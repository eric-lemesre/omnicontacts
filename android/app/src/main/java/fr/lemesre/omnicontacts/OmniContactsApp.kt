// Application : un seul cœur, ouvert sur sa base, partagé par les écrans et
// l'adaptateur de synchronisation.
// [impl->req~compte-systeme-dedie~1]
package fr.lemesre.omnicontacts

import android.app.Application
import android.app.UiModeManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import fr.lemesre.omnicontacts.canaux.Numeros
import fr.lemesre.omnicontacts.canaux.ReglageNumeros
import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.Coeur
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.EtatCleFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.photos.Cadrage
import fr.lemesre.omnicontacts.photos.Images
import fr.lemesre.omnicontacts.photos.PhotosTelephone
import fr.lemesre.omnicontacts.photos.Recuperation
import fr.lemesre.omnicontacts.photos.ReglageImmich
import fr.lemesre.omnicontacts.photos.Serie
import fr.lemesre.omnicontacts.photos.servicesActifs
import fr.lemesre.omnicontacts.protection.Absence
import fr.lemesre.omnicontacts.protection.ReglageProtection
import fr.lemesre.omnicontacts.rappels.Rappels
import fr.lemesre.omnicontacts.rappels.ReglageRappels
import fr.lemesre.omnicontacts.sauvegarde.Sauvegardes
import fr.lemesre.omnicontacts.sauvegarde.TravailSauvegarde
import fr.lemesre.omnicontacts.sources.ConfigurationsSources
import fr.lemesre.omnicontacts.sources.ConnexionGoogle
import fr.lemesre.omnicontacts.fichier.FichierContacts
import fr.lemesre.omnicontacts.sources.GroupesSuivis
import fr.lemesre.omnicontacts.stockage.ComptesLus
import fr.lemesre.omnicontacts.ui.Ecran
import fr.lemesre.omnicontacts.ui.FILTRE_VIDE
import fr.lemesre.omnicontacts.ui.ReglageAVenir
import fr.lemesre.omnicontacts.ui.ReglageBalayage
import fr.lemesre.omnicontacts.ui.ReglageNoms
import fr.lemesre.omnicontacts.ui.ThemeVoulu
import fr.lemesre.omnicontacts.ui.Tri
import fr.lemesre.omnicontacts.ui.Volet
import fr.lemesre.omnicontacts.ui.aMarquer
import fr.lemesre.omnicontacts.ui.ecrireReplis
import fr.lemesre.omnicontacts.ui.ecrireVolets
import fr.lemesre.omnicontacts.ui.horsInterface
import fr.lemesre.omnicontacts.ui.lireReplis
import fr.lemesre.omnicontacts.ui.lireVolets
import fr.lemesre.omnicontacts.widget.Widgets
import java.io.File
import java.time.LocalDate
import java.util.concurrent.locks.ReentrantLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** Issue d'un enregistrement : la fiche écrite, ou le motif du refus ; ni l'une ni l'autre tant qu'il dure. */
data class Enregistrement(val saisie: String, val fiche: String? = null, val refus: String? = null)

class OmniContactsApp : Application() {
    private val affichage by lazy { getSharedPreferences("affichage", MODE_PRIVATE) }

    /** Ordre des noms, à l'écran et pour le tri. */
    val noms: ReglageNoms get() = ReglageNoms.lire(affichage)

    /** À appeler au démarrage, et après une restauration. */
    fun lireNumeros() {
        Numeros.reglage = ReglageNumeros.lire { affichage.getString(it, null) }
    }

    fun reglerNumeros(voulu: ReglageNumeros) {
        voulu.enregistrer(affichage)
        Numeros.reglage = voulu
    }

    private val reglagesProtection by lazy { getSharedPreferences("protection", MODE_PRIVATE) }

    /** Verrou et captures d'écran, propres à ce téléphone. */
    // [impl->req~verrouillage~1]
    var protection: ReglageProtection
        get() = ReglageProtection.lire(reglagesProtection)
        set(voulu) = voulu.enregistrer(reglagesProtection)

    /** Vrai tant que la personne reste à vérifier : au démarrage, puis après une absence. */
    var verrouillee by mutableStateOf(false)
    val absence = Absence()

    /** Thème clair ou sombre. */
    // [impl->req~theme-au-choix~1]
    var theme: ThemeVoulu
        get() = ThemeVoulu.lire(affichage)
        set(voulu) {
            voulu.enregistrer(affichage)
            appliquerTheme()
        }

    /** À appeler au démarrage : une restauration a pu changer le choix. */
    private fun appliquerTheme() = getSystemService(UiModeManager::class.java).setApplicationNightMode(theme.mode)

    /** Gestes de la liste. */
    val balayage: ReglageBalayage get() = ReglageBalayage.lire(affichage)

    fun reglerBalayage(voulu: ReglageBalayage) = voulu.enregistrer(affichage)

    /** Présentation des dates à venir. */
    val aVenir: ReglageAVenir get() = ReglageAVenir.lire(affichage)

