// Traduction d'une fiche du référentiel en lignes de données des contacts
// Android : un contact brut par fiche, quel que soit le nombre de ses
// sources. Code pur, sans classe Android, éprouvé sur la JVM.
// [impl->req~ecriture-sous-compte-unique~1]
// [impl->req~synchronisation-relations~1]
// [impl->req~synchronisation-dates~1]
package fr.lemesre.omnicontacts.synchro

import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RelationFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import fr.lemesre.omnicontacts.coeur.ValeurLueFfi
import fr.lemesre.omnicontacts.ui.libellePersonnalise
import java.security.MessageDigest

/** Une ligne de la table `Data` : son type MIME et ses colonnes. */
data class Ligne(val mimetype: String, val colonnes: Map<String, String>)

/** Types MIME et colonnes de `ContactsContract.CommonDataKinds`. */
object Mime {
    const val NOM = "vnd.android.cursor.item/name"
    const val TELEPHONE = "vnd.android.cursor.item/phone_v2"
    const val EMAIL = "vnd.android.cursor.item/email_v2"
    const val ADRESSE = "vnd.android.cursor.item/postal-address_v2"
    const val GROUPE = "vnd.android.cursor.item/group_membership"
    const val ORGANISATION = "vnd.android.cursor.item/organization"
    const val NOTE = "vnd.android.cursor.item/note"
    const val SITE = "vnd.android.cursor.item/website"
    const val EVENEMENT = "vnd.android.cursor.item/contact_event"
    const val RELATION = "vnd.android.cursor.item/relation"
    const val PHOTO = "vnd.android.cursor.item/photo"
}

object LignesContacts {
    /** Lignes de données d'une fiche, dans un ordre stable. */
    fun lignes(fiche: FicheFfi): List<Ligne> {
        val valeurs = fiche.champs.associate { it.champ to it.valeurs }
        fun de(champ: ChampFfi): List<ValeurFfi> = valeurs[champ].orEmpty()

        val lignes = mutableListOf<Ligne>()
        // Une adresse ou un numéro qui tient lieu de nom n'en devient pas un sur le téléphone, qui sait s'en passer.
        // [impl->req~contact-sans-nom~1]
        if ((de(ChampFfi.EMAIL) + de(ChampFfi.TELEPHONE)).none { it.texte == fiche.nom }) {
            lignes += nom(fiche.nom, de(ChampFfi.NOM_STRUCTURE).firstOrNull()?.texte)
        }
        de(ChampFfi.TELEPHONE).forEach {
            lignes += Ligne(Mime.TELEPHONE, mapOf("data1" to it.texte) + type(it.types, ::typeTelephone))
        }
        de(ChampFfi.EMAIL).forEach {
            lignes += Ligne(Mime.EMAIL, mapOf("data1" to it.texte) + type(it.types, ::typeAdresse))
        }
        de(ChampFfi.ADRESSE).forEach { lignes += adresse(it.texte, it.types) }
        val organisation = de(ChampFfi.ORGANISATION).firstOrNull()?.texte
        val fonction = de(ChampFfi.FONCTION).firstOrNull()?.texte
        if (organisation != null || fonction != null) {
            val parties = composantes(organisation.orEmpty())
            lignes += Ligne(
                Mime.ORGANISATION,
                listOfNotNull(
                    parties.getOrNull(0)?.takeIf { it.isNotBlank() }?.let { "data1" to it },
                    fonction?.let { "data4" to it },
                    parties.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { "data5" to it },
                ).toMap(),
            )
        }
        de(ChampFfi.NOTE).firstOrNull()?.let { lignes += Ligne(Mime.NOTE, mapOf("data1" to it.texte)) }
        de(ChampFfi.URL).forEach { lignes += Ligne(Mime.SITE, mapOf("data1" to it.texte, "data2" to "7")) }
        fiche.dates.forEach { lignes += evenement(it) }
        fiche.relations.forEach { lignes += relation(it) }
        // L'identifiant tient lieu d'image : il suffit à l'empreinte.
        fiche.photo?.let { lignes += Ligne(Mime.PHOTO, mapOf("data15" to it)) }
        return lignes
    }

