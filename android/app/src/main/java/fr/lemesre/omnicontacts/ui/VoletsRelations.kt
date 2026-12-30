// Relations d'une fiche, par catégorie : dépliées, repliées ou masquées au
// choix. Sans Android : éprouvé sur la JVM.
// [impl->req~relations-de-la-fiche-au-choix~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi

/** État d'une catégorie de relations à l'ouverture d'une fiche. */
enum class Volet(val nom: String) { DEPLIE("Dépliées"), REPLIE("Repliées"), MASQUE("Masquées") }

/** Volet de chaque catégorie, tel qu'enregistré ; ce qui manque ou n'est pas connu est déplié. */
fun lireVolets(texte: String?): Map<CategorieFfi, Volet> {
    val ecrits = texte.orEmpty().split(',').associate { it.substringBefore(':') to it.substringAfter(':', "") }
    return CategorieFfi.entries.associateWith { categorie -> Volet.entries.firstOrNull { it.name == ecrits[categorie.name] } ?: Volet.DEPLIE }
}

fun ecrireVolets(volets: Map<CategorieFfi, Volet>): String = volets.entries.joinToString(",") { (categorie, volet) -> "${categorie.name}:${volet.name}" }

/** Relations d'une catégorie, celles qui ont une fiche d'abord. */
data class RelationsRangees(val categorie: CategorieFfi, val relations: List<Any>, val volet: Volet)

/** Relations de la fiche par catégorie, dans l'ordre des catégories ; celles qui n'ont rien manquent. */
fun ranger(fiche: FicheFfi, volets: Map<CategorieFfi, Volet>): List<RelationsRangees> = CategorieFfi.entries.mapNotNull { categorie ->
    val siennes = fiche.relations.filter { it.categorie == categorie } + fiche.relationsSansFiche.filter { it.categorie == categorie }
    RelationsRangees(categorie, siennes, volets[categorie] ?: Volet.DEPLIE).takeIf { siennes.isNotEmpty() }
}
