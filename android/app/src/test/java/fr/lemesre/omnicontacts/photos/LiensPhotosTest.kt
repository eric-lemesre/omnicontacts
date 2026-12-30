// [utest->req~liens-vers-les-services-de-photos~2]
package fr.lemesre.omnicontacts.photos

import org.junit.Assert.assertEquals
import org.junit.Test

class LiensPhotosTest {
    @Test
    fun `le profil de la fiche passe avant la recherche du nom`() {
        val liens = liensPhotos("Zoé & Cie", listOf("http://fr.linkedin.com/in/zoe"), setOf("app.alextran.immich"))

        assertEquals(
            listOf("https://fr.linkedin.com/in/zoe", "https://www.facebook.com/search/people/?q=Zo%C3%A9%20%26%20Cie", "https://photos.google.com/search/Zo%C3%A9%20%26%20Cie", null),
            liens.map { it.adresse },
        )
        assertEquals("app.alextran.immich", liens.last().paquet)
    }

    @Test
    fun `le navigateur n est propose que si une application prendrait le lien`() {
        val liens = liensPhotos("Zoé", emptyList(), setOf("com.linkedin.android")).filter { it.navigateur }

        assertEquals(listOf("LinkedIn, dans le navigateur" to "https://www.linkedin.com/search/results/people/?keywords=Zo%C3%A9"), liens.map { it.service to it.adresse })
    }

    @Test
    fun `une adresse trompeuse ne passe pas pour un profil et un contact sans nom ne se cherche pas`() {
        val sites = listOf("https://linkedin.com.exemple.fr/in/a", "https://linkedin.com@exemple.fr/", "javascript://facebook.com/x", "facebook")

        assertEquals(emptyList<LienPhotos>(), liensPhotos(null, sites, emptySet()))
    }
}
