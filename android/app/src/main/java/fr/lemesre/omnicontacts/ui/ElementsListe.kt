// Ordre et découpage de la liste des contacts : profil, favoris, proches, puis tous
// les contacts sous leur initiale. Sans Android : éprouvé sur la JVM.
// [impl->req~presentation-des-contacts~1]
// [impl->req~favoris~1]
// [impl->req~sections-repliables~2]
// [impl->req~section-proches~2]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.ProchesFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Rubrique des noms qui ne commencent pas par une lettre latine. */
const val RUBRIQUE_AUTRES = "#"

/** Élément de la liste : un titre de section, ou un contact et sa place dans son bloc. */
sealed interface ElementListe {
    val cle: String

    /** [repliee] est nul pour une section qui reste toujours ouverte ; [nombre] compte ses contacts. */
    data class Titre(val texte: String, val nombre: Int = 0, val repliee: Boolean? = null, val section: String = texte) : ElementListe {
        override val cle = "titre-$section"
    }

    data class Contact(
        val fiche: ResumeFicheFfi,
        val section: String,
        val premier: Boolean,
        val dernier: Boolean,
    ) : ElementListe {
        override val cle = "$section-${fiche.id}"
    }
}

/** Initiale sous laquelle un nom se range : sans accent, « # » hors de l'alphabet. */
fun initiale(nom: String): String {
    val lettre = Normalizer.normalize(nom.trim(), Normalizer.Form.NFD).firstOrNull()?.uppercaseChar()
    return if (lettre != null && lettre in 'A'..'Z') lettre.toString() else RUBRIQUE_AUTRES
}

/** Contacts dans l'ordre alphabétique français du nom de tri. */
fun parNom(fiches: List<ResumeFicheFfi>): List<ResumeFicheFfi> {
    val ordre = Collator.getInstance(Locale.FRENCH)
    return fiches.sortedWith { a, b -> ordre.compare(a.cleTri, b.cleTri) }
}

/** Titre de l'accueil, déplié ou non ; pendant un choix de contacts, il dit combien le sont. */
// [impl->req~titre-de-l-accueil~1]
fun titreAccueil(choisis: Int?, deplie: Boolean): String = when (choisis) {
    null -> if (deplie) "Omni-Contacts" else "Contacts"
    0 -> "Choisir des contacts"
    1 -> "1 choisi"
    else -> "$choisis choisis"
}

/** Titres des sections de proches. */
val CATEGORIES: Set<String> get() = CategorieFfi.entries.map(::libelle).toSet()

/** Sections que l'on peut replier ; leurs contacts figurent aussi à leur initiale. */
val REPLIABLES = setOf("Favoris") + CATEGORIES

/** Marque les sections du tri : un groupe peut porter le nom d'une section de l'accueil. */
const val SECTION_TRI = "tri:"

/** Titre de la section qui montre les proches d'une catégorie. */
fun libelle(categorie: CategorieFfi): String = when (categorie) {
    CategorieFfi.FAMILLE -> "Famille"
    CategorieFfi.AMIS -> "Amis"
    CategorieFfi.SANTE -> "Santé"
    CategorieFfi.TRAVAIL -> "Travail"
    CategorieFfi.AUTRES -> "Autres liens"
}

private fun bloc(titre: String, fiches: List<ResumeFicheFfi>, section: String = titre): List<ElementListe> =
    if (fiches.isEmpty()) {
        emptyList()
    } else {
        listOf(ElementListe.Titre(titre, fiches.size, if (section in REPLIABLES || section.startsWith(SECTION_TRI)) false else null, section)) + fiches.mapIndexed { rang, fiche ->
            ElementListe.Contact(fiche, section, rang == 0, rang == fiches.lastIndex)
        }
    }

/** Toute la liste, à plat. */
fun elementsListe(
    moi: ResumeFicheFfi?,
    favoris: List<ResumeFicheFfi>,
    proches: List<ProchesFfi>,
    fiches: List<ResumeFicheFfi>,
    tri: Tri = Tri(),
): List<ElementListe> =
    bloc("Mon profil", listOfNotNull(moi)) + bloc("Favoris", parNom(favoris)) + proches.flatMap { bloc(libelle(it.categorie), it.fiches) } +
        tri.ranger(fiches.filter { it.id != moi?.id }).flatMap { (titre, rangees, initiale) ->
            bloc(titre, rangees, if (initiale) titre else SECTION_TRI + titre)
        }

/** Sections repliées, une par ligne : un titre de groupe ou de société peut porter une virgule. */
fun ecrireReplis(sections: Set<String>): String = sections.joinToString("") { "\n$it" }

/** Sections écrites par [ecrireReplis], ou entre virgules avant la 0.34.0. */
fun lireReplis(texte: String?): Set<String> =
    texte.orEmpty().let { it.split(if (it.startsWith('\n')) '\n' else ',') }.filter { it.isNotEmpty() }.toSet()

/** La liste sans les contacts des sections repliées, dont le titre reste. */
fun replier(elements: List<ElementListe>, repliees: Set<String>): List<ElementListe> = elements.mapNotNull { element ->
    when (element) {
        is ElementListe.Titre -> if (element.repliee == null) element else element.copy(repliee = element.section in repliees)
        is ElementListe.Contact -> element.takeIf { it.section !in repliees }
    }
}

/** Contacts montrés que l'on peut choisir : tous sauf sa propre fiche, à qui l'on n'écrit pas. */
fun aChoisir(elements: List<ElementListe>, moi: String?): List<String> =
    elements.filterIsInstance<ElementListe.Contact>().map { it.fiche.id }.filter { it != moi }.distinct()

/** Place du titre de chaque initiale dans la liste à plat. */
fun reperes(elements: List<ElementListe>): List<Pair<String, Int>> =
    elements.mapIndexedNotNull { place, element ->
        (element as? ElementListe.Titre)?.takeIf { it.section.length == 1 }?.let { it.texte to place }
    }
