// Retour de l'autorisation Google sur l'adresse locale, éprouvé sur la JVM
// avec de vraies connexions.
// [utest->req~source-google~1]
package fr.lemesre.omnicontacts.sources

import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EcouteGoogleTest {
    private fun visiter(adresse: String): Int =
        (URI(adresse).toURL().openConnection() as HttpURLConnection).run { responseCode.also { disconnect() } }

    private fun attendre(ecoute: EcouteGoogle, delai: Long = 10_000) =
        CompletableFuture.supplyAsync { ecoute.use { it.attendre(delai) { retour -> retour.etat == "attendu" } } }

    @Test
    fun `le bon retour rend son code, decode`() {
        val ecoute = EcouteGoogle.ouvrir()
        val issue = attendre(ecoute)
        assertEquals(200, visiter("${ecoute.adresse}/?state=attendu&code=4%2F0Ab%2Bc&scope=x"))
        assertEquals(RetourGoogle("attendu", "4/0Ab+c", null), issue.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `une visite etrangere est ecartee sans arreter l'attente`() {
        val ecoute = EcouteGoogle.ouvrir()
        val issue = attendre(ecoute)
        assertEquals(404, visiter("${ecoute.adresse}/?state=forge&code=vole"))
        assertEquals(404, visiter("${ecoute.adresse}/favicon.ico"))
        assertEquals(200, visiter("${ecoute.adresse}/?state=attendu&error=access_denied"))
        assertEquals("access_denied", issue.get(5, TimeUnit.SECONDS)?.refus)
    }

    @Test
    fun `l'ecoute prend fin au bout de son delai, ou fermee`() {
        assertNull(attendre(EcouteGoogle.ouvrir(), 50).get(5, TimeUnit.SECONDS))
        val fermee = EcouteGoogle.ouvrir()
        val issue = attendre(fermee)
        fermee.close()
        assertNull(issue.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `seul ce telephone atteint l'adresse de retour`() {
        EcouteGoogle.ouvrir().use { assertTrue(it.adresse.matches(Regex("""http://127\.0\.0\.1:\d+"""))) }
    }

    @Test
    fun `une adresse collee se lit, une autre non`() {
        assertEquals(RetourGoogle("e", "c", null), RetourGoogle.lire(" http://127.0.0.1:4242/?code=c&state=e#x "))
        assertNull(RetourGoogle.lire("https://example.org/"))
        assertNull(RetourGoogle.lire("http://127.0.0.1:4242/?code=c"))
    }
}
