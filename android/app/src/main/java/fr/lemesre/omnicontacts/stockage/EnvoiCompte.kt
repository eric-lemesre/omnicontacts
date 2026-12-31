// Contacts d'un compte que son application n'a pas encore remis au serveur :
// ils n'existent alors que sur ce téléphone.
// [impl->req~contacts-jamais-envoyes~1]
package fr.lemesre.omnicontacts.stockage

/** Contacts d'un compte, et ceux d'entre eux que le serveur n'a jamais reçus. */
data class EnvoiCompte(val contacts: Int, val jamaisEnvoyes: Int) {
    /** Le compte n'a rien envoyé du tout : sa synchronisation ne marche sans doute pas. */
    val aucunEnvoye: Boolean get() = contacts > 0 && jamaisEnvoyes == contacts

    /** Ce qu'il faut en dire ; null si tout est parti. */
    val alerte: String?
        get() = when {
            jamaisEnvoyes == 0 -> null
            aucunEnvoye && contacts == 1 -> "Le seul contact de ce compte n'a jamais été envoyé au serveur : il n'existe que sur ce téléphone."
            aucunEnvoye -> "Aucun des $contacts contacts de ce compte n'a été envoyé au serveur : ils n'existent que sur ce téléphone."
            jamaisEnvoyes == 1 -> "1 contact attend encore d'être envoyé au serveur."
            else -> "$jamaisEnvoyes contacts attendent encore d'être envoyés au serveur."
        }

    companion object {
        /**
         * Un contact modifié ici et sans identifiant de serveur n'est jamais
         * parti ; sans l'un des deux signes, rien ne permet de le dire.
         */
        fun compter(contacts: Iterable<Pair<Boolean, String?>>): EnvoiCompte =
            EnvoiCompte(contacts.count(), contacts.count { (modifie, identifiant) -> modifie && identifiant.isNullOrEmpty() })
    }
}
