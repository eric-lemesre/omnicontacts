// Adaptateur de synchronisation du compte d'OmniContacts : chaque source est
// synchronisée directement avec son serveur (Google sous jeton OAuth), la
// carte SIM et les comptes du téléphone relus, puis le référentiel est publié
// dans les contacts Android sous le seul compte de l'application.
// [impl->req~synchronisation-directe~1]
// [impl->req~source-sim-lecture-seule~1]
// [impl->req~source-google~1]
package fr.lemesre.omnicontacts.synchro

import android.accounts.Account
import android.app.Service
import android.content.AbstractThreadedSyncAdapter
import android.content.ContentProviderClient
import android.content.Context
import android.content.Intent
import android.content.OperationApplicationException
import android.content.SyncResult
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DirectionFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.stockage.CarteSim
import fr.lemesre.omnicontacts.stockage.CompteTelephone
import fr.lemesre.omnicontacts.stockage.ComptesTelephone
import fr.lemesre.omnicontacts.stockage.EcrivainCompte
import fr.lemesre.omnicontacts.stockage.LectureImpossible
import fr.lemesre.omnicontacts.stockage.StockageLocal
import fr.lemesre.omnicontacts.ui.nomDeSuivi
import java.security.GeneralSecurityException
import kotlin.concurrent.withLock

class AdaptateurSynchro(context: Context) : AbstractThreadedSyncAdapter(context, true, false) {
    override fun onPerformSync(
        account: Account,
        extras: Bundle,
        authority: String,
        provider: ContentProviderClient,
        syncResult: SyncResult,
    ) {
        val app = context.applicationContext as OmniContactsApp
        app.debuterSynchronisation()
        try {
            app.verrouSynchro.withLock { synchroniser(app, account, provider, syncResult) }
        } finally {
            app.terminerSynchronisation()
        }
    }

    private fun synchroniser(
        app: OmniContactsApp,
        account: Account,
        provider: ContentProviderClient,
        syncResult: SyncResult,
    ) {
        val coeur = app.coeur
        for (source in app.configurations.sansSecret(coeur.sources())) {
            syncResult.stats.numAuthExceptions++
            app.signaler(source.nom, "mot de passe ou autorisation à redonner")
        }
        for (source in app.configurations.toutes(coeur.sources())) {
            try {
                val bilan = coeur.synchroniserCarddav(source.id, source.carnet, source.utilisateur, source.motDePasse())
                syncResult.stats.numUpdates += bilan.ecrites.toLong()
                syncResult.stats.numDeletes += bilan.supprimees.toLong()
                syncResult.stats.numSkippedEntries += bilan.refusees.toLong()
            } catch (erreur: ErreurFfi.Autorisation) {
                syncResult.stats.numAuthExceptions++
                app.signaler(source.nom, "le serveur refuse l'identifiant ou le mot de passe : les ressaisir par « Identifiants »")
            } catch (erreur: ErreurFfi) {
                // L'échec d'une source n'arrête pas les autres ; le message
                // ne porte ni identifiant ni mot de passe.
                syncResult.stats.numIoExceptions++
                app.signaler(source.nom, erreur.message.orEmpty())
            } catch (erreur: GeneralSecurityException) {
                // Clé du coffre perdue (réinstallation, ADR-0010) : le mot de
                // passe est à ressaisir.
                syncResult.stats.numAuthExceptions++
                app.signaler(source.nom, "mot de passe à ressaisir (${erreur.javaClass.simpleName})")
            }
        }
        for (source in app.configurations.toutesGoogle(coeur.sources())) {
            try {
                val bilan = coeur.synchroniserGoogle(source.id, source.adresse, source.client.ouvrir(), source.renouvellement())
                syncResult.stats.numUpdates += bilan.ecrites.toLong()
                syncResult.stats.numDeletes += bilan.supprimees.toLong()
                syncResult.stats.numSkippedEntries += bilan.refusees.toLong()
            } catch (erreur: ErreurFfi.Autorisation) {
                // Jeton révoqué ou expiré : rien n'a été modifié, il faut
                // autoriser à nouveau depuis l'écran des sources (ADR-0017).
                syncResult.stats.numAuthExceptions++
                app.signaler(source.nom, "autorisation à renouveler : reconnecter le compte Google")
            } catch (erreur: ErreurFfi) {
                syncResult.stats.numIoExceptions++
                app.signaler(source.nom, erreur.message.orEmpty())
            } catch (erreur: GeneralSecurityException) {
                syncResult.stats.numAuthExceptions++
                app.signaler(source.nom, "autorisation à renouveler (${erreur.javaClass.simpleName})")
            }
        }
        app.configurations.sourceSim?.let { sim ->
            // La SIM est relue, jamais écrite (ADR-0016) ; sans annuaire
            // lisible, elle est sautée plutôt que vidée.
            try {
                CarteSim(context).lire()?.let { entrees ->
                    val bilan = coeur.importer(sim, entrees)
                    syncResult.stats.numSkippedEntries += bilan.illisibles.toLong()
                }
            } catch (erreur: ErreurFfi) {
                syncResult.stats.numIoExceptions++
                app.signaler("Carte SIM", erreur.message.orEmpty())
            } catch (erreur: SecurityException) {
                syncResult.stats.numAuthExceptions++
                app.signaler("Carte SIM", "accès non accordé (${erreur.javaClass.simpleName})")
            }
        }
        lireComptes(app, syncResult)
        suivreGroupes(app, syncResult)
        val fiches = coeur.fichesCompletes()
        try {
            val (ecrits, retires) = EcrivainContacts(provider, account, coeur::imagePhoto).publier(fiches)
            syncResult.stats.numInserts += ecrits.toLong()
            syncResult.stats.numDeletes += retires.toLong()
        } catch (erreur: SecurityException) {
            // Accès aux contacts non accordé : la publication attend la
            // permission, le référentiel reste synchronisé.
            syncResult.databaseError = true
            app.signaler("Contacts du téléphone", "accès non accordé (${erreur.javaClass.simpleName})")
        } catch (erreur: OperationApplicationException) {
            syncResult.databaseError = true
            app.signaler("Contacts du téléphone", erreur.message.orEmpty())
        } catch (erreur: RemoteException) {
            syncResult.databaseError = true
            app.signaler("Contacts du téléphone", erreur.message.orEmpty())
        }
    }

