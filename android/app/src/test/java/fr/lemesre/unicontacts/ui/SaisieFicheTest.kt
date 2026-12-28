// [utest->req~consultation-avant-edition~1]
// [utest->req~edition-par-blocs~1]
package fr.lemesre.unicontacts.ui

import fr.lemesre.unicontacts.coeur.ChampFfi
import fr.lemesre.unicontacts.coeur.ChampSaisiFfi
import fr.lemesre.unicontacts.coeur.DateSaisieFfi
import fr.lemesre.unicontacts.coeur.ValeurSaisieFfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaisieFicheTest {
    private val nom = ChampFfi.NOM_STRUCTURE
    private val adresse = ChampFfi.ADRESSE
    private val telephone = ChampFfi.TELEPHONE

    private fun avec(champ: ChampFfi, vararg valeurs: Pair<String, List<String>>): Saisie =
        saisieInitiale(null).avec(
            champ,
            valeurs.map { (texte, types) ->
                val parties = if (parties(champ).isEmpty()) listOf(texte) else fr.lemesre.unicontacts.synchro.LignesContacts.composantes(texte)
                LigneSaisie(parties + List((parties(champ).size - parties.size).coerceAtLeast(0)) { "" }, types, texte)
            },
        )

    private fun Saisie.changer(champ: ChampFfi, rang: Int, change: (LigneSaisie) -> LigneSaisie): Saisie =
        avec(champ, lignes(champ).mapIndexed { place, ligne -> if (place == rang) change(ligne) else ligne })

    private fun textes(avant: Saisie, apres: Saisie): List<String> =
        changements(avant, apres)?.champs.orEmpty().flatMap { it.valeurs }.map { it.texte }

    @Test
    fun `une fiche ouverte et refermee n enregistre rien`() {
        val avant = avec(adresse, ";;1 rue du Port\\, bâtiment B;Lille;;59000;" to listOf("home"))

        assertNull(changements(avant, avant))
    }

    @Test
    fun `une ligne ajoutee et laissee vide n enregistre rien`() {
        val avant = avec(telephone, "01" to listOf("cell"))

        assertNull(changements(avant, avant.avec(telephone, avant.lignes(telephone) + ligneVide(telephone))))
    }

    @Test
    fun `une partie du nom se change sans toucher aux autres`() {
        val avant = avec(nom, "Martin;Alice;;Dr;" to emptyList())

        assertEquals(listOf("Durand;Alice;;Dr"), textes(avant, avant.changer(nom, 0) { it.avec(0, "Durand") }))
    }

    @Test
    fun `un point-virgule saisi ne decale pas les parties`() {
        val avant = avec(adresse, ";;1 rue du Port;Lille;;59000;" to emptyList())

        assertEquals(
            listOf(";;1 rue du Port\\; B;Lille;;59000"),
            textes(avant, avant.changer(adresse, 0) { it.avec(2, "1 rue du Port; B") }),
        )
    }

    @Test
    fun `changer le seul type d un numero enregistre le numero avec ce type`() {
        val avant = avec(telephone, "01" to listOf("home", "pref"), "02" to listOf("cell"))
        val pro = typesProposes(telephone).first { it.nom == "Pro." }

        val apres = avant.changer(telephone, 0) { it.copy(types = changerType(it.types, pro)) }

        val attendues = listOf(ValeurSaisieFfi("01", listOf("pref", "work")), ValeurSaisieFfi("02", listOf("cell")))
        assertEquals(listOf(ChampSaisiFfi(telephone, attendues)), changements(avant, apres)?.champs)
    }

    @Test
    fun `une valeur videe est retiree et un champ vide est efface`() {
        val avant = avec(telephone, "01" to emptyList())

        assertEquals(
            listOf(ChampSaisiFfi(telephone, emptyList())),
            changements(avant, avant.changer(telephone, 0) { it.avec(0, " ") })?.champs,
        )
    }

    @Test
    fun `une date remplacee est retiree puis ajoutee`() {
        val avant = saisieInitiale(null).copy(dates = listOf(DateSaisie("fete", "Fête", "--05-17", "17 mai")))

        val change = changements(avant, avant.copy(dates = listOf(DateSaisie("fete", "Fête", "18/05", "18/05"))))

        assertEquals(
            listOf(DateSaisieFfi("fete", "--05-17")) to listOf(DateSaisieFfi("fete", "18/05")),
            change?.datesRetirees to change?.datesAjoutees,
        )
    }

    @Test
    fun `un fax professionnel n est pas pris pour un numero professionnel`() {
        assertEquals("Fax pro.", nomDuType(telephone, listOf("fax", "work")))
        assertEquals("Mobile", nomDuType(telephone, listOf("cell", "voice")))
        assertEquals("Autre", nomDuType(ChampFfi.EMAIL, listOf("internet")))
    }
}
