// Ajout d'un carnet CardDAV : un fournisseur dans une liste, un identifiant
// et un mot de passe ; le carnet se trouve seul. Tout, sauf le mot de passe,
// survit au passage par une autre application et à une rotation.
// [impl->req~decouverte-du-carnet~1]
// [impl->req~ajout-en-lecture-seule~1]
// [impl->req~synchronisation-directe~1]
package fr.lemesre.omnicontacts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.CarnetFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.decouvrirCarnets
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.sources.ConfigurationsSources
import fr.lemesre.omnicontacts.sources.Fournisseur
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

/** Ce qu'on fait d'un carnet trouvé, au lieu d'en faire une source : son nom, son adresse, l'identifiant et le mot de passe. */
typealias EmploiCarnet = suspend (String, String, String, String) -> Unit

@Composable
fun EcranAjoutCarnet(app: OmniContactsApp, retour: () -> Unit, emploi: EmploiCarnet? = null) {
    var choisi by rememberSaveable { mutableStateOf<String?>(null) }
    val fournisseur = Fournisseur.TOUS.firstOrNull { it.nom == choisi }
    if (fournisseur == null) {
        Cadre(titre = "Ajouter un carnet", retour = retour) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                Fournisseur.TOUS.forEachIndexed { rang, propose ->
                    if (rang > 0) Filet()
                    Text(
                        if (propose == Fournisseur.AUTRE) "Autre serveur (saisie libre)" else propose.nom,
                        fontSize = 18.sp,
                        modifier = Modifier.fillMaxWidth().clickable { choisi = propose.nom }.padding(horizontal = 20.dp, vertical = 17.dp),
                    )
                }
            }
        }
    } else {
        val liste = { choisi = null }
        BackHandler(onBack = liste)
        Connexion(app, fournisseur, retour = liste, emploi = emploi, onAjoute = retour)
    }
}

@Composable
private fun Connexion(app: OmniContactsApp, fournisseur: Fournisseur, retour: () -> Unit, emploi: EmploiCarnet?, onAjoute: () -> Unit) {
    var serveur by rememberSaveable { mutableStateOf("") }
    var utilisateur by rememberSaveable { mutableStateOf("") }
    // Jamais dans l'état sauvegardé, qui sort du processus.
    var motDePasse by remember { mutableStateOf("") }
    var vcard4 by rememberSaveable { mutableStateOf(false) }
    var lectureSeule by rememberSaveable { mutableStateOf(true) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf(false) }
    var trouves by remember { mutableStateOf(emptyList<CarnetFfi>()) }
    val portee = rememberCoroutineScope()

    fun nomDe(carnet: CarnetFfi, seul: Boolean): String {
        val base = if (fournisseur == Fournisseur.AUTRE) carnet.url.substringAfter("://").substringBefore('/') else fournisseur.nom
        return if (seul) base else "$base – ${carnet.nom}"
    }

    suspend fun ajouter(carnet: CarnetFfi, seul: Boolean) {
        if (emploi != null) {
            emploi(nomDe(carnet, seul), carnet.url, utilisateur.trim(), motDePasse)
            return
        }
        val refus = horsInterface {
            val sources = app.coeur.sources()
            if (sources.any { app.configurations.carnet(it.id) == carnet.url }) {
                "Ce carnet est déjà ajouté"
            } else {
                val nom = Fournisseur.nomLibre(nomDe(carnet, seul), sources.map { it.nom })
                val id = app.coeur.ajouterSource(nom, vcard4, lectureSeule)
                app.configurations.enregistrer(id, carnet.url, utilisateur.trim(), motDePasse)
                null
            }
        }
        if (refus == null) {
            Compte.synchroniser()
            onAjoute()
        } else {
            message = refus
        }
    }

    /** Exécute une étape, son échec dit à l'écran. */
    fun etape(action: suspend () -> Unit) {
        message = null
        enCours = true
        portee.launch {
            try {
                action()
            } catch (_: ErreurFfi.Autorisation) {
                message = "Identifiant ou mot de passe refusé par le serveur"
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            } catch (erreur: GeneralSecurityException) {
                message = "Coffre indisponible (${erreur.javaClass.simpleName})"
            } finally {
                enCours = false
            }
        }
    }

    Cadre(titre = if (fournisseur == Fournisseur.AUTRE) "Autre serveur" else fournisseur.nom, retour = retour) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (fournisseur.serveur == null) {
                OutlinedTextField(
                    serveur,
                    { serveur = it },
                    label = { Text("Adresse du serveur") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ChampIdentifiant(utilisateur) { utilisateur = it }
            ChampMotDePasse(motDePasse, "Mot de passe") { motDePasse = it }
            Text(fournisseur.aide, style = MaterialTheme.typography.bodySmall)
            if (emploi == null) {
                LigneCase("Lecture seule : ne rien modifier sur le serveur", lectureSeule) { lectureSeule = it }
                Text(
                    "À garder le temps de vérifier le résultat ; « Régler » permet ensuite de synchroniser dans les deux sens.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (fournisseur == Fournisseur.AUTRE) LigneCase("Le serveur sert du vCard 4.0", vcard4) { vcard4 = it }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                enabled = !enCours,
                onClick = {
                    val adresse = fournisseur.serveur ?: Fournisseur.adresse(serveur)
                    val refus = ConfigurationsSources.refusCarnet(adresse)
                        ?: ConfigurationsSources.refusIdentifiants(utilisateur, motDePasse)
                    if (refus != null) {
                        message = refus
                    } else {
                        etape {
                            val carnets = horsInterface { decouvrirCarnets(adresse, utilisateur.trim(), motDePasse) }
                            val seul = carnets.singleOrNull()
                            if (seul != null) ajouter(seul, seul = true) else trouves = carnets
                        }
                    }
                },
            ) { Text(if (enCours) "Recherche du carnet…" else "Se connecter") }
        }
    }

    if (trouves.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { trouves = emptyList() },
            title = { Text("Quel carnet ajouter ?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    trouves.forEach { carnet ->
                        Text(
                            carnet.nom,
                            fontSize = 18.sp,
                            modifier = Modifier.fillMaxWidth().clickable {
                                trouves = emptyList()
                                etape { ajouter(carnet, seul = false) }
                            }.padding(vertical = 14.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { trouves = emptyList() }) { Text("Annuler") } },
        )
    }
}
