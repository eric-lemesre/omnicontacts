// Types d'une valeur (mobile, perso, pro…) : le nom qu'on leur donne, et ce
// qu'en écrit la fiche. Sans Android : éprouvé sur la JVM.
// [impl->req~edition-par-blocs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ChampFfi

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

/** Début d'un type personnalisé dans les mots d'une valeur, suivi de son libellé (convention du cœur). */
private const val LIBELLE = "libelle:"

/** Libellé d'un type personnalisé, s'il y en a un parmi ces mots. */
fun libellePersonnalise(mots: List<String>): String? = mots.firstOrNull { it.startsWith(LIBELLE) }?.removePrefix(LIBELLE)

/** Type personnalisé portant ce libellé. */
fun typePersonnalise(libelle: String): TypeValeur = libelle.trim().let { TypeValeur(it, listOf(LIBELLE + it)) }

/** Nom du type d'une valeur : son libellé personnalisé, sinon le type proposé qui reprend le plus de ses mots. */
fun nomDuType(champ: ChampFfi, mots: List<String>): String? =
    libellePersonnalise(mots) ?: typesProposes(champ).filter { mots.containsAll(it.mots) }.maxByOrNull { it.mots.size }?.nom

/** Mots d'une valeur une fois rangée sous [type]. */
fun changerType(mots: List<String>, type: TypeValeur): List<String> = 
    (mots.filter { it !in REMPLACES && !it.startsWith(LIBELLE) } + type.mots).sorted()
