// [utest->req~presentation-des-contacts~1]
package fr.lemesre.unicontacts.ui

import fr.lemesre.unicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class ElementsListeTest {
    private fun fiche(nom: String) = ResumeFicheFfi(id = nom, nom = nom, telephone = null, email = null)

    @Test
    fun `un nom accentue se range sous sa lettre sans accent`() {
        val rangs = parInitiale(listOf("Zoé", "Élodie", "eric", "Emma").map(::fiche)).map { (l, f) -> l to f.map { it.nom } }

        assertEquals(listOf("E" to listOf("Élodie", "Emma", "eric"), "Z" to listOf("Zoé")), rangs)
    }

    @Test
    fun `numeros noms vides et autres alphabets se rangent en dernier`() {
        val rangs = parInitiale(listOf("0612", "", "Яна", "Alice").map(::fiche)).map { (l, f) -> l to f.size }

        assertEquals(listOf("A" to 1, RUBRIQUE_AUTRES to 3), rangs)
    }

    @Test
    fun `le profil et les proches precedent et les cles restent uniques`() {
        val (moi, alice, bruno) = listOf("Moi", "Alice", "Bruno").map(::fiche)
        val elements = elementsListe(moi, listOf(alice), listOf(alice, bruno, moi))

        val titres = elements.filterIsInstance<ElementListe.Titre>().map { it.texte }
        assertEquals(listOf("Mon profil", "Proches", "A", "B"), titres)
        assertEquals(elements.size, elements.map { it.cle }.toSet().size)
    }

    @Test
    fun `sans profil ni proche la liste commence aux initiales`() {
        val elements = elementsListe(null, emptyList(), listOf("Alice", "Anne", "Bruno").map(::fiche))

        assertEquals(listOf("A" to 0, "B" to 3), reperes(elements))
        val bords = elements.filterIsInstance<ElementListe.Contact>().map { it.premier to it.dernier }
        assertEquals(listOf(true to false, false to true, true to true), bords)
    }
}
