// Paramètres : tous les réglages, par thème, et une recherche qui descend
// jusqu'à chaque option de leurs écrans.
// [impl->req~parametres-reunis~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Écran de réglages : son thème, ce qu'il règle, et les autres mots qui y mènent. */
data class Parametre(val theme: String, val titre: String, val precision: String, val ecran: Ecran, val options: List<Option>)

/** Option d'un écran de réglages ; [synonymes] : des mots que l'écran n'écrit pas, mais que l'on cherche. */
data class Option(val nom: String, val synonymes: String = "")

/** Réglage trouvé : l'écran entier, ou l'une de ses options, dite dans [precision]. */
data class Trouve(val titre: String, val precision: String, val ecran: Ecran)

/** Tous les réglages. Une option ajoutée à un écran s'ajoute aussi ici, pour qu'on la trouve. */
val PARAMETRES: List<Parametre> = listOf(
    Parametre(
        "Présentation", "Affichage", "Thème, noms, numéros, relations de l'accueil", Ecran.Noms,
        listOf(
            Option("Thème", "clair sombre nuit noir couleur"),
            Option("Afficher les noms", "ordre prénom"),
            Option("Écrire les noms en", "casse majuscules minuscules propre"),
            Option("Trier les contacts par", "tri ordre alphabétique nom prénom groupe relation société"),
            Option("Relations à montrer sous votre profil", "catégories famille amis santé travail proches accueil"),
            Option("Relations dans une fiche", "catégories replier déplier masquer famille amis santé travail"),
            Option("Afficher les numéros", "téléphone international local national saisi +33 indicatif format"),
            Option("Espaces entre les chiffres", "numéros téléphone"),
            Option("Drapeau du pays devant l'indicatif"),
        ),
    ),
    Parametre(
        "Présentation", "Balayer un contact", "Appel ou message d'un glissement", Ecran.Gestes,
        listOf(Option("Vers la droite", "geste glisser appeler message"), Option("Vers la gauche", "geste glisser appeler message")),
    ),
    Parametre(
        "Présentation", "Groupes", "Créer, remplir, renommer, supprimer", Ecran.Groupes,
        listOf(Option("Nouveau groupe", "ajouter créer"), Option("Contacts d'un groupe", "membres ajouter retirer personnes"), Option("Suivre ceux de Google ou de Murena", "libellés synchroniser carnet")),
    ),
    Parametre(
        "Rappels", "Rappels d'anniversaire", "Qui, quand, à l'avance", Ecran.Rappels,
        listOf(
            Option("Me rappeler les anniversaires", "notification activer gâteau"),
            Option("Qui rappeler", "favoris relations famille groupes tout le monde"),
            Option("Personnes, une par une", "ajouter enlever"),
            Option("Heure du rappel", "notification"),
            Option("Prévenir aussi à l'avance", "jours avant veille"),
            Option("Aussi les fêtes, mariages et autres dates"),
            Option("Signes astrologique et chinois", "zodiaque horoscope"),
        ),
    ),
    Parametre(
        "Comptes et données", "Sources", "Comptes du téléphone et carnets", Ecran.Sources,
        listOf(
            Option("Ajouter un carnet", "carddav compte fournisseur google murena nextcloud"),
            Option("Synchroniser maintenant", "synchronisation actualiser"),
            Option("Contacts du téléphone", "importer import"),
            Option("Carte SIM"),
        ),
    ),
    Parametre(
        "Comptes et données", "Importer et exporter", "Tous les contacts dans un fichier vCard", Ecran.FichierContacts,
        listOf(Option("Exporter tous les contacts", "vcf vcard fichier transférer sauvegarder"), Option("Importer un fichier vCard", "vcf vcard restaurer")),
    ),
    Parametre("Comptes et données", "Doublons / fusions", "Fiches à réunir, valeurs à départager", Ecran.Decisions, listOf(Option("Fiches à réunir", "doublons fusion conflits décisions"))),
    Parametre(
        "Comptes et données", "Annuaires de clés", "Où chercher les clés de chiffrement", Ecran.AnnuairesCles,
        listOf(Option("Clés publiques", "openpgp pgp gpg chiffrement clef github")),
    ),
    Parametre(
        "Comptes et données", "Photos manquantes", "Une personne après l'autre, chez LinkedIn, Facebook…", Ecran.PhotosManquantes,
        listOf(Option("Contacts sans photo", "portrait image linkedin facebook google immich synology partager")),
    ),
    Parametre(
        "Comptes et données", "Immich", "Assistant : visages nommés de votre photothèque", Ecran.Immich,
        listOf(Option("Serveur et clé Immich", "photo portrait phototheque visage")),
    ),
    Parametre(
        "Comptes et données", "Google Photos", "Assistant : y prendre les photos manquantes", Ecran.GooglePhotos,
        listOf(Option("Photos de Google", "photo portrait image")),
    ),
    Parametre(
        "Comptes et données", "LinkedIn", "Assistant : reprendre les profils de vos relations", Ecran.LinkedIn,
        listOf(Option("Relations LinkedIn", "photo portrait profil importer")),
    ),
    Parametre(
        "Comptes et données", "Photos en ligne", "Services publics : Gravatar, GitHub…", Ecran.RecherchePhotos(null),
        listOf(Option("Choisir les services", "portrait image gravatar")),
    ),
    Parametre(
        "Comptes et données", "Sauvegarde", "Copie chiffrée et restauration", Ecran.Sauvegarde,
        listOf(Option("Sauvegarde automatique", "dossier mot de passe exporter"), Option("Restaurer une sauvegarde", "restauration importer récupérer")),
    ),
    Parametre(
        "Comptes et données", "Protection", "Verrouillage et captures d'écran", Ecran.Protection,
        listOf(Option("Verrouiller l'application", "empreinte visage code biométrie sécurité"), Option("Interdire les captures d'écran", "copie écran confidentialité")),
    ),
    Parametre("Comptes et données", "Archives", "Contacts gardés hors de la liste", Ecran.Archives, listOf(Option("Contacts archivés", "cachés masqués rangés"))),
    Parametre("Comptes et données", "Modifications récentes", "Voir et annuler, pendant trente jours", Ecran.Modifications(null), listOf(Option("Annuler une modification", "historique défaire rétablir revenir en arrière"))),
    Parametre("Comptes et données", "Corbeille", "Contacts supprimés", Ecran.Corbeille, listOf(Option("Vider la corbeille", "restaurer supprimés effacer"))),
)

