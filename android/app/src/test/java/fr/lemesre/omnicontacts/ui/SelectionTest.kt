// Écrire à plusieurs personnes, éprouvé sur la JVM.
// [utest->req~ecrire-a-plusieurs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.canaux.Destinataires
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionTest {
    private fun fiche(nom: String, numero: String?) = FicheFfi(
        id = nom,
        nom = nom,
        champs = emptyList(),
        sources = emptyList(),
        relations = emptyList(),
        relationsSansFiche = emptyList(),
        estMoi = false,
        favori = false,
        archivee = false,
        decedee = false,
        rappel = RappelFfi.SUIVRE,
        groupes = emptyList(),
        dates = emptyList(),
        canaux = listOfNotNull(numero?.let { CanalFfi("sms:$it", "sms", "SMS", it, null, false, false, false) }),
        classementPro = emptyList(),
        classementPerso = emptyList(),
    )

    @Test
    fun `un numero partage ne compte qu'une fois et les absents sont nommes`() {
        val fiches = listOf(fiche("Alix", "0639980000"), fiche("Basile", "0639980000"), fiche("Chloé", null))

        val destinataires = Destinataires.de(fiches) { canalDuGeste(it, Geste.ECRIRE) }

        assertEquals(Destinataires(listOf("0639980000"), listOf("Chloé")), destinataires)
    }

    @Test
    fun `les numeros sont au format international et separes`() {
        assertEquals("smsto:+33639980000;+33639980001", Destinataires.uriSms(listOf("06 39 98 00 00", "+33 6 39 98 00 01")))
    }

    @Test
    fun `un SMS a plusieurs previent et un courriel non`() {
        val deux = Destinataires(listOf("a", "b"), emptyList())
        assertNull(avertissement(Geste.COURRIEL, deux))
        assertEquals("Selon votre application de messages, chacun peut voir les numéros des autres.", avertissement(Geste.ECRIRE, deux))
    }

    @Test
    fun `les absents sont cites puis comptes`() {
        assertEquals(
            listOf("A", "A et B", "A, B, C et 1 autre", "A, B, C et 2 autres"),
            listOf(1, 2, 4, 5).map { citer(listOf("A", "B", "C", "D", "E").take(it)) },
        )
    }
}
