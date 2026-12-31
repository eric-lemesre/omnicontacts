// Écriture vers un compte du téléphone : allumée par l'utilisateur, d'abord
// pour les seuls contacts qu'il désigne ; l'étendre à tous montre avant ce
// qui changerait. Le partage d'un contact se règle depuis ses origines.
// [impl->req~ecriture-vers-les-comptes~1]
// [impl->req~partage-par-contact~1]
package fr.lemesre.omnicontacts.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ApercuEnvoiFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.DirectionFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.PartageFfi
import fr.lemesre.omnicontacts.coeur.PlaceFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.coeur.champsDesComptes
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.stockage.CompteTelephone
import fr.lemesre.omnicontacts.stockage.EnvoiCompte
import fr.lemesre.omnicontacts.stockage.LectureImpossible
import fr.lemesre.omnicontacts.stockage.StockageLocal
import kotlinx.coroutines.launch

val SourceFfi.ecrite: Boolean get() = reglages.direction != DirectionFfi.LECTURE_SEULE

/** Champs d'un partage ; null s'il porte toute la fiche. */
val PartageFfi.champs: Set<ChampFfi>?
    get() = when (this) {
        is PartageFfi.Tout -> null
        is PartageFfi.Champs -> champs.toSet()
    }

/** État d'une source lue sur le téléphone, en une ligne. */
fun etatEcriture(source: SourceFfi): String = when {
    !source.ecrite -> "Lue sur ce téléphone, sans jamais y écrire"
    source.partage.champs?.isEmpty() == true -> "Vos modifications y partent, pour les contacts que vous désignez"
    else -> "Vos modifications y partent, pour tous les contacts"
}

/** Ce que ferait l'écriture, en une phrase. */
fun resume(apercu: ApercuEnvoiFfi): String {
    val gestes = listOfNotNull(
        apercu.modifies.size.takeIf { it > 0 }?.let { pluriel(it, "contact modifié", "contacts modifiés") },
        apercu.crees.toInt().takeIf { it > 0 }?.let { pluriel(it, "contact créé", "contacts créés") },
        apercu.supprimes.toInt().takeIf { it > 0 }?.let { pluriel(it, "contact supprimé", "contacts supprimés") },
    )
    return if (gestes.isEmpty()) "Rien ne changerait dans ce compte aujourd'hui" else gestes.joinToString(", ")
}

private fun pluriel(nombre: Int, un: String, plusieurs: String) = if (nombre == 1) "1 $un" else "$nombre $plusieurs"

/** Champs à cocher parmi ceux que le compte sait recevoir. */
@Composable
fun ChampsPartages(possibles: List<ChampFfi>, choisis: Set<ChampFfi>, changer: (Set<ChampFfi>) -> Unit) = Bloc {
    LigneCase("Tous ces champs", choisis.containsAll(possibles)) { changer(if (it) possibles.toSet() else emptySet()) }
    possibles.forEach { champ ->
        Filet(debut = 56.dp)
        LigneCase(nomCourt(champ), champ in choisis) { changer(if (it) choisis + champ else choisis - champ) }
    }
}

private suspend fun apercevoir(app: OmniContactsApp, contexte: Context, source: SourceFfi, compte: CompteTelephone, partage: PartageFfi) =
    horsInterface { app.coeur.apercuEnvoi(source.id, StockageLocal(contexte.applicationContext).lire(compte), partage) }

