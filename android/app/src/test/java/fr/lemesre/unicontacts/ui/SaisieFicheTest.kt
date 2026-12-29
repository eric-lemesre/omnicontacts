// [utest->req~consultation-avant-edition~1]
package fr.lemesre.unicontacts.ui

import fr.lemesre.unicontacts.coeur.ChampFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class SaisieFicheTest {
    private val nom = ChampFfi.NOM_STRUCTURE
    private val telephone = ChampFfi.TELEPHONE

    private fun ecrites(champ: ChampFfi, avant: List<String>, saisie: (List<String>) -> List<String>): Map<ChampFfi, List<String>> {
        val lignes = lignesSaisie(champ, avant)
        return modifications(mapOf(champ to lignes), mapOf(champ to saisie(lignes)))
    }

    @Test
    fun `une fiche ouverte et refermee n enregistre rien`() {
        assertEquals(emptyMap<ChampFfi, List<String>>(), ecrites(nom, listOf("Martin;Alice")) { it })
        assertEquals(emptyMap<ChampFfi, List<String>>(), ecrites(telephone, listOf("01", "02")) { it })
    }

    @Test
    fun `une partie du nom se change sans toucher aux autres`() {
        val apres = ecrites(nom, listOf("Martin;Alice;;Dr;")) { saisir(nom, it, 0, "Durand") }

        assertEquals(mapOf(nom to listOf("Durand;Alice;;Dr;")), apres)
    }

    @Test
    fun `un point-virgule saisi ne decale pas les parties du nom`() {
        val apres = ecrites(nom, emptyList()) { saisir(nom, it, 0, "Martin; Durand") }

        assertEquals(mapOf(nom to listOf("Martin, Durand;;;;")), apres)
    }

    @Test
    fun `un champ multiple garde une ligne libre et s ajoute`() {
        val lignes = saisir(telephone, lignesSaisie(telephone, listOf("01")), 1, "02")

        assertEquals(listOf("01", "02", ""), lignes)
        assertEquals(mapOf(telephone to listOf("01", "02")), ecrites(telephone, listOf("01")) { lignes })
    }

    @Test
    fun `une valeur videe est retiree et un champ vide est efface`() {
        assertEquals(mapOf(telephone to listOf("02")), ecrites(telephone, listOf("01", "02")) { saisir(telephone, it, 0, " ") })
        assertEquals(mapOf(nom to emptyList<String>()), ecrites(nom, listOf("Martin;;;;")) { saisir(nom, it, 0, "") })
    }
}
