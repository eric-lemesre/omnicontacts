// [utest->req~presentation-des-contacts~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.OrdreNomFfi
import fr.lemesre.omnicontacts.coeur.ProchesFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class ElementsListeTest {
    private fun fiche(nom: String, tri: String = nom) = ResumeFicheFfi(id = nom, nom = nom, cleTri = tri, telephone = null, email = null)

    private fun famille(vararg fiches: ResumeFicheFfi) = ProchesFfi(CategorieFfi.FAMILLE, fiches.toList())

    @Test
    fun `un nom accentue se range sous sa lettre sans accent`() {
        val rangs = Tri().ranger(listOf("Zoé", "Élodie", "eric", "Emma").map { fiche(it) }).map { (l, f) -> l to f.map { it.nom } }

        assertEquals(listOf("E" to listOf("Élodie", "Emma", "eric"), "Z" to listOf("Zoé")), rangs)
    }

    // [utest->req~ordre-des-noms~1]
    @Test
    fun `un contact se range sous son nom de tri et garde son nom affiche`() {
        val fiches = listOf(fiche("Alix Zola", "Zola Alix"), fiche("Basile Aubry", "Aubry Basile"))

        val rangs = Tri().ranger(fiches).map { (l, f) -> l to f.map { it.nom } }

        assertEquals(listOf("A" to listOf("Basile Aubry"), "Z" to listOf("Alix Zola")), rangs)
    }

    @Test
    fun `un ordre inconnu vaut prenom d abord`() {
        assertEquals(
            listOf(OrdreNomFfi.PRENOM_NOM, OrdreNomFfi.PRENOM_NOM, OrdreNomFfi.NOM_PRENOM),
            listOf(null, "AUTRE", "NOM_PRENOM").map(ReglageNoms::ordre),
        )
    }

    @Test
    fun `numeros noms vides et autres alphabets se rangent en dernier`() {
        val rangs = Tri().ranger(listOf("0612", "", "Яна", "Alice").map { fiche(it) }).map { (l, f) -> l to f.size }

        assertEquals(listOf("A" to 1, RUBRIQUE_AUTRES to 3), rangs)
    }

    // [utest->req~favoris~1]
    @Test
    fun `le profil les favoris et les proches precedent et les cles restent uniques`() {
        val (moi, alice, bruno) = listOf("Moi", "Alice", "Bruno").map { fiche(it) }
        val elements = elementsListe(moi, listOf(bruno, alice), listOf(famille(alice)), listOf(alice, bruno, moi))

        val titres = elements.filterIsInstance<ElementListe.Titre>().map { it.texte }
        assertEquals(listOf("Mon profil", "Favoris", "Famille", "A", "B"), titres)
        assertEquals(elements.size, elements.map { it.cle }.toSet().size)
    }

    // [utest->req~favoris~1]
    @Test
    fun `les favoris suivent l'ordre francais`() {
        val elements = elementsListe(null, listOf("Zoé", "Élise", "Ève").map { fiche(it) }, emptyList(), emptyList())

        assertEquals(listOf("Élise", "Ève", "Zoé"), elements.filterIsInstance<ElementListe.Contact>().map { it.fiche.nom })
    }

    // [utest->req~ecrire-a-plusieurs~1]
    @Test
    fun `sa propre fiche ne se choisit ni favorite ni filtree`() {
        val (moi, alice) = listOf("Moi", "Alice").map { fiche(it) }
        val favorite = elementsListe(moi, listOf(moi, alice), emptyList(), listOf(alice, moi))
        val filtree = elementsListe(null, emptyList(), emptyList(), listOf(alice, moi))

        assertEquals(listOf(listOf(alice.id), listOf(alice.id)), listOf(favorite, filtree).map { aChoisir(it, moi.id) })
    }

    @Test
    fun `sans profil ni proche la liste commence aux initiales`() {
        val elements = elementsListe(null, emptyList(), emptyList(), listOf("Alice", "Anne", "Bruno").map { fiche(it) })

        assertEquals(listOf("A" to 0, "B" to 3), reperes(elements))
        val bords = elements.filterIsInstance<ElementListe.Contact>().map { it.premier to it.dernier }
        assertEquals(listOf(true to false, false to true, true to true), bords)
    }

    // [utest->req~sections-repliables~2]
    @Test
    fun `une section repliee garde son titre et ses contacts restent a leur initiale`() {
        val (alice, bruno) = listOf("Alice", "Bruno").map { fiche(it) }
        val elements = replier(elementsListe(null, listOf(bruno), listOf(famille(alice)), listOf(alice, bruno)), setOf("Famille"))

        val titres = elements.filterIsInstance<ElementListe.Titre>().map { Triple(it.texte, it.nombre, it.repliee) }
        assertEquals(listOf(Triple("Favoris", 1, false), Triple("Famille", 1, true), Triple("A", 1, null), Triple("B", 1, null)), titres)
        assertEquals(listOf("Favoris", "A", "B"), elements.filterIsInstance<ElementListe.Contact>().map { it.section })
    }

    // [utest->req~titre-de-l-accueil~1]
    @Test
    fun `l accueil porte le nom de l application en grand et contacts une fois replie`() {
        assertEquals(listOf("Omni-Contacts", "Contacts"), listOf(true, false).map { titreAccueil(null, deplie = it) })
        assertEquals(listOf("Choisir des contacts", "1 choisi", "2 choisis"), listOf(0, 1, 2).map { titreAccueil(it, deplie = false) })
    }
}
