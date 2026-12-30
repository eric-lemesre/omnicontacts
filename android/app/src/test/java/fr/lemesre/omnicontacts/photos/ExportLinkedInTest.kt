// [utest->req~relations-de-linkedin~1]
package fr.lemesre.omnicontacts.photos

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportLinkedInTest {
    private val export = "Notes:\r\n\"Un avis, avec \"\"guillemets\"\"\nsur deux lignes\"\r\n\r\n" +
        "First Name,Last Name,URL,Connected On\r\n" +
        "Zoé,\"Exemple, Dr\",https://www.linkedin.com/in/zoe-exemple,30 Dec 2026\r\n" +
        ",,https://www.linkedin.com/in/anonyme,30 Dec 2026\r\nAlix,Modèle,,30 Dec 2026\r\n"

    @Test
    fun `les relations se lisent sous leur en-tete, celles sans nom ou sans profil sont laissees`() {
        assertEquals(listOf("zoe-exemple" to "Zoé Exemple, Dr"), relationsLinkedIn(export).map { it.id to it.nom })
    }

    @Test
    fun `l ordre des colonnes suit l en-tete`() {
        val autre = "URL,Last Name,First Name\nhttps://www.linkedin.com/in/alix-m,Modèle,Alix\n"

        assertEquals(listOf("Alix Modèle"), relationsLinkedIn(autre).map { it.nom })
    }

    @Test
    fun `l archive recue s ouvre telle quelle, une autre archive ne donne rien`() {
        fun archive(nom: String) = ByteArrayOutputStream().also { sortie ->
            ZipOutputStream(sortie).use {
                it.putNextEntry(ZipEntry(nom))
                it.write(export.toByteArray())
            }
        }.toByteArray()

        assertEquals(listOf(export, null), listOf("Export/Connections.csv", "Messages.csv").map { relationsDuFichier(archive(it)) })
    }
}
