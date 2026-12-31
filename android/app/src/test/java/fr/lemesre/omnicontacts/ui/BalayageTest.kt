// Balayage d'un contact, éprouvé sur la JVM.
// [utest->req~balayage~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BalayageTest {
    private val reglage = ReglageBalayage(droite = Geste.APPELER, gauche = Geste.COURRIEL)

    private fun appel(numero: String) = CanalFfi("appel:$numero", "appel", "Appel", numero, null, false, false, false)

    private fun fiche(canaux: List<CanalFfi>, classement: List<String>) = FicheFfi(
        id = "f1",
        nom = "Camille",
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
        canaux = canaux,
        classementPro = emptyList(),
        classementPerso = classement,
    )

    @Test
    fun `un geste court ne fait rien`() {
        assertEquals(listOf(Geste.RIEN, Geste.RIEN, Geste.RIEN), listOf(290f, -290f, 0f).map { gesteDe(it, 1000, reglage) })
    }

    @Test
    fun `chaque sens a son action`() {
        assertEquals(listOf(Geste.APPELER, Geste.COURRIEL), listOf(300f, -300f).map { gesteDe(it, 1000, reglage) })
    }

    @Test
    fun `une ligne sans largeur ne declenche rien`() {
        assertEquals(Geste.RIEN, gesteDe(50f, 0, reglage))
    }

    @Test
    fun `un reglage inconnu reprend le geste d'origine`() {
        assertEquals(listOf(Geste.ECRIRE, Geste.RIEN), listOf("DISPARU", "RIEN").map { ReglageBalayage.geste(it, Geste.ECRIRE) })
    }

    @Test
    fun `le numero prefere passe avant le premier`() {
        val (un, deux) = listOf("1", "2").map(::appel)
        assertEquals(deux, canalDuGeste(fiche(listOf(un, deux), classement = listOf("sms:1", deux.cle)), Geste.APPELER))
    }

    @Test
    fun `sans preference le premier numero sert et sans adresse rien`() {
        val lue = fiche(listOf("1", "2").map(::appel), classement = emptyList())
        assertEquals("1", canalDuGeste(lue, Geste.APPELER)?.identifiant)
        assertNull(canalDuGeste(lue, Geste.COURRIEL))
    }
}
