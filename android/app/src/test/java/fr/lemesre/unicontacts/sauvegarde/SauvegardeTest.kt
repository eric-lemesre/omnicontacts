package fr.lemesre.unicontacts.sauvegarde

import java.time.LocalDateTime
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val JOUR = 24 * 60 * 60 * 1000L

class SauvegardeTest {
    private val clair = "contacts".toByteArray()

    // [utest->req~sauvegarde-chiffree~1]
    @Test
    fun `une enveloppe se rouvre avec son mot de passe, accents composés ou non`() {
        val scelle = Enveloppe.sceller(clair, Enveloppe.nouvelleCle("d\u00e9j\u00e0 vu ailleurs"))

        assertArrayEquals(clair, Enveloppe.ouvrir(scelle, "de\u0301ja\u0300 vu ailleurs"))
        assertFalse(String(scelle, Charsets.ISO_8859_1).contains("contacts"))
    }

    // [utest->req~sauvegarde-chiffree~1]
    @Test
    fun `un mot de passe faux, un octet changé ou un fichier étranger sont refusés`() {
        val scelle = Enveloppe.sceller(clair, Enveloppe.nouvelleCle("mot de passe"))
        val altere = scelle.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        val tours = scelle.copyOf().also { it[14] = 0x7f }

        assertThrows(SauvegardeRefusee::class.java) { Enveloppe.ouvrir(scelle, "autre mot de passe") }
        assertThrows(SauvegardeRefusee::class.java) { Enveloppe.ouvrir(altere, "mot de passe") }
        assertThrows(SauvegardeRefusee::class.java) { Enveloppe.ouvrir(tours, "mot de passe") }
        assertThrows(SauvegardeRefusee::class.java) { Enveloppe.ouvrir(ByteArray(200), "mot de passe") }
    }

    // [utest->req~sauvegarde-chiffree~1]
    @Test
    fun `une archive rend la base et les réglages, et refuse un contenu sans base`() {
        val lue = Archive.lire(Archive(clair, mapOf("affichage" to mapOf("noms.tri" to "NOM_PRENOM", "é" to "à=b"))).octets())

        assertArrayEquals(clair, lue.base)
        assertEquals(mapOf("affichage" to mapOf("noms.tri" to "NOM_PRENOM", "é" to "à=b")), lue.reglages)
        assertThrows(SauvegardeRefusee::class.java) { Archive.lire(ByteArray(0)) }
    }

    // [utest->req~sauvegarde-chiffree~1]
    @Test
    fun `aucun secret de connexion n'entre dans une sauvegarde`() {
        val reglages = mapOf(
            "s1.carnet" to "https://a", "s1.utilisateur" to "u", "s1.iv" to "x", "s1.mdp" to "x",
            "s2.adresse" to "g", "s2.jeton" to "x", "google.attente.etat" to "x", "google.client" to "c",
        )

        assertEquals(setOf("s1.carnet", "s1.utilisateur", "s2.adresse", "google.client"), ReglagesSources.sansSecrets(reglages).keys)
    }

    // [utest->req~restauration-complete~1]
    @Test
    fun `un mot de passe présent ne sert qu'à la source dont la connexion n'a pas changé`() {
        val presents = mapOf(
            "s1.carnet" to "https://a", "s1.utilisateur" to "u", "s1.iv" to "i1", "s1.mdp" to "m1",
            "s2.carnet" to "https://b", "s2.utilisateur" to "u", "s2.iv" to "i2", "s2.mdp" to "m2",
            "s3.carnet" to "https://c", "s3.utilisateur" to "u", "s3.iv" to "i3", "s3.mdp" to "m3",
        )
        val sauvegardes = mapOf(
            "s1.carnet" to "https://a", "s1.utilisateur" to "u",
            "s2.carnet" to "https://ailleurs", "s2.utilisateur" to "u",
        )

        assertEquals(sauvegardes + mapOf("s1.iv" to "i1", "s1.mdp" to "m1"), ReglagesSources.restaurer(sauvegardes, presents))
    }

    // [utest->req~sauvegarde-automatique~1]
    @Test
    fun `seules les plus anciennes sauvegardes sont retirées, jamais un autre fichier`() {
        val noms = listOf(1, 3, 2).map { Sauvegardes.nom(LocalDateTime.of(2026, 12, it, 8, 0)) }

        assertEquals(listOf("omnicontacts-2026-12-01-080000.omni"), Sauvegardes.aRetirer(noms + "photo.jpg" + "omnicontacts-notes.omni", 2))
        assertEquals(2, Sauvegardes.aRetirer(noms, 0).size)
        assertEquals(1, Sauvegardes.aRetirer(listOf("omnicontacts-2026-12-01-080000 (1).omni", "omnicontacts-2026-12-01-080000.omni"), 1).size)
    }

    // [utest->req~sauvegarde-automatique~1]
    @Test
    fun `une sauvegarde est due à l'échéance, ou si l'horloge a reculé`() {
        val derniere = 100 * JOUR

        assertTrue(Sauvegardes.due(0, 7, derniere))
        assertFalse(Sauvegardes.due(derniere, 7, derniere + 6 * JOUR))
        assertTrue(Sauvegardes.due(derniere, 7, derniere + 7 * JOUR - 60_000))
        assertTrue(Sauvegardes.due(derniere, 7, derniere - 1))
    }

    // [utest->req~sauvegarde-chiffree~1]
    @Test
    fun `un mot de passe court ou mal confirmé est refusé`() {
        assertNotNull(Sauvegardes.refus("court", "court"))
        assertNotNull(Sauvegardes.refus("assez long ici", "assez long la"))
        assertNull(Sauvegardes.refus("assez long ici", "assez long ici"))
    }
}
