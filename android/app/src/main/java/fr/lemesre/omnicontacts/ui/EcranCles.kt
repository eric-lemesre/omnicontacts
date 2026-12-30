// Clés publiques OpenPGP d'un contact : les trouver, les vérifier, s'en servir.
// [impl->req~cles-publiques-openpgp~1]
// [impl->req~recherche-de-cles~1]
package fr.lemesre.omnicontacts.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.CleFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.RechercheClesFfi
import fr.lemesre.omnicontacts.coeur.annuairesDeCles
import fr.lemesre.omnicontacts.partage.Partage
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** Empreinte par groupes de quatre, plus facile à lire à voix haute. */
fun empreinteLisible(empreinte: String): String = empreinte.chunked(4).joinToString(" ")

/** Ce qu'une recherche a donné, en une phrase. */
fun bilan(recherche: RechercheClesFfi): String = when {
    recherche.nouvelles > 0u -> if (recherche.nouvelles == 1u) "Une clé ajoutée" else "${recherche.nouvelles} clés ajoutées"
    recherche.trouvees > 0u -> "Clé déjà connue, mise à jour"
    recherche.echec != null -> "Échec : ${recherche.echec}"
    else -> "Aucune clé publiée ici"
}

/** Une clé tient en quelques kilo-octets ; au-delà, ce n'en est pas une. */
private const val FICHIER_MAX = 1024 * 1024

