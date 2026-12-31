package fr.lemesre.omnicontacts.sauvegarde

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
            "s2.adresse" to "g", "s2.jeton" to "x", "s2.secret" to "x", "s2.iv-secret" to "x", "google.attente.etat" to "x", "google.client" to "c",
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
    fun `seules les plus anciennes copies écrites ici sont retirées, dans l'ordre des écritures`() {
        val presentes = setOf("a", "b", "c", "d", "photo.jpg", "copie d'un autre téléphone")

        assertEquals(listOf("a", "b"), Sauvegardes.aRetirer(listOf("a", "b", "c", "d"), presentes, 2))
        assertEquals(listOf("a"), Sauvegardes.aRetirer(listOf("a", "effacée", "b", "c"), presentes, 2))
        assertEquals(listOf("a"), Sauvegardes.aRetirer(listOf("a", "pas encore listée"), presentes, 0))
    }

    // [utest->req~restauration-complete~1]
    @Test
    fun `un fichier étranger ou démesuré est refusé avant d'être lu en entier`() {
        val sansFin = object : java.io.InputStream() {
            var lus = 0L
            override fun read(): Int = 0.also { lus++ }
        }
        val scelle = Enveloppe.sceller(ByteArray(500_000), Enveloppe.nouvelleCle("mot de passe"))

        assertThrows(SauvegardeRefusee::class.java) { Sauvegardes.lireBornee(sansFin) }
        assertTrue(sansFin.lus < 1_000_000)
        assertThrows(SauvegardeRefusee::class.java) { Sauvegardes.lireBornee(scelle.inputStream(), 100_000) }
        assertArrayEquals(scelle, Sauvegardes.lireBornee(scelle.inputStream()))
    }

    // [utest->req~restauration-complete~1]
    @Test
    fun `le retour en arrière rend les mots de passe, sauf s'il en existe un plus récent`() {
        val precedents = mapOf(
            "s1.carnet" to "https://a", "s1.utilisateur" to "u", "s1.iv" to "i1", "s1.mdp" to "m1",
            "s2.carnet" to "https://b", "s2.utilisateur" to "u", "s2.iv" to "i2", "s2.mdp" to "m2",
        )
        val presents = mapOf("s2.carnet" to "https://b", "s2.utilisateur" to "u", "s2.iv" to "i3", "s2.mdp" to "m3")

        assertEquals(precedents + mapOf("s2.iv" to "i3", "s2.mdp" to "m3"), ReglagesSources.revenir(precedents, presents))
    }

    // [utest->req~restauration-sur-un-autre-appareil~1]
    @Test
    fun `la SIM, le stockage local et les comptes repris sont propres au téléphone`() {
        val reglages = mapOf("s1.carnet" to "https://a", "sim.source" to "s2", "stockage-local.source" to "s3")

        assertEquals(listOf("s2", "s3"), ReglagesSources.propresAuTelephone(reglages))
        val comptes = mapOf("compte|com.google|a@b" to "s4", "compte|com.x|c" to "", "stockage-local.source" to "")
        assertEquals(listOf("s4"), ReglagesSources.propresAuTelephone(comptes))
        assertEquals(emptyList<String>(), ReglagesSources.propresAuTelephone(emptyMap()))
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

    // [utest->req~source-google~1]
    @Test
    fun `le secret d'un client Google inchange survit entier a la restauration`() {
        val sauvegardes = mapOf("s1.adresse" to "a", "s1.client" to "c")
        val presents = sauvegardes + mapOf("s1.secret" to "s", "s1.iv-secret" to "i", "s1.jeton" to "j", "s1.iv" to "v")
        assertEquals(presents, ReglagesSources.restaurer(sauvegardes, presents))
    }
}
