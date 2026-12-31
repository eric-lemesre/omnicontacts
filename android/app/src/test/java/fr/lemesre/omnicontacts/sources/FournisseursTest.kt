// [utest->req~decouverte-du-carnet~1]
package fr.lemesre.omnicontacts.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FournisseursTest {
    @Test
    fun chaqueServeurProposeEstUneAdresseAcceptee() {
        Fournisseur.TOUS.mapNotNull { it.serveur }.forEach { assertNull(it, ConfigurationsSources.refusCarnet(it)) }
    }

    @Test
    fun laSaisieLibreFermeLaListe() {
        assertEquals(Fournisseur.AUTRE, Fournisseur.TOUS.last())
        assertEquals(Fournisseur.TOUS.size, Fournisseur.TOUS.map { it.nom }.toSet().size)
    }

    @Test
    fun uneAdresseSansSchemaEstEnHttps() {
        assertEquals("https://cloud.exemple.org", Fournisseur.adresse(" cloud.exemple.org "))
        assertEquals("http://cloud.exemple.org", Fournisseur.adresse("http://cloud.exemple.org"))
    }

    @Test
    fun unSecondCompteDuMemeFournisseurPrendUnAutreNom() {
        assertEquals("Murena", Fournisseur.nomLibre("Murena", emptyList()))
        assertEquals("Murena 3", Fournisseur.nomLibre("Murena", listOf("Murena", "Murena 2")))
    }
}