    fun reglerAVenir(voulu: ReglageAVenir) = voulu.enregistrer(affichage)

    /** Vrai si les signes de naissance sont montrés. */
    var signes: Boolean
        get() = affichage.getString(SIGNES, null)?.toBoolean() ?: true
        set(voulu) = affichage.edit { putString(SIGNES, "$voulu") }

    /** Catégories de proches montrées sous le profil ; toutes à l'origine. */
    // [impl->req~section-proches~2]
    var categories: Set<CategorieFfi>
        get() {
            val masquees = affichage.getString(MASQUEES, null).orEmpty().split(',')
            return CategorieFfi.entries.filter { it.name !in masquees }.toSet()
        }
        set(voulues) = affichage.edit { putString(MASQUEES, (CategorieFfi.entries - voulues).joinToString(",") { it.name }) }

    /** Sections de la liste que l'utilisateur a repliées. */
    // [impl->req~sections-repliables~2]
    var sectionsRepliees: Set<String>
        get() = lireReplis(affichage.getString(REPLIEES, null))
        set(voulues) = affichage.edit { putString(REPLIEES, ecrireReplis(voulues)) }

    /** Catégories de relations dépliées, repliées ou masquées dans une fiche. */
    // [impl->req~relations-de-la-fiche-au-choix~1]
    var voletsRelations: Map<CategorieFfi, Volet>
        get() = lireVolets(affichage.getString(VOLETS, null))
        set(voulus) = affichage.edit { putString(VOLETS, ecrireVolets(voulus)) }

    /** Rappels d'anniversaire. */
    val rappels: ReglageRappels get() = ReglageRappels.lire(affichage)

    /** À appeler hors du fil de l'interface. */
    fun reglerRappels(voulu: ReglageRappels) {
        voulu.enregistrer(affichage)
        Rappels.executer(this)
    }

    /** Fiches à marquer d'un gâteau : celles dont une date se rappelle, si ce n'est pas le cas de toutes. */
    // [impl->req~gateau-des-rappeles~1]
    var marquees: Set<String> by mutableStateOf(emptySet())
        private set

    /** Fiches qui ont une clé publique ; vrai si elle est vérifiée. */
    // [impl->req~icone-de-cle~1]
    var clesConnues: Map<String, EtatCleFfi> by mutableStateOf(emptyMap())
        private set

    /** Annuaires de clés activés ; aucun au départ. */
    // [impl->req~recherche-de-cles~1]
    var annuaires: Set<String>
        get() = servicesActifs(affichage.getString(ANNUAIRES, null))
        set(voulus) = affichage.edit { putString(ANNUAIRES, voulus.joinToString(" ")) }

    /** À appeler hors du fil de l'interface, quand un rappel ou une clé a pu changer. */
    fun relireMarquees() {
        clesConnues = coeur.fichesAvecCle()
        val reglage = rappels
        marquees = if (!reglage.actif) {
            emptySet()
        } else {
            val jour = LocalDate.now().toEpochDay()
            val avecDate = coeur.aVenir(FILTRE_VIDE, jour).filter { reglage.toutesDates || it.date.code == "naissance" }
            aMarquer(
                coeur.datesRappelees(jour, reglage.regle).map { it.ficheId }.toSet(),
                avecDate.map { it.ficheId }.toSet(),
                coeur.moi()?.id,
            )
        }
    }

    /** Tri de la liste, avec ce qu'il faut savoir des fiches ; hors du fil de l'interface. */
    // [impl->req~tri-sur-plusieurs-champs~1]
    fun tri(): Tri = Tri(noms.tri, coeur.reperesDeTri())

    fun reglerNoms(voulu: ReglageNoms) {
        voulu.enregistrer(affichage)
        coeur.reglerNoms(voulu.affichage, voulu.ordreTri, voulu.casse)
    }

    val coeur: Coeur by lazy {
        Coeur.ouvrir(File(filesDir, "referentiel.sqlite").path).also { it.reglerNoms(noms.affichage, noms.ordreTri, noms.casse) }
    }
    val configurations: ConfigurationsSources by lazy { ConfigurationsSources(this) }

    val sauvegardes: Sauvegardes by lazy { Sauvegardes(this) }

    // [impl->req~export-vcard-complet~1]
    val fichierContacts by lazy { FichierContacts(this) }

    /** Tenu par une synchronisation ou une restauration : jamais les deux à la fois. */
    val verrouSynchro = ReentrantLock()

    val photos: PhotosTelephone by lazy { PhotosTelephone(contentResolver) { coeur } }

    /** Autorisation d'un compte Google, en cours ou aboutie. */
    // [impl->req~source-google~1]
    val connexionGoogle by lazy { ConnexionGoogle(this) }

    // [impl->req~groupes-suivis~1]
    val groupesSuivis by lazy { GroupesSuivis(getSharedPreferences("sources", MODE_PRIVATE), configurations) { coeur } }

