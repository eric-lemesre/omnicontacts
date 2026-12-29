// Canaux d'une fiche : un bouton par canal disponible, préférés pro et
// perso marqués, ouvrant l'application concernée ; notes, messageries
// déclarées, messageries installées détectées, classements.
// [impl->req~actions-triees-par-preference~2]
// [impl->req~detection-assistee-canaux~2]
// [impl->req~note-par-canal~1]
package fr.lemesre.omnicontacts.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.ActionsCanaux
import fr.lemesre.omnicontacts.canaux.ApplicationsMessageries
import fr.lemesre.omnicontacts.canaux.DetectionCanaux
import fr.lemesre.omnicontacts.canaux.Numeros.lisible
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import kotlinx.coroutines.launch

/** Messageries proposées à la déclaration : code et libellé. */
private val MESSAGERIES = listOf("whatsapp" to "WhatsApp", "signal" to "Signal", "telegram" to "Telegram", "matrix" to "Matrix")

/** Canaux filtrables : code et libellé. */
val CANAUX_FILTRABLES = listOf("appel" to "Appel", "sms" to "SMS", "email" to "E-mail") + MESSAGERIES

@Composable
fun SectionCanaux(app: OmniContactsApp, fiche: FicheFfi, detectes: List<CanalFfi>, onPreferes: () -> Unit, recharger: suspend () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var ajout by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<CanalFfi?>(null) }
    var details by remember { mutableStateOf<List<CanalFfi>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun modifier(appel: () -> Unit) {
        portee.launch {
            message = try {
                horsInterface(appel)
                null
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
            recharger()
        }
    }

    fun ouvrir(canal: CanalFfi) {
        message = joindre(app, contexte, fiche, canal)
    }

    TitreBloc("Joindre")
    Bloc {
        DetectionCanaux.parCoordonnee(fiche.canaux + detectes).forEachIndexed { rang, canaux ->
            if (rang > 0) Filet()
            LigneCoordonnee(canaux, typeDe(fiche, canaux), onOuvrir = ::ouvrir) { details = canaux }
        }
        message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
        FlowRow(Modifier.padding(horizontal = 12.dp)) {
            TextButton(onClick = { ajout = true }) { Text("Ajouter une messagerie") }
            TextButton(onClick = onPreferes, enabled = fiche.canaux.isNotEmpty()) { Text("Moyens préférés") }
        }
    }

    details?.let { canaux ->
        DialogueCoordonnee(
            canaux,
            onFermer = { details = null },
            onNote = {
                details = null
                note = it
            },
            onGarder = {
                details = null
                modifier { app.coeur.declarerCanal(fiche.id, it.code, it.identifiant) }
            },
        ) {
            details = null
            modifier { app.coeur.retirerCanal(fiche.id, it.cle) }
        }
    }
    if (ajout) {
        val numeros = fiche.champs.filter { it.champ == ChampFfi.TELEPHONE }.flatMap { it.valeurs }.map { it.texte }
        DialogueMessagerie(numeros, onAnnuler = { ajout = false }) { code, identifiant ->
            ajout = false
            modifier { app.coeur.declarerCanal(fiche.id, code, identifiant) }
        }
    }
    note?.let { canal ->
        DialogueNote(canal, onAnnuler = { note = null }) { texte ->
            note = null
            modifier { app.coeur.annoterCanal(fiche.id, canal.cle, texte) }
        }
    }
}

/**
 * Ouvre l'application du canal ; rend le motif d'un échec, ou null. Un
 * numéro s'ouvre dans le composeur : l'appel ne part jamais d'un seul geste.
 */
fun ouvrirCanal(contexte: Context, canal: CanalFfi): String? {
    val uri = ActionsCanaux.uri(canal.code, canal.identifiant) ?: return "${canal.libelle} ne s'ouvre pas d'ici"
    val action = when {
        uri.startsWith("tel:") -> Intent.ACTION_DIAL
        uri.startsWith("smsto:") || uri.startsWith("mailto:") -> Intent.ACTION_SENDTO
        else -> Intent.ACTION_VIEW
    }
    val intention = Intent(action, uri.toUri())
    // La messagerie elle-même d'abord ; à défaut, ce qui sait ouvrir son lien.
    val paquet = ApplicationsMessageries.paquet(contexte.packageManager, canal.code)
    if (paquet != null) {
        try {
            contexte.startActivity(Intent(intention).setPackage(paquet))
            return null
        } catch (_: ActivityNotFoundException) {
            // Cette version de la messagerie n'ouvre pas ses propres liens.
        }
    }
    return try {
        contexte.startActivity(intention)
        null
    } catch (_: ActivityNotFoundException) {
        "Aucune application pour ${canal.libelle}"
    }
}

/** Fonds des boutons ronds, assez soutenus pour une icône blanche. */
val VERT = Color(0xFF14804A)
val BLEU = Color(0xFF1F6FC2)

/** Bouton rond d'une action, à la taille de ceux des canaux. */
@Composable
fun BoutonRond(icone: ImageVector, fond: Color, libelle: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = libelle },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(fond), contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = null, Modifier.size(18.dp), tint = Color.White)
        }
    }
}

