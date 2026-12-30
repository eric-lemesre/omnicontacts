// [utest->req~cles-publiques-openpgp~1]
// [utest->req~recherche-de-cles~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.RechercheClesFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class EcranClesTest {
    @Test
    fun `une empreinte se lit par groupes de quatre`() {
        assertEquals("41A3 81B2 CB", empreinteLisible("41A381B2CB"))
    }

    @Test
    fun `le bilan distingue une cle nouvelle, connue, absente et un echec`() {
        val recherches = listOf(
            RechercheClesFfi(1u, 1u, null),
            RechercheClesFfi(1u, 0u, null),
            RechercheClesFfi(0u, 0u, null),
            RechercheClesFfi(0u, 0u, "le service ne répond pas"),
        )

        assertEquals(
            listOf("Une clé ajoutée", "Clé déjà connue, mise à jour", "Aucune clé publiée ici", "Échec : le service ne répond pas"),
            recherches.map(::bilan),
        )
    }
}
