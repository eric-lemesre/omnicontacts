// Actions et détection des canaux, éprouvées sur la JVM.
// [impl->req~actions-triees-par-preference~2]
// [impl->req~detection-assistee-canaux~2]
// [utest->req~numeros-lisibles~1]
package fr.lemesre.omnicontacts.canaux

import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampValeursFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class CanauxTest {
    private fun fiche(numeros: List<String>, canaux: List<CanalFfi> = emptyList()) = FicheFfi(
        id = "f1",
        nom = "Camille",
        champs = listOf(ChampValeursFfi(ChampFfi.TELEPHONE, numeros.map { ValeurFfi(it, emptyList(), "Nextcloud", 0L) })),
        sources = emptyList(),
        relations = emptyList(),
        relationsSansFiche = emptyList(),
        estMoi = false,
        favori = false,
        archivee = false,
        decedee = false,
        rappel = RappelFfi.SUIVRE,
        groupes = emptyList(),
        dates = emptyList(),
        canaux = canaux,
        classementPro = emptyList(),
        classementPerso = emptyList(),
    )

    @Test
    fun chaqueCanalOuvreSonApplication() {
        val uris = listOf(
            "appel" to "06 39 98 00 00",
            "sms" to "+33639980000",
            "email" to "camille@example.org",
            "whatsapp" to "06 39 98 00 00",
            "signal" to "06 39 98 00 00",
            "telegram" to "@camille",
            "matrix" to "@camille:example.org",
        ).map { (code, identifiant) -> ActionsCanaux.uri(code, identifiant) }

        assertEquals(
            listOf(
                "tel:+33639980000",
                "smsto:+33639980000",
                "mailto:camille@example.org",
                "https://wa.me/33639980000",
                "https://signal.me/#p/+33639980000",
                "https://t.me/camille",
                "https://matrix.to/#/@camille:example.org",
            ),
            uris,
        )
    }

    @Test
    fun unIdentifiantNeGlisseNiParametreNiFragmentDansLAdresse() {
        val uris = listOf(
            ActionsCanaux.uri("email", "camille@example.org?bcc=espion@example.org&body=x"),
            ActionsCanaux.uri("matrix", "@camille:example.org#/!salle"),
            ActionsCanaux.uri("telegram", "@camille/../?start=x"),
        )

        assertEquals(
            listOf(
                "mailto:camille@example.org%3Fbcc%3Despion@example.org%26body%3Dx",
                "https://matrix.to/#/@camille:example.org%23%2F%21salle",
                null,
            ),
            uris,
        )
    }

    @Test
    fun uneMessagerieQuiADeclareUnNumeroDeLaFicheEstDetecteeSansEtreEnregistree() {
        val detectes = DetectionCanaux.detectes(
            fiche(listOf("06 39 98 00 00")),
            listOf(Declaration("signal", listOf("+33 6 39 98 00 00")), Declaration("whatsapp", listOf("+33611111111"))),
        )

        assertEquals(
            listOf(CanalFfi("signal:+33639980000", "signal", "Signal", "06 39 98 00 00", null, false, false, false)),
            detectes,
        )
        assertEquals(listOf(true), detectes.map { DetectionCanaux.estDetecte(it) })
    }

    @Test
    fun unCanalDejaEnregistreNEstPlusDetecte() {
        val signal = CanalFfi("signal:+33639980000", "signal", "Signal", "+33639980000", null, true, false, false)

        val detectes = DetectionCanaux.detectes(
            fiche(listOf("06 39 98 00 00"), listOf(signal)),
            listOf(Declaration("signal", listOf("+33639980000"))),
        )

        assertEquals(emptyList<CanalFfi>(), detectes)
    }

    @Test
    fun unNumeroNAQuUneLigneQuelleQueSoitSonEcriture() {
        fun canal(code: String, identifiant: String) = CanalFfi("$code:$identifiant", code, code, identifiant, null, false, false, false)

        val lignes = DetectionCanaux.parCoordonnee(
            listOf(
                canal("appel", "06 39 98 00 00"),
                canal("email", "camille0639980000@example.org"),
                canal("telegram", "@camille"),
                canal("whatsapp", "+33639980000"),
            ),
        )

        assertEquals(listOf(listOf("appel", "whatsapp"), listOf("email"), listOf("telegram")), lignes.map { l -> l.map { it.code } })
    }

    @Test
    fun seulUnNumeroSeRegroupePourLAffichage() {
        val textes = listOf("+33639980000", "06.39.98.00.00", "3639", "camille0639980000@example.org", "@camille2", "+")

        assertEquals(listOf(true, true, true, false, false, false), textes.map { Numeros.estNumero(it) })
    }

    @Test
    fun leNumeroDUnIdentifiantWhatsAppSeRetrouve() {
        assertEquals("+33639980000", DetectionCanaux.numeroWhatsApp("33639980000@s.whatsapp.net"))
    }

    // [utest->req~numero-compose~1]
    @Test
    fun `un numero court se compose tel quel et un poste ne s y colle pas`() {
        val lus = listOf("15", "112", "3949", "+33143000000;ext=12", "06 39 98 00 00", "0041791234567").map { ActionsCanaux.uri("appel", it) }

        assertEquals(listOf("tel:15", "tel:112", "tel:3949", "tel:+33143000000", "tel:+33639980000", "tel:+41791234567"), lus)
    }
}
