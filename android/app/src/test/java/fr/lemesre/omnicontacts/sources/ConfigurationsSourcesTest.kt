// Contrôle de l'adresse d'un carnet saisie par l'utilisateur.
// [impl->req~synchronisation-directe~1]
package fr.lemesre.omnicontacts.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfigurationsSourcesTest {
    @Test
    fun uneAdresseHttpsEstAdmise() {
        assertNull(ConfigurationsSources.refusCarnet("https://murena.io/remote.php/dav/addressbooks/users/c/contacts/"))
    }

    @Test
    fun uneAdresseHttpVersUnServeurDistantEstRefusee() {
        assertEquals("L'adresse doit commencer par https://", ConfigurationsSources.refusCarnet("http://exemple.org/carnet/"))
    }

    @Test
    fun unServeurLocalDeTestPeutEtreEnHttp() {
        assertNull(ConfigurationsSources.refusCarnet("http://127.0.0.1:5232/essai/carnet/"))
    }

    @Test
    fun desIdentifiantsDansLAdresseSontRefuses() {
        assertEquals(
            "L'identifiant se saisit à part, pas dans l'adresse",
            ConfigurationsSources.refusCarnet("https://camille:secret@exemple.org/carnet/"),
        )
    }

    @Test
    fun desIdentifiantsCompletsConviennent() {
        assertNull(ConfigurationsSources.refusIdentifiants("camille", "s3cret"))
    }

    @Test
    fun unMotDePasseVideEstRefuse() {
        assertEquals(
            "L'identifiant et le mot de passe sont requis",
            ConfigurationsSources.refusIdentifiants("camille", ""),
        )
    }

    @Test
    fun unIdentifiantBlancEstRefuse() {
        assertEquals(
            "L'identifiant et le mot de passe sont requis",
            ConfigurationsSources.refusIdentifiants("  ", "s3cret"),
        )
    }

    @Test
    fun `un domaine qui commence comme le poste local reste refuse en clair`() {
        assertEquals("L'adresse doit commencer par https://", ConfigurationsSources.refusCarnet("http://localhost.exemple.org/carnet/"))
    }
}
