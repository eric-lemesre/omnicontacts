// Sources : liste, réglages, synchronisation à la demande, et import des
// contacts du téléphone, carte SIM en lecture seule, compte Google.
// [impl->req~synchronisation-directe~1]
// [impl->req~source-sim-lecture-seule~1]
package fr.lemesre.omnicontacts.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.stockage.CompteTelephone
import fr.lemesre.omnicontacts.stockage.ComptesTelephone
import fr.lemesre.omnicontacts.stockage.EnvoiCompte
import fr.lemesre.omnicontacts.stockage.LectureImpossible
import fr.lemesre.omnicontacts.stockage.StockageLocal
import kotlinx.coroutines.launch

/** Ce que chaque compte du téléphone n'a pas envoyé ; le stockage local n'envoie rien par nature. */
// [impl->req~contacts-jamais-envoyes~1]
private fun envois(app: OmniContactsApp, contexte: Context, sources: List<SourceFfi>): Map<String, EnvoiCompte> = buildMap {
    val stockage = StockageLocal(contexte)
    for (source in sources) {
        val compte = app.configurations.compteDe(source.id)?.takeUnless { it.local } ?: continue
        try {
            put(source.id, stockage.envoi(compte))
        } catch (_: LectureImpossible) {
            // Sans réponse, rien à en dire.
        } catch (_: SecurityException) {
            return@buildMap
        }
    }
}

@Composable
fun EcranSources(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var sources by remember { mutableStateOf(emptyList<SourceFfi>()) }
    var aRegler by remember { mutableStateOf<SourceFfi?>(null) }
    var aReconnecter by remember { mutableStateOf<SourceFfi?>(null) }
    var aCopier by remember { mutableStateOf<List<String>?>(null) }

    var envois by remember { mutableStateOf(emptyMap<String, EnvoiCompte>()) }
    var ecartes by remember { mutableStateOf(emptyList<CompteTelephone>()) }
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()

    suspend fun charger() {
        sources = horsInterface { app.coeur.sources() }
        ecartes = horsInterface {
            try {
                ComptesTelephone(contexte.applicationContext).lister().filter(app.configurations::ecarte)
            } catch (_: SecurityException) {
                emptyList()
            }
        }
        envois = horsInterface { envois(app, contexte.applicationContext, sources) }
    }

    fun reprendre(compte: CompteTelephone) {
        portee.launch {
            try {
                horsInterface { app.configurations.reprendre(compte, app.coeur::ajouterSourceImport) }
                Compte.synchroniser()
            } catch (erreur: ErreurFfi) {
                app.signaler(compte.libelle, erreur.message.orEmpty())
            }
            charger()
        }
    }
    LaunchedEffect(app.synchronisations) { charger() }

    val origines = lireOrigines(app)
    Cadre(titre = "Sources", retour = retour, panneau = false) {
        Blocs {
            sources.forEach { source ->
                Bloc {
                    // La SIM reste en lecture seule (ADR-0016) : rien à y
                    // régler ; un compte du téléphone peut être écrit (ADR-0027).
                    val carnet = app.configurations.carnet(source.id)
                    val compte = app.configurations.compteDe(source.id)
                    val origine = when {
                        carnet != null -> carnet
                        compte != null -> etatEcriture(source)
                        source.id == app.configurations.sourceSim -> "Lue sur ce téléphone, sans jamais y écrire"
                        else -> "Importée à la demande, rien à régler"
                    }
                    Row(
                        Modifier.padding(start = MARGE_CONTENU, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PastilleOrigine(source.nom, origines, 32.dp, nommee = true)
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(source.nom, fontSize = 18.sp)
                            listOfNotNull(compte?.gestion, origine, carnet?.let { resume(source) }).forEach {
                                Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (carnet != null || compte != null) BoutonModifier("Régler ${source.nom}") { aRegler = source }
                        BoutonRetirer("Retirer ${source.nom}") { ouvrir(Ecran.Retrait(source.id, source.nom)) }
                    }
                    app.echecs[source.nom]?.let { Refus("Dernier échec : $it") }
                    envois[source.id]?.let { envoi ->
                        envoi.alerte?.let { if (envoi.aucunEnvoye) Refus(it) else Aide(it) }
                        // [impl->req~copie-en-masse~1]
                        if (envoi.aucunEnvoye) {
                            Filet()
                            LigneAction("Les copier dans un autre compte", icone = null) {
                                portee.launch {
                                    essayer(contexte) { aCopier = app.coeur.fichesSeulementDans(source.id) }
                                    if (aCopier?.isEmpty() == true) {
                                        aCopier = null
                                        Toast.makeText(contexte, "Ces contacts sont déjà tous dans un autre compte", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    }
                    if (app.configurations.utilisateur(source.id) != null) {
                        Filet()
                        LigneAction("Changer les identifiants", icone = null) { aReconnecter = source }
                    }
                }
            }
            // [impl->req~comptes-du-telephone~2]
            ecartes.forEach { compte ->
                Bloc {
                    LigneReglage(compte.libelle, "Présent sur ce téléphone, non repris : toucher pour reprendre ses contacts") {
                        reprendre(compte)
                    }
                }
            }
            Bloc {
                LigneAction("Ajouter un carnet") { ouvrir(Ecran.AjoutCarnet) }
                if (sources.isNotEmpty()) {
                    Filet()
                    LigneAction("Synchroniser maintenant", Icones.Synchroniser) { Compte.synchroniser() }
                }
            }
            SectionStockageLocal(app) { charger() }
            SectionCarteSim(app, configuree = sources.any { it.id == app.configurations.sourceSim }) { charger() }
            SectionGoogle(app)
        }
    }

    aCopier?.let { fiches ->
        DialogueCopie(app, fiches, onFermer = { aCopier = null }) {
            aCopier = null
            Toast.makeText(contexte, it, Toast.LENGTH_LONG).show()
        }
    }
    aReconnecter?.let { source ->
        DialogueIdentifiants(app, source, onFermer = { aReconnecter = null }) {
            aReconnecter = null
            Compte.synchroniser()
        }
    }
    aRegler?.let { source ->
        val fermer = { aRegler = null }
        val regle: suspend () -> Unit = {
            aRegler = null
            charger()
        }
        when (val compte = app.configurations.compteDe(source.id)) {
            null -> EcranReglages(app, source, fermer, regle)
            else -> EcranEcriture(app, source, compte, fermer, regle)
        }
    }
}
