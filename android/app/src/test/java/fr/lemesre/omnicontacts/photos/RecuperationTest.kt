// [utest->req~fournisseurs-desactives-par-defaut~1]
// [utest->req~recuperation-a-la-demande~1]
package fr.lemesre.omnicontacts.photos

import fr.lemesre.omnicontacts.coeur.RechercheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class RecuperationTest {
    @Test
    fun `sans service active, aucun n est interroge, meme choisi`() {
        assertEquals(emptySet<String>(), aInterroger(setOf("gravatar", "github"), actifs = servicesActifs(null), echecs = emptyMap()))
    }

    @Test
    fun `un service desactive ou abandonne en route n est plus interroge`() {
        assertEquals(
            setOf("github"),
            aInterroger(setOf("gravatar", "github", "gitlab"), actifs = setOf("github", "gitlab"), echecs = mapOf("gitlab" to Echecs(3, 3, "muet", abandonne = true))),
        )
    }

    @Test
    fun `une trouvaille se relit telle qu enregistree`() {
        val trouvaille = Trouvaille("f1", "p1")

        assertEquals(trouvaille, Trouvaille.lire(trouvaille.texte))
        assertEquals(null, Trouvaille.lire("abime"))
    }

    private fun reponse(echec: String? = null, interroge: Boolean = true, limite: Boolean = false) =
        RechercheFfi(images = emptyList(), interroge = interroge, echec = echec, limite = limite)

    @Test
    fun `des fiches sans profil n effacent pas les echecs de suite`() {
        val fin = listOf(reponse("muet"), reponse(interroge = false), reponse("muet"), reponse(interroge = false), reponse("muet"))
            .fold(Avancement(0, 5)) { etat, reponse -> etat.apres("github", reponse) }

        assertEquals(Echecs(3, 3, "muet", abandonne = true), fin.echecs["github"])
    }

    @Test
    fun `une reponse remet la suite a zero sans taire l echec`() {
        val fin = Avancement(0, 2).apres("github", reponse("muet")).apres("github", reponse())

        assertEquals(Echecs(1, 0, "muet", abandonne = false), fin.echecs["github"])
    }

    @Test
    fun `une limite atteinte abandonne aussitot le service`() {
        assertEquals(true, Avancement(0, 1).apres("github", reponse("limite", limite = true)).echecs["github"]?.abandonne)
    }
}
