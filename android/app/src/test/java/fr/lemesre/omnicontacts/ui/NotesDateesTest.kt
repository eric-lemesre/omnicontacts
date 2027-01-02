package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.NoteDateeFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class NotesDateesTest {
    private val a = NoteDateeFfi(1, "a")
    private val b = NoteDateeFfi(2, "b")
    private val c = NoteDateeFfi(3, "c")

    // [utest->req~notes-datees~1]
    @Test
    fun `une note s'ajoute, se remplace ou se retire sans toucher aux autres`() {
        assertEquals(listOf(a, b, c), notesApres(listOf(a, b), -1, c))
        assertEquals(listOf(b, c), notesApres(listOf(a, b), 0, c))
        assertEquals(listOf(a), notesApres(listOf(a, b), 1, null))
    }
}