    /** Ligne neuve d'une valeur ; le type d'une date en est le code ou le libellé. */
    // [impl->req~ecriture-vers-les-comptes~1]
    fun ligne(valeur: ValeurLueFfi): Ligne = when (valeur.champ) {
        ChampFfi.TELEPHONE -> Ligne(Mime.TELEPHONE, mapOf("data1" to valeur.texte) + type(valeur.types, ::typeTelephone))
        ChampFfi.EMAIL -> Ligne(Mime.EMAIL, mapOf("data1" to valeur.texte) + type(valeur.types, ::typeAdresse))
        ChampFfi.ADRESSE -> adresse(valeur.texte, valeur.types)
        ChampFfi.URL -> Ligne(Mime.SITE, mapOf("data1" to valeur.texte, "data2" to "7"))
        ChampFfi.ANNIVERSAIRE -> evenement("naissance", "", valeur.texte)
        ChampFfi.DATES -> valeur.types.firstOrNull().orEmpty().let { evenement(it, it, valeur.texte) }
        else -> error("pas de ligne propre à ce champ : ${valeur.champ}")
    }

    /**
     * Date (ADR-0011) : champ « Événement », de type anniversaire (3),
     * anniversaire de mariage (1), ou personnalisé (0) portant le libellé.
     */
    fun evenement(date: DateFfi): Ligne = evenement(date.code, date.libelle, date.texte)

    private fun evenement(code: String, libelle: String, texte: String): Ligne {
        val type = when (code) {
            "naissance" -> "3"
            "mariage" -> "1"
            else -> "0"
        }
        val colonnes = mutableMapOf("data1" to texte, "data2" to type)
        if (type == "0") colonnes["data3"] = libelle
        return Ligne(Mime.EVENEMENT, colonnes)
    }

    /**
     * Relation (ADR-0011) : le nom de la fiche liée ; le type Android quand
     * il en existe un (14 conjoint, 3 enfant, 9 parent, 6 ami), sinon un
     * type personnalisé portant le libellé.
     */
    fun relation(relation: RelationFfi): Ligne {
        val type = when (relation.code) {
            "conjoint" -> "14"
            "enfant" -> "3"
            "parent" -> "9"
            "ami" -> "6"
            else -> "0"
        }
        val colonnes = mutableMapOf("data1" to relation.nom, "data2" to type)
        if (type == "0") colonnes["data3"] = relation.libelle
        return Ligne(Mime.RELATION, colonnes)
    }

    /**
     * Empreinte des lignes : gardée dans `SYNC1` du contact brut, elle évite
     * de réécrire un contact inchangé.
     */
    fun empreinte(lignes: List<Ligne>): String {
        val texte = lignes.joinToString("\n") { ligne ->
            ligne.mimetype + "|" + ligne.colonnes.toSortedMap().entries.joinToString("|") { "${it.key}=${it.value}" }
        }
        val octets = MessageDigest.getInstance("SHA-256").digest(texte.toByteArray(Charsets.UTF_8))
        return octets.joinToString("") { "%02x".format(it) }
    }

