// Contenu d'une sauvegarde : la base du référentiel et les réglages de
// l'application, sans aucun secret de connexion (ADR-0010, ADR-0019).
// [impl->req~sauvegarde-chiffree~1]
package fr.lemesre.omnicontacts.sauvegarde

import fr.lemesre.omnicontacts.sources.ConfigurationsSources
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Base et réglages, chaque fichier de réglages sous son nom. */
class Archive(val base: ByteArray, val reglages: Map<String, Map<String, String>>) {
    fun octets(): ByteArray {
        val sortie = ByteArrayOutputStream()
        ZipOutputStream(sortie).use { zip ->
            zip.putNextEntry(ZipEntry(BASE))
            zip.write(base)
            for ((nom, valeurs) in reglages) {
                zip.putNextEntry(ZipEntry(PREFIXE + nom))
                Properties().apply { putAll(valeurs) }.store(zip, null)
            }
        }
        return sortie.toByteArray()
    }

    companion object {
        private const val BASE = "referentiel.sqlite"
        private const val PREFIXE = "reglages/"

        fun lire(octets: ByteArray): Archive {
            var base: ByteArray? = null
            val reglages = mutableMapOf<String, Map<String, String>>()
            try {
                ZipInputStream(ByteArrayInputStream(octets)).use { zip ->
                    generateSequence { zip.nextEntry }.forEach { entree ->
                        when {
                            entree.name == BASE -> base = zip.readBytes()
                            entree.name.startsWith(PREFIXE) -> {
                                val lues = Properties().apply { load(ByteArrayInputStream(zip.readBytes())) }
                                reglages[entree.name.removePrefix(PREFIXE)] =
                                    lues.stringPropertyNames().associateWith(lues::getProperty)
                            }
                        }
                    }
                }
            } catch (erreur: IOException) {
                throw SauvegardeRefusee("Sauvegarde altérée", erreur)
            }
            return Archive(base ?: throw SauvegardeRefusee("Sauvegarde sans contacts"), reglages)
        }
    }
}

/** Réglages des sources, séparés de leurs secrets. */
object ReglagesSources {
    private val SUFFIXES_SECRETS = listOf(".iv", ".mdp", ".jeton", ".secret", ".iv-secret")
    private val CONNEXION = listOf(".carnet", ".utilisateur", ".adresse", ".client")

    private fun secret(cle: String) = SUFFIXES_SECRETS.any(cle::endsWith) || cle.startsWith("google.attente.")

    fun sansSecrets(reglages: Map<String, String>): Map<String, String> = reglages.filterKeys { !secret(it) }

    /**
     * Réglages après restauration : ceux de la sauvegarde, et les secrets
     * présents des seules sources dont la connexion n'a pas changé ; un mot
     * de passe ne part jamais vers un autre serveur ni un autre compte.
     */
    // [impl->req~restauration-complete~1]
    fun restaurer(sauvegardes: Map<String, String>, presents: Map<String, String>): Map<String, String> {
        val propres = sansSecrets(sauvegardes)
        val gardes = presents.filterKeys { cle ->
            val source = cle.substringBeforeLast('.')
            SUFFIXES_SECRETS.any(cle::endsWith) && !cle.startsWith("google.attente.") &&
                CONNEXION.any { propres.containsKey(source + it) } &&
                CONNEXION.all { propres[source + it] == presents[source + it] }
        }
        return propres + gardes
    }

    /**
     * Réglages au retour en arrière : ceux d'avant la restauration, secrets
     * compris, sauf si un secret plus récent vaut pour la même connexion.
     */
    // [impl->req~restauration-complete~1]
    fun revenir(precedents: Map<String, String>, presents: Map<String, String>): Map<String, String> =
        precedents.filterKeys { !it.startsWith("google.attente.") } + restaurer(precedents, presents)

    /** Sources lues sur le téléphone même : leurs identifiants ne valent que là où la sauvegarde a été écrite. */
    // [impl->req~restauration-sur-un-autre-appareil~1]
    fun propresAuTelephone(reglages: Map<String, String>): List<String> =
        (listOf(reglages["sim.source"], reglages["stockage-local.source"]) +
            reglages.filterKeys { it.startsWith(ConfigurationsSources.PREFIXE_COMPTE) }.values).filterNot { it.isNullOrEmpty() }.filterNotNull()
}
