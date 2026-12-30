// Tri de la liste sur plusieurs champs : le premier fait les sections, les
// suivants départagent. Sans Android : éprouvé sur la JVM.
// [impl->req~tri-sur-plusieurs-champs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.RepereTriFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import java.text.Collator
import java.util.Locale

/** Champ selon lequel trier. */
enum class ChampTri(val nom: String) {
    PRENOM("Prénom"),
    NOM("Nom"),
    GROUPE("Groupe"),
    RELATION("Relation"),
    SOCIETE("Société"),
}

/** Champs du tri tels qu'on les écrit : « Nom, Prénom ». */
fun ecrireChamps(champs: List<ChampTri>): String = champs.joinToString(", ") { it.nom }

/** Champs lus dans un [texte] à virgules, accents et casse à part, et ce qui n'en est pas un. */
fun lireChamps(texte: String): Pair<List<ChampTri>, List<String>> {
    val morceaux = texte.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val lus = morceaux.map { morceau -> ChampTri.entries.firstOrNull { mots(it.nom) == mots(morceau) } }
    return lus.filterNotNull().distinct() to morceaux.filterIndexed { rang, _ -> lus[rang] == null }
}

/** Contacts d'une section ; [initiale] : son titre est une lettre, que l'index propose. */
data class Section(val titre: String, val fiches: List<ResumeFicheFfi>, val initiale: Boolean)

/** Tri voulu, et ce qu'il faut savoir de chaque fiche ; sans repère, elle se range sous son nom de tri. */
class Tri(private val champs: List<ChampTri> = listOf(ChampTri.PRENOM), reperes: List<RepereTriFfi> = emptyList()) {
    private val reperes = reperes.associateBy { it.ficheId }
    private val alphabet: Collator = Collator.getInstance(Locale.FRENCH)

    /** Vrai si les catégories de lien font les sections : celles de l'accueil les répéteraient. */
    val parRelation: Boolean get() = champs.firstOrNull() == ChampTri.RELATION

    /** Le même tri, où ne comptent que les [groupes] montrés et leurs sous-groupes. */
    fun parmi(groupes: List<String>): Tri = Tri(
        champs,
        reperes.values.map { repere ->
            repere.copy(groupes = repere.groupes.filter { sien -> groupes.any { sien == it || sien.startsWith("$it/") } })
        },
    )

    private fun texte(fiche: ResumeFicheFfi, champ: ChampTri): String {
        val repere = reperes[fiche.id]
        return when (champ) {
            ChampTri.NOM -> repere?.famille ?: fiche.cleTri
            ChampTri.PRENOM -> repere?.prenom ?: fiche.cleTri
            ChampTri.SOCIETE -> repere?.societe.orEmpty()
            ChampTri.GROUPE -> repere?.groupes.orEmpty().minWithOrNull(alphabet).orEmpty()
            ChampTri.RELATION -> repere?.categories.orEmpty().minOrNull()?.ordinal?.toString().orEmpty()
        }
    }

    /** Un champ après l'autre, sans valeur en dernier, puis le nom complet. */
    private fun comparateur(selon: List<ChampTri>): Comparator<ResumeFicheFfi> {
        val parNomComplet = Comparator<ResumeFicheFfi> { a, b -> alphabet.compare(a.cleTri, b.cleTri) }
        return selon.map { champ ->
            compareBy<ResumeFicheFfi> { texte(it, champ).isEmpty() }.thenComparing { a, b -> alphabet.compare(texte(a, champ), texte(b, champ)) }
        }.plus(parNomComplet).reduce { avant, apres -> avant.thenComparing(apres) }
    }

    private fun parInitiale(fiches: List<ResumeFicheFfi>, champ: ChampTri, selon: List<ChampTri>): List<Section> =
        fiches.groupBy { initiale(texte(it, champ)) }.toList()
            .sortedWith(compareBy({ it.first == RUBRIQUE_AUTRES }, { it.first }))
            .map { (lettre, siennes) -> Section(lettre, siennes.sortedWith(comparateur(selon)), initiale = true) }

    /**
     * Contacts en sections. Celui qui a plusieurs groupes ou catégories figure
     * sous chacun ; ceux qui n'en ont pas suivent, par ordre alphabétique :
     * l'index des lettres reste ainsi utile.
     */
    fun ranger(fiches: List<ResumeFicheFfi>): List<Section> {
        val premier = champs.firstOrNull() ?: ChampTri.PRENOM
        if (premier in NOMS) return parInitiale(fiches, premier, champs)
        val suivants = champs.drop(1)
        val (avec, sans) = fiches.partition { titres(it, premier).isNotEmpty() }
        val rangees = avec.flatMap { fiche -> titres(fiche, premier).map { it to fiche } }.groupBy({ it.first }, { it.second })
        val ordre = if (premier == ChampTri.RELATION) CategorieFfi.entries.map(::libelle).filter { it in rangees } else rangees.keys.sortedWith(alphabet)
        val lettre = suivants.firstOrNull { it in NOMS } ?: ChampTri.PRENOM
        return ordre.map { titre -> Section(titre, rangees.getValue(titre).sortedWith(comparateur(suivants)), initiale = false) } +
            parInitiale(sans, lettre, listOf(lettre) + suivants)
    }

    private fun titres(fiche: ResumeFicheFfi, champ: ChampTri): List<String> {
        val repere = reperes[fiche.id] ?: return emptyList()
        return when (champ) {
            ChampTri.GROUPE -> repere.groupes.map { it.replace("/", " › ") }
            ChampTri.RELATION -> repere.categories.map(::libelle)
            else -> listOf(repere.societe).filter { it.isNotEmpty() }
        }.distinct()
    }

    private companion object {
        val NOMS = setOf(ChampTri.NOM, ChampTri.PRENOM)
    }
}
