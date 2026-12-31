// Suivi des groupes de Google et d'un carnet : relier le service, choisir les
// groupes, relire. Seuls les groupes en sont pris, et rien n'y est écrit.
// [impl->req~groupes-suivis~1]
package fr.lemesre.omnicontacts.ui

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.BilanGroupesFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.GroupeLuFfi
import fr.lemesre.omnicontacts.coeur.PorteeGoogleFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.sources.ServiceGroupes
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

private const val A_RELIER = "L'accès est à redonner : reliez ce service de nouveau."

/** Ce qu'a changé une relecture, en une phrase. */
fun resume(bilan: BilanGroupesFfi): String {
    val gestes = listOfNotNull(
        bilan.ajoutes.toInt().takeIf { it > 0 }?.let { if (it == 1) "1 contact rangé" else "$it contacts rangés" },
        bilan.retires.toInt().takeIf { it > 0 }?.let { if (it == 1) "1 contact sorti d'un groupe" else "$it contacts sortis d'un groupe" },
    )
    return if (gestes.isEmpty()) "Rien n'a changé" else gestes.joinToString(", ")
}

@Composable
fun EcranGroupesSuivis(app: OmniContactsApp, retour: () -> Unit) {
    var relier by rememberSaveable { mutableStateOf<ServiceGroupes?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf<String?>(null) }
    var aChoisir by remember { mutableStateOf<Pair<ServiceGroupes, List<GroupeLuFfi>>?>(null) }
    // Les réglages ne s'observent pas : ce compteur les fait relire.
    var tour by remember { mutableIntStateOf(0) }
    val portee = rememberCoroutineScope()
    val suivis = app.groupesSuivis

    fun etape(titre: String, action: suspend () -> Unit) {
        if (enCours != null) return
        message = null
        enCours = titre
        portee.launch {
            try {
                action()
            } catch (_: ErreurFfi.Autorisation) {
                message = A_RELIER
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            } catch (_: GeneralSecurityException) {
                message = A_RELIER
            } finally {
                enCours = null
                tour++
            }
        }
    }
    fun choisir(service: ServiceGroupes) = etape("Lecture des groupes…") {
        val lus = horsInterface { suivis.groupes(service) }
        if (lus == null) message = A_RELIER else if (lus.isEmpty()) message = "Aucun groupe chez ce service." else aChoisir = service to lus
    }
    fun relire(service: ServiceGroupes) = etape("Relecture…") {
        val bilan = horsInterface { suivis.relire(service) }
        message = bilan?.let(::resume) ?: A_RELIER
        if (bilan != null) {
            app.fichesArrivees()
            Compte.synchroniser()
        }
    }
    // Google rend la main par le navigateur : le choix suit dès qu'il est relié.
    LaunchedEffect(app.connexionGoogle.enAttente) {
        val google = ServiceGroupes.GOOGLE
        if (!app.connexionGoogle.enAttente && relier == google && suivis.compte(google) != null) {
            relier = null
            if (suivis.ecartes(google) == null) choisir(google) else tour++
        }
    }

    when (relier) {
        ServiceGroupes.GOOGLE -> {
            Cadre(titre = "Groupes de Google", retour = { relier = null }, panneau = false) {
                Blocs {
                    Aide("OmniContacts demande à lire vos contacts et leurs libellés, sans pouvoir les modifier. L'API « People » doit être activée dans votre console Google Cloud.")
                    SectionGoogle(app, PorteeGoogleFfi.LIBELLES)
                }
            }
            return
        }
        ServiceGroupes.CARNET -> {
            EcranAjoutCarnet(app, retour = { relier = null }) { nom, carnet, utilisateur, motDePasse ->
                horsInterface { suivis.relierCarnet(nom, carnet, utilisateur, motDePasse) }
                relier = null
                choisir(ServiceGroupes.CARNET)
            }
            return
        }
        null -> Unit
    }

    Cadre(titre = "Groupes suivis", retour = retour, panneau = false) {
        Blocs {
            message?.let { Aide(it) }
            enCours?.let { Aide(it) }
            Aide("Les applications de compte gardent leurs groupes pour elles. Relié ici, un service est relu chaque jour : ce qui y change est repris, et ce que vous changez dans OmniContacts reste.")
            ServiceGroupes.entries.forEach { service ->
                val compte = remember(tour, enCours) { suivis.compte(service) }
                TitreBloc(service.libelle)
                Bloc {
                    if (compte == null) {
                        LigneReglage("Relier", "Seuls les groupes en seront lus") { relier = service }
                    } else {
                        val relu = suivis.derniere(service)?.let {
                            "Relu ${DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)}"
                        }
                        app.echecs[nomDeSuivi(service)]?.let { Refus(it) }
                        LigneReglage(compte, relu ?: "Choisissez les groupes à suivre") { choisir(service) }
                        Filet()
                        if (suivis.ecartes(service) != null) {
                            LigneAction("Relire maintenant", Icones.Synchroniser) { relire(service) }
                            Filet()
                        }
                        LigneReglage("Relier de nouveau") { relier = service }
                        Filet()
                        LigneReglage("Ne plus suivre", "Efface l'accès ; vos contacts gardent leurs groupes") {
                            etape("Oubli…") { horsInterface { suivis.oublier(service) } }
                        }
                    }
                }
            }
        }
    }
    aChoisir?.let { (service, lus) ->
        ChoixDesGroupes(lus, suivis.ecartes(service).orEmpty(), onAnnuler = { aChoisir = null }) { ecartes ->
            aChoisir = null
            suivis.choisir(service, ecartes)
            relire(service)
        }
    }
}

/** Nom sous lequel se signale l'échec d'un suivi. */
fun nomDeSuivi(service: ServiceGroupes): String = "Groupes – ${service.libelle}"

/** Groupes d'un service, à cocher ; un nouveau groupe se suivra de lui-même. */
@Composable
private fun ChoixDesGroupes(lus: List<GroupeLuFfi>, deja: Set<String>, onAnnuler: () -> Unit, onValider: (Set<String>) -> Unit) {
    var ecartes by remember { mutableStateOf(deja) }
    EcranSaisie(
        titre = "Groupes à suivre",
        valide = true,
        modifiee = ecartes != deja,
        onAnnuler = onAnnuler,
        action = "Suivre",
        onValider = { onValider(ecartes) },
    ) {
        Aide("Un groupe décoché n'est plus suivi ; ceux que vous créerez plus tard chez ce service le seront.")
        Bloc {
            lus.forEach { groupe ->
                LigneCase("${groupe.chemin.replace("/", " › ")} — ${precision(groupe)}", groupe.chemin !in ecartes) { voulu ->
                    ecartes = if (voulu) ecartes - groupe.chemin else ecartes + groupe.chemin
                }
            }
        }
    }
}