@Composable
fun EcranEcriture(app: OmniContactsApp, source: SourceFfi, compte: CompteTelephone, onFermer: () -> Unit, onRegle: suspend () -> Unit) {
    val possibles = remember { champsDesComptes() }
    val initiaux = source.partage.champs ?: possibles.toSet()
    var allumee by remember { mutableStateOf(source.ecrite) }
    var pourTous by remember { mutableStateOf(source.ecrite && initiaux.isNotEmpty()) }
    var champs by remember { mutableStateOf(if (source.ecrite) initiaux else emptySet()) }
    var apercu by remember { mutableStateOf<ApercuEnvoiFfi?>(null) }
    var calcul by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var envoi by remember { mutableStateOf<EnvoiCompte?>(null) }
    val portee = rememberCoroutineScope()
    val contexte = LocalContext.current
    LaunchedEffect(compte) {
        envoi = horsInterface {
            try {
                StockageLocal(contexte.applicationContext).envoi(compte)
            } catch (_: LectureImpossible) {
                null
            } catch (_: SecurityException) {
                null
            }
        }
    }
    val retenus = if (allumee && pourTous) champs else emptySet()
    val change = allumee != source.ecrite || (allumee && retenus != initiaux)
    // Étendre à tous les contacts peut en toucher beaucoup d'un coup.
    val aApercevoir = change && retenus.isNotEmpty()

    fun enregistrer() = portee.launch {
        try {
            horsInterface {
                if (allumee != source.ecrite) app.coeur.ecrireVersLeCompte(source.id, allumee)
                if (allumee) app.coeur.reglerPartage(source.id, PartageFfi.Champs(retenus.toList()))
            }
            if (allumee) Compte.synchroniser()
            onRegle()
        } catch (erreur: ErreurFfi) {
            message = erreur.message
        }
    }

    EcranSaisie(
        titre = "Écrire dans « ${source.nom} »",
        valide = change && !calcul && (!pourTous || !allumee || champs.isNotEmpty()),
        modifiee = change,
        action = if (aApercevoir) "Voir avant" else "Enregistrer",
        message = message,
        onAnnuler = onFermer,
        onValider = {
            if (!aApercevoir) {
                enregistrer()
            } else {
                portee.launch {
                    calcul = true
                    message = null
                    try {
                        apercu = apercevoir(app, contexte, source, compte, PartageFfi.Champs(retenus.toList()))
                    } catch (erreur: ErreurFfi) {
                        message = erreur.message
                    } catch (erreur: LectureImpossible) {
                        message = erreur.message
                    } catch (_: SecurityException) {
                        message = "L'accès aux contacts n'est pas accordé"
                    } finally {
                        calcul = false
                    }
                }
            }
        },
    ) {
        Bloc { LigneCase("Envoyer mes modifications à ce compte", allumee) { allumee = it } }
        Aide(
            "Ce que vous changez dans OmniContacts est alors inscrit dans les contacts de ce compte sur le téléphone, " +
                "et son application l'envoie à son serveur. Les relations, les photos et les clés publiques n'y partent pas.",
        )
        // [impl->req~contacts-jamais-envoyes~1]
        if (envoi?.aucunEnvoye == true && !compte.local) {
            Refus("Ce compte n'a encore rien envoyé à son serveur : ce que vous y écririez resterait sans doute sur ce téléphone.")
        }
        if (allumee) {
            TitreBloc("Quels contacts")
            Bloc {
                LigneOption("Ceux que je désigne", !pourTous) { pourTous = false }
                Filet(debut = 56.dp)
                LigneOption("Tous les contacts de ce compte", pourTous) {
                    pourTous = true
                    if (champs.isEmpty()) champs = possibles.toSet()
                }
            }
            if (pourTous) {
                TitreBloc("Ce qui est envoyé")
                ChampsPartages(possibles, champs) { champs = it }
            } else {
                Aide("Pour désigner un contact : sa fiche, puis « Sources et origine des valeurs ».")
            }
        }
        if (calcul) CircularProgressIndicator(Modifier.padding(18.dp))
    }

    apercu?.let { vu ->
        PleinEcran({ apercu = null }) {
            ApercuEnvoi(source, vu, onFermer = { apercu = null }) {
                apercu = null
                enregistrer()
            }
        }
    }
}

