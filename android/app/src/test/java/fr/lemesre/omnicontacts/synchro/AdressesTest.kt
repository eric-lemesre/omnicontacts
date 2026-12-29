// [utest->req~adresse-sans-repetition~1]
package fr.lemesre.omnicontacts.synchro

import org.junit.Assert.assertEquals
import org.junit.Test

class AdressesTest {
    @Test
    fun `l'adresse repetee en huitieme partie ne se montre pas`() {
        assertEquals("1 rue du Port, 59000 Lille", Adresses.lisible(";;1 rue du Port;Lille;;59000;;1 rue du Port 59000 Lille"))
        assertEquals("1 rue du Port, 59000", Adresses.lisible(";;1 rue du Port;;;59000;;1 rue du Port 59000"))
    }

    @Test
    fun `la commune et le code absents viennent de la repetition`() {
        assertEquals("1, rue du Port, 59000 Lille", Adresses.lisible(";;1\\, rue du Port;;;59000;;1\\, rue du Port\\n59000 Lille"))
        assertEquals("1 rue du Port, 59000 Lille", Adresses.lisible(";;1 rue du Port;;;;;1 Rue du port\\nLille  59000"))
        assertEquals("1 rue du Port, 59000 Lille, France", Adresses.lisible(";;1 rue du Port;;;59000;France;1 rue du Port\\, 59000 Lille\\, France"))
    }

    @Test
    fun `rien n'est devine quand la repetition differe`() {
        assertEquals("1 rue du Port, 59000", Adresses.lisible(";;1 rue du Port;;;59000;;2 quai Neuf 59000 Lille"))
        assertEquals("1 rue du Port, 59000 Lille", Adresses.lisible(";;1 rue du Port;Lille;;59000;;1 rue du Port 59000 Lomme"))
        // « R » n'est pas la première lettre de « Roubaix ».
        assertEquals("1 rue du Port, R", Adresses.lisible(";;1 rue du Port;;R;;;1 rue du Port Roubaix"))
    }

    @Test
    fun `une adresse courte ou complete garde toutes ses parties`() {
        assertEquals("BP 12, Bât. A, 1 rue du Port, 59000 Lille, Nord, France", Adresses.lisible("BP 12;Bât. A;1 rue du Port;Lille;Nord;59000;France"))
        assertEquals("1 rue du Port", Adresses.lisible(";;1 rue du Port"))
    }

    @Test
    fun `la repetition suit une adresse sans commune, au lieu de se perdre`() {
        val seule = ";;1 rue du Port;;;59000;;1 r. Port 59000 Lille"
        assertEquals("1 r. Port 59000 Lille", Adresses.aModifier(seule).last())
        assertEquals(7, Adresses.aModifier(";;1 rue du Port;;;59000;;1 rue du Port 59000").size)
        assertEquals(7, Adresses.aModifier(";;1 rue du Port;;;59000;;1 rue du Port 59000 Lille").size)
    }

    @Test
    fun `le pays en fin de repetition n'est pas la commune`() {
        assertEquals("1 rue du Port, 59000 Lille, France", Adresses.lisible(";;1 rue du Port;;;59000;;1 rue du Port 59000 Lille France"))
    }
}
