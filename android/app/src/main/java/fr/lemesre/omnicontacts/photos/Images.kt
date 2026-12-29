// Image choisie, prise ou reçue : copiée dans un dossier de travail, cadrée en
// carré, puis réduite à la taille d'une photo de contact.
// [impl->req~photo-manuelle~2]
// [impl->req~photo-poussee-redimensionnee~1]
package fr.lemesre.omnicontacts.photos

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.graphics.createBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Carré retenu dans une image : son centre, en parts de la largeur et de la
 * hauteur, et son agrandissement ; à 1, il prend tout le petit côté.
 */
data class Cadrage(val x: Float = 0.5f, val y: Float = 0.5f, val zoom: Float = 1f) {
    /** Côté du carré, en points de l'image. */
    fun cote(largeur: Int, hauteur: Int): Float = minOf(largeur, hauteur) / zoom

    /**
     * Cadrage après un geste : déplacement en parts du cadre, et facteur
     * d'agrandissement. Le carré ne sort jamais de l'image.
     */
    fun deplace(dx: Float, dy: Float, facteur: Float, largeur: Int, hauteur: Int): Cadrage {
        val agrandi = (zoom * facteur).coerceIn(1f, ZOOM_MAX)
        val cote = minOf(largeur, hauteur) / agrandi
        val (demiX, demiY) = cote / 2 / largeur to cote / 2 / hauteur
        return Cadrage(
            (x - dx * cote / largeur).coerceIn(demiX, maxOf(demiX, 1 - demiX)),
            (y - dy * cote / hauteur).coerceIn(demiY, maxOf(demiY, 1 - demiY)),
            agrandi,
        )
    }

    /** Coin supérieur gauche et côté du carré, en points entiers de l'image. */
    fun carre(largeur: Int, hauteur: Int): Triple<Int, Int, Int> {
        val cote = cote(largeur, hauteur).toInt().coerceIn(1, minOf(largeur, hauteur))
        return Triple(
            (x * largeur - cote / 2f).toInt().coerceIn(0, largeur - cote),
            (y * hauteur - cote / 2f).toInt().coerceIn(0, hauteur - cote),
            cote,
        )
    }

    private companion object {
        const val ZOOM_MAX = 6f
    }
}

/** Côté minimal voulu pour l'image à cadrer, et points qu'elle ne dépasse jamais. */
private const val COTE_CADRAGE = 1600
private const val POINTS_MAX = 12_000_000L

/** Réduction d'une image dont on veut [cote] points de côté : une capture très longue y perd en finesse plutôt que d'épuiser la mémoire. */
fun echantillon(largeur: Int, hauteur: Int, cote: Int = COTE_CADRAGE): Int {
    var facteur = reduction(largeur, hauteur, cote)
    while ((largeur / facteur).toLong() * (hauteur / facteur) > POINTS_MAX) facteur *= 2
    return facteur
}

object Images {
    /** Côté d'une photo de contact : au-delà, ni Android ni les carnets ne la montrent mieux. */
    const val COTE = 512

    private const val QUALITE = 88
    private const val DOSSIER = "photos"

    /** Taille au-delà de laquelle une image reçue est refusée, en octets. */
    private const val TAILLE_MAX = 60L * 1024 * 1024

    private fun dossier(contexte: Context) = File(contexte.cacheDir, DOSSIER).apply { mkdirs() }

    /** Fichier de travail, encore vide. */
    fun nouveau(contexte: Context): File = File(dossier(contexte), UUID.randomUUID().toString() + ".jpg")

    /** Adresse où l'appareil photo écrit ce fichier. */
    fun adresse(contexte: Context, fichier: File): Uri =
        FileProvider.getUriForFile(contexte, contexte.packageName + ".partage", fichier)

    /** Image partagée par une autre application ; null si l'intention n'en porte pas. */
    fun recue(intention: Intent): Uri? =
        if (intention.action != Intent.ACTION_SEND || intention.type?.startsWith("image/") != true) {
            null
        } else {
            IntentCompat.getParcelableExtra(intention, Intent.EXTRA_STREAM, Uri::class.java)
        }

    /**
     * Copie une image dans le dossier de travail : le droit de la lire peut
     * cesser avec l'écran qui l'a reçue. Seul un contenu qu'une autre
     * application prête est lu, jamais un fichier de celle-ci. À appeler hors
     * du fil de l'interface.
     */
    fun copier(contexte: Context, adresse: Uri): File? {
        val permise = adresse.scheme == "content" && adresse.host?.startsWith(contexte.packageName) != true
        if (!permise) return null
        val fichier = nouveau(contexte)
        val copiee = try {
            contexte.contentResolver.openInputStream(adresse)?.use { source ->
                fichier.outputStream().use { cible ->
                    val tampon = ByteArray(64 * 1024)
                    var total = 0L
                    while (total <= TAILLE_MAX) {
                        val lus = source.read(tampon)
                        if (lus < 0) break
                        cible.write(tampon, 0, lus)
                        total += lus
                    }
                    total in 1..TAILLE_MAX
                }
            } ?: false
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (!copiee) fichier.delete()
        return fichier.takeIf { copiee }
    }

    /** Image d'un fichier, redressée selon son orientation ; null si elle est illisible. Hors du fil de l'interface. */
    fun lire(fichier: File): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(fichier)) { decodeur, infos, _ ->
            decodeur.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decodeur.setTargetSampleSize(echantillon(infos.size.width, infos.size.height))
        }
    } catch (_: IOException) {
        null
    }

    /** Photo de contact : le carré cadré, réduit, en JPEG sur fond blanc, sans les métadonnées de l'original. */
    fun cadrer(image: Bitmap, cadrage: Cadrage): ByteArray {
        val (gauche, haut, cote) = cadrage.carre(image.width, image.height)
        val arrivee = minOf(cote, COTE)
        val photo = createBitmap(arrivee, arrivee)
        val toile = Canvas(photo)
        toile.drawColor(android.graphics.Color.WHITE)
        toile.drawBitmap(
            image,
            Rect(gauche, haut, gauche + cote, haut + cote),
            Rect(0, 0, arrivee, arrivee),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        return ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, QUALITE, it) }.toByteArray()
    }

    /** Efface les images de travail de plus de [age] millisecondes : un cadrage abandonné n'en laisse pas. */
    fun purger(contexte: Context, age: Long) {
        val limite = System.currentTimeMillis() - age
        dossier(contexte).listFiles().orEmpty().filter { it.lastModified() <= limite }.forEach { it.delete() }
    }
}
