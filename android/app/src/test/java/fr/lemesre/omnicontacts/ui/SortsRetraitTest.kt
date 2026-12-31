// Choix commun, exceptions et récapitulatif du retrait d'une source.
// [utest->req~retrait-d-une-source~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ConflitsFfi
import fr.lemesre.omnicontacts.coeur.DirectionFfi
import fr.lemesre.omnicontacts.coeur.PartageFfi
import fr.lemesre.omnicontacts.coeur.ReglagesFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.coeur.SortFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.coeur.SuppressionsFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class SortsRetraitTest {
    private fun contact(id: String, nom: String) = ResumeFicheFfi(id, nom, nom, null, null)

    private val reglages = ReglagesFfi(DirectionFfi.BIDIRECTIONNELLE, false, SuppressionsFfi.DEMANDER, ConflitsFfi.DEMANDER)
    private val murena = SourceFfi("m", "Murena", false, reglages, emptyList(), PartageFfi.Tout)
    private val contacts = listOf(contact("1", "Alice"), contact("2", "Bruno"))

    @Test
    fun uneExceptionLEmporteSurLeChoixCommun() {
        assertEquals(
            mapOf("1" to SortFfi.Retirer, "2" to SortFfi.Affecter("m")),
            sorts(contacts, SortFfi.Affecter("m"), mapOf("1" to SortFfi.Retirer)),
        )
    }

    @Test
    fun uneExceptionPourUnContactDisparuEstSansEffet() {
        assertEquals(
            mapOf("1" to SortFfi.Garder, "2" to SortFfi.Garder),
            sorts(contacts, SortFfi.Garder, mapOf("parti" to SortFfi.Retirer)),
        )
    }

    @Test
    fun leRecapitulatifCompteEtNommeChaqueSort() {
        assertEquals(
            listOf("Retirer d'OmniContacts : 1 (Alice)", "Affecter à « Murena » : 1 (Bruno)"),
            recapitulatif(contacts, mapOf("1" to SortFfi.Retirer, "2" to SortFfi.Affecter("m")), listOf(murena)),
        )
    }

    @Test
    fun leRecapitulatifNeNommePasUneLongueListe() {
        val nombreux = (1..6).map { contact("$it", "Contact $it") }

        assertEquals(
            listOf("Garder, sans serveur : 6"),
            recapitulatif(nombreux, sorts(nombreux, SortFfi.Garder, emptyMap()), emptyList()),
        )
    }

    @Test
    fun `chaque sort se retrouve de son ecriture`() {
        val sorts = listOf(SortFfi.Garder, SortFfi.Retirer, SortFfi.Affecter("s"))

        assertEquals(sorts, sorts.map { sortDe(codeDe(it)) })
    }
}
