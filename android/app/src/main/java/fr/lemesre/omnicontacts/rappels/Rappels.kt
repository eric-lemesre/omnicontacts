// Rappel quotidien : une alarme inexacte à l'heure choisie, et une seule
// notification par jour, qui réunit les dates à fêter. Rien n'est écrit dans
// l'agenda (OQ-004).
// [impl->req~rappels-d-anniversaire~1]
package fr.lemesre.omnicontacts.rappels

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.util.Log
import androidx.core.content.edit
import fr.lemesre.omnicontacts.R
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.ActionsCanaux
import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.partage.Raccourci
import fr.lemesre.omnicontacts.partage.Relais
import fr.lemesre.omnicontacts.ui.ActivitePrincipale
import fr.lemesre.omnicontacts.ui.Geste
import fr.lemesre.omnicontacts.ui.canalDuGeste
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Quand tombe une date. */
fun quand(dansJours: Int): String = when (dansJours) {
    -1 -> "hier"
    0 -> "aujourd'hui"
    1 -> "demain"
    else -> "dans $dansJours jours"
}

object Rappels {
    private const val CANAL = "anniversaires"
    private const val NOTIFICATION = 1
    private const val ETAT = "rappels"
    private const val DERNIER = "dernier"
    private val RETARD_ADMIS = Duration.ofHours(3)

    /** Lignes montrées dans la notification dépliée ; au-delà, leur nombre. */
    private const val LIGNES = 6

    fun autorises(contexte: Context): Boolean =
        contexte.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            notifications(contexte).areNotificationsEnabled()

    /** Prochaine échéance, après [maintenant]. */
    fun prochaine(maintenant: ZonedDateTime, heure: LocalTime): ZonedDateTime {
        val zone = maintenant.zone
        val aujourdhui = maintenant.toLocalDate().atTime(heure).atZone(zone)
        return if (aujourdhui.isAfter(maintenant)) aujourdhui else maintenant.toLocalDate().plusDays(1).atTime(heure).atZone(zone)
    }

    /**
     * Jour dont le rappel reste à faire, ou null : celui-ci si l'heure est
     * passée, téléphone éteint compris ; sinon la veille, quand une alarme
     * réglée tard le soir n'arrive qu'après minuit.
     */
    fun jourDu(maintenant: ZonedDateTime, heure: LocalTime, dernier: LocalDate?): LocalDate? {
        val jour = maintenant.toLocalDate()
        val du = if (maintenant.toLocalTime().isBefore(heure)) {
            jour.minusDays(1).takeIf { Duration.between(it.atTime(heure).atZone(maintenant.zone), maintenant) <= RETARD_ADMIS }
        } else {
            jour
        }
        return du?.takeIf { dernier == null || it.isAfter(dernier) }
    }

    /** « Camille : anniversaire aujourd'hui, 40 ans » ; [retard] : jours écoulés depuis celui du rappel. */
    fun ligne(date: DateAVenirFfi, retard: Int = 0): String {
        val ans = date.annees?.takeIf { it > 0u && date.date.code != "fete" }?.let { ", $it an" + (if (it > 1u) "s" else "") }.orEmpty()
        val nom = date.nom.ifBlank { "Sans nom" }
        return "$nom : ${date.date.libelle.replaceFirstChar(Char::lowercase)} ${quand(date.dansJours.toInt() - retard)}$ans"
    }

