// Lignes à changer dans un contact du téléphone pour qu'il porte ce que le
// cœur demande. Seules les lignes des valeurs changées bougent : ce
// qu'OmniContacts ne connaît pas (photo, champs du compte) reste intact
// (ADR-0027). Code pur, sans classe Android, éprouvé sur la JVM.
// [impl->req~ecriture-vers-les-comptes~1]
package fr.lemesre.omnicontacts.stockage

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChangementFfi
import fr.lemesre.omnicontacts.coeur.ContactLuFfi
import fr.lemesre.omnicontacts.coeur.ValeurLueFfi
import fr.lemesre.omnicontacts.synchro.Ligne
import fr.lemesre.omnicontacts.synchro.LignesContacts
import fr.lemesre.omnicontacts.synchro.Mime

/** Ligne d'un contact, avec son identifiant dans le téléphone. */
data class LignePlacee(val id: Long, val ligne: Ligne)

sealed interface Geste {
    data class Inserer(val ligne: Ligne) : Geste

    /** Colonnes à changer ; une colonne nulle se vide. */
    data class Modifier(val id: Long, val colonnes: Map<String, String?>) : Geste

    data class Supprimer(val id: Long) : Geste

    /** Ranger le contact dans ce groupe du compte, créé s'il n'existe pas. */
    data class Ranger(val groupe: String) : Geste
}

/** La valeur à remplacer n'est plus dans le contact : il a changé depuis sa lecture. */
class ContactChange : IllegalStateException("le contact a changé depuis sa lecture")

object PlanEnvoi {
    private val COLONNES_NOM = listOf("data3", "data2", "data5", "data4", "data6")
    private val COLONNES_ORGANISATION = listOf("data1", "data5", "data4")

    /** Gestes à faire sur les [lignes] d'un contact ; [groupes] donne le titre d'un groupe par identifiant. */
    fun gestes(lignes: List<LignePlacee>, changements: List<ChangementFfi>, groupes: Map<String, String>): List<Geste> {
        val parChamp = changements.groupBy { (it.apres ?: it.avant)?.champ }
        fun voulu(champ: ChampFfi): List<ChangementFfi> = parChamp[champ].orEmpty()
        return listOfNotNull(nom(lignes, voulu(ChampFfi.NOM_AFFICHE), voulu(ChampFfi.NOM_STRUCTURE))) +
            listOfNotNull(organisation(lignes, voulu(ChampFfi.ORGANISATION), voulu(ChampFfi.FONCTION))) +
            note(lignes, voulu(ChampFfi.NOTE)) +
            parChamp.filterKeys { it !in SUR_UNE_LIGNE }.values.flatten().mapNotNull { geste(lignes, it, groupes) }
    }

    private val SUR_UNE_LIGNE =
        setOf(ChampFfi.NOM_AFFICHE, ChampFfi.NOM_STRUCTURE, ChampFfi.ORGANISATION, ChampFfi.FONCTION, ChampFfi.NOTE)

    /**
     * Toutes les colonnes du nom s'écrivent ensemble : Android recompose
     * celles qu'on omet d'après les autres.
     */
    private fun nom(lignes: List<LignePlacee>, affiche: List<ChangementFfi>, structure: List<ChangementFfi>): Geste? {
        if (affiche.isEmpty() && structure.isEmpty()) return null
        val existante = lignes.firstOrNull { it.ligne.mimetype == Mime.NOM }
        val colonnes = (listOf("data1") + COLONNES_NOM).associateWith { existante?.ligne?.colonnes?.get(it) }.toMutableMap()
        affiche.firstOrNull()?.let { colonnes["data1"] = it.apres?.texte }
        structure.firstOrNull()?.let { changement ->
            val parties = LignesContacts.composantes(changement.apres?.texte.orEmpty())
            COLONNES_NOM.forEachIndexed { rang, colonne -> colonnes[colonne] = parties.getOrNull(rang)?.takeIf(String::isNotBlank) }
        }
        return ecrire(existante, Mime.NOM, colonnes)
    }

