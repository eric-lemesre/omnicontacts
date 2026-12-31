// Enveloppe chiffrée d'une sauvegarde (ADR-0019) : clé tirée du mot de passe
// par PBKDF2, contenu chiffré et scellé en AES-GCM. L'en-tête porte tout ce
// qu'il faut pour rouvrir le fichier ailleurs, sauf le mot de passe.
// [impl->req~sauvegarde-chiffree~1]
package fr.lemesre.omnicontacts.sauvegarde

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Fichier qui ne se rouvre pas ; le message s'adresse à l'utilisateur. */
class SauvegardeRefusee(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Clé d'une sauvegarde, avec le sel et le nombre de tours dont elle est tirée. */
class CleSauvegarde(val sel: ByteArray, val tours: Int, val cle: ByteArray)

object Enveloppe {
    internal val MARQUE = "OMNICONTACTS1\n".toByteArray(Charsets.US_ASCII)
    private const val TOURS = 600_000

    /** Bornes admises à l'ouverture : l'en-tête d'un fichier forgé ne doit ni affaiblir la clé ni figer le téléphone. */
    private val TOURS_ADMIS = 100_000..5_000_000
    private const val SEL = 16
    private const val VECTEUR = 12
    private const val ETIQUETTE_BITS = 128
    private const val CLE_BITS = 256
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun nouvelleCle(motDePasse: String): CleSauvegarde {
        val sel = ByteArray(SEL).also(SecureRandom()::nextBytes)
        return CleSauvegarde(sel, TOURS, deriver(motDePasse, sel, TOURS))
    }

    private fun deriver(motDePasse: String, sel: ByteArray, tours: Int): ByteArray {
        // Un « é » se saisit composé ou décomposé selon le clavier : une seule forme compte.
        val texte = Normalizer.normalize(motDePasse, Normalizer.Form.NFC).toCharArray()
        val secret = PBEKeySpec(texte, sel, tours, CLE_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(secret).encoded
    }

    fun sceller(clair: ByteArray, cle: CleSauvegarde): ByteArray {
        val vecteur = ByteArray(VECTEUR).also(SecureRandom()::nextBytes)
        val entete = ByteBuffer.allocate(MARQUE.size + Int.SIZE_BYTES + SEL + VECTEUR)
            .put(MARQUE).putInt(cle.tours).put(cle.sel).put(vecteur).array()
        return entete + chiffreur(Cipher.ENCRYPT_MODE, cle.cle, vecteur, entete).doFinal(clair)
    }

    /** Refuse un fichier qui ne commence pas comme une sauvegarde. */
    fun reconnaitre(octets: ByteArray) {
        if (octets.size < MARQUE.size || !octets.copyOf(MARQUE.size).contentEquals(MARQUE)) {
            throw SauvegardeRefusee("Ce fichier n'est pas une sauvegarde d'OmniContacts")
        }
    }

    /** Contenu en clair ; [SauvegardeRefusee] si le fichier est étranger, altéré, ou le mot de passe faux. */
    fun ouvrir(octets: ByteArray, motDePasse: String): ByteArray {
        val taille = MARQUE.size + Int.SIZE_BYTES + SEL + VECTEUR
        reconnaitre(octets)
        if (octets.size <= taille) throw SauvegardeRefusee("Sauvegarde altérée")
        val lecture = ByteBuffer.wrap(octets, MARQUE.size, octets.size - MARQUE.size)
        val tours = lecture.getInt()
        if (tours !in TOURS_ADMIS) throw SauvegardeRefusee("Sauvegarde altérée")
        val sel = ByteArray(SEL).also { lecture.get(it) }
        val vecteur = ByteArray(VECTEUR).also { lecture.get(it) }
        val entete = octets.copyOf(taille)
        return try {
            chiffreur(Cipher.DECRYPT_MODE, deriver(motDePasse, sel, tours), vecteur, entete)
                .doFinal(octets, taille, octets.size - taille)
        } catch (erreur: GeneralSecurityException) {
            throw SauvegardeRefusee("Mot de passe faux, ou sauvegarde altérée", erreur)
        }
    }

    private fun chiffreur(mode: Int, cle: ByteArray, vecteur: ByteArray, entete: ByteArray) =
        Cipher.getInstance(TRANSFORMATION).apply {
            init(mode, SecretKeySpec(cle, "AES"), GCMParameterSpec(ETIQUETTE_BITS, vecteur))
            updateAAD(entete)
        }
}
