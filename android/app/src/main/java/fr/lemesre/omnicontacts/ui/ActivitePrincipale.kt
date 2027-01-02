// Activité unique : écrans de la liste, d'une fiche, des sources et des
// décisions. Les appels au cœur se font hors du fil de l'interface.
// [impl->req~boite-de-decisions~1]
// [impl->req~compte-systeme-dedie~1]
package fr.lemesre.omnicontacts.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Plateformes
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.partage.Partage
import fr.lemesre.omnicontacts.partage.Raccourci
import fr.lemesre.omnicontacts.photos.Images
import fr.lemesre.omnicontacts.protection.Protection
import fr.lemesre.omnicontacts.rappels.Rappels
import java.io.Serializable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Écran affiché ; sérialisable, pour survivre à une rotation. */
sealed interface Ecran : Serializable {
    data object Liste : Ecran
    data class Recherche(val filtrer: Boolean) : Ecran
    data class Fiche(val id: String) : Ecran

    /** Saisie d'une fiche ; sans identifiant, d'une fiche nouvelle. */
    data class Edition(val id: String?) : Ecran
    data class MoyensPreferes(val id: String) : Ecran
    data class Photos(val id: String) : Ecran

    /** Code QR d'une carte dont les champs viennent d'être choisis. */
    data class CodeQr(val nom: String, val carte: String) : Ecran

    /** Cadrage d'une image du dossier de travail pour une fiche. */
    data class Cadrer(val id: String, val fichier: String, val provenance: String, val serie: Boolean = false) : Ecran

    /** Choix du contact d'une image partagée, et le texte qui l'accompagnait. */
    data class Destinataire(val fichier: String, val texte: String) : Ecran

    /** Recherche de photos en ligne, pour une fiche ou, sans identifiant, pour plusieurs. */
    data class RecherchePhotos(val id: String?) : Ecran
    data object ServicesPhotos : Ecran
    data object Immich : Ecran
    data object GooglePhotos : Ecran
    data object LinkedIn : Ecran
    data class Cles(val id: String) : Ecran
    data object AnnuairesCles : Ecran

    /** Compte reçu par un partage, dont il faut dire à qui il est. */
    data class CompteRecu(val plateforme: String, val compte: String, val texte: String) : Ecran
    data object PhotosManquantes : Ecran
    data object RevuePhotos : Ecran
    data object Parametres : Ecran
    data object Sources : Ecran
    data object Noms : Ecran
    data object Gestes : Ecran
    data object Rappels : Ecran
    data object Recontacter : Ecran
    data object Sauvegarde : Ecran
    data object Corbeille : Ecran
    data object Archives : Ecran

    /** Modifications récentes, d'une fiche ou de toutes. */
    data class Modifications(val id: String?) : Ecran
    data object Protection : Ecran
    data object AjoutCarnet : Ecran
    data object GroupesSuivis : Ecran
    data object FichierContacts : Ecran
    data class Retrait(val id: String, val nom: String) : Ecran
    data object Groupes : Ecran
    data object AVenir : Ecran
    data object Statistiques : Ecran
    data object Decisions : Ecran
    data class Decision(val id: String) : Ecran
}

/**
 * Ouverture d'un écran. Son numéro, jamais réutilisé, est la clé de son état :
 * l'état d'un écran quitté peut survivre dans le conteneur (il y est copié
 * quand l'application passe en arrière-plan), et une saisie abandonnée
 * reparaissait à l'ouverture suivante.
 */
private data class Visite(val numero: Int, val ecran: Ecran) : Serializable

/** Exécute un appel au cœur hors du fil de l'interface. */
suspend fun <T> horsInterface(appel: () -> T): T = withContext(Dispatchers.IO) { appel() }

/** Création du compte : nombre d'essais, et attente entre deux, en millisecondes. */
private const val ESSAIS_COMPTE = 20
private const val DELAI_COMPTE = 500L

/** Âge, en millisecondes, d'une carte partagée que son destinataire a eu le temps de lire. */
private const val AGE_PARTAGE = 24 * 60 * 60 * 1000L

/** Longueur gardée du texte qui accompagne une image : un nom y tient. */
private const val TEXTE_RECU = 500