/** Ce qui changerait dans le compte : combien de contacts, quels champs, lesquels. */
@Composable
private fun ApercuEnvoi(source: SourceFfi, apercu: ApercuEnvoiFfi, onFermer: () -> Unit, onConfirmer: () -> Unit) {
    var sur by remember { mutableStateOf(false) }
    Cadre(titre = "Avant d'écrire dans « ${source.nom} »", retour = onFermer, panneau = false) {
        Blocs {
            Bloc { Text(resume(apercu), Modifier.padding(MARGE_CONTENU), fontSize = 18.sp) }
            if (apercu.champs.isNotEmpty()) {
                TitreBloc("Champs touchés")
                Bloc {
                    apercu.champs.entries.sortedByDescending { it.value }.forEachIndexed { rang, (champ, nombre) ->
                        if (rang > 0) Filet()
                        Column(Modifier.padding(horizontal = MARGE_CONTENU, vertical = 7.dp)) {
                            Text(nomCourt(champ), fontSize = 17.sp)
                            Text(
                                pluriel(nombre.toInt(), "contact", "contacts"),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (apercu.modifies.isNotEmpty()) {
                TitreBloc("Contacts modifiés")
                Bloc {
                    apercu.modifies.take(MONTRES).forEachIndexed { rang, fiche ->
                        if (rang > 0) Filet()
                        Text(fiche.nom, Modifier.padding(horizontal = MARGE_CONTENU, vertical = 10.dp), fontSize = 17.sp)
                    }
                }
                (apercu.modifies.size - MONTRES).takeIf { it > 0 }?.let { Aide("Et ${pluriel(it, "autre", "autres")}.") }
            }
            BoutonPilule("Écrire dans ce compte") { sur = true }
        }
    }
    if (sur) {
        Confirmation(
            "Écrire dans « ${source.nom} » ?",
            "${resume(apercu)}. Les changements partent à la prochaine synchronisation ; les suivants partiront d'eux-mêmes.",
            "Écrire",
            onFermer = { sur = false },
            onConfirmer = onConfirmer,
        )
    }
}

/** Contacts nommés dans l'aperçu ; les autres sont comptés. */
private const val MONTRES = 100

/** État d'un contact dans une source, en une ligne ; null s'il n'y a rien à en dire ni à y faire. */
fun etatPlace(place: PlaceFfi): String? {
    val partage = place.partage ?: place.source.partage
    return when {
        !place.liee -> if (place.ecrite) "Pas dans ce compte : toucher pour l'y ajouter" else null
        !place.ecrite -> "Lu seulement"
        partage.champs == null -> "Reçoit toute la fiche"
        partage.champs.orEmpty().isEmpty() -> "Ne reçoit rien : toucher pour choisir"
        else -> "Reçoit : " + partage.champs.orEmpty().sortedBy { it.ordinal }.joinToString { nomCourt(it) }
    }
}

/** Partage d'un contact avec une source où il est. */
@Composable
fun EcranPartage(app: OmniContactsApp, fiche: FicheFfi, place: PlaceFfi, onFermer: () -> Unit, onRegle: suspend () -> Unit) {
    val duTelephone = app.configurations.lueSurLeTelephone(place.source.id)
    val possibles = remember { if (duTelephone) champsDesComptes() else ChampFfi.entries }
    val defaut = place.source.partage.champs ?: possibles.toSet()
    var propre by remember { mutableStateOf(place.partage != null) }
    val initiaux = place.partage?.let { it.champs ?: possibles.toSet() } ?: defaut
    var champs by remember { mutableStateOf(initiaux) }
    var retrait by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()

    fun agir(action: () -> Unit) = portee.launch {
        try {
            horsInterface(action)
            Compte.synchroniser()
            onRegle()
        } catch (erreur: ErreurFfi) {
            message = erreur.message
        }
    }

    EcranSaisie(
        titre = "${fiche.nom} dans « ${place.source.nom} »",
        valide = true,
        modifiee = propre != (place.partage != null) || (propre && champs != initiaux),
        message = message,
        onAnnuler = onFermer,
        onValider = {
            // Tout cocher pour un carnet CardDAV envoie aussi la photo et ce que l'application ajoutera.
            val entier = !duTelephone && champs.containsAll(possibles)
            val partage = if (entier) PartageFfi.Tout else PartageFfi.Champs(champs.toList())
            agir { app.coeur.partagerFiche(fiche.id, place.source.id, partage.takeIf { propre }) }
        },
    ) {
        Bloc {
            LigneOption(if (defaut.isEmpty()) "Ne rien envoyer (réglage du compte)" else "Comme réglé pour ce compte", !propre) { propre = false }
            Filet(debut = 56.dp)
            LigneOption("Choisir pour ce contact", propre) {
                propre = true
                if (champs.isEmpty()) champs = possibles.toSet()
            }
        }
        if (propre) {
            TitreBloc("Ce qui est envoyé")
            ChampsPartages(possibles, champs) { champs = it }
        }
        Bloc { LigneAction("Retirer de ce compte", Icones.Corbeille) { retrait = true } }
        Aide("La fiche reste dans OmniContacts et dans ses autres comptes.")
    }
    if (retrait) {
        Confirmation(
            "Retirer de « ${place.source.nom} » ?",
            "Le contact y sera supprimé à la prochaine synchronisation. Il reste dans OmniContacts.",
            "Retirer",
            onFermer = { retrait = false },
            retrait = true,
        ) { agir { app.coeur.retirerDeLaSource(fiche.id, place.source.id) } }
    }
}
