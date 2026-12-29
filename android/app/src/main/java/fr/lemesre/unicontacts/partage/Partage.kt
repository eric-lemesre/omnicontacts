// Partage d'un contact : fichier vCard, ou texte lisible. L'application
// destinataire se choisit dans la feuille de partage d'Android ; rien ne part
// sans ce choix.
// [impl->req~partage-d-un-contact~1]
package fr.lemesre.unicontacts.partage

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import fr.lemesre.unicontacts.canaux.Numeros
import fr.lemesre.unicontacts.coeur.ChampFfi
import fr.lemesre.unicontacts.coeur.FicheFfi
import fr.lemesre.unicontacts.ui.nomDuType
import fr.lemesre.unicontacts.ui.partiesLisibles
import java.io.File
import java.util.UUID

object Partage {
    private const val DOSSIER = "partage"
    private val CHAMPS = listOf(
        ChampFfi.ORGANISATION, ChampFfi.FONCTION, ChampFfi.TELEPHONE, ChampFfi.EMAIL, ChampFfi.ADRESSE, ChampFfi.URL,
    )

    /** Coordonnées d'une fiche en texte, une par ligne ; ni note, ni groupes, ni relations. */
    fun texte(fiche: FicheFfi, numero: (String) -> String = Numeros::lisible): String {
        val lignes = CHAMPS.flatMap { champ ->
            fiche.champs.filter { it.champ == champ }.flatMap { it.valeurs }.map { valeur ->
                val texte = if (champ == ChampFfi.TELEPHONE) numero(valeur.texte) else partiesLisibles(champ, valeur.texte)
                nomDuType(champ, valeur.types)?.takeIf { it != "Autre" }?.let { "$it : $texte" } ?: texte
            }
        }
        return (listOf(fiche.nom) + lignes).joinToString("\n")
    }

    /** Nom de fichier tiré du nom de la fiche, sans caractère gênant pour un système de fichiers. */
    fun nomFichier(nom: String): String =
        nom.map { if (it.isLetterOrDigit() || it in " -_") it else ' ' }.joinToString("").trim().take(60).trim().ifEmpty { "contact" } + ".vcf"

    /** Écrit la carte à partager ; celle du partage précédent disparaît. À appeler hors du fil de l'interface. */
    fun ecrire(contexte: Context, nom: String, carte: String): File {
        purger(contexte)
        // Un dossier par partage : deux homonymes n'ont pas la même adresse, et le droit de lire l'un ne vaut pas pour l'autre.
        val dossier = File(File(contexte.cacheDir, DOSSIER), UUID.randomUUID().toString())
        dossier.mkdirs()
        return File(dossier, nomFichier(nom)).apply { writeText(carte) }
    }

    /** Efface les cartes partagées, sauf celles qui ont moins de [age] millisecondes. */
    fun purger(contexte: Context, age: Long = 0) {
        val limite = System.currentTimeMillis() - age
        File(contexte.cacheDir, DOSSIER).listFiles().orEmpty().filter { it.lastModified() <= limite }.forEach { it.deleteRecursively() }
    }

    fun partagerCarte(contexte: Context, fichier: File) {
        val adresse = FileProvider.getUriForFile(contexte, contexte.packageName + ".partage", fichier)
        val envoi = Intent(Intent.ACTION_SEND).setType("text/x-vcard").putExtra(Intent.EXTRA_STREAM, adresse)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Porte le droit de lecture jusqu'à l'application choisie.
        envoi.clipData = ClipData.newRawUri(fichier.name, adresse)
        contexte.startActivity(Intent.createChooser(envoi, null))
    }

    fun partagerTexte(contexte: Context, texte: String) {
        contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texte), null))
    }
}