private fun lireFichier(contexte: Context, adresse: Uri): ByteArray? = try {
    contexte.contentResolver.openInputStream(adresse)?.use { flux ->
        val lu = ByteArray(FICHIER_MAX + 1)
        var taille = 0
        while (taille < lu.size) {
            val n = flux.read(lu, taille, lu.size - taille)
            if (n < 0) break
            taille += n
        }
        lu.copyOf(taille).takeIf { taille <= FICHIER_MAX }
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

@Composable
fun EcranCles(app: OmniContactsApp, id: String, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var nom by remember { mutableStateOf("") }
    var cles by remember { mutableStateOf(emptyList<CleFfi>()) }
    var hotes by remember { mutableStateOf(emptyMap<String, List<String>>()) }
    var bilans by remember { mutableStateOf(emptyMap<String, String>()) }
    var enCours by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var aRetirer by remember { mutableStateOf<CleFfi?>(null) }
    val actifs = remember { app.annuaires }
    suspend fun charger() = essayer(contexte) {
        nom = app.coeur.fiche(id).nom
        cles = app.coeur.clesPubliques(id)
        hotes = actifs.associateWith { app.coeur.hotesDesCles(id, it) }
        app.relireMarquees()
    }
    LaunchedEffect(id) { charger() }
    fun agir(action: () -> Unit) {
        message = null
        portee.launch {
            try {
                horsInterface(action)
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            }
            charger()
        }
    }
    val fichier = rememberLauncherForActivityResult(OpenDocument()) { adresse ->
        if (adresse != null) {
            agir {
                val lu = lireFichier(contexte, adresse)
                if (lu == null) message = "Ce fichier n'a pas pu être lu" else app.coeur.ajouterCles(id, lu, "Fichier")
            }
        }
    }

    Cadre(titre = "Clés de chiffrement", retour = retour, panneau = false) {
        Blocs {
            if (nom.isNotEmpty()) TitreBloc(nom)
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            if (cles.isEmpty()) Aide("Aucune clé OpenPGP pour ce contact. Une clé publique permet de lui écrire un message que cette personne seule peut lire.")
            cles.forEach { cle ->
                BlocCle(
                    cle,
                    onVerifier = { voulu -> agir { app.coeur.verifierCle(id, cle.empreinte, voulu) } },
                    onRetirer = { aRetirer = cle },
                )
            }
            TitreBloc("Chercher sa clé")
            Bloc {
                annuairesDeCles().filter { it.code in actifs }.forEachIndexed { rang, annuaire ->
                    if (rang > 0) Filet()
                    val vers = hotes[annuaire.code].orEmpty()
                    val precision = when {
                        enCours == annuaire.code -> "Recherche…"
                        bilans[annuaire.code] != null -> bilans[annuaire.code]
                        vers.isEmpty() -> if (annuaire.code == "github") "Aucun compte GitHub sur cette fiche" else "Aucune adresse e-mail sur cette fiche"
                        else -> "Demande envoyée à ${vers.joinToString(", ")}"
                    }
                    LigneReglage(annuaire.nom, precision) {
                        if (enCours == null && vers.isNotEmpty()) {
                            enCours = annuaire.code
                            agir {
                                try {
                                    bilans = bilans + (annuaire.code to bilan(app.coeur.chercherCles(id, annuaire.code)))
                                } finally {
                                    enCours = null
                                }
                            }
                        }
                    }
                }
                if (actifs.isNotEmpty()) Filet()
                LigneReglage("Choisir les annuaires", if (actifs.isEmpty()) "Aucun n'est activé" else null) { ouvrir(Ecran.AnnuairesCles) }
            }
            TitreBloc("L'ajouter soi-même")
            Bloc {
                LigneReglage("Coller", "Le texte qui commence par « BEGIN PGP PUBLIC KEY BLOCK »") {
                    val copie = contexte.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(contexte)?.toString().orEmpty()
                    agir { app.coeur.ajouterCles(id, copie.toByteArray(), "Collage") }
                }
                Filet()
                LigneReglage("Ouvrir un fichier", "Une clé reçue, .asc ou .gpg") { fichier.launch(arrayOf("*/*")) }
            }
        }
    }
    aRetirer?.let { cle ->
        AlertDialog(
            onDismissRequest = { aRetirer = null },
            title = { Text("Retirer cette clé ?") },
            text = { Text(empreinteLisible(cle.empreinte)) },
            confirmButton = {
                TextButton({
                    aRetirer = null
                    agir { app.coeur.retirerCle(id, cle.empreinte) }
                }) { Text("Retirer") }
            },
            dismissButton = { TextButton({ aRetirer = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun BlocCle(cle: CleFfi, onVerifier: (Boolean) -> Unit, onRetirer: () -> Unit) {
    val contexte = LocalContext.current
    Bloc {
        Text(
            cle.identites.joinToString("\n").ifEmpty { "Clé sans nom" },
            Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, top = 12.dp),
            fontSize = 18.sp,
        )
        Text(
            empreinteLisible(cle.empreinte),
            Modifier.padding(horizontal = MARGE_CONTENU, vertical = 6.dp),
            fontFamily = FontFamily.Monospace,
            fontSize = 15.sp,
        )
        Text(
            "Créée le ${DateFormat.getDateInstance(DateFormat.LONG).format(Date(cle.creation))} · ${cle.provenance}",
            Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, bottom = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
        )
        // [impl->req~cles-expirees~1]
        cle.expiration?.let { fin ->
            val jour = DateFormat.getDateInstance(DateFormat.LONG).format(Date(fin))
            Text(
                if (cle.expiree) "Expirée depuis le $jour : cherchez-la de nouveau, la personne a pu la prolonger." else "Expire le $jour",
                Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, bottom = 8.dp),
                color = if (cle.expiree) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
            )
        }
        if (cle.revoquee) {
            Text(
                "Cette clé annonce qu'elle est révoquée : ne l'utilisez plus.",
                Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, bottom = 8.dp),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Filet()
        LigneInterrupteur("J'ai vérifié l'empreinte", cle.verifiee, onVerifier)
        Filet()
        LigneReglage("Copier") {
            contexte.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Clé publique", cle.texte))
        }
        Filet()
        LigneReglage("Partager", "Vers une application de chiffrement, par exemple") { Partage.partagerTexte(contexte, cle.texte) }
        Filet()
        LigneReglage("Retirer") { onRetirer() }
    }
    if (!cle.verifiee) Aide("Lisez l'empreinte à la personne, de vive voix ou par un moyen sûr. Si elle a la même, la clé est bien la sienne.")
}

/** Annuaires activés un par un ; aucun ne l'est au départ. */
@Composable
fun EcranAnnuairesCles(app: OmniContactsApp, retour: () -> Unit) {
    var actifs by remember { mutableStateOf(app.annuaires) }
    Cadre(titre = "Annuaires de clés", retour = retour, panneau = false) {
        Blocs {
            Aide("Activer un annuaire n'envoie rien. Il n'est interrogé que lorsque vous lancez une recherche, depuis « Clés de chiffrement » dans le menu « Plus » d'un contact.")
            Bloc {
                annuairesDeCles().forEachIndexed { rang, annuaire ->
                    if (rang > 0) Filet()
                    LigneInterrupteur(annuaire.nom, annuaire.code in actifs) { voulu ->
                        actifs = if (voulu) actifs + annuaire.code else actifs - annuaire.code
                        app.annuaires = actifs
                    }
                }
            }
            Aide(
                "Le domaine de l'adresse (exemple.org pour nom@exemple.org) et keys.openpgp.org reçoivent l'adresse e-mail du contact. " +
                    "GitHub reçoit le nom de son compte. Chacun voit aussi l'adresse internet du téléphone.",
            )
        }
    }
}
