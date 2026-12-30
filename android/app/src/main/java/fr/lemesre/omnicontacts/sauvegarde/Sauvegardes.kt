// Sauvegardes : écriture dans le dossier choisi, copies gardées, échéance,
// restauration et retour en arrière (ADR-0019).
// [impl->req~sauvegarde-automatique~1]
// [impl->req~restauration-complete~1]
// [impl->req~restauration-sur-un-autre-appareil~1]
package fr.lemesre.omnicontacts.sauvegarde

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ApercuBaseFfi
import fr.lemesre.omnicontacts.coeur.apercuBase
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.rappels.Rappels
import fr.lemesre.omnicontacts.sources.Chiffre
import fr.lemesre.omnicontacts.sources.Coffre
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID
import kotlin.concurrent.withLock

/** Réglage et dernier résultat ; [derniere] en millisecondes, zéro si aucune. */
data class EtatSauvegarde(val dossier: Uri, val jours: Int, val garder: Int, val derniere: Long, val echec: String?)

/** Sauvegarde ouverte, prête à être restaurée. */
class SauvegardeOuverte(val archive: Archive, val apercu: ApercuBaseFfi)

class Sauvegardes(private val app: OmniContactsApp) {
    private val preferences = app.getSharedPreferences("sauvegarde", Context.MODE_PRIVATE)
    private val resolveur: ContentResolver get() = app.contentResolver

    /** Opération en cours, son résultat et la sauvegarde ouverte : l'écran peut être recréé entre-temps. */
    var occupe by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var ouverte by mutableStateOf<SauvegardeOuverte?>(null)

    /** Tenu le temps de lire ou de remplacer ensemble la base et les réglages. */
    private val ensemble = Any()

    /** États d'avant chaque restauration, dans l'espace privé, comme la base elle-même ; le nom porte leur rang. */
    private val dossierPrecedents get() = File(app.filesDir, "avant-restauration")
    private val precedents: List<File>
        get() = dossierPrecedents.listFiles { f -> f.extension == "zip" }.orEmpty().sortedBy { it.nameWithoutExtension.toLongOrNull() ?: 0 }

    val retourPossible: Boolean get() = precedents.isNotEmpty()

    /**
     * Téléphone d'où vient une archive : l'identifiant qu'Android donne aux
     * applications d'un même signataire, gardé d'une installation à l'autre
     * et perdu à la remise à zéro. Il ne sort que chiffré, dans l'archive.
     */
    @get:SuppressLint("HardwareIds")
    private val appareil: String get() = Settings.Secure.getString(resolveur, Settings.Secure.ANDROID_ID).orEmpty()

    /** Réglage en vigueur ; null tant qu'aucun dossier n'est choisi. */
    fun etat(): EtatSauvegarde? = preferences.getString(DOSSIER, null)?.let {
        EtatSauvegarde(
            it.toUri(),
            preferences.getInt(JOURS, JOURS_PROPOSES),
            preferences.getInt(GARDER, GARDER_PROPOSE),
            preferences.getLong(DERNIERE, 0),
            preferences.getString(ECHEC, null),
        )
    }

    /** Active la sauvegarde : le mot de passe n'est pas gardé, seule la clé qui en est tirée l'est, chiffrée. */
    fun activer(dossier: Uri, motDePasse: String) {
        val cle = Enveloppe.nouvelleCle(motDePasse)
        val encodeur = Base64.getEncoder()
        val chiffre = Coffre.chiffrer(encodeur.encodeToString(cle.cle))
        resolveur.takePersistableUriPermission(dossier, DROITS)
        val autreDossier = preferences.getString(DOSSIER, null) != dossier.toString()
        preferences.edit {
            if (autreDossier) {
                remove(ECRITES)
                remove(EN_COURS)
            }
            putString(DOSSIER, dossier.toString())
            putString(SEL, encodeur.encodeToString(cle.sel))
            putInt(TOURS, cle.tours)
            putString(CLE_IV, chiffre.iv)
            putString(CLE, chiffre.donnees)
            remove(ECHEC)
        }
        TravailSauvegarde.planifier(app)
    }

    fun regler(jours: Int, garder: Int) = preferences.edit {
        putInt(JOURS, jours)
        putInt(GARDER, garder)
    }

