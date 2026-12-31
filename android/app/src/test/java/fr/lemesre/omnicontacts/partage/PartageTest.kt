// [utest->req~partage-d-un-contact~1]
// [utest->req~raccourci-d-accueil~1]
package fr.lemesre.omnicontacts.partage

import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampValeursFfi
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.DateRetenueFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import fr.lemesre.omnicontacts.coeur.ValeurRetenueFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class PartageTest {
    private fun champ(champ: ChampFfi, texte: String, vararg types: String) =
        ChampValeursFfi(champ, listOf(ValeurFfi(texte, types.toList(), "Serveur", 0L)))

    private fun canal(code: String) = CanalFfi("$code:01", code, code, "01", null, false, false, false)

    private val fiche = FicheFfi(
        id = "a",
        nom = "Alix Exemple",
        champs = listOf(
            champ(ChampFfi.NOTE, "code 1234"),
            champ(ChampFfi.TELEPHONE, "+33639980000", "cell"),
            champ(ChampFfi.ADRESSE, ";;1 rue du Port\\, B;Lille;;59000;", "home"),
        ),
        sources = emptyList(),
        relations = emptyList(),
        relationsSansFiche = emptyList(),
        estMoi = false,
        favori = false,
        archivee = false,
        decedee = false,
        rappel = RappelFfi.SUIVRE,
        groupes = listOf("Travail"),
        dates = emptyList(),
        canaux = listOf(canal("appel"), canal("sms"), canal("signal")),
        classementPro = emptyList(),
        classementPerso = emptyList(),
    )

    @Test
    fun `le texte partage porte les coordonnees sans la note ni les groupes`() {
        assertEquals(
            "Alix Exemple\nMobile : +33639980000\nPerso. : 1 rue du Port, B, 59000 Lille",
            Partage.texte("Alix Exemple", Partage.elements(fiche, carte = false) { it }),
        )
    }

    // [utest->req~choix-des-champs-partages~1]
    @Test
    fun `les dates se proposent pour une carte seulement`() {
        val mariage = DateFfi("mariage", "Anniversaire de mariage", "2001-06-02", 2001, 6u, 2u)
        val datee = fiche.copy(dates = listOf(mariage))

        val (carte, texte) = listOf(true, false).map { Partage.elements(datee, it) { numero -> numero } }

        assertEquals(DateRetenueFfi("mariage", "2001-06-02"), carte.last().date)
        assertEquals(carte.dropLast(1), texte)
    }

    // [utest->req~choix-des-champs-partages~1]
    @Test
    fun `une fiche sans nom ne donne pas la coordonnee qui en tient lieu`() {
        val nommee = fiche.copy(champs = listOf(champ(ChampFfi.NOM_AFFICHE, "Alix Exemple")))

        assertEquals(listOf("Contact", "Alix Exemple"), listOf(fiche, nommee).map(Partage::nom))
    }

    // [utest->req~choix-des-champs-partages~1]
    @Test
    fun `un element designe sa valeur telle que la fiche la porte`() {
        val adresse = Partage.elements(fiche, carte = true) { it }.last()

        assertEquals(ValeurRetenueFfi(ChampFfi.ADRESSE, ";;1 rue du Port\\, B;Lille;;59000;"), adresse.valeur)
    }

    @Test
    fun `un nom de fichier ne sort pas de son dossier`() {
        assertEquals(listOf("Élodie D Arc.vcf", "etc passwd.vcf", "contact.vcf"), listOf("Élodie D'Arc", "../etc/passwd", "//").map(Partage::nomFichier))
    }

    @Test
    fun `seuls l appel et le sms ont un raccourci, chacun sous sa cle`() {
        val canaux = Raccourci.canaux(fiche)

        assertEquals(listOf("appel", "sms"), canaux.map { it.code })
        assertEquals(3, (canaux + null).map { Raccourci.cle("a", it) }.toSet().size)
    }

    @Test
    fun `la cle d un raccourci rend sa fiche, et son libelle dit son action`() {
        val id = "0f8fad5b-d9cb-469f-a165-70867728950e"
        val choix = Raccourci.canaux(fiche) + null

        assertEquals(listOf(id, id, id), choix.map { Raccourci.ficheDe(Raccourci.cle(id, it)) })
        assertEquals(listOf("Appeler Alix", "Écrire à Alix", "Alix"), choix.map { Raccourci.libelle("Alix", it) })
    }
}
