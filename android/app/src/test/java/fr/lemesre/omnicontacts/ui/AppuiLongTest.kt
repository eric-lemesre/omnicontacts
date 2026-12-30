// Réglage qu'ouvre un appui long, sans appareil.
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppuiLongTest {
    // [utest->req~appui-long-regle~1]
    @Test
    fun `un appui long mene au reglage de ce qu on touche`() {
        assertEquals(
            listOf(Ecran.Noms, Ecran.Groupes, Ecran.MoyensPreferes("a"), Ecran.Noms, Ecran.Rappels, Ecran.Sources),
            Reglable.entries.map { reglageDe(it, "a") },
        )
    }
}
