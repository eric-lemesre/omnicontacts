// Échéance et texte des rappels, éprouvés sur la JVM.
// [utest->req~rappels-d-anniversaire~2]
package fr.lemesre.omnicontacts.rappels

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.PorteeRappelsFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.ui.PersonneRappelee
import fr.lemesre.omnicontacts.ui.Voir
import fr.lemesre.omnicontacts.ui.aMarquer
import fr.lemesre.omnicontacts.ui.filtrer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RappelsTest {
    private val neuf = LocalTime.of(9, 0)

    private fun le(texte: String) = ZonedDateTime.of(java.time.LocalDateTime.parse(texte), ZoneId.of("Europe/Paris"))

    @Test
    fun `l'echeance passee se reporte au lendemain`() {
        val prochaines = listOf("2026-04-01T08:59", "2026-04-01T09:00").map { Rappels.prochaine(le(it), neuf) }

        assertEquals(listOf(le("2026-04-01T09:00"), le("2026-04-02T09:00")), prochaines)
    }

    @Test
    fun `une heure sautee au passage a l'heure d'ete se reporte apres`() {
        assertEquals(le("2026-03-29T03:30"), Rappels.prochaine(le("2026-03-28T12:00"), LocalTime.of(2, 30)))
    }

    @Test
    fun `le rappel manque telephone eteint se fait encore le jour meme une seule fois`() {
        val (hier, jour) = listOf(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 1))
        val midi = le("2026-04-01T12:00")

        assertEquals(listOf(jour, jour, null), listOf(null, hier, jour).map { Rappels.jourDu(midi, neuf, it) })
        assertEquals(null, Rappels.jourDu(le("2026-04-01T08:00"), neuf, null))
    }

    @Test
    fun `une alarme du soir arrivee apres minuit rappelle encore la veille`() {
        val soir = LocalTime.of(23, 30)
        val hier = LocalDate.of(2026, 3, 31)

        assertEquals(listOf(hier, null), listOf("2026-04-01T00:10", "2026-04-01T04:00").map { Rappels.jourDu(le(it), soir, null) })
        assertEquals(null, Rappels.jourDu(le("2026-04-01T00:10"), soir, hier))
    }

    @Test
    fun `une ligne dit qui quoi quand et l'age`() {
        fun date(code: String, libelle: String, dans: UInt, annees: UInt?) =
            DateAVenirFfi("a", "Alix", DateFfi(code, libelle, "--04-01", null, 4u, 1u), dans, annees, RappelFfi.SUIVRE)

        assertEquals(
            listOf(
                "Alix : anniversaire aujourd'hui, 40 ans",
                "Alix : anniversaire demain",
                "Alix : fête du prénom dans 3 jours",
                "Alix : anniversaire aujourd'hui, 1 an",
            ),
            listOf(
                date("naissance", "Anniversaire", 0u, 40u),
                date("naissance", "Anniversaire", 1u, null),
                date("fete", "Fête du prénom", 3u, 12u),
                date("naissance", "Anniversaire", 0u, 1u),
            ).map { Rappels.ligne(it) },
        )
    }

    @Test
    fun `un rappel en retard parle au jour de sa lecture`() {
        val dates = listOf(0u, 1u, 3u).map {
            DateAVenirFfi("a", "Alix", DateFfi("naissance", "Anniversaire", "--04-01", null, 4u, 1u), it, null, RappelFfi.SUIVRE)
        }

        assertEquals(
            listOf("Alix : anniversaire hier", "Alix : anniversaire aujourd'hui", "Alix : anniversaire dans 2 jours"),
            dates.map { Rappels.ligne(it, retard = 1) },
        )
    }

    @Test
    fun `le reglage se relit et l'illisible reprend l'origine`() {
        val regle = ReglageRappels(
            true, PorteeRappelsFfi.TOUS, false, setOf(CategorieFfi.SANTE), listOf("Travail/Clients, grands", "Club"),
            LocalTime.of(7, 45), 7, chaqueJour = true, toutesDates = true,
        )
        val mauvais = mapOf("rappels.portee" to "AUTRE", "rappels.heure" to "9999", "rappels.avance" to "-3")

        assertEquals(regle, ReglageRappels.depuis(regle.textes()::get))
        assertEquals(ReglageRappels(), ReglageRappels.depuis(mauvais::get))
    }

    // [utest->req~personnes-rappelees-au-choix~1]
    @Test
    fun `les portees des versions anterieures gardent leur sens`() {
        val proches = ReglageRappels.depuis(mapOf("rappels.portee" to "PROCHES_ET_FAVORIS")::get)
        val ajoutes = ReglageRappels.depuis(mapOf("rappels.portee" to "AJOUTES")::get)

        assertEquals(ReglageRappels(), proches)
        assertEquals(ReglageRappels(favoris = false, categories = emptySet()), ajoutes)
    }

    // [utest->req~personnes-rappelees-au-choix~1]
    @Test
    fun `la liste a cocher se filtre et se cherche a chaque lettre`() {
        val personnes = listOf("Zoé Martin" to true, "Alix Durand" to false, "Zacharie Petit" to false)
            .map { (nom, rappelee) -> PersonneRappelee(nom, nom, "", rappelee) }
        fun noms(voir: Voir, recherche: String) = filtrer(personnes, voir, recherche).map { it.nom }

        assertEquals(listOf("Zoé Martin", "Alix Durand", "Zacharie Petit"), noms(Voir.TOUTES, ""))
        assertEquals(listOf("Zoé Martin"), noms(Voir.COCHEES, ""))
        assertEquals(listOf("Zacharie Petit"), noms(Voir.NON_COCHEES, "z"))
        assertEquals(listOf("Zoé Martin"), noms(Voir.TOUTES, "mar zoe"))
    }

    // [utest->req~gateau-des-rappeles~1]
    @Test
    fun `le gateau ne marque ni tout le monde ni personne`() {
        val avecDate = setOf("a", "b", "moi")

        assertEquals(setOf("a"), aMarquer(setOf("a"), avecDate, "moi"))
        assertEquals(emptySet<String>(), aMarquer(setOf("a", "b"), avecDate, "moi"))
        assertEquals(emptySet<String>(), aMarquer(emptySet(), avecDate, "moi"))
    }

    // [utest->req~personnes-rappelees-au-choix~1]
    @Test
    fun `un groupe renomme ou supprime suit dans le reglage`() {
        val regle = ReglageRappels(groupes = listOf("Travail", "Travail/Clients", "Travaux"))

        assertEquals(listOf("Pro", "Pro/Clients", "Travaux"), regle.avecGroupeDeplace("Travail", "Pro").groupes)
        assertEquals(listOf("Travaux"), regle.avecGroupeDeplace("Travail", null).groupes)
    }
}
