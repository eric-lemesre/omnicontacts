// [utest->req~visages-d-immich~1]
package fr.lemesre.omnicontacts.photos

import fr.lemesre.omnicontacts.coeur.PersonneFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class RapprochementTest {
    private fun fiche(id: String, nom: String) = ResumeFicheFfi(id, nom, nom, null, null)

    @Test
    fun `seul un nom entier et sans homonyme est rapproche d office`() {
        val fiches = listOf(fiche("a", "Exemple Zoé"), fiche("b", "Alix"), fiche("c", "Camille Modèle"), fiche("d", "Camille Modèle"), fiche("e", "Dominique Essai"))
        val personnes = listOf("zoe exemple", "Alix", "Camille Modèle", "Dominique Essai", "Dominique Essai", "Inconnu Total")
            .mapIndexed { rang, nom -> PersonneFfi("$rang", nom) }

        val resultat = rapprocher(personnes, fiches)

        assertEquals(mapOf("0" to "a"), resultat.surs.entries.associate { it.key.id to it.value.id })
        assertEquals(listOf("1", "2", "3", "4", "5"), resultat.autres.map { it.id })
    }
}
