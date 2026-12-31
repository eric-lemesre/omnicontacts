// Sorts choisis au retrait d'une source : un choix pour tous, des exceptions
// contact par contact, et le récapitulatif à confirmer.
// [impl->req~retrait-d-une-source~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.coeur.SortFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi

/** Noms cités par ligne du récapitulatif ; au-delà, seul le nombre reste. */
private const val NOMS_CITES = 5

/** Sort de chaque contact : son exception s'il en a une, sinon le choix commun. */
fun sorts(contacts: List<ResumeFicheFfi>, commun: SortFfi, exceptions: Map<String, SortFfi>): Map<String, SortFfi> =
    contacts.associate { it.id to (exceptions[it.id] ?: commun) }

private const val AFFECTER = "affecter:"

/** Écriture d'un sort, pour le retrouver après une rotation. */
fun codeDe(sort: SortFfi): String = when (sort) {
    SortFfi.Garder -> "garder"
    SortFfi.Retirer -> "retirer"
    is SortFfi.Affecter -> AFFECTER + sort.source
}

/** Sort d'une écriture de [codeDe] ; ce qui ne se reconnaît pas garde le contact. */
fun sortDe(code: String): SortFfi = when {
    code == "retirer" -> SortFfi.Retirer
    code.startsWith(AFFECTER) -> SortFfi.Affecter(code.removePrefix(AFFECTER))
    else -> SortFfi.Garder
}

/** Libellé d'un sort. */
fun libelle(sort: SortFfi, arrivees: List<SourceFfi>): String = when (sort) {
    SortFfi.Garder -> "Garder, sans serveur"
    SortFfi.Retirer -> "Retirer d'OmniContacts"
    is SortFfi.Affecter -> "Affecter à « ${arrivees.firstOrNull { it.id == sort.source }?.nom.orEmpty()} »"
}

/** Une ligne par sort employé : son nombre de contacts, et leurs noms s'ils sont peu nombreux. */
fun recapitulatif(
    contacts: List<ResumeFicheFfi>,
    sorts: Map<String, SortFfi>,
    arrivees: List<SourceFfi>,
): List<String> = contacts.groupBy { sorts.getValue(it.id) }.map { (sort, concernes) ->
    val noms = concernes.takeIf { it.size <= NOMS_CITES }?.joinToString(prefix = " (", postfix = ")") { it.nom }.orEmpty()
    "${libelle(sort, arrivees)} : ${concernes.size}$noms"
}
