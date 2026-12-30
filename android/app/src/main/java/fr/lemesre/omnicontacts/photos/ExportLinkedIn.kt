// Relations que LinkedIn remet à l'utilisateur dans un fichier : leur nom et
// l'adresse de leur profil. Rien n'est demandé à LinkedIn par l'application.
// [impl->req~relations-de-linkedin~1]
package fr.lemesre.omnicontacts.photos

import fr.lemesre.omnicontacts.canaux.Plateformes
import fr.lemesre.omnicontacts.coeur.PersonneFfi
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.zip.ZipInputStream

/** Taille admise, décompressée : trente mille relations y tiennent dix fois. */
const val EXPORT_LINKEDIN_MAX = 20 * 1024 * 1024

/** Texte du fichier des relations, reçu tel quel ou dans son archive ZIP ; null s'il n'y est pas. */
fun relationsDuFichier(octets: ByteArray): String? {
    if (octets.size < 2 || octets[0] != 'P'.code.toByte() || octets[1] != 'K'.code.toByte()) return octets.toString(Charsets.UTF_8)
    return try {
        ZipInputStream(ByteArrayInputStream(octets)).use { archive ->
            generateSequence { archive.nextEntry }.firstOrNull { it.name.substringAfterLast('/').equals("Connections.csv", ignoreCase = true) }
                ?.let { archive.readNBytes(EXPORT_LINKEDIN_MAX).toString(Charsets.UTF_8) }
        }
    } catch (_: IOException) {
        null
    }
}

/** Lignes d'un texte CSV, guillemets compris. */
fun lignesCsv(texte: String): List<List<String>> {
    val lignes = mutableListOf<List<String>>()
    var ligne = mutableListOf<String>()
    val valeur = StringBuilder()
    var cite = false
    var i = 0
    while (i < texte.length) {
        val c = texte[i]
        when {
            cite && c == '"' && texte.getOrNull(i + 1) == '"' -> {
                valeur.append('"')
                i++
            }
            c == '"' -> cite = !cite
            !cite && c == ',' -> {
                ligne += valeur.toString()
                valeur.clear()
            }
            !cite && c == '\n' -> {
                lignes += ligne + valeur.toString()
                ligne = mutableListOf()
                valeur.clear()
            }
            c != '\r' || cite -> valeur.append(c)
        }
        i++
    }
    if (valeur.isNotEmpty() || ligne.isNotEmpty()) lignes += ligne + valeur.toString()
    return lignes
}

/**
 * Relations du fichier : le compte en identifiant, le prénom et le nom. Le
 * profil se reconnaît à son adresse ; le nom est dans les deux premières
 * colonnes, sauf si l'en-tête en désigne d'autres. Ce qui précède est ignoré.
 */
fun relationsLinkedIn(texte: String): List<PersonneFfi> {
    val linkedin = checkNotNull(Plateformes.de("LinkedIn"))
    val lignes = lignesCsv(texte.removePrefix("\uFEFF"))
    val entete = lignes.firstOrNull { ligne -> ligne.any { it.trim().equals("First Name", ignoreCase = true) } }.orEmpty().map { it.trim().lowercase() }
    val prenom = entete.indexOf("first name").coerceAtLeast(0)
    val nom = entete.indexOf("last name").let { if (it < 0) 1 else it }
    return lignes.mapNotNull { ligne ->
        val compte = Plateformes.parmi(linkedin, ligne.filter { "linkedin.com/" in it }) ?: return@mapNotNull null
        val entier = listOfNotNull(ligne.getOrNull(prenom), ligne.getOrNull(nom)).joinToString(" ") { it.trim() }.trim()
        if (entier.isEmpty() || "linkedin.com/" in entier) null else PersonneFfi(compte, entier)
    }.distinctBy { it.id }
}
