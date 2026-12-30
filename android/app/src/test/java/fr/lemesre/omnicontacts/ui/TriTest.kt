// [utest->req~tri-sur-plusieurs-champs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.RepereTriFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class TriTest {
    private fun repere(nom: String, societe: String = "", groupes: List<String> = emptyList(), categories: List<CategorieFfi> = emptyList()) =
        RepereTriFfi(nom, nom.substringAfter(' '), nom.substringBefore(' '), societe, groupes, categories)

    private val reperes = listOf(
        repere("Zoé Aubry", groupes = listOf("Club", "Chorale")),
        repere("Alix Zola", societe = "Garage du Port", groupes = listOf("Club")),
        repere("Basile Aubry", societe = "Garage du Port", categories = listOf(CategorieFfi.AMIS, CategorieFfi.FAMILLE)),
    )
    private val fiches = reperes.map { ResumeFicheFfi(it.ficheId, it.ficheId, it.ficheId, null, null) }

    private fun ranger(vararg champs: ChampTri) = Tri(champs.toList(), reperes).ranger(fiches).map { it.titre to it.fiches.map { f -> f.nom } }

    @Test
    fun `le nom fait les initiales et le prenom departage`() {
        assertEquals(listOf("A" to listOf("Basile Aubry", "Zoé Aubry"), "Z" to listOf("Alix Zola")), ranger(ChampTri.NOM, ChampTri.PRENOM))
    }

    @Test
    fun `un second champ sans valeur passe apres`() {
        assertEquals(listOf("Basile Aubry", "Zoé Aubry"), ranger(ChampTri.NOM, ChampTri.SOCIETE).first().second)
        assertEquals(listOf("Zoé Aubry", "Basile Aubry"), ranger(ChampTri.NOM, ChampTri.GROUPE).first().second)
    }

    @Test
    fun `un contact figure sous chacun de ses groupes et les autres suivent par initiale`() {
        val attendu = listOf("Chorale" to listOf("Zoé Aubry"), "Club" to listOf("Zoé Aubry", "Alix Zola"), "A" to listOf("Basile Aubry"))

        assertEquals(attendu, ranger(ChampTri.GROUPE, ChampTri.NOM))
    }

    @Test
    fun `les relations suivent l ordre des categories`() {
        assertEquals(listOf("Famille", "Amis", "A", "Z"), ranger(ChampTri.RELATION).map { it.first })
    }

    @Test
    fun `filtre sur un groupe seul celui ci fait section`() {
        val sections = Tri(listOf(ChampTri.GROUPE), reperes).parmi(listOf("Club")).ranger(fiches.take(2))

        assertEquals(listOf("Club"), sections.map { it.titre })
    }

    @Test
    fun `une section du tri se replie sans toucher celle de l accueil du meme nom`() {
        val club = Tri(listOf(ChampTri.GROUPE), listOf(repere("Zoé Aubry", groupes = listOf("Favoris"))))
        val elements = elementsListe(null, fiches.take(1), emptyList(), fiches.take(1), club)

        assertEquals(elements.size, elements.map { it.cle }.toSet().size)
        assertEquals(listOf("Favoris"), replier(elements, setOf(SECTION_TRI + "Favoris")).filterIsInstance<ElementListe.Contact>().map { it.section })
        assertEquals(emptyList<Pair<String, Int>>(), reperes(elements))
    }

    @Test
    fun `les champs s ecrivent et se lisent entre virgules dans l ordre voulu`() {
        val champs = listOf(ChampTri.SOCIETE, ChampTri.NOM, ChampTri.PRENOM)

        assertEquals("Société, Nom, Prénom", ecrireChamps(champs))
        assertEquals(champs to emptyList<String>(), lireChamps("societe,NOM , prénom, nom,"))
        assertEquals(listOf(ChampTri.NOM) to listOf("Ville"), lireChamps("Nom, Ville"))
    }

    @Test
    fun `l ancien reglage se relit et un texte inconnu reprend celui d origine`() {
        assertEquals(listOf(ChampTri.NOM, ChampTri.PRENOM), ReglageNoms.champs(null, "NOM_PRENOM"))
        assertEquals(listOf(ChampTri.PRENOM, ChampTri.NOM), ReglageNoms.champs("AUTRE", null))
        assertEquals(listOf(ChampTri.GROUPE, ChampTri.NOM), ReglageNoms.champs("GROUPE,NOM", "PRENOM_NOM"))
    }
}
