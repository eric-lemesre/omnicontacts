// Sauvegardes : écriture dans le dossier choisi, copies gardées, échéance,
// restauration et retour en arrière (ADR-0019).
// [impl->req~sauvegarde-automatique~1]
// [impl->req~restauration-complete~1]
package fr.lemesre.unicontacts.sauvegarde

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.content.edit
import androidx.core.net.toUri
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.ApercuBaseFfi
import fr.lemesre.unicontacts.coeur.apercuBase
import fr.lemesre.unicontacts.compte.Compte
import fr.lemesre.unicontacts.sources.Chiffre
import fr.lemesre.unicontacts.sources.Coffre
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID
import kotlin.concurrent.withLock

/** Réglage et dernier résultat ; [derniere] en millisecondes, zéro si aucune. */
data class EtatSauvegarde(val dossier: Uri, val jours: Int, val garder: Int, val derniere: Long, val echec: String?)

/** Sauvegarde ouverte, prête à être restaurée. */
class SauvegardeOuverte(val archive: Archive, val apercu: ApercuBaseFfi)

class Sauvegardes(private val app: UnicontactsApp) {
    private val preferences = app.getSharedPreferences("sauvegarde", Context.MODE_PRIVATE)
    private val resolveur: ContentResolver get() = app.contentResolver

    /** Archive d'avant la dernière restauration, dans l'espace privé, comme la base elle-même. */
    private val precedente get() = File(app.filesDir, "avant-restauration.zip")

    val retourPossible: Boolean get() = precedente.exists()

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
        preferences.edit {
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

    /** Écrit une sauvegarde, la relit, puis retire les plus anciennes ; rend le motif d'un échec, ou null. */
    @Synchronized
    fun executer(maintenant: Long): String? {
        val etat = etat() ?: return "Aucun dossier choisi"
        // Fournisseurs de documents tiers (nuages) : ils lèvent ce qu'ils veulent.
        @Suppress("TooGenericExceptionCaught")
        val echec = try {
            val octets = Enveloppe.sceller(composer().octets(), cle())
            ecrire(etat.dossier, nom(LocalDateTime.now()), octets)
            elaguer(etat.dossier, etat.garder)
            null
        } catch (erreur: Exception) {
            "Sauvegarde impossible : ${erreur.message ?: erreur.javaClass.simpleName}"
        }
        preferences.edit {
            if (echec == null) {
                putLong(DERNIERE, maintenant)
                remove(ECHEC)
            } else {
                putString(ECHEC, echec)
            }
        }
        return echec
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

    private fun composer(): Archive {
        val base = avecFichier { copie ->
            app.coeur.copierBase(copie.path)
            copie.readBytes()
        }
        val sources = ReglagesSources.sansSecrets(textes(prefs(SOURCES)))
        return Archive(base, mapOf(AFFICHAGE to textes(prefs(AFFICHAGE)), SOURCES to sources))
    }

    private fun prefs(nom: String) = app.getSharedPreferences(nom, Context.MODE_PRIVATE)

    private fun textes(preferences: SharedPreferences): Map<String, String> =
        preferences.all.entries.mapNotNull { (cle, valeur) -> (valeur as? String)?.let { cle to it } }.toMap()

    private fun racine(dossier: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(dossier, DocumentsContract.getTreeDocumentId(dossier))

    private fun ecrire(dossier: Uri, nom: String, octets: ByteArray) {
        val fichier = DocumentsContract.createDocument(resolveur, racine(dossier), TYPE, nom)
            ?: throw IOException("le dossier refuse le fichier")
        try {
            resolveur.openOutputStream(fichier, "w")?.use { it.write(octets) } ?: throw IOException("écriture refusée")
            val relu = resolveur.openInputStream(fichier)?.use { it.readBytes() }
            if (relu == null || !relu.contentEquals(octets)) throw IOException("le fichier relu diffère de ce qui a été écrit")
        } catch (erreur: IOException) {
            // Une sauvegarde incomplète ne doit pas passer pour bonne.
            DocumentsContract.deleteDocument(resolveur, fichier)
            throw erreur
        }
    }

    private fun elaguer(dossier: Uri, garder: Int) {
        val enfants = DocumentsContract.buildChildDocumentsUriUsingTree(dossier, DocumentsContract.getTreeDocumentId(dossier))
        val fichiers = mutableMapOf<String, String>()
        resolveur.query(enfants, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID), null, null, null)?.use {
            while (it.moveToNext()) fichiers[it.getString(0)] = it.getString(1)
        }
        for (nom in aRetirer(fichiers.keys, garder)) {
            DocumentsContract.deleteDocument(resolveur, DocumentsContract.buildDocumentUriUsingTree(dossier, fichiers.getValue(nom)))
        }
    }

    /** Ouvre et contrôle une sauvegarde, sans rien changer. */
    fun ouvrir(fichier: Uri, motDePasse: String): SauvegardeOuverte {
        val octets = resolveur.openInputStream(fichier)?.use { it.readBytes() } ?: throw IOException("fichier illisible")
        val archive = Archive.lire(Enveloppe.ouvrir(octets, motDePasse))
        val apercu = avecFichier { copie ->
            copie.writeBytes(archive.base)
            apercuBase(copie.path)
        }
        return SauvegardeOuverte(archive, apercu)
    }

    /** Remplace contacts et réglages par ceux de la sauvegarde ; l'état présent reste récupérable. */
    fun restaurer(archive: Archive) = remplacer(archive) { precedente.writeBytes(composer().octets()) }

    /** Revient à l'état d'avant la dernière restauration. */
    fun revenir() {
        remplacer(Archive.lire(precedente.readBytes())) {}
        precedente.delete()
    }

    private fun remplacer(archive: Archive, avant: () -> Unit) {
        // Une synchronisation en cours rapporterait dans la base restaurée ce qu'elle a lu pour l'ancienne.
        app.verrouSynchro.withLock {
            avant()
            avecFichier { copie ->
                copie.writeBytes(archive.base)
                app.coeur.restaurerBase(copie.path)
            }
            archive.reglages[AFFICHAGE]?.let { remplacerTextes(prefs(AFFICHAGE), it) }
            archive.reglages[SOURCES]?.let {
                remplacerTextes(prefs(SOURCES), ReglagesSources.restaurer(it, textes(prefs(SOURCES))))
            }
            app.reglerNoms(app.noms)
        }
        app.terminerSynchronisation()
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
        private const val TYPE = "application/octet-stream"
        private const val JOURS_PROPOSES = 7
        private const val GARDER_PROPOSE = 5
        private const val DROITS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        private const val JOUR = 24 * 60 * 60 * 1000L

        /** Marge d'une échéance : le travail quotidien ne tombe pas toujours à la même heure. */
        private const val MARGE = 6 * 60 * 60 * 1000L
        private val HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")

        /** Un fournisseur ajoute « (1) » au nom déjà pris : c'est encore une sauvegarde. */
        private val NOM = Regex("""omnicontacts-\d{4}-\d{2}-\d{2}-\d{6}( \(\d+\))?\.omni""")

        /** Longueur minimale du mot de passe d'une sauvegarde. */
        const val MOT_DE_PASSE_MIN = 10

        fun nom(date: LocalDateTime) = "omnicontacts-${HORODATAGE.format(date)}.omni"

        /** Sauvegardes au-delà des [garder] plus récentes ; tout autre fichier du dossier est ignoré. */
        fun aRetirer(noms: Collection<String>, garder: Int): List<String> =
            noms.filter(NOM::matches).sortedDescending().drop(garder.coerceAtLeast(1))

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
