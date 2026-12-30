// [utest->req~export-vcard-complet~1]
// [utest->req~import-d-un-fichier-vcard~1]
package fr.lemesre.omnicontacts.fichier

import fr.lemesre.omnicontacts.coeur.ImportFfi
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FichierContactsTest {
    @Test
    fun `l'apercu nomme tout ce qui se passe et tait le reste`() {
        val bilan = ImportFfi(creees = 3u, rattachees = 1u, decisions = 0u, illisibles = 1u)
        assertEquals("3 nouveaux contacts, 1 contact déjà présent, complété au besoin, 1 carte illisible, laissée de côté", resumeImport(bilan))
    }

    @Test
    fun `le fichier propose porte la date du jour`() {
        assertEquals("contacts-2026-12-30.vcf", FichierContacts.nomPropose(LocalDate.of(2026, 12, 30)))
    }
}
