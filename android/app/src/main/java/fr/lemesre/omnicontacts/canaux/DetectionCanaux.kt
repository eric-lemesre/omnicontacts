// Détection des messageries : celles qui sont installées déclarent leurs
// contacts dans Android ; on rapproche leurs numéros de ceux d'une fiche
// pour montrer ces canaux à côté du numéro, sans les enregistrer. Le
// rapprochement est du code pur, éprouvé sur la JVM.
// [impl->req~detection-assistee-canaux~2]
package fr.lemesre.omnicontacts.canaux

import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi

/** Contact déclaré par une messagerie : son code de canal et ses numéros. */
data class Declaration(val code: String, val numeros: List<String>)

object DetectionCanaux {
    /** Type MIME des lignes de contact des messageries reconnues, et leur code de canal. */
    val MESSAGERIES = mapOf(
        "vnd.android.cursor.item/vnd.com.whatsapp.profile" to "whatsapp",
        "vnd.android.cursor.item/vnd.org.thoughtcrime.securesms.contact" to "signal",
        "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile" to "telegram",
    )

    private val LIBELLES = mapOf("whatsapp" to "WhatsApp", "signal" to "Signal", "telegram" to "Telegram")

    /**
     * Canaux détectés d'une fiche : chaque messagerie qui a déclaré un de
     * ses numéros, et qu'elle n'a pas encore pour ce numéro. Rien n'est
     * enregistré : `declare` y est faux.
     */
    fun detectes(fiche: FicheFfi, declarations: List<Declaration>): List<CanalFfi> {
        val numeros = fiche.champs
            .filter { it.champ == ChampFfi.TELEPHONE }
            .flatMap { it.valeurs }
            .map { it.texte }
        val deja = fiche.canaux.map { it.cle }.toSet()
        return declarations.flatMap { declaration ->
            val declares = declaration.numeros.map { ActionsCanaux.numero(it) }.toSet()
            numeros.filter { ActionsCanaux.numero(it) in declares }.map { numero ->
                CanalFfi(
                    cle = "${declaration.code}:${ActionsCanaux.numero(numero)}",
                    code = declaration.code,
                    libelle = LIBELLES[declaration.code] ?: declaration.code,
                    identifiant = numero,
                    note = null,
                    declare = false,
                    preferePro = false,
                    preferePerso = false,
                )
            }
        }.filter { it.cle !in deja }.distinctBy { it.cle }.sortedBy { LIBELLES.keys.indexOf(it.code) }
    }

    /** Vrai si le canal est une messagerie montrée sans être enregistrée. */
    fun estDetecte(canal: CanalFfi): Boolean = canal.code in LIBELLES && !canal.declare

    /**
     * Canaux réunis par coordonnée, dans leur ordre : un même numéro n'a
     * qu'une ligne, quelle que soit la façon dont chaque canal l'écrit.
     */
    fun parCoordonnee(canaux: List<CanalFfi>): List<List<CanalFfi>> = canaux.groupBy { canal ->
        val identifiant = canal.identifiant.trim()
        when {
            // Un compte fait de chiffres n'est pas un numéro de téléphone.
            Plateformes.de(canal.code) != null -> "compte:$identifiant"
            Numeros.estNumero(identifiant) -> ActionsCanaux.numero(identifiant)
            else -> identifiant
        }
    }.values.toList()

    /** Numéro porté par l'identifiant WhatsApp (`33612345678@s.whatsapp.net`), s'il y en a un. */
    fun numeroWhatsApp(identifiant: String): String? =
        identifiant.substringBefore('@').filter { it.isDigit() }.takeIf { it.length >= 6 }?.let { "+$it" }
}
