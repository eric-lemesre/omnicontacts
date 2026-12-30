// Ce que l'application dit de l'écriture vers un compte, éprouvé sur la JVM.
// [utest->req~ecriture-vers-les-comptes~1]
// [utest->req~partage-par-contact~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ApercuEnvoiFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ConflitsFfi
import fr.lemesre.omnicontacts.coeur.DirectionFfi
import fr.lemesre.omnicontacts.coeur.PartageFfi
import fr.lemesre.omnicontacts.coeur.PlaceFfi
import fr.lemesre.omnicontacts.coeur.ReglagesFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.coeur.SuppressionsFfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EcritureTest {
    private val rien = PartageFfi.Champs(emptyList())

    private fun source(direction: DirectionFfi, partage: PartageFfi) = SourceFfi(
        "s",
        "Google",
        true,
        ReglagesFfi(direction, false, SuppressionsFfi.IGNORER, ConflitsFfi.DEMANDER),
        emptyList(),
        partage,
    )

    private val allumee = source(DirectionFfi.BIDIRECTIONNELLE, rien)

    @Test
    fun `un compte eteint se dit jamais ecrit, meme avec un partage`() {
        assertEquals("Lue sur ce téléphone, sans jamais y écrire", etatEcriture(source(DirectionFfi.LECTURE_SEULE, PartageFfi.Tout)))
    }

    @Test
    fun `un compte allume sans partage ne vaut que pour les contacts designes`() {
        assertEquals("Vos modifications y partent, pour les contacts que vous désignez", etatEcriture(allumee))
    }

    @Test
    fun `un contact non designe se dit sans envoi`() {
        assertEquals("Ne reçoit rien : toucher pour choisir", etatPlace(PlaceFfi(allumee, true, true, null)))
    }

    @Test
    fun `le partage du contact l'emporte sur celui du compte`() {
        val propre = PartageFfi.Champs(listOf(ChampFfi.EMAIL, ChampFfi.TELEPHONE))
        assertEquals("Reçoit : Téléphone, E-mail", etatPlace(PlaceFfi(allumee, true, true, propre)))
    }

    @Test
    fun `un compte en lecture ou le contact n'est pas ne se montre pas`() {
        assertNull(etatPlace(PlaceFfi(source(DirectionFfi.LECTURE_SEULE, rien), false, false, null)))
    }

    @Test
    fun `l'apercu compte ce qui changerait`() {
        assertEquals("1 contact créé, 2 contacts supprimés", resume(ApercuEnvoiFfi(1u, 2u, emptyList(), emptyMap())))
        assertEquals("Rien ne changerait dans ce compte aujourd'hui", resume(ApercuEnvoiFfi(0u, 0u, emptyList(), emptyMap())))
    }
}
