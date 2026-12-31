// Choix du thème, éprouvé sur la JVM.
// [utest->req~theme-au-choix~1]
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ReglageThemeTest {
    @Test
    fun `sans choix ou sous un nom inconnu le theme est celui du telephone`() {
        assertEquals(List(2) { ThemeVoulu.TELEPHONE }, listOf(null, "MAUVE").map(ThemeVoulu::depuis))
    }

    @Test
    fun `chaque theme se retrouve sous son nom`() {
        assertEquals(ThemeVoulu.entries, ThemeVoulu.entries.map { ThemeVoulu.depuis(it.name) })
    }
}