    /** Arrête la sauvegarde ; les fichiers déjà écrits restent dans le dossier. */
    fun arreter() {
        val dossier = etat()?.dossier
        TravailSauvegarde.annuler(app)
        preferences.edit { clear() }
        if (dossier != null && resolveur.persistedUriPermissions.any { it.uri == dossier }) {
            resolveur.releasePersistableUriPermission(dossier, DROITS)
        }
    }

    /** Écrit une sauvegarde si l'échéance est passée ; jugée sous le verrou, pour ne pas doubler celle qui s'achève. */
    @Synchronized
    fun executerSiDue(maintenant: Long) {
        val etat = etat() ?: return
        if (due(etat.derniere, etat.jours, maintenant)) executer(maintenant)
    }

    /**
     * Écrit une sauvegarde, la relit, puis retire les plus anciennes de
     * celles que cette installation a écrites et relues ; rend le motif d'un
     * échec, ou null.
     */
    @Synchronized
    fun executer(maintenant: Long): String? {
        val etat = etat() ?: return "Aucun dossier choisi"
        val echec = essayer("Sauvegarde impossible") {
            retirerInachevee()
            ecrire(etat.dossier, nom(LocalDateTime.now()), Enveloppe.sceller(composer().octets(), cle()))
            preferences.edit { putLong(DERNIERE, maintenant) }
        } ?: essayer("Copie écrite, mais les anciennes restent") { elaguer(etat.dossier, etat.garder) }
        preferences.edit { if (echec == null) remove(ECHEC) else putString(ECHEC, echec) }
        return echec
    }

    /** Motif de l'échec de [action], ou null : les fournisseurs de documents tiers (nuages) lèvent ce qu'ils veulent. */
    @Suppress("TooGenericExceptionCaught")
    private fun essayer(quoi: String, action: () -> Unit): String? = try {
        action()
        null
    } catch (erreur: Exception) {
        "$quoi : ${erreur.message ?: erreur.javaClass.simpleName}"
    } catch (_: OutOfMemoryError) {
        "$quoi : mémoire insuffisante"
    }

    private fun cle(): CleSauvegarde {
        val decodeur = Base64.getDecoder()
        val lire = { nom: String -> preferences.getString(nom, null) ?: throw IOException("clé absente") }
        return CleSauvegarde(
            decodeur.decode(lire(SEL)),
            preferences.getInt(TOURS, 0),
            decodeur.decode(Coffre.dechiffrer(Chiffre(lire(CLE_IV), lire(CLE)))),
        )
    }

    private fun <T> avecFichier(action: (File) -> T): T {
        val dossier = File(app.cacheDir, "sauvegarde-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            return action(File(dossier, "base.sqlite"))
        } finally {
            dossier.deleteRecursively()
        }
    }

    /** Base et réglages pris ensemble ; [avecSecrets] pour le seul état précédent, qui ne quitte pas l'espace privé. */
    private fun composer(avecSecrets: Boolean = false): Archive = synchronized(ensemble) {
        val base = avecFichier { copie ->
            app.coeur.copierBase(copie.path)
            copie.readBytes()
        }
        val sources = textes(prefs(SOURCES)).let { if (avecSecrets) it else ReglagesSources.sansSecrets(it) }
        Archive(
            base,
            mapOf(AFFICHAGE to textes(prefs(AFFICHAGE)), SOURCES to sources, APPAREIL to mapOf(ID to appareil)),
        )
    }

    private fun prefs(nom: String) = app.getSharedPreferences(nom, Context.MODE_PRIVATE)

    private fun textes(preferences: SharedPreferences): Map<String, String> =
        preferences.all.entries.mapNotNull { (cle, valeur) -> (valeur as? String)?.let { cle to it } }.toMap()