    /** Fait le rappel du jour s'il reste à faire, puis programme le suivant. À appeler hors du fil de l'interface. */
    @Synchronized
    fun executer(app: OmniContactsApp) {
        val reglage = app.rappels
        val alarmes = app.getSystemService(AlarmManager::class.java)
        val reveil = Intent(app, RecepteurRappels::class.java).setAction(RecepteurRappels.RAPPEL)
        val alarme = PendingIntent.getBroadcast(app, 0, reveil, PendingIntent.FLAG_IMMUTABLE)
        if (!reglage.actif) {
            alarmes.cancel(alarme)
            return
        }
        val maintenant = ZonedDateTime.now()
        // Programmée d'abord : un échec de lecture ne prive pas des jours suivants.
        alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, prochaine(maintenant, reglage.heure).toInstant().toEpochMilli(), alarme)
        val etat = app.getSharedPreferences(ETAT, Context.MODE_PRIVATE)
        val dernier = etat.getLong(DERNIER, -1).takeIf { it >= 0 }?.let(LocalDate::ofEpochDay)
        val jour = jourDu(maintenant, reglage.heure, dernier) ?: return
        if (!autorises(app)) return
        val dates = app.coeur.rappels(jour.toEpochDay(), reglage.regle)
        // Rien à fêter : une personne ajoutée plus tard dans la journée sera encore rappelée.
        if (dates.isEmpty()) return
        notifier(app, dates, maintenant, if (jour == maintenant.toLocalDate()) 0 else 1)
        etat.edit { putLong(DERNIER, jour.toEpochDay()) }
    }

    /** [executer], dont un échec se note au journal : le rappel attendra le prochain réveil. */
    fun reveiller(app: OmniContactsApp) {
        try {
            executer(app)
        } catch (erreur: ErreurFfi) {
            Log.w("omnicontacts", "rappel non fait : ${erreur.javaClass.simpleName}")
        }
    }

    private fun notifications(contexte: Context) = contexte.getSystemService(NotificationManager::class.java)

    private fun notifier(app: OmniContactsApp, dates: List<DateAVenirFfi>, maintenant: ZonedDateTime, retard: Int) {
        val gestionnaire = notifications(app)
        gestionnaire.createNotificationChannel(
            NotificationChannel(CANAL, "Anniversaires et dates", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val lignes = dates.map { ligne(it, retard) }
        val minuit = maintenant.toLocalDate().plusDays(1).atStartOfDay(maintenant.zone)
        val personnes = dates.map { it.ficheId }.distinct()
        val seule = personnes.singleOrNull()
        val notification = Notification.Builder(app, CANAL)
            .setSmallIcon(R.drawable.notification)
            .setContentTitle(lignes.singleOrNull() ?: "${dates.size} dates à fêter")
            // Écran verrouillé : le nombre, sans les noms.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                Notification.Builder(app, CANAL).setSmallIcon(R.drawable.notification)
                    .setContentTitle(if (dates.size == 1) "1 date à fêter" else "${dates.size} dates à fêter").build(),
            )
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            // « Aujourd'hui » serait faux demain.
            .setTimeoutAfter(Duration.between(maintenant, minuit).toMillis())
            .setContentIntent(ouvrir(app, seule))
        if (dates.size > 1) {
            notification.setContentText(lignes.joinToString(" · "))
            val style = Notification.InboxStyle()
            lignes.take(LIGNES).forEach(style::addLine)
            if (dates.size > LIGNES) style.setSummaryText("et ${dates.size - LIGNES} de plus")
            notification.setStyle(style)
        }
        seule?.let { id -> actions(app, id).forEach(notification::addAction) }
        gestionnaire.notify(NOTIFICATION, notification.build())
    }

    private fun ouvrir(app: OmniContactsApp, fiche: String?): PendingIntent {
        val intention = fiche?.let { Raccourci.ouvrirFiche(app, it) } ?: ActivitePrincipale.ouvrirAVenir(app)
        return PendingIntent.getActivity(app, 0, intention, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Appeler, par le composeur, ou écrire : rien ne part d'un seul geste. */
    private fun actions(app: OmniContactsApp, id: String): List<Notification.Action> {
        val fiche = try {
            app.coeur.fiche(id)
        } catch (_: ErreurFfi) {
            // Réunie ou supprimée entre-temps : le rappel se fait sans ses boutons.
            return emptyList()
        }
        return listOf(Geste.APPELER, Geste.ECRIRE).mapNotNull { geste ->
            val uri = canalDuGeste(fiche, geste)?.let { ActionsCanaux.uri(it.code, it.identifiant) } ?: return@mapNotNull null
            val ouverture = PendingIntent.getActivity(
                app,
                0,
                Relais.vers(app, id, uri),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            Notification.Action.Builder(Icon.createWithResource(app, R.drawable.notification), geste.libelle, ouverture).build()
        }
    }
}