/** Fond du bouton d'un canal ; l'icône y est blanche. */
private fun couleur(canal: CanalFfi): Color = when (canal.code) {
    "appel" -> VERT
    "sms" -> BLEU
    "email" -> Color(0xFF6B6B70)
    else -> Color(0xFF7059BF)
}

/** Bouton rond d'un canal ; une messagerie porte l'icône de son application, à défaut son initiale. */
@Composable
fun BoutonCanal(canal: CanalFfi, taille: Dp, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(
            role = Role.Button,
            onClickLabel = "${canal.libelle} ${lisible(canal.identifiant)}",
            onClick = onClick,
        ).semantics { contentDescription = "${canal.libelle} ${lisible(canal.identifiant)}" },
        contentAlignment = Alignment.Center,
    ) { PastilleCanal(canal, taille) }
}

/** Icône ronde d'un canal, décorative : le canal est toujours nommé à côté ou par son bouton. */
@Composable
fun PastilleCanal(canal: CanalFfi, taille: Dp) {
    val paquets = LocalContext.current.packageManager
    val cote = with(LocalDensity.current) { taille.roundToPx() }
    val application = remember(canal.code, cote) { ApplicationsMessageries.icone(paquets, canal.code, cote)?.asImageBitmap() }
    Box(contentAlignment = Alignment.Center) {
        if (application != null) {
            Image(application, contentDescription = null, Modifier.size(taille).clip(CircleShape))
            return@Box
        }
        Box(Modifier.size(taille).clip(CircleShape).background(couleur(canal)), contentAlignment = Alignment.Center) {
            val icone = when (canal.code) {
                "appel" -> Icones.Telephone
                "sms" -> Icones.Message
                "email" -> Icones.Email
                else -> null
            }
            if (icone != null) {
                Icon(icone, contentDescription = null, Modifier.size(taille * 0.5f), tint = Color.White)
            } else {
                Text(initiale(canal.libelle), Modifier.clearAndSetSemantics {}, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Type sous lequel la fiche range un numéro ou un e-mail : « Mobile », « E-mail pro. »… ; null s'il n'en dit rien. */
fun typeDe(fiche: FicheFfi, canaux: List<CanalFfi>): String? {
    val identifiants = canaux.map { it.identifiant }
    for (champ in listOf(ChampFfi.TELEPHONE, ChampFfi.EMAIL)) {
        val valeur = fiche.champs.filter { it.champ == champ }.flatMap { it.valeurs }.firstOrNull { it.texte in identifiants } ?: continue
        val nom = nomDuType(champ, valeur.types)?.takeIf { it != "Autre" } ?: return null
        return when {
            champ != ChampFfi.EMAIL -> nom
            libellePersonnalise(valeur.types) != null -> "E-mail — $nom"
            else -> "E-mail ${nom.lowercase()}"
        }
    }
    return null
}

/** Nature d'une coordonnée : « Téléphone » pour un numéro, dont les messageries se voient à leur icône. */
private fun nature(canaux: List<CanalFfi>): String =
    if (canaux.any { it.code == "appel" }) "Téléphone" else canaux.map { it.libelle }.distinct().joinToString(", ")

/** Boutons au-delà desquels ils passent sous la coordonnée, faute de place à côté. */
private const val BOUTONS_A_COTE = 3

/** Un numéro ou une adresse, et les canaux qui y mènent ; la toucher ouvre ses réglages. */
@Composable
private fun LigneCoordonnee(canaux: List<CanalFfi>, type: String?, onOuvrir: (CanalFfi) -> Unit, onDetails: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Notes et réglages", onClick = onDetails)
            .padding(start = MARGE_CONTENU, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(type ?: nature(canaux), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(lisible(canaux.first().identifiant), fontSize = 18.sp)
            canaux.forEach { canal ->
                val marques = listOfNotNull("travail".takeIf { canal.preferePro }, "privé".takeIf { canal.preferePerso })
                if (marques.isNotEmpty()) {
                    Text("★ ${canal.libelle} préféré (${marques.joinToString(" et ")})", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                }
                canal.note?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (canaux.size > BOUTONS_A_COTE) {
                // Le bouton fait 48 dp autour d'une icône de 36 : on l'aligne sur le texte.
                FlowRow(Modifier.offset(x = (-6).dp).padding(top = 4.dp)) {
                    canaux.forEach { canal -> BoutonCanal(canal, 36.dp) { onOuvrir(canal) } }
                }
            }
        }
        if (canaux.size <= BOUTONS_A_COTE) canaux.forEach { canal -> BoutonCanal(canal, 36.dp) { onOuvrir(canal) } }
    }
}

/**
 * Réglages des canaux d'une même coordonnée : note, retrait d'une messagerie
 * enregistrée ; une messagerie détectée s'enregistre pour pouvoir la classer.
 */
@Composable
private fun DialogueCoordonnee(
    canaux: List<CanalFfi>,
    onFermer: () -> Unit,
    onNote: (CanalFfi) -> Unit,
    onGarder: (CanalFfi) -> Unit,
    onRetirer: (CanalFfi) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(lisible(canaux.first().identifiant)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                canaux.forEach { canal ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(canal.libelle, Modifier.weight(1f))
                        if (DetectionCanaux.estDetecte(canal)) {
                            TextButton(onClick = { onGarder(canal) }) { Text("Enregistrer") }
                        } else {
                            TextButton(onClick = { onNote(canal) }) { Text("Note") }
                        }
                        if (canal.declare) TextButton(onClick = { onRetirer(canal) }) { Text("Retirer") }
                    }
                }
                if (canaux.any { DetectionCanaux.estDetecte(it) }) {
                    Text(
                        "Une messagerie détectée s'utilise telle quelle ; l'enregistrer permet de la préférer, de l'annoter et de filtrer la liste.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onFermer) { Text("Fermer") } },
    )
}

/** Déclaration d'une messagerie : type, puis numéro de la fiche ou pseudonyme. */
@Composable
private fun DialogueMessagerie(numeros: List<String>, onAnnuler: () -> Unit, onConfirmer: (String, String) -> Unit) {
    var code by remember { mutableStateOf("signal") }
    var autre by remember { mutableStateOf("") }
    var identifiant by remember { mutableStateOf(numeros.firstOrNull().orEmpty()) }
    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text("Ajouter une messagerie") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (MESSAGERIES + ("" to "Autre…")).forEach { (valeur, nom) ->
                    Row(Modifier.fillMaxWidth().clickable { code = valeur }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = code == valeur, onClick = { code = valeur })
                        Text(nom)
                    }
                }
                if (code.isEmpty()) {
                    OutlinedTextField(autre, { autre = it }, label = { Text("Nom de la messagerie") }, singleLine = true)
                }
                Text("Numéro de la fiche, ou pseudonyme", style = MaterialTheme.typography.titleSmall)
                numeros.forEach { numero ->
                    Row(Modifier.fillMaxWidth().clickable { identifiant = numero }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = identifiant == numero, onClick = { identifiant = numero })
                        Text(lisible(numero))
                    }
                }
                OutlinedTextField(identifiant, { identifiant = it }, label = { Text("Identifiant (@pseudo…)") }, singleLine = true)
            }
        },
        confirmButton = {
            val type = if (code.isEmpty()) autre.trim() else code
            TextButton(enabled = type.isNotEmpty() && identifiant.isNotBlank(), onClick = { onConfirmer(type, identifiant.trim()) }) {
                Text("Ajouter")
            }
        },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

@Composable
private fun DialogueNote(canal: CanalFfi, onAnnuler: () -> Unit, onConfirmer: (String) -> Unit) {
    var texte by remember { mutableStateOf(canal.note.orEmpty()) }
    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text("Note — ${canal.libelle} ${lisible(canal.identifiant)}") },
        text = { OutlinedTextField(texte, { texte = it }, label = { Text("Note (vide : aucune)") }) },
        confirmButton = { TextButton(onClick = { onConfirmer(texte) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}