    private fun racine(dossier: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(dossier, DocumentsContract.getTreeDocumentId(dossier))

    private fun ecrire(dossier: Uri, nom: String, octets: ByteArray) {
        val fichier = DocumentsContract.createDocument(resolveur, racine(dossier), TYPE, nom)
            ?: throw IOException("le dossier refuse le fichier")
        val id = DocumentsContract.getDocumentId(fichier)
        // Le processus peut mourir pendant l'écriture : la suivante retirera ce fichier incomplet.
        preferences.edit(commit = true) { putString(EN_COURS, id) }
        var bonne = false
        try {
            resolveur.openOutputStream(fichier, "w")?.use { it.write(octets) } ?: throw IOException("écriture refusée")
            val relu = resolveur.openInputStream(fichier)?.use { it.readBytes() }
            if (relu == null || !relu.contentEquals(octets)) throw IOException("le fichier relu diffère de ce qui a été écrit")
            bonne = true
            preferences.edit(commit = true) {
                putString(ECRITES, (ecrites() + id).joinToString("\n"))
                remove(EN_COURS)
            }
        } finally {
            // Une sauvegarde incomplète ne doit pas passer pour bonne.
            if (!bonne) essayer("Retrait") { retirerInachevee() }
        }
    }

    /** Identifiants des copies écrites et relues par cette installation, de la plus ancienne à la plus récente. */
    private fun ecrites(): List<String> = preferences.getString(ECRITES, null)?.lines().orEmpty()

    private fun retirerInachevee() {
        val id = preferences.getString(EN_COURS, null) ?: return
        etat()?.let { retirer(it.dossier, id) }
        preferences.edit { remove(EN_COURS) }
    }

    private fun retirer(dossier: Uri, id: String) {
        try {
            DocumentsContract.deleteDocument(resolveur, DocumentsContract.buildDocumentUriUsingTree(dossier, id))
        } catch (_: FileNotFoundException) {
            // Déjà retirée par l'utilisateur.
        }
    }

    private fun elaguer(dossier: Uri, garder: Int) {
        val enfants = DocumentsContract.buildChildDocumentsUriUsingTree(dossier, DocumentsContract.getTreeDocumentId(dossier))
        val presentes = mutableSetOf<String>()
        resolveur.query(enfants, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use {
            while (it.moveToNext()) presentes += it.getString(0)
        } ?: return
        for (id in aRetirer(ecrites(), presentes, garder)) {
            retirer(dossier, id)
            preferences.edit { putString(ECRITES, (ecrites() - id).joinToString("\n")) }
        }
    }

    /** Ouvre et contrôle une sauvegarde, sans rien changer. */
    fun ouvrir(fichier: Uri, motDePasse: String): SauvegardeOuverte {
        val octets = resolveur.openInputStream(fichier)?.use(::lireBornee) ?: throw IOException("fichier illisible")
        val archive = Archive.lire(Enveloppe.ouvrir(octets, motDePasse))
        val apercu = avecFichier { copie ->
            copie.writeBytes(archive.base)
            apercuBase(copie.path)
        }
        return SauvegardeOuverte(archive, apercu)
    }

    /** Remplace contacts et réglages par ceux de la sauvegarde ; l'état présent reste récupérable. */
    fun restaurer(archive: Archive) = app.verrouSynchro.withLock {
        val precedent = garderPresent()
        var faite = false
        try {
            remplacer(archive, ReglagesSources::restaurer)
            faite = true
        } finally {
            if (!faite) precedent.delete()
        }
        // Le premier état, celui d'avant toute restauration, n'est jamais retiré.
        precedents.drop(1).dropLast(PRECEDENTS_GARDES - 1).forEach(File::delete)
    }

    /** Écrit l'état présent à côté des précédents ; complet, ou absent. */
    private fun garderPresent(): File {
        dossierPrecedents.mkdirs()
        val rang = (precedents.lastOrNull()?.nameWithoutExtension?.toLongOrNull() ?: 0) + 1
        val provisoire = File(dossierPrecedents, "$rang.partiel")
        val fichier = File(dossierPrecedents, "$rang.zip")
        provisoire.writeBytes(composer(avecSecrets = true).octets())
        if (!provisoire.renameTo(fichier)) throw IOException("l'état présent n'a pas pu être gardé")
        return fichier
    }

    /** Revient à l'état d'avant la dernière restauration ; les états plus anciens restent récupérables. */
    fun revenir() = app.verrouSynchro.withLock {
        val precedent = precedents.lastOrNull() ?: throw IOException("aucun état précédent")
        remplacer(Archive.lire(precedent.readBytes()), ReglagesSources::revenir)
        precedent.delete()
        Unit
    }

    private fun remplacer(archive: Archive, fusionner: (Map<String, String>, Map<String, String>) -> Map<String, String>) {
        // Une synchronisation en cours rapporterait dans la base restaurée ce qu'elle a lu pour l'ancienne.
        check(app.verrouSynchro.isHeldByCurrentThread)
        app.recuperation.arreter()
        // D'un autre téléphone, le rang 3 de la SIM ou le contact local 12 désignent quelqu'un d'autre.
        val memeTelephone = appareil.isNotEmpty() && archive.reglages[APPAREIL]?.get(ID) == appareil
        val etrangeres = if (memeTelephone) emptyList() else ReglagesSources.propresAuTelephone(archive.reglages[SOURCES].orEmpty())
        synchronized(ensemble) {
            avecFichier { copie ->
                copie.writeBytes(archive.base)
                app.coeur.restaurerBase(copie.path, etrangeres)
            }
            app.comptesLus.oublier()
            archive.reglages[AFFICHAGE]?.let { remplacerTextes(prefs(AFFICHAGE), it) }
            archive.reglages[SOURCES]?.let {
                remplacerTextes(prefs(SOURCES), fusionner(it, textes(prefs(SOURCES))))
            }
            app.reglerNoms(app.noms)
            app.lireNumeros()
        }
        app.recuperation.recharger()
        app.terminerSynchronisation()
        // Le réglage des rappels a pu changer avec les autres.
        Rappels.reveiller(app)
        Compte.synchroniser()
    }

    private fun remplacerTextes(preferences: SharedPreferences, valeurs: Map<String, String>) = preferences.edit(commit = true) {
        clear()
        valeurs.forEach { (cle, valeur) -> putString(cle, valeur) }
    }

    companion object {
        private const val DOSSIER = "dossier"
        private const val JOURS = "jours"
        private const val GARDER = "garder"
        private const val DERNIERE = "derniere"
        private const val ECHEC = "echec"
        private const val SEL = "sel"
        private const val TOURS = "tours"
        private const val CLE = "cle"
        private const val CLE_IV = "cle.iv"
        private const val AFFICHAGE = "affichage"
        private const val SOURCES = "sources"
        private const val APPAREIL = "appareil"
        private const val ID = "id"
        private const val ECRITES = "ecrites"
        private const val EN_COURS = "en-cours"
        private const val PRECEDENTS_GARDES = 5
        private const val TAILLE_MAX = 200 * 1024 * 1024
        private const val TYPE = "application/octet-stream"
        private const val JOURS_PROPOSES = 7
        private const val GARDER_PROPOSE = 5
        private const val DROITS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        private const val JOUR = 24 * 60 * 60 * 1000L

        /** Marge d'une échéance : le travail quotidien ne tombe pas toujours à la même heure. */
        private const val MARGE = 6 * 60 * 60 * 1000L
        private val HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")

        /** Longueur minimale du mot de passe d'une sauvegarde. */
        const val MOT_DE_PASSE_MIN = 10

        fun nom(date: LocalDateTime) = "omnicontacts-${HORODATAGE.format(date)}.omni"

        /**
         * Copies à retirer, parmi les seules [ecrites] encore [presentes] :
         * l'ordre est celui des écritures, pas celui de l'horloge, et la
         * dernière écrite n'en est jamais.
         */
        fun aRetirer(ecrites: List<String>, presentes: Set<String>, garder: Int): List<String> =
            ecrites.dropLast(1).filter(presentes::contains).dropLast(garder.coerceAtLeast(1) - 1)

        /** Contenu d'un fichier choisi, contrôlé avant d'être lu en entier. */
        fun lireBornee(flux: InputStream, max: Int = TAILLE_MAX): ByteArray {
            val lu = ByteArrayOutputStream()
            val tampon = ByteArray(64 * 1024)
            var reconnue = false
            while (true) {
                val nombre = flux.read(tampon)
                if (nombre < 0) return lu.toByteArray()
                lu.write(tampon, 0, nombre)
                if (!reconnue && lu.size() >= Enveloppe.MARQUE.size) {
                    Enveloppe.reconnaitre(lu.toByteArray())
                    reconnue = true
                }
                if (lu.size() > max) throw SauvegardeRefusee("Sauvegarde trop volumineuse")
            }
        }

        /** Échéance passée, ou horloge revenue en arrière. */
        fun due(derniere: Long, jours: Int, maintenant: Long): Boolean =
            maintenant < derniere || maintenant - derniere >= jours * JOUR - MARGE

        /** Motif du refus d'un mot de passe, ou null s'il convient. */
        fun refus(motDePasse: String, confirmation: String): String? = when {
            motDePasse.length < MOT_DE_PASSE_MIN -> "Au moins $MOT_DE_PASSE_MIN caractères"
            motDePasse != confirmation -> "Les deux saisies diffèrent"
            else -> null
        }
    }
}
