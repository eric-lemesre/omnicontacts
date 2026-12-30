// Tri de la liste sur plusieurs champs : le premier fait les sections, les
// suivants départagent. Sans Android : éprouvé sur la JVM.
// [impl->req~tri-sur-plusieurs-champs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.RepereTriFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import java.text.Collator
import java.util.Locale

/** Champ selon lequel trier ; [sans] : section des contacts qui ne l'ont pas. */
enum class ChampTri(val nom: String, val sans: String = "") {
    PRENOM("Prénom"),
    NOM("Nom"),
    GROUPE("Groupe", "Sans groupe"),
    RELATION("Relation", "Sans relation"),
    SOCIETE("Société", "Sans société"),
}

/** Nombre de champs que l'on peut enchaîner. */
const val CHAMPS_TRI = 3

/** [champs] choisis, une fois [champ] mis au [rang] voulu ; null y met fin au tri. Un champ ne sert qu'une fois. */
fun avecChamp(champs: List<ChampTri>, rang: Int, champ: ChampTri?): List<ChampTri> =
    if (champ == null) champs.take(rang) else (champs.take(rang) + champ + champs.drop(rang + 1)).distinct()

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

    /** Contacts en sections. Celui qui a plusieurs groupes ou catégories figure sous chacun. */
    fun ranger(fiches: List<ResumeFicheFfi>): List<Section> {
        val premier = champs.firstOrNull() ?: ChampTri.PRENOM
        if (premier == ChampTri.NOM || premier == ChampTri.PRENOM) {
            return fiches.groupBy { initiale(texte(it, premier)) }.toList()
                .sortedWith(compareBy({ it.first == RUBRIQUE_AUTRES }, { it.first }))
                .map { (lettre, siennes) -> Section(lettre, siennes.sortedWith(comparateur(champs)), initiale = true) }
        }
        val rangees = fiches.flatMap { fiche -> titres(fiche, premier).ifEmpty { listOf("") }.map { it to fiche } }
            .groupBy({ it.first }, { it.second })
        val ordre = if (premier == ChampTri.RELATION) {
            CategorieFfi.entries.map(::libelle).filter { it in rangees }
        } else {
            rangees.keys.filter { it.isNotEmpty() }.sortedWith(alphabet)
        }
        return (ordre + listOf("").filter { it in rangees }).map { titre ->
            Section(titre.ifEmpty { premier.sans }, rangees.getValue(titre).sortedWith(comparateur(champs.drop(1))), initiale = false)
        }
    }

    private fun titres(fiche: ResumeFicheFfi, champ: ChampTri): List<String> {
        val repere = reperes[fiche.id] ?: return emptyList()
        return when (champ) {
            ChampTri.GROUPE -> repere.groupes.map { it.replace("/", " › ") }
            ChampTri.RELATION -> repere.categories.map(::libelle)
            else -> listOf(repere.societe).filter { it.isNotEmpty() }
        }.distinct()
    }
}
