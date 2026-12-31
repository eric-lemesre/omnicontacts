// [utest->req~contacts-jamais-envoyes~1]
package fr.lemesre.omnicontacts.stockage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvoiCompteTest {
    @Test
    fun `seul un contact modifié et sans identifiant n'est jamais parti`() {
        val envoi = EnvoiCompte.compter(listOf(true to null, true to "", true to "a", false to null, false to "b"))

        assertEquals(EnvoiCompte(5, 2), envoi)
        assertFalse(envoi.aucunEnvoye)
        assertEquals("2 contacts attendent encore d'être envoyés au serveur.", envoi.alerte)
    }

    @Test
    fun `un compte qui n'a rien envoyé le dit, un compte à jour ou vide se tait`() {
        val bloque = EnvoiCompte(36, 36)

        assertTrue(bloque.aucunEnvoye)
        assertTrue(bloque.alerte.orEmpty().startsWith("Aucun des 36 contacts"))
        assertNull(EnvoiCompte(36, 0).alerte)
        assertNull(EnvoiCompte.compter(emptyList()).alerte)
    }

    @Test
    fun `deux comptes du même service se distinguent par ce qui les gère`() {
        assertEquals("Compte Google d'Android", CompteTelephone("com.google", "a@b").gestion)
        assertEquals("Compte géré par /e/OS", CompteTelephone("foundation.e.accountmanager.google.address_book", "a@b").gestion)
        assertNull(CompteTelephone("", "").gestion)
    }
}
