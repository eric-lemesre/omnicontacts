// Canaux d'une fiche : un bouton par canal disponible, préférés pro et
// perso marqués, ouvrant l'application concernée ; notes, messageries
// déclarées, messageries installées détectées, classements.
// [impl->req~actions-triees-par-preference~2]
// [impl->req~detection-assistee-canaux~2]
// [impl->req~note-par-canal~1]
package fr.lemesre.omnicontacts.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.ActionsCanaux
import fr.lemesre.omnicontacts.canaux.ApplicationsMessageries
import fr.lemesre.omnicontacts.canaux.DetectionCanaux
import fr.lemesre.omnicontacts.canaux.Numeros.avecDrapeau
import fr.lemesre.omnicontacts.canaux.Numeros.lisible
import fr.lemesre.omnicontacts.canaux.Plateforme
import fr.lemesre.omnicontacts.canaux.Plateformes
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.partage.Partage
import kotlinx.coroutines.launch

/** Messageries proposées à la déclaration : code et libellé. */
private val MESSAGERIES = listOf("whatsapp" to "WhatsApp", "signal" to "Signal", "telegram" to "Telegram", "matrix" to "Matrix (Element)")

/** Canaux filtrables : code et libellé. */
val CANAUX_FILTRABLES = listOf("appel" to "Appel", "sms" to "SMS", "email" to "E-mail") + MESSAGERIES + Plateformes.TOUTES.map { it.nom to it.nom }

/** Identifiant d'un canal, tel qu'on le lit : un numéro mis en forme, un compte à la lettre. */
private fun lu(canal: CanalFfi, drapeau: Boolean = false): String = when {
    Plateformes.de(canal.code) != null -> canal.identifiant
    drapeau -> avecDrapeau(canal.identifiant)
    else -> lisible(canal.identifiant)
}

