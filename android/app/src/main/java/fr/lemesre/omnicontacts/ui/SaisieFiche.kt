// Saisie d'une fiche : ce que le formulaire montre, et ce qu'il faut en
// enregistrer. Un champ laissé tel quel n'est jamais réécrit, pour garder sa
// provenance. Sans Android : éprouvé sur la JVM.
// [impl->req~consultation-avant-edition~1]
// [impl->req~edition-par-blocs~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampSaisiFfi
import fr.lemesre.omnicontacts.coeur.DateSaisieFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RelationSaisieFfi
import fr.lemesre.omnicontacts.coeur.SaisieFicheFfi
import fr.lemesre.omnicontacts.coeur.ValeurSaisieFfi
import fr.lemesre.omnicontacts.stockage.ContactsLocaux
import fr.lemesre.omnicontacts.synchro.Adresses
import fr.lemesre.omnicontacts.synchro.LignesContacts
import java.io.Serializable

/** Partie d'un champ structuré : son rang dans la valeur, et si elle ne se montre qu'à la demande. */
data class Partie(val rang: Int, val nom: String, val detail: Boolean = false)

private val PARTIES_NOM = listOf(
    Partie(3, "Titre", detail = true),
    Partie(1, "Prénom"),
    Partie(2, "Autres prénoms", detail = true),
    Partie(0, "Nom de famille"),
    Partie(4, "Suffixe", detail = true),
)
private val PARTIES_ADRESSE = listOf(
    Partie(0, "Boîte postale", detail = true),
    Partie(1, "Complément", detail = true),
    Partie(2, "Rue"),
    Partie(5, "Code postal"),
    Partie(3, "Ville"),
    Partie(4, "Région", detail = true),
    Partie(6, "Pays"),
)
private val PARTIES_ORGANISATION = listOf(Partie(0, "Société"), Partie(1, "Service"))

/** Parties d'un champ structuré, dans l'ordre où on les saisit ; aucune pour un texte simple. */
fun parties(champ: ChampFfi): List<Partie> = when (champ) {
    ChampFfi.NOM_STRUCTURE -> PARTIES_NOM
    ChampFfi.ADRESSE -> PARTIES_ADRESSE
    ChampFfi.ORGANISATION -> PARTIES_ORGANISATION
    else -> emptyList()
}

/** Vrai pour un champ multivalué : une ligne par valeur. */
fun multivalue(champ: ChampFfi): Boolean =
    champ in setOf(ChampFfi.TELEPHONE, ChampFfi.EMAIL, ChampFfi.ADRESSE, ChampFfi.URL)

/** Champs saisis comme du texte : tous, sauf les relations, les groupes et les dates. */
val CHAMPS_SAISIS: List<ChampFfi> = ChampFfi.entries.filter {
    it !in setOf(ChampFfi.RELATION, ChampFfi.GROUPES, ChampFfi.DATES, ChampFfi.ANNIVERSAIRE)
}

/** Valeur en cours de saisie : ses parties (une seule pour un texte simple), ses types, et le texte dont elle part. */
data class LigneSaisie(val parties: List<String>, val types: List<String>, val origine: String?) : Serializable {
    fun avec(rang: Int, texte: String): LigneSaisie = copy(parties = parties.mapIndexed { place, p -> if (place == rang) texte else p })
}

/** Date de la fiche ; [lisible] est ce qu'on en montre. */
data class DateSaisie(val code: String, val libelle: String, val texte: String, val lisible: String) : Serializable

/** Types à proposer pour une date, à côté des [autres] : une fiche n'a qu'une date de naissance. */
fun typesDate(autres: List<DateSaisie>): List<Pair<String, String>> =
    TYPES_DATE.filter { (code, _) -> code != NAISSANCE || autres.none { it.code == NAISSANCE } }

/** Relation de la fiche ; [inverse] se déclare avec un type nouveau. */
data class RelationSaisie(val code: String, val libelle: String, val inverse: String?, val ficheId: String, val nom: String) :
    Serializable

