// Annonce d'une copie en masse, éprouvée sur la JVM.
// [utest->req~copie-en-masse~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.DestinationFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class DialogueCopieTest {
    private fun effet(aAjouter: UInt, presentes: UInt) = effetDeLaCopie(DestinationFfi("s", "Carnet", aAjouter, presentes))

    @Test
    fun `l'annonce compte ce qui part et ce qui y est deja`() {
        assertEquals(
            listOf("30 contacts à ajouter, 5 déjà présents", "1 contact à ajouter, 1 déjà présent", "2 contacts à ajouter", "Tous y sont déjà"),
            listOf(effet(30u, 5u), effet(1u, 1u), effet(2u, 0u), effet(0u, 3u)),
        )
    }
}