@Composable
fun SectionCanaux(app: OmniContactsApp, fiche: FicheFfi, detectes: List<CanalFfi>, onPreferes: () -> Unit, recharger: suspend () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var ajout by rememberSaveable { mutableStateOf(false) }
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

    TitreBloc("Joindre", onPreferes)
    Bloc {
        DetectionCanaux.parCoordonnee(fiche.canaux + detectes).forEachIndexed { rang, canaux ->
            if (rang > 0) Filet()
            LigneCoordonnee(canaux, typeDe(fiche, canaux), onOuvrir = ::ouvrir, onRegler = onPreferes) { details = canaux }
        }
        message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
        Filet()
        LigneAction("Ajouter une messagerie ou un réseau") { ajout = true }
        if (fiche.canaux.isNotEmpty()) LigneAction("Moyens préférés", Icones.Etoile, onPreferes)
    }

    details?.let { canaux ->
        EcranCoordonnee(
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
        EcranMessagerie(fiche, numeros, onAnnuler = { ajout = false }) { code, identifiant ->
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
    val uri = ActionsCanaux.uri(canal.code, canal.identifiant) ?: return copier(contexte, canal)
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

/** Copie un identifiant qu'aucun lien n'ouvre, et le dit. */
// [impl->req~identifiants-de-plateformes~1]
private fun copier(contexte: Context, canal: CanalFfi): String {
    contexte.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(canal.libelle, canal.identifiant))
    return "« ${canal.identifiant} » est copié : ${canal.libelle} n'ouvre pas ce compte par un lien"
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
fun BoutonCanal(canal: CanalFfi, taille: Dp, onAppuiLong: () -> Unit, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).combinedClickable(
            role = Role.Button,
            onClickLabel = "${canal.libelle} ${lu(canal)}",
            onLongClickLabel = REGLER,
            onLongClick = onAppuiLong,
            onClick = onClick,
        ).semantics { contentDescription = "${canal.libelle} ${lu(canal)}" },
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
private fun LigneCoordonnee(
    canaux: List<CanalFfi>,
    type: String?,
    onOuvrir: (CanalFfi) -> Unit,
    onRegler: () -> Unit,
    onDetails: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Notes et réglages", onClick = onDetails)
            .padding(start = MARGE_CONTENU, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(type ?: nature(canaux), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(lu(canaux.first(), drapeau = true), fontSize = 18.sp)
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
                    canaux.forEach { canal -> BoutonCanal(canal, 36.dp, onRegler) { onOuvrir(canal) } }
                }
            }
        }
        if (canaux.size <= BOUTONS_A_COTE) canaux.forEach { canal -> BoutonCanal(canal, 36.dp, onRegler) { onOuvrir(canal) } }
    }
}

/**
 * Réglages des canaux d'une même coordonnée : note, retrait d'une messagerie
 * enregistrée ; une messagerie détectée s'enregistre pour pouvoir la classer.
 */
@Composable
private fun EcranCoordonnee(
    canaux: List<CanalFfi>,
    onFermer: () -> Unit,
    onNote: (CanalFfi) -> Unit,
    onGarder: (CanalFfi) -> Unit,
    onRetirer: (CanalFfi) -> Unit,
) {
    var aRetirer by remember { mutableStateOf<CanalFfi?>(null) }
    PleinEcran(onFermer) {
        Cadre(titre = lu(canaux.first(), drapeau = true), retour = onFermer, panneau = false) {
            Blocs {
                Bloc {
                    canaux.forEachIndexed { rang, canal ->
                        if (rang > 0) Filet(debut = 68.dp)
                        Row(
                            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PastilleCanal(canal, 32.dp)
                            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                Text(canal.libelle, fontSize = 18.sp)
                                canal.note?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            if (DetectionCanaux.estDetecte(canal)) {
                                BoutonIcone(Icones.Ajouter, "Enregistrer ${canal.libelle}") { onGarder(canal) }
                            } else {
                                BoutonModifier("Modifier la note de ${canal.libelle}") { onNote(canal) }
                            }
                            if (canal.declare) BoutonRetirer("Retirer ${canal.libelle}") { aRetirer = canal }
                        }
                    }
                }
                if (canaux.any { DetectionCanaux.estDetecte(it) }) {
                    Aide(
                        "Une messagerie détectée s'utilise telle quelle ; l'ajouter par « + » permet de la préférer, " +
                            "de l'annoter et de filtrer la liste.",
                    )
                }
            }
        }
        aRetirer?.let { canal ->
            Confirmation(
                "Retirer ${canal.libelle} ?",
                "Cette messagerie quitte la fiche, avec sa note.",
                "Retirer",
                onFermer = { aRetirer = null },
                retrait = true,
            ) { onRetirer(canal) }
        }
    }
}

/** Messageries qui se rattachent à un numéro ; les autres, à un compte. */
private val PAR_NUMERO = listOf("whatsapp", "signal", "telegram", "")

/** Déclaration d'une messagerie ou d'un réseau : type, puis numéro de la fiche ou compte. */
@Composable
private fun EcranMessagerie(fiche: FicheFfi, numeros: List<String>, onAnnuler: () -> Unit, onConfirmer: (String, String) -> Unit) {
    val contexte = LocalContext.current
    val sites = fiche.champs.filter { it.champ == ChampFfi.URL }.flatMap { it.valeurs }.map { it.texte }
    var message by remember { mutableStateOf<String?>(null) }
    var code by rememberSaveable { mutableStateOf("signal") }
    var autre by rememberSaveable { mutableStateOf("") }
    // Vide : un pseudonyme, à écrire.
    var numero by rememberSaveable { mutableStateOf(numeros.firstOrNull().orEmpty()) }
    var pseudonyme by rememberSaveable { mutableStateOf("") }
    val type = if (code.isEmpty()) autre.trim() else code
    val plateforme = Plateformes.assistee(type)
    val offerts = if (code in PAR_NUMERO) numeros.distinct() else emptyList()
    val identifiant = numero.takeIf { it in offerts } ?: plateforme?.let { Plateformes.compte(it, pseudonyme) } ?: pseudonyme.trim()
    EcranSaisie(
        titre = "Messagerie ou réseau",
        valide = type.isNotEmpty() && identifiant.isNotEmpty(),
        modifiee = autre.isNotBlank() || pseudonyme.isNotBlank(),
        onAnnuler = onAnnuler,
        action = "Ajouter",
        onValider = { onConfirmer(type, identifiant) },
    ) {
        Bloc {
            val noms = (MESSAGERIES + Plateformes.TOUTES.map { it.nom to it.nom } + ("" to "Autre…")).toMap()
            ListeDeroulante("Messagerie", noms.keys.toList(), code, { noms.getValue(it) }) { choisi ->
                code = choisi
                // Le profil est peut-être déjà parmi les sites de la fiche.
                if (pseudonyme.isBlank()) pseudonyme = Plateformes.assistee(choisi)?.let { Plateformes.parmi(it, sites) }.orEmpty()
            }
            if (code.isEmpty()) {
                Filet()
                ChampBloc(autre, "Nom de la messagerie") { autre = it }
            }
        }
        Bloc {
            if (offerts.isNotEmpty()) {
                ListeDeroulante("Identifiant", offerts + "", numero, { if (it.isEmpty()) "Pseudonyme…" else avecDrapeau(it) }) { numero = it }
            }
            if (numero !in offerts) {
                if (offerts.isNotEmpty()) Filet()
                ChampBloc(pseudonyme, "Compte (${plateforme?.exemple ?: "@nom"})", clavier = PSEUDONYME) { pseudonyme = it }
            }
        }
        message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
        if (plateforme != null && numero !in offerts) {
            AssistantCompte(
                fiche,
                plateforme,
                identifiant,
                onOuvrir = { adresse -> message = ouvrirAdresse(contexte, adresse) },
                onTrouve = { trouvee, compte ->
                    message = null
                    code = trouvee.code
                    numero = ""
                    pseudonyme = compte
                },
                onRefus = { message = it },
            )
        }
    }
}

/**
 * Ouvre une adresse du web, au besoin dans le [navigateur] même si une
 * application sait l'ouvrir ; rend le motif d'un échec, ou null.
 */
fun ouvrirAdresse(contexte: Context, adresse: String, navigateur: Boolean = false): String? = try {
    val intention = Intent(Intent.ACTION_VIEW, adresse.toUri())
    // Seul un navigateur accepte une adresse sans hôte : c'est lui que ce sélecteur désigne.
    if (navigateur) intention.selector = Intent(Intent.ACTION_VIEW, "https:".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
    contexte.startActivity(intention)
    null
} catch (_: ActivityNotFoundException) {
    "Aucune application pour ouvrir cette page"
}

/** Comptes que la personne a ailleurs, sauf les suites de chiffres : elle reprend souvent le même nom. */
fun comptesAilleurs(canaux: List<CanalFfi>, plateforme: Plateforme): List<String> = canaux
    .filter { it.declare && it.code != plateforme.code && (Plateformes.de(it.code) != null || it.identifiant.startsWith("@")) }
    .map { it.identifiant.removePrefix("@").substringBefore('@').substringBefore(':') }
    .filter { compte -> compte.any { it.isLetter() } }
    .distinct()

/**
 * Aide à trouver un compte : le chercher sur la plateforme, coller ce qu'on y a
 * copié, essayer un nom pris ailleurs, et vérifier en ouvrant le profil.
 */
// [impl->req~assistant-de-compte~2]
@Composable
private fun AssistantCompte(
    fiche: FicheFfi,
    plateforme: Plateforme,
    compte: String,
    onOuvrir: (String) -> Unit,
    onTrouve: (Plateforme, String) -> Unit,
    onRefus: (String) -> Unit,
) {
    val contexte = LocalContext.current
    val nomme = fiche.champs.any { it.champ == ChampFfi.NOM_AFFICHE || it.champ == ChampFfi.NOM_STRUCTURE }
    val recherche = plateforme.chercher(fiche.nom).takeIf { nomme }
    val web = plateforme.chercherSurLeWeb(fiche.nom).takeIf { nomme }
    // Sa recherche à elle s'ouvre déjà dans son application.
    val application = remember(plateforme) {
        if (recherche != null) null else ApplicationsMessageries.paquet(contexte.packageManager, plateforme.code)?.let(contexte.packageManager::getLaunchIntentForPackage)
    }
    TitreBloc("Trouver le compte")
    Bloc {
        if (recherche != null) {
            LigneReglage("Chercher « ${fiche.nom} »", "Le nom part vers ${recherche.toUri().host}") { onOuvrir(recherche) }
            Filet()
        }
        if (application != null) {
            LigneReglage("Ouvrir ${plateforme.nom}", "Pour y copier son nom de compte") { contexte.startActivity(application) }
            Filet()
        }
        if (web != null) {
            LigneReglage("Chercher sur le web", "« ${fiche.nom} » part vers ${web.toUri().host}") { onOuvrir(web) }
            Filet()
        }
        LigneReglage("Lui demander", "Un message prêt, à relire puis envoyer par l'application de votre choix") {
            Partage.partagerTexte(contexte, demandeDeCompte(plateforme))
        }
    }
    TitreBloc("Reprendre le compte")
    Bloc {
        LigneReglage("Coller", "Le lien ou le nom que vous venez de copier") {
            val copie = contexte.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(contexte)?.toString()?.trim().orEmpty()
            // Un lien Facebook vaut aussi pour Messenger : la plateforme choisie passe d'abord.
            val reconnu = Plateformes.parmi(plateforme, copie.split(Regex("\\s+")))?.let { plateforme to it } ?: Plateformes.reconnaitre(copie)
            when {
                reconnu != null -> onTrouve(reconnu.first, reconnu.second)
                copie.isEmpty() || copie.any { it.isWhitespace() || it == '/' } -> onRefus("Ce qui est copié n'est ni un profil connu, ni un nom de compte")
                else -> onTrouve(plateforme, Plateformes.compte(plateforme, copie))
            }
        }
        comptesAilleurs(fiche.canaux, plateforme).filter { it != compte }.forEach { ailleurs ->
            Filet()
            LigneReglage("Essayer « $ailleurs »", "Son compte sur un autre service") { onTrouve(plateforme, ailleurs) }
        }
        plateforme.adresse(compte)?.let { adresse ->
            Filet()
            LigneReglage("Vérifier", "Ouvrir le profil de « $compte »") { onOuvrir(adresse) }
        }
    }
    Aide(plateforme.aide + " Vous pouvez aussi partager le profil vers « Compte d'un contact ».")
}

/** Message qui demande son compte à la personne ; rien n'y dit de quel contact il s'agit. */
fun demandeDeCompte(plateforme: Plateforme): String =
    "Bonjour ! Peux-tu m'envoyer ton nom de compte ${plateforme.nom}, ou le lien de ton profil ? C'est pour compléter ta fiche dans mes contacts."

/** Un pseudonyme s'écrit à la lettre. */
private val PSEUDONYME = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false)

@Composable
private fun DialogueNote(canal: CanalFfi, onAnnuler: () -> Unit, onConfirmer: (String) -> Unit) {
    var texte by remember { mutableStateOf(canal.note.orEmpty()) }
    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text("Note — ${canal.libelle} ${lu(canal)}") },
        text = { OutlinedTextField(texte, { texte = it }, label = { Text("Note (vide : aucune)") }) },
        confirmButton = { TextButton(onClick = { onConfirmer(texte) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}
