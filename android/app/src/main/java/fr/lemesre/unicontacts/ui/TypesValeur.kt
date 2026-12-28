// Types d'une valeur (mobile, perso, pro…) : le nom qu'on leur donne, et ce
// qu'en écrit la fiche. Sans Android : éprouvé sur la JVM.
// [impl->req~edition-par-blocs~1]
package fr.lemesre.unicontacts.ui

import fr.lemesre.unicontacts.coeur.ChampFfi

/** Type proposé : son nom, et les mots qui le disent dans une carte. */
data class TypeValeur(val nom: String, val mots: List<String>)

private val TELEPHONES = listOf(
    TypeValeur("Mobile", listOf("cell")),
    TypeValeur("Perso.", listOf("home")),
    TypeValeur("Pro.", listOf("work")),
    TypeValeur("Principal", listOf("main")),
    TypeValeur("Fax pro.", listOf("fax", "work")),
    TypeValeur("Fax perso.", listOf("fax", "home")),
    TypeValeur("Pager", listOf("pager")),
    TypeValeur("Autre", emptyList()),
)

private val LIEUX = listOf(
    TypeValeur("Perso.", listOf("home")),
    TypeValeur("Pro.", listOf("work")),
    TypeValeur("Autre", emptyList()),
)

/** Mots que les types proposés remplacent ; les autres (« internet », « pref »…) sont gardés. */
private val REMPLACES = (TELEPHONES + LIEUX).flatMap { it.mots }.toSet()

/** Types proposés pour un champ ; aucun s'il n'en a pas l'usage. Le premier vaut pour une valeur nouvelle. */
fun typesProposes(champ: ChampFfi): List<TypeValeur> = when (champ) {
    ChampFfi.TELEPHONE -> TELEPHONES
    ChampFfi.EMAIL, ChampFfi.ADRESSE -> LIEUX
    else -> emptyList()
}

/** Nom du type qui décrit le mieux ces mots : celui qui en reprend le plus. */
fun nomDuType(champ: ChampFfi, mots: List<String>): String? =
    typesProposes(champ).filter { mots.containsAll(it.mots) }.maxByOrNull { it.mots.size }?.nom

/** Mots d'une valeur une fois rangée sous [type]. */
fun changerType(mots: List<String>, type: TypeValeur): List<String> = (mots.filter { it !in REMPLACES } + type.mots).sorted()
