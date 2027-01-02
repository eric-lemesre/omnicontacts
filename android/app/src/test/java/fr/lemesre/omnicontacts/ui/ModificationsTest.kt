package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampModifieFfi
import fr.lemesre.omnicontacts.coeur.ModificationFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class ModificationsTest {
    private val note = ChampModifieFfi(ChampFfi.NOTE, emptyList(), listOf("vue au salon"))
    private val nom = ChampModifieFfi(ChampFfi.NOM_STRUCTURE, listOf("Unicontacts;Essai;;;"), listOf("Unicontacts;Essais;;;"))

    // [utest->req~modifications-recentes~1]
    @Test
    fun `un champ vide se dit, un nom se lit`() {
        assertEquals("Note\nAvant : vide\nAprès : vue au salon", changementLisible(note))
        assertEquals("Nom et prénoms\nAvant : Essai Unicontacts\nAprès : Essais Unicontacts", changementLisible(nom))
    }

    // [utest->req~modifications-recentes~1]
    @Test
    fun `une modification nomme ses champs`() {
        assertEquals("Nom et prénoms, Note", champsTouches(ModificationFfi(1, "x", "Essai", 0, listOf(nom, note))))
    }
}
