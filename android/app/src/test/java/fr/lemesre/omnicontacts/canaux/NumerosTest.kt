// [utest->req~format-des-numeros~2]
package fr.lemesre.omnicontacts.canaux

import org.junit.Assert.assertEquals
import org.junit.Test

class NumerosTest {
    @Test
    fun `seul un numero du pays perd son indicatif sous la forme nationale`() {
        val complets = listOf("+33639980000", "+41791234567")

        assertEquals(listOf("0639980000", "+41791234567"), complets.map { Numeros.sousForme(it, FormeNumero.NATIONALE) })
        assertEquals(complets, complets.map { Numeros.sousForme(it, FormeNumero.INTERNATIONALE) })
    }

    @Test
    fun `le drapeau suit l indicatif le plus long et manque s il est partage`() {
        val pays = mapOf("+33639980000" to "FR", "+41791234567" to "CH", "+262692000000" to "RE", "+262639000000" to "YT", "+590690000000" to "GP")

        val lus = pays.keys.map { drapeau(it)?.codePoints()?.toArray()?.joinToString("") { point -> "${'A' + (point - 0x1F1E6)}" } }

        assertEquals(pays.values.toList(), lus)
        assertEquals(null, drapeau("+12025550123"))
    }

    @Test
    fun `un reglage absent ou inconnu reprend celui d origine`() {
        val inconnu = ReglageNumeros.lire { if (it == "numeros.forme") "AUTRE" else null }

        assertEquals(ReglageNumeros(FormeNumero.INTERNATIONALE, drapeau = true, espaces = true), inconnu)
    }

    @Test
    fun `sans espaces un numero comme saisi garde son ecriture mais colle ses chiffres`() {
        val avant = Numeros.reglage
        Numeros.reglage = ReglageNumeros(FormeNumero.SAISIE, espaces = false)
        try {
            assertEquals(
                listOf("0639980000", "+33639980000", "alix@exemple.fr"),
                listOf("06 39.98-00\u00A000", "+33 6 39 98 00 00", "alix@exemple.fr").map(Numeros::lisible),
            )
        } finally {
            Numeros.reglage = avant
        }
    }
}
