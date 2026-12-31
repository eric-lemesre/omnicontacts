// Raccourci d'un contact sur l'écran d'accueil : ouvrir sa fiche, l'appeler ou
// lui écrire. L'appel passe par le composeur : il ne part jamais d'un seul geste.
// [impl->req~raccourci-d-accueil~1]
package fr.lemesre.omnicontacts.partage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.ActionsCanaux
import fr.lemesre.omnicontacts.canaux.Numeros
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.ui.ActivitePrincipale
import fr.lemesre.omnicontacts.ui.initiale
import fr.lemesre.omnicontacts.ui.teinte

object Raccourci {
    /** Identifiant de la fiche qu'ouvre un raccourci. */
    const val FICHE = "fr.lemesre.omnicontacts.FICHE"

    /** Côté d'une icône adaptative, et de sa partie toujours visible, en points d'image. */
    private const val COTE = 324
    private const val VISIBLE = 216

    private val IDENTIFIANT = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")

    /** Canaux qui ont un raccourci : l'appel et le SMS. */
    fun canaux(fiche: FicheFfi): List<CanalFfi> = fiche.canaux.filter { it.code == "appel" || it.code == "sms" }

    /** Clé stable d'un raccourci : le demander deux fois ne crée pas deux raccourcis distincts pour Android. */
    fun cle(fiche: String, canal: CanalFfi?): String = if (canal == null) "fiche-$fiche" else "${canal.code}-$fiche-${canal.identifiant}"

    /** Fiche que désigne la clé d'un raccourci. */
    fun ficheDe(cle: String): String? = IDENTIFIANT.find(cle)?.value

    /** Nom du raccourci : ceux d'une même personne se distinguent par leur action. */
    fun libelle(nom: String, canal: CanalFfi?): String = nom.ifBlank { "Contact" }.let {
        when (canal?.code) {
            "appel" -> "Appeler $it"
            "sms" -> "Écrire à $it"
            else -> it
        }
    }

    /**
     * Désactive les raccourcis dont la fiche n'existe plus, supprimée ou
     * réunie à une autre : ils appelleraient encore son numéro. À appeler
     * hors du fil de l'interface.
     */
    fun nettoyer(app: OmniContactsApp) {
        val epingles = ShortcutManagerCompat.getShortcuts(app, ShortcutManagerCompat.FLAG_MATCH_PINNED).filter { it.isEnabled }
        if (epingles.isEmpty()) return
        val fiches = app.coeur.fiches().map { it.id }.toSet()
        val perimes = epingles.map { it.id }.filter { cle -> ficheDe(cle)?.let { it !in fiches } == true }
        if (perimes.isNotEmpty()) ShortcutManagerCompat.disableShortcuts(app, perimes, "Cette fiche n'existe plus")
    }

    /**
     * Demande au lanceur d'ajouter le raccourci, ce qu'il fait confirmer ;
     * faux s'il ne sait pas le faire. À appeler hors du fil de l'interface :
     * la photo se lit.
     */
    fun demander(app: OmniContactsApp, fiche: FicheFfi, canal: CanalFfi?): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(app)) return false
        val raccourci = ShortcutInfoCompat.Builder(app, cle(fiche.id, canal))
            .setShortLabel(libelle(fiche.nom, canal))
            .setLongLabel(listOfNotNull(libelle(fiche.nom, canal), canal?.let { Numeros.lisible(it.identifiant) }).joinToString(" · "))
            .setIcon(IconCompat.createWithAdaptiveBitmap(portrait(app, fiche.id, fiche.nom, COTE, VISIBLE)))
            .setIntent(intention(app, fiche.id, canal) ?: return false)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(app, raccourci, null)
    }

    /**
     * Android compare deux intentions sans regarder leurs extras : la fiche figure aussi dans l'adresse, sans quoi
     * le raccourci d'une personne ramènerait la fiche d'une autre. Les drapeaux rendent la demande à l'activité
     * déjà ouverte au lieu d'en empiler une seconde.
     */
    fun ouvrirFiche(contexte: Context, fiche: String): Intent = ouvrir(contexte).setData(adresse(fiche)).putExtra(FICHE, fiche)

    /** Ce qui, d'une fiche, complète [ouvrir] : une ligne de widget ne porte que cela. */
    fun complement(fiche: String): Intent = Intent().setData(adresse(fiche)).putExtra(FICHE, fiche)

    private fun adresse(fiche: String) = "omnicontacts:fiche/$fiche".toUri()

    /** Ouverture de l'application, sans la fiche. */
    fun ouvrir(contexte: Context): Intent = Intent(contexte, ActivitePrincipale::class.java)
        .setAction(Intent.ACTION_VIEW)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    private fun intention(contexte: Context, fiche: String, canal: CanalFfi?): Intent? = when (canal) {
        null -> ouvrirFiche(contexte, fiche)
        else -> ActionsCanaux.uri(canal.code, canal.identifiant)?.let { Relais.vers(contexte, fiche, it) }
    }

    /**
     * Photo de la fiche, à défaut son initiale, sur sa teinte ; [visible] : côté
     * de la partie centrale, en points d'image. À appeler hors du fil de l'interface.
     */
    fun portrait(app: OmniContactsApp, id: String, nom: String, cote: Int, visible: Int): Bitmap {
        val image = createBitmap(cote, cote)
        val toile = Canvas(image)
        toile.drawColor(teinte(id).toArgb())
        val photo = app.photos.lire(id, visible, app.synchronisations)
        if (photo != null) {
            val carre = minOf(photo.width, photo.height)
            val (x, y) = (photo.width - carre) / 2 to (photo.height - carre) / 2
            val marge = (cote - visible) / 2
            val lisse = Paint(Paint.FILTER_BITMAP_FLAG)
            toile.drawBitmap(photo, Rect(x, y, x + carre, y + carre), Rect(marge, marge, cote - marge, cote - marge), lisse)
        } else {
            val encre = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = visible * 0.55f
                textAlign = Paint.Align.CENTER
            }
            toile.drawText(initiale(nom), cote / 2f, cote / 2f - (encre.ascent() + encre.descent()) / 2, encre)
        }
        return image
    }
}
