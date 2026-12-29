// Raccourci d'un contact sur l'écran d'accueil : ouvrir sa fiche, l'appeler ou
// lui écrire. L'appel passe par le composeur : il ne part jamais d'un seul geste.
// [impl->req~raccourci-d-accueil~1]
package fr.lemesre.unicontacts.partage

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
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.canaux.ActionsCanaux
import fr.lemesre.unicontacts.canaux.Numeros
import fr.lemesre.unicontacts.coeur.CanalFfi
import fr.lemesre.unicontacts.coeur.FicheFfi
import fr.lemesre.unicontacts.ui.ActivitePrincipale
import fr.lemesre.unicontacts.ui.initiale
import fr.lemesre.unicontacts.ui.teinte

object Raccourci {
    /** Identifiant de la fiche qu'ouvre un raccourci. */
    const val FICHE = "fr.lemesre.unicontacts.FICHE"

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
    fun nettoyer(app: UnicontactsApp) {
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
    fun demander(app: UnicontactsApp, fiche: FicheFfi, canal: CanalFfi?): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(app)) return false
        val raccourci = ShortcutInfoCompat.Builder(app, cle(fiche.id, canal))
            .setShortLabel(libelle(fiche.nom, canal))
            .setLongLabel(listOfNotNull(libelle(fiche.nom, canal), canal?.let { Numeros.lisible(it.identifiant) }).joinToString(" · "))
            .setIcon(IconCompat.createWithAdaptiveBitmap(icone(app, fiche)))
            .setIntent(intention(app, fiche.id, canal) ?: return false)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(app, raccourci, null)
    }

    /**
     * Android compare deux intentions sans regarder leurs extras : la fiche figure aussi dans l'adresse, sans quoi
     * le raccourci d'une personne ramènerait la fiche d'une autre. Les drapeaux rendent la demande à l'activité
     * déjà ouverte au lieu d'en empiler une seconde.
     */
    fun ouvrirFiche(contexte: Context, fiche: String): Intent = Intent(contexte, ActivitePrincipale::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setData("unicontacts:fiche/$fiche".toUri())
        .putExtra(FICHE, fiche)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    private fun intention(contexte: Context, fiche: String, canal: CanalFfi?): Intent? = when (canal) {
        null -> ouvrirFiche(contexte, fiche)
        else -> ActionsCanaux.uri(canal.code, canal.identifiant)?.let {
            Intent(if (canal.code == "appel") Intent.ACTION_DIAL else Intent.ACTION_SENDTO, it.toUri())
        }
    }

    /** Photo de la fiche, à défaut son initiale, sur sa teinte. */
    private fun icone(app: UnicontactsApp, fiche: FicheFfi): Bitmap {
        val image = createBitmap(COTE, COTE)
        val toile = Canvas(image)
        toile.drawColor(teinte(fiche.id).toArgb())
        val photo = app.photos.lire(fiche.id, VISIBLE, app.synchronisations)
        if (photo != null) {
            val cote = minOf(photo.width, photo.height)
            val (x, y) = (photo.width - cote) / 2 to (photo.height - cote) / 2
            val marge = (COTE - VISIBLE) / 2
            val lisse = Paint(Paint.FILTER_BITMAP_FLAG)
            toile.drawBitmap(photo, Rect(x, y, x + cote, y + cote), Rect(marge, marge, COTE - marge, COTE - marge), lisse)
        } else {
            val encre = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = VISIBLE * 0.55f
                textAlign = Paint.Align.CENTER
            }
            toile.drawText(initiale(fiche.nom), COTE / 2f, COTE / 2f - (encre.ascent() + encre.descent()) / 2, encre)
        }
        return image
    }
}
