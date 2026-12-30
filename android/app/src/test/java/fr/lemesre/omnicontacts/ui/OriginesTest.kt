// [utest->req~origines-en-icones~2]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampValeursFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class OriginesTest {
    @Test
    fun `deux comptes d un meme service sont numerotes et un compte seul ne l est pas`() {
        val origines = numeroter(listOf(Origine("Google (a)", "Google"), Origine("Murena (b)", "Murena"), Origine("Google (c)", "Google")))

        assertEquals(listOf(1, null, 2), listOf("Google (a)", "Murena (b)", "Google (c)").map { origines.getValue(it).numero })
    }

    @Test
    fun `un nom et une date se lisent sans leur ponctuation d ecriture`() {
        val lus = listOf(
            ChampFfi.NOM_STRUCTURE to "Martin;Alice;;Dr;",
            ChampFfi.ANNIVERSAIRE to "1980-05-17",
            ChampFfi.ANNIVERSAIRE to "--05-17",
            ChampFfi.ANNIVERSAIRE to "au printemps",
        ).map { (champ, texte) -> valeurLisible(champ, texte) }

        assertEquals(listOf("Dr Alice Martin", "17 mai 1980", "17 mai", "au printemps"), lus)
    }

    @Test
    fun `une valeur montre toutes ses sources et un nom identique ne se lit qu une fois`() {
        val nom = listOf("Google", "Murena")
        fun champ(champ: ChampFfi, texte: String) =
            ChampValeursFfi(champ, listOf(ValeurFfi(texte, emptyList(), "Google", 0L, nom)))

        val identiques = lignesOrigine(listOf(champ(ChampFfi.NOM_AFFICHE, "Alice Martin"), champ(ChampFfi.NOM_STRUCTURE, "Martin;Alice;;;")))
        val differents = lignesOrigine(listOf(champ(ChampFfi.NOM_AFFICHE, "Lili"), champ(ChampFfi.NOM_STRUCTURE, "Martin;Alice;;;")))

        assertEquals(listOf("Alice Martin" to nom), identiques.map { it.texte to it.sources })
        assertEquals(listOf("Lili", "Alice Martin"), differents.map { it.texte })
    }
}
