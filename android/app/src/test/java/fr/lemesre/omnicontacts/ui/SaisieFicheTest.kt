// [utest->req~consultation-avant-edition~1]
// [utest->req~edition-par-blocs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampSaisiFfi
import fr.lemesre.omnicontacts.coeur.ChampValeursFfi
import fr.lemesre.omnicontacts.coeur.DateSaisieFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import fr.lemesre.omnicontacts.coeur.ValeurSaisieFfi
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
                val parties = if (parties(champ).isEmpty()) listOf(texte) else fr.lemesre.omnicontacts.synchro.LignesContacts.composantes(texte)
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

        val initiales = listOf(ValeurSaisieFfi("01", listOf("home", "pref")), ValeurSaisieFfi("02", listOf("cell")))
        val attendues = listOf(ValeurSaisieFfi("01", listOf("pref", "work")), ValeurSaisieFfi("02", listOf("cell")))
        assertEquals(listOf(ChampSaisiFfi(telephone, initiales, attendues)), changements(avant, apres)?.champs)
    }

    @Test
    fun `une valeur videe est retiree et un champ vide est efface`() {
        val avant = avec(telephone, "01" to emptyList())

        assertEquals(
            listOf(ChampSaisiFfi(telephone, listOf(ValeurSaisieFfi("01", emptyList())), emptyList())),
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

    // [utest->req~type-personnalise~1]
    @Test
    fun `un type personnalise remplace le type ordinaire puis lui rend la place`() {
        val nice = changerType(listOf("home", "pref"), typePersonnalise(" Maison de Nice "))
        val mobile = changerType(nice, typesProposes(telephone).first())

        assertEquals("Maison de Nice", nomDuType(telephone, nice))
        assertEquals(listOf("cell", "pref"), mobile)
    }

    @Test
    fun `une date se modifie a sa place`() {
        val mariage = DateSaisie("mariage", "Mariage", "2005-06-11", "11 juin 2005")
        val fete = DateSaisie("fete", "Fête", "--05-17", "17 mai")
        val nouvelle = mariage.copy(texte = "12/06/2005", lisible = "12/06/2005")

        val apres = saisieInitiale(null).copy(dates = listOf(mariage, fete)).avecDate(mariage, nouvelle)

        assertEquals(listOf(nouvelle, fete), apres.dates)
    }

    @Test
    fun `une seconde date de naissance remplace la premiere`() {
        val ancienne = DateSaisie("naissance", "Anniversaire", "1980-05-17", "17 mai 1980")
        val nouvelle = ancienne.copy(texte = "18/05/1980", lisible = "18/05/1980")

        assertEquals(listOf(nouvelle), saisieInitiale(null).copy(dates = listOf(ancienne)).avecDate(null, nouvelle).dates)
    }

    @Test
    fun `changer le type d une relation retire l ancienne et ajoute la nouvelle`() {
        val amie = RelationSaisie("ami", "Ami", null, "b", "Basile")
        val conjoint = amie.copy(code = "conjoint", libelle = "Conjoint")
        val avant = saisieInitiale(null).copy(relations = listOf(amie))

        val change = changements(avant, avant.avecRelation(amie, conjoint))

        assertEquals(listOf("ami") to listOf("conjoint"), change?.relationsRetirees?.map { it.code } to change?.relationsAjoutees?.map { it.code })
    }

    @Test
    fun `une seconde date ne se propose pas comme naissance`() {
        val naissance = DateSaisie("naissance", "Anniversaire", "1980-05-17", "17 mai 1980")

        assertEquals("mariage", typesDate(listOf(naissance)).first().first)
        assertEquals("naissance", typesDate(emptyList()).first().first)
    }

    @Test
    fun `un fax professionnel n est pas pris pour un numero professionnel`() {
        assertEquals("Fax pro.", nomDuType(telephone, listOf("fax", "work")))
        assertEquals("Mobile", nomDuType(telephone, listOf("cell", "voice")))
        assertEquals("Autre", nomDuType(ChampFfi.EMAIL, listOf("internet")))
    }

    private fun nomme(affiche: String): Saisie =
        avec(nom, "Martin;Alice;;Dr;" to emptyList()).avec(ChampFfi.NOM_AFFICHE, listOf(LigneSaisie(listOf(affiche), emptyList(), affiche)))

    @Test
    fun `le nom affiche suit le nom detaille dans l ordre ou il etait ecrit`() {
        val noms = listOf("Alice Martin", "Martin Alice", "Dr Alice Martin").map { affiche ->
            val avant = nomme(affiche)
            changements(avant, avant.changer(nom, 0) { it.avec(0, "Durand") })?.champs
                ?.firstOrNull { it.champ == ChampFfi.NOM_AFFICHE }?.valeurs?.map { it.texte }
        }

        assertEquals(listOf(listOf("Alice Durand"), listOf("Durand Alice"), listOf("Dr Alice Durand")), noms)
    }

    // [utest->req~contact-sans-nom~1]
    @Test
    fun `un contact sans nom en recoit un par son prenom et son nom, et le perd avec eux`() {
        val vide = saisieInitiale(null)
        val saisi = vide.changer(nom, 0) { it.avec(1, "Alice").avec(0, "Martin") }
        val nomme = nomme("Alice Martin")
        val efface = nomme.changer(nom, 0) { ligne -> ligne.parties.indices.fold(ligne) { l, rang -> l.avec(rang, "") } }
        fun affiche(avant: Saisie, apres: Saisie) =
            changements(avant, apres)?.champs?.first { it.champ == ChampFfi.NOM_AFFICHE }?.valeurs?.map { it.texte }

        assertEquals(listOf("Alice Martin"), affiche(vide, saisi))
        assertEquals(emptyList<String>(), affiche(nomme, efface))
        assertEquals(listOf(false, false, true), listOf(vide, nomme, nomme("Lili")).map(::nomAPart))
    }

    // [utest->req~contact-sans-nom~1]
    @Test
    fun `un nom affiche qui n est que le nom de famille se complete du prenom`() {
        val avant = avec(nom, ";Alice" to emptyList()).avec(ChampFfi.NOM_AFFICHE, listOf(LigneSaisie(listOf("Martin"), emptyList(), "Martin")))

        val apres = changements(avant, avant.changer(nom, 0) { it.avec(0, "Martin") })

        assertEquals(listOf("Alice Martin"), apres?.champs?.first { it.champ == ChampFfi.NOM_AFFICHE }?.valeurs?.map { it.texte })
    }

    @Test
    fun `un surnom affiche ne suit pas le nom detaille`() {
        val avant = nomme("Lili")

        assertEquals(listOf("Durand;Alice;;Dr"), textes(avant, avant.changer(nom, 0) { it.avec(0, "Durand") }))
    }

    @Test
    fun `une fiche lue du coeur s ouvre avec tout ce qu elle porte`() {
        val fiche = FicheFfi(
            id = "a",
            nom = "Alice",
            champs = listOf(ChampValeursFfi(telephone, listOf(ValeurFfi("01", listOf("cell"), "Serveur", 0L)))),
            sources = emptyList(),
            relations = emptyList(),
            relationsSansFiche = emptyList(),
            estMoi = false,
            favori = false,
            archivee = false,
            decedee = false,
            rappel = RappelFfi.SUIVRE,
            groupes = listOf("Amis"),
            dates = emptyList(),
            canaux = emptyList(),
            classementPro = emptyList(),
            classementPerso = emptyList(),
        )

        val saisie = saisieInitiale(fiche)

        assertEquals(listOf(LigneSaisie(listOf("01"), listOf("cell"), "01")), saisie.lignes(telephone))
        assertEquals(listOf("Amis"), saisie.groupes)
        assertNull(changements(saisie, saisie))
    }

    // [utest->req~adresse-sans-repetition~1]
    @Test
    fun `une adresse modifiee perd sa repetition, une adresse intacte la garde`() {
        val texte = ";;1 rue du Port;;;59000;;1 rue du Port 59000"
        val champ = ChampValeursFfi(adresse, listOf(ValeurFfi(texte, listOf("home"), "Carnet", 0L)))
        val avant = saisieInitiale(null).avec(adresse, listOf(LigneSaisie(listOf("", "", "1 rue du Port", "", "", "59000", ""), listOf("home"), texte)))

        assertNull(changements(avant, avant))
        assertEquals(listOf(";;1 rue du Port;Lille;;59000"), textes(avant, avant.changer(adresse, 0) { it.avec(3, "Lille") }))
        assertEquals(1, sansRepetition(adresse, champ.valeurs + ValeurFfi(";;1 rue du Port;;;59000;", listOf("home"), "Carnet", 0L)).size)
        assertEquals(2, sansRepetition(adresse, champ.valeurs + ValeurFfi(";;1 rue du Port;;;59000;", listOf("work"), "Carnet", 0L)).size)
    }

    @Test
    fun `une adresse se lit sans ses echappements`() {
        assertEquals("1 rue du Port, bâtiment B, Lille", partiesLisibles(adresse, ";;1 rue du Port\\, bâtiment B;Lille;;;"))
    }

    // [utest->req~adresse-sans-repetition~1]
    @Test
    fun `une commune connue de la seule repetition survit a la correction de la rue`() {
        val origine = ";;1 rue du Port;;;59000;;1 r. Port 59000 Lille"
        val lue = fr.lemesre.omnicontacts.synchro.Adresses.aModifier(origine)
        val avant = saisieInitiale(null).avec(adresse, listOf(LigneSaisie(lue, emptyList(), origine)))

        assertEquals(listOf(";;2 rue du Port;;;59000;;1 r. Port 59000 Lille"), textes(avant, avant.changer(adresse, 0) { it.avec(2, "2 rue du Port") }))
        assertEquals(listOf(";;1 rue du Port;Lille;;59000"), textes(avant, avant.changer(adresse, 0) { it.avec(3, "Lille") }))
    }
}
