// [utest->req~adresse-sur-une-carte~1]
package fr.lemesre.omnicontacts.canaux

import org.junit.Assert.assertEquals
import org.junit.Test

class LieuxTest {
    @Test
    fun `la recherche va de la rue au pays sans le complement`() {
        assertEquals("1 rue du Port, 59000 Lille, France", Lieux.recherche("BP 12;Bât. A;1 rue du Port;Lille;;59000;France"))
        assertEquals("Bât. A", Lieux.recherche(";Bât. A;;;;;"))
    }

    @Test
    fun `une adresse ne peut pas ajouter de parametre`() {
        assertEquals("geo:0,0?q=1%20rue%20A%26z%3D1%20%23B", Lieux.carte(";;1 rue A&z=1 #B;;;;"))
        assertEquals("google.navigation:q=Lille%26mode%3Dw", Lieux.itineraire(";;;Lille&mode=w;;;"))
    }
}
