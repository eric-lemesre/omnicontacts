// Saisie d'une fiche : ce que le formulaire montre d'un champ, et ce qu'il
// faut en enregistrer. Un champ laissé tel quel n'est jamais réécrit, pour
// garder sa provenance. Sans Android : éprouvé sur la JVM.
// [impl->req~consultation-avant-edition~1]
package fr.lemesre.unicontacts.ui

import fr.lemesre.unicontacts.coeur.ChampFfi
import fr.lemesre.unicontacts.coeur.FicheFfi

/** Parties du nom structuré, dans l'ordre du vCard. */
val PARTIES_NOM = listOf("Nom de famille", "Prénom", "Autres prénoms", "Titre", "Suffixe")

/** Lignes de saisie d'un champ : ses valeurs, puis une ligne libre s'il en accepte plusieurs. */
fun lignesSaisie(champ: ChampFfi, valeurs: List<String>): List<String> = when {
    champ == ChampFfi.NOM_STRUCTURE -> {
        val parties = valeurs.firstOrNull().orEmpty().split(';')
        parties + List((PARTIES_NOM.size - parties.size).coerceAtLeast(0)) { "" }
    }
    multivalue(champ) -> valeurs.filter { it.isNotBlank() } + ""
    else -> listOf(valeurs.firstOrNull().orEmpty())
}

/** Lignes après la saisie de [texte] au [rang] donné ; une ligne libre reste toujours en fin de champ multiple. */
fun saisir(champ: ChampFfi, lignes: List<String>, rang: Int, texte: String): List<String> {
    // Le point-virgule sépare les parties du nom : saisi, il en décalerait la suite.
    val net = if (champ == ChampFfi.NOM_STRUCTURE) texte.replace(';', ',') else texte
    val saisies = lignes.mapIndexed { place, ligne -> if (place == rang) net else ligne }
    return if (multivalue(champ) && saisies.last().isNotBlank()) saisies + "" else saisies
}

/** Valeurs à enregistrer d'après les lignes saisies ; vide : le champ s'efface. */
private fun valeurs(champ: ChampFfi, lignes: List<String>): List<String> {
    val nettes = lignes.map { it.trim() }
    if (champ != ChampFfi.NOM_STRUCTURE) return nettes.filter { it.isNotEmpty() }
    return if (nettes.all { it.isEmpty() }) emptyList() else listOf(nettes.joinToString(";"))
}

/** Lignes du formulaire pour chaque champ éditable d'une fiche ; `null` : fiche nouvelle. */
fun saisiesInitiales(fiche: FicheFfi?): Map<ChampFfi, List<String>> = champsEditables.associateWith { champ ->
    lignesSaisie(champ, fiche?.champs?.firstOrNull { it.champ == champ }?.valeurs.orEmpty().map { it.texte })
}

/** Champs que la saisie a changés, avec leurs nouvelles valeurs. */
fun modifications(
    initiales: Map<ChampFfi, List<String>>,
    saisies: Map<ChampFfi, List<String>>,
): Map<ChampFfi, List<String>> = saisies
    .filter { (champ, lignes) -> valeurs(champ, lignes) != valeurs(champ, initiales[champ].orEmpty()) }
    .mapValues { (champ, lignes) -> valeurs(champ, lignes) }