    /** Reprend les comptes du téléphone, chacun seulement s'il a changé depuis son dernier import. */
    // [impl->req~comptes-du-telephone~2]
    private fun lireComptes(app: OmniContactsApp, syncResult: SyncResult) {
        val stockage = StockageLocal(context)
        val comptes = try {
            ComptesTelephone(context).lister()
        } catch (_: SecurityException) {
            // La publication qui suit signale la permission manquante.
            return
        }
        for (compte in comptes) {
            try {
                val source = app.configurations.sourceDuCompte(compte, app.coeur::ajouterSourceImport) ?: continue
                if (app.coeur.sources().any { it.id == source && it.reglages.direction != DirectionFfi.LECTURE_SEULE }) {
                    ecrireCompte(app, stockage, compte, source, syncResult)
                    continue
                }
                // Relevé avant la lecture : un changement survenu pendant sera relu.
                val etat = stockage.etat(compte)
                if (app.comptesLus.inchange(source, etat)) continue
                val bilan = app.coeur.importer(source, stockage.lire(compte))
                app.comptesLus.retenir(source, etat)
                syncResult.stats.numSkippedEntries += bilan.illisibles.toLong()
                app.fichesArrivees()
            } catch (erreur: ErreurFfi) {
                syncResult.stats.numIoExceptions++
                app.signaler(compte.libelle, erreur.message.orEmpty())
            } catch (erreur: LectureImpossible) {
                // Rien n'est importé : la synchronisation suivante relira.
                syncResult.stats.numIoExceptions++
                app.signaler(compte.libelle, erreur.message.orEmpty())
            } catch (_: SecurityException) {
                // Permission retirée entre-temps ; la publication la signale.
                return
            }
        }
    }
}

/** Reporte les groupes des services dont la relecture du jour est due. */
// [impl->req~groupes-suivis~1]
private fun suivreGroupes(app: OmniContactsApp, syncResult: SyncResult) {
    for (service in app.groupesSuivis.dus(System.currentTimeMillis())) {
        val echec = try {
            if (app.groupesSuivis.relire(service) == null) "accès à redonner, par « Relier de nouveau »" else null
        } catch (_: ErreurFfi.Autorisation) {
            "accès refusé : à redonner, par « Relier de nouveau »"
        } catch (erreur: ErreurFfi) {
            erreur.message.orEmpty()
        } catch (_: GeneralSecurityException) {
            "accès à redonner, par « Relier de nouveau »"
        }
        if (echec == null) {
            app.fichesArrivees()
        } else {
            syncResult.stats.numIoExceptions++
            app.signaler(nomDeSuivi(service), echec)
        }
    }
}

/** Relit un compte où l'utilisateur écrit, et lui envoie ce qui a changé ici. */
// [impl->req~ecriture-vers-les-comptes~1]
private fun ecrireCompte(app: OmniContactsApp, stockage: StockageLocal, compte: CompteTelephone, source: String, syncResult: SyncResult) {
    val versions = stockage.versions(compte)
    val ecrivain = EcrivainCompte(app.contentResolver, stockage, compte, versions)
    val bilan = app.coeur.synchroniserCompte(source, stockage.lire(compte), ecrivain)
    // Éteinte ensuite, l'écriture ne doit pas laisser croire le compte déjà lu.
    app.comptesLus.oublier(source)
    syncResult.stats.numUpdates += bilan.ecrites.toLong()
    syncResult.stats.numDeletes += bilan.supprimees.toLong()
    syncResult.stats.numSkippedEntries += (bilan.refusees + bilan.illisibles).toLong()
    if (bilan.refusees > 0u) app.signaler(compte.libelle, "${bilan.refusees} contact(s) à réécrire : ${ecrivain.refus}")
    app.fichesArrivees()
}

class ServiceSynchro : Service() {
    override fun onBind(intent: Intent?): IBinder? = adaptateur(this).syncAdapterBinder

    private companion object {
        private val verrou = Any()
        private var instance: AdaptateurSynchro? = null

        fun adaptateur(context: Context): AdaptateurSynchro = synchronized(verrou) {
            instance ?: AdaptateurSynchro(context.applicationContext).also { instance = it }
        }
    }
}