    /**
     * Nom : nom affiché, puis nom, prénom, autres prénoms, préfixe, suffixe.
     * Android compose le nom qu'il montre d'après ces composantes, sans
     * regarder le nom affiché : quand les deux ne portent pas les mêmes mots,
     * seul le nom affiché est écrit, pour que le téléphone montre celui-là.
     */
    private fun nom(affiche: String, structure: String?): Ligne {
        val parties = composantes(structure.orEmpty())
        val colonnes = mutableMapOf("data1" to affiche)
        if (mots(affiche) != mots(parties.joinToString(" "))) {
            // Écrit seul, le nom est découpé par Android, qui sépare les mots
            // aux points et aux virgules et le recompose autrement (« .00 »
            // devient « . 00 ») : donné comme prénom, il reste tel quel.
            if (affiche.any { it == '.' || it == ',' }) colonnes["data2"] = affiche
            return Ligne(Mime.NOM, colonnes)
        }
        listOf("data3", "data2", "data5", "data4", "data6").forEachIndexed { i, colonne ->
            parties.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { colonnes[colonne] = it }
        }
        return Ligne(Mime.NOM, colonnes)
    }

    /** Mots d'un nom, sans casse, ponctuation ni ordre. */
    private fun mots(texte: String): List<String> =
        texte.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }.sorted()

    /** Adresse : boîte postale, complément, rue, ville, région, code postal, pays. */
    private fun adresse(texte: String, types: List<String>): Ligne {
        val parties = Adresses.parties(texte)
        val colonnes = type(types, ::typeAdresse).toMutableMap()
        val ordre = listOf("data5", "data6", "data4", "data7", "data8", "data9", "data10")
        ordre.forEachIndexed { i, colonne ->
            parties.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { colonnes[colonne] = it }
        }
        val formatee = listOfNotNull(
            parties.getOrNull(2),
            listOfNotNull(parties.getOrNull(5), parties.getOrNull(3)).filter { it.isNotBlank() }.joinToString(" "),
            parties.getOrNull(6),
        ).filter { it.isNotBlank() }.joinToString("\n")
        if (formatee.isNotEmpty()) colonnes["data1"] = formatee
        return Ligne(Mime.ADRESSE, colonnes)
    }

    /** Colonnes du type : personnalisé (0) avec son libellé, sinon celui que donne [ordinaire]. */
    // [impl->req~type-personnalise~1]
    private fun type(types: List<String>, ordinaire: (List<String>) -> String): Map<String, String> =
        libellePersonnalise(types)?.let { mapOf("data2" to "0", "data3" to it) } ?: mapOf("data2" to ordinaire(types))

    /** Types de téléphone : 2 mobile, 3 travail, 1 domicile, 7 autre. */
    fun typeTelephone(types: List<String>): String = when {
        "fax" in types -> if ("work" in types) "4" else "5"
        "pager" in types -> "6"
        "main" in types -> "12"
        "cell" in types -> "2"
        "work" in types -> "3"
        "home" in types -> "1"
        else -> "7"
    }

    /** Types d'e-mail et d'adresse : 2 travail, 1 domicile, 3 autre. */
    fun typeAdresse(types: List<String>): String = when {
        "work" in types -> "2"
        "home" in types -> "1"
        else -> "3"
    }

    /** Date vCard (`19800517`, `1980-05-17`, `--0517`) au format Android. */
    fun date(texte: String): String? {
        val sansAnnee = texte.startsWith("--")
        val chiffres = texte.substringBefore('T').filter { it.isDigit() }
        return when {
            sansAnnee && chiffres.length == 4 -> "--${chiffres.substring(0, 2)}-${chiffres.substring(2)}"
            chiffres.length == 8 -> "${chiffres.substring(0, 4)}-${chiffres.substring(4, 6)}-${chiffres.substring(6)}"
            else -> null
        }
    }

    /** Composantes d'une valeur structurée, échappements vCard retirés. */
    fun composantes(texte: String): List<String> {
        val resultat = mutableListOf<String>()
        val courante = StringBuilder()
        var echappe = false
        for (c in texte) {
            when {
                echappe -> {
                    courante.append(if (c == 'n' || c == 'N') '\n' else c)
                    echappe = false
                }
                c == '\\' -> echappe = true
                c == ';' -> {
                    resultat += courante.toString().trim()
                    courante.clear()
                }
                else -> courante.append(c)
            }
        }
        resultat += courante.toString().trim()
        return resultat
    }
}
