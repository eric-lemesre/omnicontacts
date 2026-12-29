// Traduction des enregistrements SIM, éprouvée sur la JVM.
// [utest->req~source-sim-lecture-seule~1]
package fr.lemesre.omnicontacts.stockage

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ContactLuFfi
import fr.lemesre.omnicontacts.coeur.ValeurLueFfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntreesSimTest {
    @Test
    fun `un enregistrement SIM donne son nom et son numero`() {
        assertEquals(
            ContactLuFfi(
                "sim-1-3",
                listOf(
                    ValeurLueFfi(ChampFfi.NOM_AFFICHE, "Garage", emptyList()),
                    ValeurLueFfi(ChampFfi.TELEPHONE, "+33478000000", emptyList()),
                ),
                emptyList(),
            ),
            EntreesSim.contact(1, 3, " Garage ", "+33478000000"),
        )
    }

    @Test
    fun `un enregistrement SIM vide est ignore`() {
        assertNull(EntreesSim.contact(1, 4, "", null))
    }

    @Test
    fun `une SIM dont le contrat declare l'ADN se lit par le contrat`() {
        assertEquals(mapOf(1 to VoieSim.CONTRAT), EntreesSim.voies(listOf(1 to false, 1 to true)))
    }

    @Test
    fun `une SIM dont le contrat ne declare que d'autres annuaires se lit par le fournisseur historique`() {
        // Cas du Fairphone 6 sous /e/OS : seul l'annuaire FDN est déclaré.
        assertEquals(mapOf(2 to VoieSim.HISTORIQUE), EntreesSim.voies(listOf(2 to false)))
    }

    @Test
    fun `sans fichier declare, aucune SIM n'est lue`() {
        assertEquals(emptyMap<Int, VoieSim>(), EntreesSim.voies(emptyList()))
    }

    @Test
    fun `une sim illisible parmi deux rend la lecture incomplete`() {
        assertNull(EntreesSim.reunir(listOf(emptyList(), null)))
        assertNull(EntreesSim.reunir(emptyList()))
        assertEquals(emptyList<ContactLuFfi>(), EntreesSim.reunir(listOf(emptyList(), emptyList())))
    }
}