/** Tout ce que montre le formulaire. */
data class Saisie(
    val lignes: Map<ChampFfi, List<LigneSaisie>>,
    val groupes: List<String>,
    val dates: List<DateSaisie>,
    val relations: List<RelationSaisie>,
) : Serializable {
    fun lignes(champ: ChampFfi): List<LigneSaisie> = lignes[champ].orEmpty()

    fun avec(champ: ChampFfi, nouvelles: List<LigneSaisie>): Saisie = copy(lignes = lignes + (champ to nouvelles))

    /** Pose une date : à la place de [ancienne], ou à la fin. Une fiche n'a qu'une date de naissance : la nouvelle remplace l'autre. */
    fun avecDate(ancienne: DateSaisie?, nouvelle: DateSaisie): Saisie = copy(
        dates = remplacer(dates, ancienne, nouvelle) { it == nouvelle || (it.code == nouvelle.code && it.code == NAISSANCE) },
    )

    /** Pose une relation : à la place de [ancienne], ou à la fin ; la même relation ne se répète pas. */
    fun avecRelation(ancienne: RelationSaisie?, nouvelle: RelationSaisie): Saisie = copy(
        relations = remplacer(relations, ancienne, nouvelle) { it.code == nouvelle.code && it.ficheId == nouvelle.ficheId },
    )

    /** Vrai si le champ porte au moins une valeur. */
    fun renseigne(champ: ChampFfi): Boolean = lignes(champ).any { texteDe(champ, it).isNotEmpty() }
}

private const val NAISSANCE = "naissance"

/** Liste où [nouvelle] prend la place de [ancienne], ou la dernière ; ce qu'elle [supplante] disparaît. */
private fun <T> remplacer(liste: List<T>, ancienne: T?, nouvelle: T, supplante: (T) -> Boolean): List<T> {
    val placees = if (ancienne in liste) liste.map { if (it == ancienne) nouvelle else it } else liste + nouvelle
    val place = placees.indexOfFirst { it === nouvelle }
    return placees.filterIndexed { rang, element -> rang == place || !supplante(element) }
}

/** Ligne vide d'un champ, sous le premier type proposé. */
fun ligneVide(champ: ChampFfi): LigneSaisie = LigneSaisie(
    parties = List(maxOf(parties(champ).size, 1)) { "" },
    types = typesProposes(champ).firstOrNull()?.mots.orEmpty(),
    origine = null,
)

private fun ligne(champ: ChampFfi, texte: String, types: List<String>): LigneSaisie =
    LigneSaisie(decouper(champ, texte), types, texte)

private fun decouper(champ: ChampFfi, texte: String): List<String> {
    val attendues = parties(champ).size
    if (attendues == 0) return listOf(texte)
    val lues = if (champ == ChampFfi.ADRESSE) Adresses.aModifier(texte) else LignesContacts.composantes(texte)
    return lues + List((attendues - lues.size).coerceAtLeast(0)) { "" }
}

/** Valeur que dit une ligne ; vide si rien n'y est saisi. Une ligne intacte garde son texte d'origine, à la lettre. */
private fun texteDe(champ: ChampFfi, ligne: LigneSaisie): String {
    if (ligne.origine != null && ligne.parties == decouper(champ, ligne.origine)) return ligne.origine
    var nettes = ligne.parties.map { it.trim() }
    // Une adresse modifiée et complète perd sa répétition, qui dirait encore l'ancienne.
    if (champ == ChampFfi.ADRESSE && Adresses.complete(nettes)) nettes = nettes.take(parties(champ).size)
    return if (parties(champ).isEmpty()) nettes.first() else ContactsLocaux.structure(nettes).orEmpty()
}

/** Formulaire d'une fiche ; `null` : fiche nouvelle. */
fun saisieInitiale(fiche: FicheFfi?): Saisie = Saisie(
    lignes = CHAMPS_SAISIS.associateWith { champ ->
        val valeurs = fiche?.champs?.firstOrNull { it.champ == champ }?.valeurs.orEmpty().map { ligne(champ, it.texte, it.types) }
        // Un champ unique a toujours sa ligne ; un multiple s'ouvre par « Ajouter ».
        if (valeurs.isEmpty() && !multivalue(champ)) listOf(ligneVide(champ)) else valeurs
    },
    groupes = fiche?.groupes.orEmpty(),
    dates = fiche?.dates.orEmpty().map { DateSaisie(it.code, it.libelle, it.texte, dateLisible(it)) },
    relations = fiche?.relations.orEmpty().map { RelationSaisie(it.code, it.libelle, null, it.ficheId, it.nom) },
)

private fun valeurs(champ: ChampFfi, lignes: List<LigneSaisie>): List<ValeurSaisieFfi> =
    lignes.map { ValeurSaisieFfi(texteDe(champ, it), it.types) }.filter { it.texte.isNotEmpty() }

