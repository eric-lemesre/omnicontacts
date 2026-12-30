// Immich : relier sa photothèque, puis proposer les visages nommés aux contacts.
// [impl->req~visages-d-immich~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.PersonneFfi
import fr.lemesre.omnicontacts.coeur.personnesImmich
import fr.lemesre.omnicontacts.coeur.visageImmich
import fr.lemesre.omnicontacts.photos.Images
import fr.lemesre.omnicontacts.photos.Rapprochement
import fr.lemesre.omnicontacts.photos.rapprocher
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

private const val PROVENANCE = "Immich"

@Composable
fun EcranImmich(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var relie by remember { mutableStateOf(app.immich.adresse) }
    var adresse by rememberSaveable { mutableStateOf(relie.orEmpty()) }
    // Jamais dans l'état sauvegardé, qui sort du processus.
    var cle by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf<String?>(null) }
    var trouvees by remember { mutableStateOf<Rapprochement?>(null) }
    val portee = rememberCoroutineScope()
    val aRevoir = app.recuperation.aRevoir.size

    fun etape(titre: String, action: suspend () -> Unit) {
        if (enCours != null) return
        message = null
        enCours = titre
        portee.launch {
            try {
                action()
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            } catch (_: GeneralSecurityException) {
                message = "La clé enregistrée ne se lit plus : saisissez-la de nouveau"
                app.immich.oublier()
                relie = null
            } finally {
                enCours = null
            }
        }
    }

    Cadre(titre = "Immich", retour = retour, panneau = false) {
        Blocs {
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            enCours?.let { Aide(it) }
            val serveur = relie
            if (serveur == null) {
                Aide(
                    "Dans Immich, ouvrez les réglages de votre compte, « Clés d'API », et créez une clé avec la seule permission " +
                        "« person.read ». Elle ne permet de lire que les noms et les visages.",
                )
                Bloc {
                    ChampBloc(adresse, "Adresse du serveur", clavier = CLAVIER_ADRESSE) { adresse = it }
                }
                ChampMotDePasse(cle, "Clé d'API") { cle = it }
                BoutonPilule("Relier") {
                    etape("Connexion au serveur…") {
                        horsInterface {
                            personnesImmich(adresse, cle)
                            app.immich.enregistrer(adresse.trim(), cle)
                        }
                        cle = ""
                        relie = app.immich.adresse
                    }
                }
                Aide("La clé est chiffrée sur ce téléphone. Une adresse en http:// n'est admise que sur le réseau de la maison, où elle circule en clair.")
            } else {
                Bloc {
                    LigneReglage("Chercher les visages", "Les noms se comparent sur ce téléphone, rien n'est envoyé à $serveur") {
                        etape("Lecture des personnes…") {
                            trouvees = horsInterface {
                                val lues = personnesImmich(serveur, app.immich.cle().orEmpty())
                                val illustrees = app.photos.illustrees(app.synchronisations)
                                val rapprochees = rapprocher(lues, app.coeur.fiches())
                                rapprochees.copy(surs = rapprochees.surs.filterValues { it.id !in illustrees })
                            }
                        }
                    }
                    Filet()
                    LigneReglage("Ne plus utiliser Immich", "Efface l'adresse et la clé de ce téléphone") {
                        app.immich.oublier()
                        trouvees = null
                        relie = null
                    }
                }
                trouvees?.let { resultat ->
                    Resultat(resultat, onProposer = {
                        etape("Lecture des visages…") {
                            val proposees = horsInterface {
                                val secret = app.immich.cle().orEmpty()
                                resultat.surs.count { (personne, fiche) -> app.recuperation.proposer(fiche.id, visageImmich(serveur, secret, personne.id), PROVENANCE) }
                            }
                            trouvees = resultat.copy(surs = emptyMap())
                            if (proposees > 0) ouvrir(Ecran.RevuePhotos) else message = "Ces photos sont déjà connues"
                        }
                    }) { personne ->
                        etape("Lecture du visage…") {
                            val fichier = horsInterface {
                                Images.nouveau(app).apply { writeBytes(visageImmich(serveur, app.immich.cle().orEmpty(), personne.id)) }
                            }
                            ouvrir(Ecran.Destinataire(fichier.path, personne.nom))
                        }
                    }
                }
            }
            if (aRevoir > 0) BoutonPilule("Revoir les photos trouvées ($aRevoir)") { ouvrir(Ecran.RevuePhotos) }
        }
    }
}

private val CLAVIER_ADRESSE = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri)

@Composable
private fun Resultat(resultat: Rapprochement, onProposer: () -> Unit, onChoisir: (PersonneFfi) -> Unit) {
    if (resultat.surs.isNotEmpty()) {
        TitreBloc("Contacts sans photo reconnus")
        Bloc {
            resultat.surs.values.forEachIndexed { rang, fiche ->
                if (rang > 0) Filet()
                Text(fiche.nom, Modifier.padding(horizontal = MARGE_CONTENU, vertical = 10.dp), fontSize = 18.sp)
            }
        }
        BoutonPilule("Voir leurs visages (${resultat.surs.size})", onProposer)
    } else {
        Aide("Aucun contact sans photo ne porte exactement le nom d'une personne d'Immich.")
    }
    if (resultat.autres.isNotEmpty()) {
        TitreBloc("Autres personnes nommées")
        Bloc {
            resultat.autres.sortedBy { it.nom.lowercase() }.forEachIndexed { rang, personne ->
                if (rang > 0) Filet()
                LigneReglage(personne.nom, "Choisir le contact") { onChoisir(personne) }
            }
        }
    }
}
