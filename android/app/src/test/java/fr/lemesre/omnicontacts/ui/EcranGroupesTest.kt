// Groupes proposés au choix, sans appareil.
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EcranGroupesTest {
    // [utest->req~groupes-proposes~1]
    @Test
    fun `sans aucun groupe les courants sont proposes`() {
        assertTrue(groupesProposes(emptyList(), emptyList()).containsAll(listOf("Voisins", "Clients")))
    }

    // [utest->req~groupes-deduits-des-relations~1]
    @Test
    fun `ce que donnent les relations ne se propose pas`() {
        val donnes = CategorieFfi.entries.map(::libelle)

        assertEquals(emptyList<String>(), groupesProposes(emptyList(), emptyList()).filter { it in donnes })
    }

    // [utest->req~groupes-proposes~1]
    @Test
    fun `un groupe qui existe deja n est pas propose casse a part`() {
        val proposes = groupesProposes(listOf("voisins"), listOf("Clients"))
        assertFalse(proposes.any { it == "Voisins" || it == "Clients" })
    }

    // [utest->req~groupes-proposes~1]
    @Test
    fun `un nom ecrit rejoint le groupe de meme nom et un nom vide n ajoute rien`() {
        assertEquals(listOf("Club", "Famille"), avecGroupe(listOf("Club"), listOf("Famille"), " famille "))
        assertEquals(listOf("Club"), avecGroupe(listOf("Club"), listOf("Famille"), "  "))
    }
}