/**
 * Réglages où chaque mot cherché commence un mot, accents et casse à part :
 * les écrans d'abord, puis leurs options, chacune sous le nom de son écran.
 */
fun chercherParametres(recherche: String): List<Trouve> {
    val cherches = mots(recherche).ifEmpty { return emptyList() }
    fun repond(vararg textes: String): Boolean {
        val presents = textes.flatMap(::mots)
        return cherches.all { debut -> presents.any { it.startsWith(debut) } }
    }
    val ecrans = PARAMETRES.filter { repond(it.titre, it.precision) }.map { Trouve(it.titre, it.precision, it.ecran) }
    val options = PARAMETRES.flatMap { parametre ->
        parametre.options.filter { repond(it.nom, it.synonymes) }.map { Trouve(it.nom, parametre.titre, parametre.ecran) }
    }
    return ecrans + options
}

@Composable
fun EcranParametres(ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var recherche by rememberSaveable { mutableStateOf("") }
    Cadre(titre = "Paramètres", retour = retour, panneau = false) {
        Blocs {
            Bloc { ChampBloc(recherche, "Rechercher un réglage") { recherche = it } }
            if (recherche.isBlank()) {
                PARAMETRES.groupBy { it.theme }.forEach { (theme, siens) ->
                    TitreBloc(theme)
                    Lignes(siens.map { Trouve(it.titre, it.precision, it.ecran) }, ouvrir)
                }
            } else {
                val trouves = chercherParametres(recherche)
                if (trouves.isEmpty()) Aide("Aucun réglage de ce nom.") else Lignes(trouves, ouvrir)
            }
        }
    }
}

@Composable
private fun Lignes(reglages: List<Trouve>, ouvrir: (Ecran) -> Unit) = Bloc {
    reglages.forEachIndexed { rang, reglage ->
        if (rang > 0) Filet()
        LigneReglage(reglage.titre, reglage.precision) { ouvrir(reglage.ecran) }
    }
}
