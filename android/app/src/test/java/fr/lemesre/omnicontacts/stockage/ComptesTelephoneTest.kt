// [utest->req~comptes-du-telephone~1]
package fr.lemesre.omnicontacts.stockage

import fr.lemesre.omnicontacts.PreferencesEnMemoire
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.RelationLueFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.sources.ConfigurationsSources
import fr.lemesre.omnicontacts.synchro.Ligne
import fr.lemesre.omnicontacts.synchro.Mime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComptesTelephoneTest {
    private val murena = CompteTelephone("foundation.e.accountmanager.eelo.address_book", "alix@exemple.org")

    @Test
    fun `les carnets sont repris, ni les messageries ni notre compte`() {
        val nombres = mapOf(
            CompteTelephone("com.whatsapp", "WhatsApp") to 900,
            CompteTelephone(Compte.TYPE, Compte.NOM) to 800,
            CompteTelephone("com.exemple.annuaire", "x") to 700,
            CompteTelephone("", "") to 3,
            murena to 500,
        )

        assertEquals(listOf(murena, CompteTelephone("", "")), ComptesTelephone.retenus(nombres, setOf("com.exemple.annuaire")))
    }

    @Test
    fun `un compte porte un nom lisible`() {
        assertEquals("Murena (alix@exemple.org)", murena.libelle)
        assertEquals("Google (a@b)", CompteTelephone("com.google", "a@b").libelle)
        assertEquals("DAVx⁵ (Carnet)", CompteTelephone("bitfire.at.davdroid.address_book", "Carnet").libelle)
        assertEquals("Exemple", CompteTelephone("org.exemple.account", "").libelle)
        assertEquals("Stockage local", CompteTelephone("", "").libelle)
    }

    @Test
    fun `sans compte ou sous le compte local du système, c'est le stockage local`() {
        assertTrue(ComptesTelephone.compte(null, null, null).local)
        assertTrue(ComptesTelephone.compte("vnd.local", "Téléphone", "vnd.local").local)
        assertFalse(ComptesTelephone.compte("com.google", "a@b", "vnd.local").local)
    }

    @Test
    fun `un carnet relié directement se reconnaît, pas l'attente de Google ni un compte`() {
        assertTrue(ConfigurationsSources.relieDirectement(setOf("s1.carnet")))
        assertTrue(ConfigurationsSources.relieDirectement(setOf("s1.adresse")))
        assertFalse(ConfigurationsSources.relieDirectement(setOf("google.attente.adresse", "compte|com.x|a.carnet", "sim.source")))
    }

    @Test
    fun `relations et groupes se lisent, sauf un groupe du système`() {
        val lignes = listOf(
            Ligne(Mime.RELATION, mapOf("data1" to "Bruno", "data2" to "5")),
            Ligne(Mime.RELATION, mapOf("data1" to "Chloé", "data2" to "0", "data3" to "Marraine")),
            Ligne(Mime.RELATION, mapOf("data1" to " ", "data2" to "3")),
            Ligne(Mime.GROUPE, mapOf("data1" to "4")),
            Ligne(Mime.GROUPE, mapOf("data1" to "1")),
        )

        val contact = ContactsLocaux.contact(1, "Alix", lignes, mapOf("4" to "Chorale"))

        assertEquals(listOf(RelationLueFfi("_\$!<Father>!\$_", "Bruno"), RelationLueFfi("Marraine", "Chloé")), contact.relations)
        assertEquals(listOf("Chorale"), contact.valeurs.filter { it.champ == ChampFfi.GROUPES }.map { it.texte })
    }

    @Test
    fun `des deux-points échappés à tort se lisent sans barre oblique`() {
        val lignes = listOf(Ligne(Mime.NOTE, mapOf("data1" to "Code\\: 12")), Ligne(Mime.SITE, mapOf("data1" to "https\\://exemple.org")))

        assertEquals(listOf("Code: 12", "https://exemple.org"), ContactsLocaux.contact(1, null, lignes).valeurs.map { it.texte })
    }

    @Test
    fun `un compte n'a qu'une source, et retiré il ne revient qu'à la demande`() {
        val configurations = ConfigurationsSources(PreferencesEnMemoire())
        var creees = 0
        val creer = { _: String -> "s${++creees}" }

        assertEquals("s1", configurations.sourceDuCompte(murena, creer))
        assertEquals("s1", configurations.sourceDuCompte(murena, creer))
        assertEquals("s1", configurations.reprendre(murena, creer))
        configurations.oublier("s1")
        assertTrue(configurations.ecarte(murena))
        assertEquals(null, configurations.sourceDuCompte(murena, creer))
        assertEquals("s2", configurations.reprendre(murena, creer))
        assertEquals("s2", configurations.sourceDuCompte(murena, creer))
    }

    @Test
    fun `un compte découvert après un carnet relié directement attend la demande`() {
        val preferences = PreferencesEnMemoire().putString("s0.carnet", "https://exemple.org/")
        val configurations = ConfigurationsSources(preferences as PreferencesEnMemoire)

        assertEquals(null, configurations.sourceDuCompte(murena) { error("rien à créer") })
        assertTrue(configurations.ecarte(murena))
    }

    @Test
    fun `un compte inchangé n'est pas relu, sauf après une mise à jour ou une restauration`() {
        val preferences = PreferencesEnMemoire()
        ComptesLus(preferences, 1).retenir("s1", "3:42")

        assertTrue(ComptesLus(preferences, 1).inchange("s1", "3:42"))
        assertFalse(ComptesLus(preferences, 1).inchange("s1", "3:43"))
        assertFalse(ComptesLus(preferences, 2).inchange("s1", "3:42"))
        ComptesLus(preferences, 1).oublier()
        assertFalse(ComptesLus(preferences, 1).inchange("s1", "3:42"))
    }

    @Test
    fun `un type de compte sans nom de service garde son texte`() {
        assertEquals("Com.contacts", CompteTelephone("com.contacts", "").libelle)
    }
}