/** Manières usuelles d'écrire un nom affiché à partir de ses parties, rangs du nom structuré. */
private val COMPOSITIONS = listOf(listOf(3, 1, 2, 0, 4), listOf(1, 2, 0), listOf(1, 0), listOf(0, 1), listOf(0, 1, 2))

private fun composer(ligne: LigneSaisie?, rangs: List<Int>): String =
    rangs.mapNotNull { ligne?.parties?.getOrNull(it)?.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

/** Vrai si le nom affiché ne vient pas du prénom et du nom : un surnom, une société. */
// [impl->req~contact-sans-nom~1]
fun nomAPart(saisie: Saisie): Boolean {
    val affiche = valeurs(ChampFfi.NOM_AFFICHE, saisie.lignes(ChampFfi.NOM_AFFICHE)).firstOrNull()?.texte?.trim().orEmpty()
    val detaille = saisie.lignes(ChampFfi.NOM_STRUCTURE).firstOrNull()
    return affiche.isNotEmpty() && COMPOSITIONS.none { composer(detaille, it) == affiche }
}

/** Nom que la saisie donne à lire : le nom affiché, sinon le prénom et le nom. */
fun nomLu(saisie: Saisie): String =
    saisie.lignes(ChampFfi.NOM_AFFICHE).firstOrNull()?.parties?.firstOrNull().orEmpty()
        .ifBlank { composer(saisie.lignes(ChampFfi.NOM_STRUCTURE).firstOrNull(), listOf(1, 0)) }

/**
 * Saisie dont le nom affiché suit le nom détaillé, si l'utilisateur n'a changé
 * que ce dernier. Un nom affiché qui ne venait pas des parties (un surnom)
 * reste tel quel, sauf s'il se révèle n'être que le prénom ou que le nom.
 */
private fun avecNomAffiche(avant: Saisie, apres: Saisie): Saisie {
    val affiche = valeurs(ChampFfi.NOM_AFFICHE, avant.lignes(ChampFfi.NOM_AFFICHE))
    val (ancien, nouveau) = listOf(avant, apres).map { it.lignes(ChampFfi.NOM_STRUCTURE).firstOrNull() }
    if (affiche != valeurs(ChampFfi.NOM_AFFICHE, apres.lignes(ChampFfi.NOM_AFFICHE)) || ancien?.parties == nouveau?.parties) return apres
    val texte = affiche.firstOrNull()?.texte?.trim().orEmpty()
    val rangs = COMPOSITIONS.firstOrNull { composer(ancien, it) == texte }
        ?: listOf(1, 0).takeIf { deux -> deux.all { composer(nouveau, listOf(it)).isNotEmpty() } && deux.any { composer(nouveau, listOf(it)) == texte } }
        ?: return apres
    // Toutes les parties effacées, le nom affiché s'efface aussi.
    val compose = composer(nouveau, rangs)
    return apres.avec(ChampFfi.NOM_AFFICHE, listOf(ligneVide(ChampFfi.NOM_AFFICHE).avec(0, compose)))
}

/** Ce que la saisie change ; `null` si elle ne change rien. */
fun changements(avant: Saisie, apres: Saisie): SaisieFicheFfi? {
    val voulue = avecNomAffiche(avant, apres)
    val champs = CHAMPS_SAISIS.mapNotNull { champ ->
        val initiales = valeurs(champ, avant.lignes(champ))
        val nouvelles = valeurs(champ, voulue.lignes(champ))
        if (nouvelles == initiales) null else ChampSaisiFfi(champ, initiales, nouvelles)
    }
    val saisie = SaisieFicheFfi(
        champs = champs,
        groupesAjoutes = apres.groupes - avant.groupes.toSet(),
        groupesRetires = avant.groupes - apres.groupes.toSet(),
        datesRetirees = (avant.dates - apres.dates.toSet()).map { DateSaisieFfi(it.code, it.texte) },
        datesAjoutees = (apres.dates - avant.dates.toSet()).map { DateSaisieFfi(it.code, it.texte) },
        relationsRetirees = (avant.relations - apres.relations.toSet()).map { RelationSaisieFfi(it.code, null, it.ficheId) },
        relationsAjoutees = (apres.relations - avant.relations.toSet()).map { RelationSaisieFfi(it.code, it.inverse, it.ficheId) },
    )
    val vide = saisie == SaisieFicheFfi(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    return saisie.takeUnless { vide }
}