    private fun organisation(lignes: List<LignePlacee>, organisation: List<ChangementFfi>, fonction: List<ChangementFfi>): Geste? {
        if (organisation.isEmpty() && fonction.isEmpty()) return null
        val existante = lignes.firstOrNull { it.ligne.mimetype == Mime.ORGANISATION }
        val colonnes = COLONNES_ORGANISATION.associateWith { existante?.ligne?.colonnes?.get(it) }.toMutableMap()
        organisation.firstOrNull()?.let { changement ->
            val parties = LignesContacts.composantes(changement.apres?.texte.orEmpty())
            colonnes["data1"] = parties.getOrNull(0)?.takeIf(String::isNotBlank)
            colonnes["data5"] = parties.getOrNull(1)?.takeIf(String::isNotBlank)
        }
        fonction.firstOrNull()?.let { colonnes["data4"] = it.apres?.texte }
        return ecrire(existante, Mime.ORGANISATION, colonnes)
    }

    /** Écrit sur la ligne existante, ou une neuve ; une ligne qui n'aurait plus rien disparaît. */
    private fun ecrire(existante: LignePlacee?, mime: String, colonnes: Map<String, String?>): Geste? {
        val pleines = colonnes.filterValues { !it.isNullOrBlank() }.mapValues { (_, texte) -> texte.orEmpty() }
        return when {
            existante == null -> if (pleines.isEmpty()) null else Geste.Inserer(Ligne(mime, pleines))
            // D'autres colonnes, comme la prononciation d'un nom, peuvent encore servir.
            pleines.isEmpty() && existante.ligne.colonnes.keys.all { it in colonnes } -> Geste.Supprimer(existante.id)
            else -> Geste.Modifier(existante.id, colonnes)
        }
    }

    /** Les notes d'un contact se lisent réunies ; la première reçoit le texte, les autres disparaissent. */
    private fun note(lignes: List<LignePlacee>, voulus: List<ChangementFfi>): List<Geste> {
        val changement = voulus.firstOrNull() ?: return emptyList()
        val existantes = lignes.filter { it.ligne.mimetype == Mime.NOTE }
        val texte = changement.apres?.texte
        return when {
            texte == null -> existantes.map { Geste.Supprimer(it.id) }
            existantes.isEmpty() -> listOf(Geste.Inserer(Ligne(Mime.NOTE, mapOf("data1" to texte))))
            else -> listOf(Geste.Modifier(existantes.first().id, mapOf("data1" to texte))) +
                existantes.drop(1).map { Geste.Supprimer(it.id) }
        }
    }

    private fun geste(lignes: List<LignePlacee>, changement: ChangementFfi, groupes: Map<String, String>): Geste? {
        val existante = changement.avant?.let { avant -> lignes.firstOrNull { porte(it.ligne, avant, groupes) } }
        val apres = changement.apres ?: return existante?.let { Geste.Supprimer(it.id) }
        if (apres.champ == ChampFfi.GROUPES) return Geste.Ranger(apres.texte)
        val voulue = LignesContacts.ligne(apres)
        return when {
            changement.avant == null -> Geste.Inserer(voulue)
            existante == null -> throw ContactChange()
            apres.champ == ChampFfi.ANNIVERSAIRE -> Geste.Modifier(existante.id, mapOf("data1" to apres.texte))
            // La valeur ne change pas, seul son type : le reste de la ligne demeure.
            else -> Geste.Modifier(existante.id, listOf("data2", "data3").associateWith { voulue.colonnes[it] })
        }
    }

    /** Vrai si la ligne donne exactement cette valeur, relue comme à l'import. */
    private fun porte(ligne: Ligne, valeur: ValeurLueFfi, groupes: Map<String, String>): Boolean {
        val lu: ContactLuFfi = ContactsLocaux.contact(0, null, listOf(ligne), groupes)
        return when (valeur.champ) {
            ChampFfi.ANNIVERSAIRE -> lu.dates.any { it.code == "naissance" && it.texte == valeur.texte }
            ChampFfi.DATES -> lu.dates.any { it.code != "naissance" && it.texte == valeur.texte && memeType(it.code, valeur) }
            else -> lu.valeurs.any { it.champ == valeur.champ && it.texte == valeur.texte }
        }
    }

    private fun memeType(code: String, valeur: ValeurLueFfi): Boolean = valeur.types.firstOrNull().equals(code, ignoreCase = true)
}