    /** Dernier échec de synchronisation par source, pour l'écran des sources. */
    val echecs: MutableMap<String, String> = java.util.concurrent.ConcurrentHashMap()

    fun signaler(source: String, message: String) {
        echecs[source] = message
    }

    /** Écritures qui doivent aboutir et se rapporter même si l'écran est recréé entre-temps. */
    val portee = MainScope()

    /** Enregistrement de fiche en cours ou achevé, reconnu par la saisie qui l'a lancé. */
    var enregistrement by mutableStateOf<Enregistrement?>(null)

    /** Synchronisations terminées : les écrans qui le lisent se rechargent à chacune. */
    var synchronisations by mutableIntStateOf(0)
        private set

    /** Vrai tant qu'une synchronisation est en cours. */
    var enSynchronisation by mutableStateOf(false)
        private set

    /** État de chaque compte du téléphone à son dernier import. */
    val comptesLus: ComptesLus by lazy {
        val version = packageManager.getPackageInfo(packageName, 0)
        ComptesLus(getSharedPreferences("comptes-lus", MODE_PRIVATE), PackageInfoCompat.getLongVersionCode(version))
    }

    /** Une synchronisation commence : les échecs de la précédente sont oubliés. */
    fun debuterSynchronisation() {
        echecs.clear()
        enSynchronisation = true
    }

    /** Des fiches viennent d'arriver, avant la fin de la synchronisation : les écrans les montrent. */
    fun fichesArrivees() {
        synchronisations++
    }

    fun terminerSynchronisation() {
        enSynchronisation = false
        synchronisations++
        actualiserWidgets()
    }

    /** Photos demandées aux services en ligne. */
    val recuperation: Recuperation by lazy { Recuperation(affichage, portee) { coeur } }
    val immich: ReglageImmich by lazy { ReglageImmich(getSharedPreferences("immich", MODE_PRIVATE)) }
    val serie: Serie by lazy { Serie(affichage) }

    /** Une photo vient de changer : les portraits se relisent, puis Android et les sources la reçoivent. */
    fun photoChangee() {
        terminerSynchronisation()
        Compte.synchroniser()
    }

    /** Dernière fiche ouverte, proposée d'emblée à une image reçue. */
    var derniereFiche: String?
        get() = affichage.getString(DERNIERE_FICHE, null)
        set(fiche) = affichage.edit { putString(DERNIERE_FICHE, fiche) }

    /** Photo en cours d'enregistrement, reconnue par son fichier de travail ; l'écran peut être recréé entre-temps. */
    var enregistrementPhoto by mutableStateOf<Enregistrement?>(null)

    /** Écran à ouvrir dès qu'une image est copiée, même si celui qui l'a demandée est recréé. */
    var ecranPret by mutableStateOf<Ecran?>(null)

    /** Copie une image, puis ouvre l'écran que [suite] donne pour son fichier. */
    fun preparerImage(adresse: Uri, suite: (String) -> Ecran) {
        portee.launch {
            val fichier = horsInterface { Images.copier(this@OmniContactsApp, adresse) }
            if (fichier == null) {
                Toast.makeText(this@OmniContactsApp, "Cette image n'a pas pu être lue", Toast.LENGTH_LONG).show()
            } else {
                ecranPret = suite(fichier.path)
            }
        }
    }

    /** Enregistre et retient la photo cadrée dans [image], tirée du fichier de travail [fichier]. */
    fun enregistrerPhoto(fiche: String, fichier: String, image: Bitmap, cadrage: Cadrage, provenance: String) {
        if (enregistrementPhoto?.let { it.saisie == fichier && it.refus == null } == true) return
        enregistrementPhoto = Enregistrement(fichier)
        portee.launch {
            enregistrementPhoto = try {
                horsInterface { coeur.ajouterPhoto(fiche, Images.cadrer(image, cadrage), provenance, true) }
                photoChangee()
                Enregistrement(fichier, fiche = fiche)
            } catch (erreur: ErreurFfi) {
                Enregistrement(fichier, refus = erreur.message)
            }
            if (enregistrementPhoto?.refus == null) horsInterface { File(fichier).delete() }
        }
    }

    /** Les widgets suivent ce qui vient de changer. */
    fun actualiserWidgets() {
        portee.launch(Dispatchers.IO) { Widgets.actualiser(this@OmniContactsApp) }
    }

    override fun onCreate() {
        super.onCreate()
        lireNumeros()
        appliquerTheme()
        verrouillee = protection.verrou
        Compte.assurer(this)
        if (sauvegardes.etat() != null) TravailSauvegarde.planifier(this)
    }

    private companion object {
        const val SIGNES = "signes"
        const val MASQUEES = "categories_masquees"
        const val REPLIEES = "sections_repliees"
        const val VOLETS = "relations.fiche"
        const val DERNIERE_FICHE = "derniere_fiche"
        const val ANNUAIRES = "cles.annuaires"
    }
}
