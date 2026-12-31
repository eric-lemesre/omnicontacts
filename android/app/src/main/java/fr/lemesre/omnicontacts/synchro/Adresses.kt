// Parties d'une adresse postale. Des exports (Google, /e/) ajoutent aux sept
// parties de la vCard une huitième, qui répète l'adresse entière et porte
// parfois seule la commune.
// [impl->req~adresse-sans-repetition~1]
package fr.lemesre.omnicontacts.synchro

object Adresses {
    const val RUE = 2
    const val VILLE = 3
    const val REGION = 4
    const val CODE_POSTAL = 5
    const val PAYS = 6
    private const val NOMBRE = 7
    private val CODE = Regex("(?<!\\d)\\d{5}(?!\\d)")
    private val BLANCS = Regex("\\s+")
    private val FRANCE = Regex("\\W+(France)$", RegexOption.IGNORE_CASE)

    /**
     * Les sept parties d'une adresse ; le code postal et la commune absents
     * sont repris de la répétition quand le reste s'y retrouve mot pour mot.
     */
    fun parties(texte: String): List<String> {
        val lues = LignesContacts.composantes(texte).map { it.replace(BLANCS, " ") }
        val parties = MutableList(NOMBRE) { lues.getOrElse(it) { "" } }
        var reste = lues.getOrElse(NOMBRE) { "" }
        if (parties[VILLE].isNotEmpty() && parties[CODE_POSTAL].isNotEmpty()) return parties
        for (partie in parties.filter { it.isNotEmpty() }.sortedByDescending { it.length }) {
            reste = sans(reste, partie) ?: return parties
        }
        if (parties[CODE_POSTAL].isEmpty()) {
            CODE.find(reste)?.let {
                parties[CODE_POSTAL] = it.value
                reste = reste.replaceRange(it.range, " ")
            }
        }
        if (parties[VILLE].isEmpty()) {
            var commune = reste.replace(BLANCS, " ").trim { !it.isLetterOrDigit() }
            FRANCE.find(commune)?.takeIf { parties[PAYS].isEmpty() }?.let {
                parties[PAYS] = it.groupValues[1]
                commune = commune.removeRange(it.range)
            }
            if (commune.any(Char::isLetter)) parties[VILLE] = commune
        }
        return parties
    }

    /** Vrai si le code postal et la commune sont connus : la répétition n'apprend plus rien. */
    fun complete(parties: List<String>): Boolean = parties[VILLE].isNotBlank() && parties[CODE_POSTAL].isNotBlank()

    /**
     * Les parties à modifier. La répétition ne suit que si elle porte
     * peut-être seule la commune ou le code postal : la jeter les perdrait.
     */
    fun aModifier(texte: String): List<String> {
        val parties = parties(texte)
        val repetition = LignesContacts.composantes(texte).getOrElse(NOMBRE) { "" }
        val inedite = (mots(repetition) - mots(parties.joinToString(" "))).isNotEmpty()
        return if (inedite && !complete(parties)) parties + repetition else parties
    }

    private fun mots(texte: String): Set<String> =
        texte.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filterTo(mutableSetOf()) { it.isNotEmpty() }

    /** Adresse sur une ligne : rue, code postal et commune, région, pays ; la boîte postale et le complément d'abord. */
    fun lisible(texte: String): String {
        val parties = parties(texte)
        return (parties.take(VILLE) + commune(parties) + parties[REGION] + parties[PAYS])
            .filter { it.isNotEmpty() }.joinToString(", ")
    }

    /** Code postal et commune. */
    fun commune(parties: List<String>): String =
        listOf(parties[CODE_POSTAL], parties[VILLE]).filter { it.isNotEmpty() }.joinToString(" ")

    /** [texte] sans la première apparition de [partie] en mots entiers ; null si elle n'y est pas. */
    private fun sans(texte: String, partie: String): String? {
        var place = texte.indexOf(partie, ignoreCase = true)
        while (place >= 0) {
            val fin = place + partie.length
            val entiere = texte.getOrNull(place - 1)?.isLetterOrDigit() != true && texte.getOrNull(fin)?.isLetterOrDigit() != true
            if (entiere) return texte.replaceRange(place, fin, " ")
            place = texte.indexOf(partie, place + 1, ignoreCase = true)
        }
        return null
    }
}