/** Vrai si une ouverture vers [cible], paquet nommé ou non, quitte l'application [notre]. */
fun horsDeLApplication(cible: String?, notre: String): Boolean = cible != notre

class ActivitePrincipale : ComponentActivity() {
    /** Écran demandé par un raccourci ou une notification alors que l'application était déjà ouverte. */
    private var demande by mutableStateOf<Ecran?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as OmniContactsApp
        Protection.appliquer(this, app.protection)
        // Recréée, l'activité garde l'écran ouvert par l'image déjà reçue.
        if (savedInstanceState == null) {
            recevoirImage(intent)
            recevoirCompte(intent)
        }
        setContent {
            ThemeOmniContacts {
                DemandePermissions { reprendreComptes() }
                CompositionLocalProvider(LocalApplication provides app) {
                    // Verrouillés, les écrans disparaissent mais gardent leur saisie.
                    val ecrans = rememberSaveableStateHolder()
                    if (app.verrouillee && Protection.possible(this)) {
                        EcranVerrouille { app.verrouillee = false }
                    } else {
                        ecrans.SaveableStateProvider("ecrans") {
                            Navigation(app, ecranDemande(intent), demande ?: app.ecranPret) {
                                if (demande != null) demande = null else app.ecranPret = null
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Une autre application s'ouvre dans sa propre tâche : restée dans celle-ci,
     * elle reparaissait à la place des contacts quand on touchait leur icône.
     */
    // [impl->req~applications-dans-leur-tache~1]
    override fun startActivity(intent: Intent, options: Bundle?) {
        if (horsDeLApplication(intent.component?.packageName, packageName)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        super.startActivity(intent, options)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ecranDemande(intent)?.let { demande = it }
        recevoirImage(intent)
        recevoirCompte(intent)
    }

    /** Reconnaît le profil partagé par une autre application, puis demande à qui il est. */
    // [impl->req~assistant-de-compte~2]
    private fun recevoirCompte(intention: Intent) {
        if (intention.action != Intent.ACTION_SEND || intention.type != "text/plain") return
        val texte = listOf(Intent.EXTRA_SUBJECT, Intent.EXTRA_TITLE, Intent.EXTRA_TEXT)
            .mapNotNull { intention.getCharSequenceExtra(it) }.joinToString(" ").take(TEXTE_RECU)
        val reconnu = Plateformes.reconnaitre(texte)
        if (reconnu == null) {
            Toast.makeText(this, "Aucun profil reconnu dans ce partage ; copiez plutôt le nom du compte", Toast.LENGTH_LONG).show()
        } else {
            (application as OmniContactsApp).ecranPret = Ecran.CompteRecu(reconnu.first.code, reconnu.second, texte)
        }
    }

    /** Copie l'image partagée, puis demande à qui elle est. */
    private fun recevoirImage(intention: Intent) {
        val adresse = Images.recue(intention) ?: return
        val texte = listOf(Intent.EXTRA_SUBJECT, Intent.EXTRA_TITLE, Intent.EXTRA_TEXT)
            .mapNotNull { intention.getCharSequenceExtra(it) }.joinToString(" ").take(TEXTE_RECU)
        val app = application as OmniContactsApp
        val attente = app.serie.attente?.takeIf { it.tient(System.currentTimeMillis()) }
        app.preparerImage(adresse) { if (attente != null) Ecran.Cadrer(attente.fiche, it, attente.service, serie = true) else Ecran.Destinataire(it, texte) }
    }

    /**
     * Le compte est assuré à chaque retour au premier plan, et pas seulement
     * au démarrage du processus : supprimé dans les réglages pendant que
     * l'application vivait encore, il est recréé dès sa réouverture. Refusé
     * juste après l'installation, il est redemandé quelques secondes.
     */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) (application as OmniContactsApp).absence.partir(SystemClock.elapsedRealtime())
        (application as OmniContactsApp).actualiserWidgets()
    }

    override fun onStart() {
        super.onStart()
        val app = application as OmniContactsApp
        if (app.absence.revenir(app.protection.verrou, SystemClock.elapsedRealtime())) app.verrouillee = true
        lifecycleScope.launch(Dispatchers.IO) {
            Partage.purger(applicationContext, AGE_PARTAGE)
            Images.purger(applicationContext, AGE_PARTAGE)
            try {
                Raccourci.nettoyer(application as OmniContactsApp)
            } catch (erreur: ErreurFfi) {
                Log.w("omnicontacts", "raccourcis non vérifiés : ${erreur.javaClass.simpleName}")
            }
            // Un arrêt forcé efface les alarmes : l'ouverture les remet.
            Rappels.reveiller(application as OmniContactsApp)
        }
        lifecycleScope.launch { assurerCompte() }
    }

    private suspend fun assurerCompte() {
        var essais = 1
        while (!Compte.assurer(this) && essais < ESSAIS_COMPTE) {
            essais++
            delay(DELAI_COMPTE)
        }
    }

    /** Les contacts du téléphone arrivent d'eux-mêmes, dès que leur accès est accordé et à chaque ouverture. */
    // [impl->req~comptes-du-telephone~2]
    private fun reprendreComptes() {
        lifecycleScope.launch {
            assurerCompte()
            Compte.synchroniser()
        }
    }

    companion object {
        private const val A_VENIR = "fr.lemesre.omnicontacts.A_VENIR"

        private fun ecranDemande(intention: Intent): Ecran? =
            intention.getStringExtra(Raccourci.FICHE)?.let { Ecran.Fiche(it) } ?: Ecran.AVenir.takeIf { intention.action == A_VENIR }

        /** Ouvre les dates à venir, dans l'activité déjà ouverte s'il y en a une. */
        fun ouvrirAVenir(contexte: Context): Intent = Intent(contexte, ActivitePrincipale::class.java).setAction(A_VENIR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

@Composable
private fun DemandePermissions(onAccordees: () -> Unit) {
    val lanceur = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { reponses ->
        if (reponses.isNotEmpty() && reponses.values.all { it }) onAccordees()
    }
    LaunchedEffect(Unit) {
        lanceur.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
    }
}

/**
 * Pile d'écrans ; [depart] : celui qu'un raccourci ou une notification ouvre
 * au démarrage ; [demande] : celui qu'ils demandent ensuite, posé sur la pile
 * pour garder dessous une saisie en cours.
 */
@Composable
private fun Navigation(app: OmniContactsApp, depart: Ecran?, demande: Ecran?, onDemandeSuivie: () -> Unit) {
    var pile by rememberSaveable { mutableStateOf(listOfNotNull(Visite(0, Ecran.Liste), depart?.let { Visite(1, it) })) }
    var visites by rememberSaveable { mutableIntStateOf(2) }
    val visiter = { ecran: Ecran -> Visite(visites++, ecran) }
    val ouvrir: (Ecran) -> Unit = { pile = pile + visiter(it) }
    LaunchedEffect(demande) {
        if (demande == null) return@LaunchedEffect
        if (pile.last().ecran != demande) ouvrir(demande)
        onDemandeSuivie()
    }
    // Chaque écran de la pile garde son état : la liste se retrouve où on l'a laissée.
    val etats = rememberSaveableStateHolder()
    val quitter = {
        etats.removeState(pile.last().numero)
        pile = pile.dropLast(1)
    }
    val retour: () -> Unit = { if (pile.size > 1) quitter() }
    BackHandler(enabled = pile.size > 1, onBack = retour)
    val visite = pile.last()
    LaunchedEffect(visite.numero, app.synchronisations) { horsInterface { app.relireMarquees() } }
    etats.SaveableStateProvider(visite.numero) {
        Affichage(app, visite.ecran, ouvrir, retour) {
            // L'écran voulu est déjà dessous : y revenir plutôt que l'empiler.
            val dessous = pile.getOrNull(pile.size - 2)?.ecran
            quitter()
            if (dessous != it) ouvrir(it)
        }
    }
}

@Composable
private fun Affichage(app: OmniContactsApp, ecran: Ecran, ouvrir: (Ecran) -> Unit, retour: () -> Unit, remplacer: (Ecran) -> Unit) {
    when (ecran) {
        Ecran.Liste -> EcranListe(app, ouvrir)
        is Ecran.Recherche -> EcranRecherche(app, ecran.filtrer, ouvrir, retour)
        is Ecran.Fiche -> EcranFiche(app, ecran.id, ouvrir, retour)
        is Ecran.Edition -> EcranEdition(app, ecran.id, retour) { cree ->
            if (ecran.id == null) remplacer(Ecran.Fiche(cree)) else retour()
        }
        is Ecran.MoyensPreferes -> EcranMoyensPreferes(app, ecran.id, retour)
        is Ecran.CodeQr -> EcranCodeQr(ecran.nom, ecran.carte, retour)
        is Ecran.Photos -> EcranPhotos(app, ecran.id, ouvrir, retour)
        is Ecran.Cadrer -> EcranCadrage(
            app,
            ecran.id,
            ecran.fichier,
            ecran.provenance,
            retour,
            onAutre = if (ecran.serie) ({ remplacer(Ecran.Destinataire(ecran.fichier, "")) }) else null,
        ) {
            when {
                ecran.serie -> {
                    app.serie.attente = null
                    remplacer(Ecran.PhotosManquantes)
                }
                ecran.provenance == PARTAGE -> remplacer(Ecran.Fiche(ecran.id))
                else -> retour()
            }
        }
        is Ecran.Destinataire -> EcranDestinataire(app, ecran.texte, retour) { remplacer(Ecran.Cadrer(it, ecran.fichier, PARTAGE)) }
        is Ecran.CompteRecu -> {
            val contexte = LocalContext.current
            EcranDestinataire(app, ecran.texte, retour, "${Plateformes.assistee(ecran.plateforme)?.nom ?: ecran.plateforme} : ${ecran.compte}") { fiche ->
                app.portee.launch {
                    essayer(contexte) { app.coeur.declarerCanal(fiche, ecran.plateforme, ecran.compte) }
                    remplacer(Ecran.Fiche(fiche))
                }
            }
        }
        is Ecran.RecherchePhotos -> EcranRecherchePhotos(app, ecran.id, ouvrir, retour)
        Ecran.PhotosManquantes -> EcranPhotosManquantes(app, ouvrir, retour)
        is Ecran.Cles -> EcranCles(app, ecran.id, ouvrir, retour)
        Ecran.AnnuairesCles -> EcranAnnuairesCles(app, retour)
        Ecran.GooglePhotos -> EcranGooglePhotos(app, ouvrir, retour)
        Ecran.LinkedIn -> EcranLinkedIn(app, ouvrir, retour)
        Ecran.Immich -> EcranImmich(app, ouvrir, retour)
        Ecran.ServicesPhotos -> EcranServicesPhotos(app, retour)
        Ecran.RevuePhotos -> EcranRevuePhotos(app, retour)
        Ecran.Noms -> EcranNoms(app, retour)
        Ecran.Gestes -> EcranGestes(app, retour)
        Ecran.Rappels -> EcranRappels(app, retour)
        Ecran.Recontacter -> EcranRecontacter(app, ouvrir, retour)
        Ecran.Sauvegarde -> EcranSauvegarde(app, retour)
        Ecran.Corbeille -> EcranCorbeille(app, retour)
        Ecran.Archives -> EcranArchives(app, ouvrir, retour)
        is Ecran.Modifications -> EcranModifications(app, ecran.id, retour)
        Ecran.Protection -> EcranProtection(app, retour)
        Ecran.Parametres -> EcranParametres(ouvrir, retour)
        Ecran.Sources -> EcranSources(app, ouvrir, retour)
        Ecran.AjoutCarnet -> EcranAjoutCarnet(app, retour)
        Ecran.GroupesSuivis -> EcranGroupesSuivis(app, retour)
        Ecran.FichierContacts -> EcranFichierContacts(app, retour)
        is Ecran.Retrait -> EcranRetrait(app, ecran.id, ecran.nom, retour)
        Ecran.Groupes -> EcranGroupes(app, ouvrir, retour)
        Ecran.AVenir -> EcranAVenir(app, ouvrir, retour)
        Ecran.Statistiques -> EcranStatistiques(app, retour)
        Ecran.Decisions -> EcranDecisions(app, ouvrir, retour)
        is Ecran.Decision -> EcranDecision(app, ecran.id, retour)
    }
}
