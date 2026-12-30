// Lignes à changer dans un contact du téléphone, éprouvées sur la JVM.
// [utest->req~ecriture-vers-les-comptes~1]
package fr.lemesre.omnicontacts.stockage

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChangementFfi
import fr.lemesre.omnicontacts.coeur.ValeurLueFfi
import fr.lemesre.omnicontacts.synchro.Ligne
import fr.lemesre.omnicontacts.synchro.Mime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PlanEnvoiTest {
    private fun valeur(champ: ChampFfi, texte: String, vararg types: String) = ValeurLueFfi(champ, texte, types.toList())
    private fun ajouter(valeur: ValeurLueFfi) = ChangementFfi(null, valeur)
    private fun retirer(valeur: ValeurLueFfi) = ChangementFfi(valeur, null)
    private fun placee(id: Long, mime: String, vararg colonnes: Pair<String, String>) = LignePlacee(id, Ligne(mime, colonnes.toMap()))
    private fun gestes(lignes: List<LignePlacee>, vararg changements: ChangementFfi) =
        PlanEnvoi.gestes(lignes, changements.toList(), mapOf("5" to "Famille"))

    private val alice = listOf(
        placee(1, Mime.NOM, "data1" to "Alice Martin", "data2" to "Alice", "data3" to "Martin", "data7" to "aliss"),
        placee(2, Mime.TELEPHONE, "data1" to "06 39 98 00 00", "data2" to "2"),
        placee(3, Mime.TELEPHONE, "data1" to "01 99 00 00 00", "data2" to "1"),
        placee(4, Mime.NOTE, "data1" to "Une"),
        placee(5, Mime.NOTE, "data1" to "Deux"),
        placee(6, Mime.GROUPE, "data1" to "5"),
        placee(7, Mime.EVENEMENT, "data1" to "1980-05-17", "data2" to "3"),
        placee(8, Mime.ORGANISATION, "data1" to "Exemple", "data4" to "Directrice"),
    )

    @Test
    fun `un numero ajoute ne touche aucune autre ligne`() {
        assertEquals(
            listOf(Geste.Inserer(Ligne(Mime.TELEPHONE, mapOf("data1" to "+33639981111", "data2" to "3")))),
            gestes(alice, ajouter(valeur(ChampFfi.TELEPHONE, "+33639981111", "work"))),
        )
    }

    @Test
    fun `un numero retire ne supprime que sa ligne`() {
        assertEquals(listOf(Geste.Supprimer(3)), gestes(alice, retirer(valeur(ChampFfi.TELEPHONE, "01 99 00 00 00", "home"))))
    }

    @Test
    fun `une valeur deja partie du contact ne se retire pas deux fois`() {
        assertEquals(emptyList<Geste>(), gestes(alice, retirer(valeur(ChampFfi.EMAIL, "alice@example.org"))))
    }

    @Test
    fun `un type change sans reecrire la valeur`() {
        val avant = valeur(ChampFfi.TELEPHONE, "06 39 98 00 00", "cell")
        assertEquals(
            listOf(Geste.Modifier(2, mapOf("data2" to "3", "data3" to null))),
            gestes(alice, ChangementFfi(avant, avant.copy(types = listOf("work")))),
        )
    }

    @Test
    fun `une valeur a remplacer et absente fait refuser le contact`() {
        val avant = valeur(ChampFfi.EMAIL, "alice@example.org", "home")
        assertThrows(ContactChange::class.java) { gestes(alice, ChangementFfi(avant, avant.copy(types = listOf("work")))) }
    }

    @Test
    fun `le nom s'ecrit entier et garde sa prononciation`() {
        val geste = gestes(
            alice,
            ChangementFfi(valeur(ChampFfi.NOM_STRUCTURE, "Martin;Alice"), valeur(ChampFfi.NOM_STRUCTURE, "Durand;Alice")),
            ChangementFfi(valeur(ChampFfi.NOM_AFFICHE, "Alice Martin"), valeur(ChampFfi.NOM_AFFICHE, "Alice Durand")),
        ).single() as Geste.Modifier
        assertEquals(1L, geste.id)
        assertEquals(listOf("Alice Durand", "Alice", "Durand"), listOf("data1", "data2", "data3").map { geste.colonnes[it] })
        assertEquals(false, "data7" in geste.colonnes)
    }

    @Test
    fun `la fonction change sans toucher l'organisation`() {
        val geste = gestes(alice, retirer(valeur(ChampFfi.FONCTION, "Directrice"))).single()
        assertEquals(Geste.Modifier(8, mapOf("data1" to "Exemple", "data5" to null, "data4" to null)), geste)
    }

    @Test
    fun `plusieurs notes se reunissent sur la premiere ligne`() {
        val changement = ChangementFfi(valeur(ChampFfi.NOTE, "Une\n\nDeux"), valeur(ChampFfi.NOTE, "Trois"))
        assertEquals(listOf(Geste.Modifier(4, mapOf("data1" to "Trois")), Geste.Supprimer(5)), gestes(alice, changement))
    }

    @Test
    fun `une date de naissance se corrige sur sa ligne`() {
        val avant = valeur(ChampFfi.ANNIVERSAIRE, "1980-05-17")
        assertEquals(
            listOf(Geste.Modifier(7, mapOf("data1" to "1980-05-18"))),
            gestes(alice, ChangementFfi(avant, avant.copy(texte = "1980-05-18"))),
        )
    }

    @Test
    fun `un groupe s'ajoute par son titre et se quitte par sa ligne`() {
        assertEquals(
            listOf(Geste.Ranger("Amis"), Geste.Supprimer(6)),
            gestes(alice, ajouter(valeur(ChampFfi.GROUPES, "Amis")), retirer(valeur(ChampFfi.GROUPES, "Famille"))),
        )
    }

    /** Ce qui est écrit doit se relire à l'identique : sinon la fiche changerait au tour suivant. */
    @Test
    fun `un contact cree se relit tel quel`() {
        val valeurs = listOf(
            valeur(ChampFfi.NOM_AFFICHE, "Chloé Petit"),
            valeur(ChampFfi.NOM_STRUCTURE, "Petit;Chloé"),
            valeur(ChampFfi.ORGANISATION, "Exemple;Ventes"),
            valeur(ChampFfi.FONCTION, "Directrice"),
            valeur(ChampFfi.NOTE, "Une note; avec, ponctuation"),
            valeur(ChampFfi.TELEPHONE, "+33639982222", "cell"),
            valeur(ChampFfi.EMAIL, "chloe@example.org", "work"),
            valeur(ChampFfi.ADRESSE, ";;3 rue des Lilas;Lyon;;69003;France", "home"),
            valeur(ChampFfi.URL, "https://example.org"),
        )
        val dates = listOf(valeur(ChampFfi.ANNIVERSAIRE, "1980-05-17"), valeur(ChampFfi.DATES, "2010-06-12", "mariage"), valeur(ChampFfi.DATES, "--01-13", "Fête du prénom"))

        val lignes = gestes(emptyList(), *(valeurs + dates).map(::ajouter).toTypedArray()).map { (it as Geste.Inserer).ligne }
        val relu = ContactsLocaux.contact(1, null, lignes)

        assertEquals(valeurs.toSet(), relu.valeurs.toSet())
        assertEquals(
            setOf("naissance" to "1980-05-17", "mariage" to "2010-06-12", "Fête du prénom" to "--01-13"),
            relu.dates.map { it.code to it.texte }.toSet(),
        )
    }
}
