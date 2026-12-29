// Widgets de l'écran d'accueil : proches et favoris, prochaines dates.
// Toucher une personne ouvre sa fiche ; rien ne part d'un geste.
// [impl->req~widgets~1]
package fr.lemesre.omnicontacts.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import fr.lemesre.omnicontacts.R
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.partage.Raccourci
import fr.lemesre.omnicontacts.ui.ActivitePrincipale
import fr.lemesre.omnicontacts.ui.FILTRE_VIDE
import fr.lemesre.omnicontacts.ui.echeance
import fr.lemesre.omnicontacts.ui.parNom
import java.time.LocalDate
import java.time.ZoneId
import kotlin.concurrent.thread

object Widgets {
    /** Au plus, pour que les portraits tiennent dans ce qu'Android accepte d'un widget. */
    private const val PERSONNES = 24
    private const val DATES = 12
    private const val PORTRAIT = 96
    private const val FENETRE_MS = 10 * 60 * 1000L

    /** Proches d'abord, puis favoris par nom, chacun une fois. */
    fun personnes(proches: List<ResumeFicheFfi>, favoris: List<ResumeFicheFfi>): List<ResumeFicheFfi> =
        (proches + parNom(favoris)).distinctBy { it.id }.take(PERSONNES)

    /** Prochaines dates, sans les personnes enlevées des rappels. */
    fun dates(aVenir: List<DateAVenirFfi>): List<DateAVenirFfi> = aVenir.filter { it.rappel != RappelFfi.JAMAIS }.take(DATES)

    /** Redessine les widgets posés ; sans effet s'il n'y en a pas. À appeler hors du fil de l'interface. */
    @Synchronized // un calcul ancien ne doit pas s'afficher après un plus récent
    fun actualiser(app: OmniContactsApp) {
        val gestionnaire = AppWidgetManager.getInstance(app)
        val pose = { genre: Class<*> -> ComponentName(app, genre).takeIf { gestionnaire.getAppWidgetIds(it).isNotEmpty() } }
        try {
            pose(WidgetProches::class.java)?.let { gestionnaire.updateAppWidget(it, vueProches(app)) }
            pose(WidgetDates::class.java)?.let {
                gestionnaire.updateAppWidget(it, vueDates(app))
                programmerMinuit(app)
            }
        } catch (erreur: ErreurFfi) {
            Log.w("omnicontacts", "widget non dessiné : ${erreur.javaClass.simpleName}")
        }
    }

    private fun vueProches(app: OmniContactsApp): RemoteViews {
        val lignes = personnes(app.coeur.proches(), app.coeur.favoris()).map { ligne(app, R.layout.widget_proche, it.id, it.nom) }
        return remplie(app, R.layout.widget_proches, lignes)
    }

    private fun vueDates(app: OmniContactsApp): RemoteViews {
        val jour = LocalDate.now()
        val lignes = dates(app.coeur.aVenir(FILTRE_VIDE, jour.toEpochDay())).map { date ->
            ligne(app, R.layout.widget_date, date.ficheId, date.nom).apply {
                val nature = if (date.date.code == "naissance") "" else "${date.date.libelle} : "
                setTextViewText(R.id.widget_detail, nature + echeance(date, jour))
            }
        }
        val ouvrir = PendingIntent.getActivity(app, 0, ActivitePrincipale.ouvrirAVenir(app), PendingIntent.FLAG_IMMUTABLE)
        return remplie(app, R.layout.widget_dates, lignes).apply { setOnClickPendingIntent(R.id.widget_titre, ouvrir) }
    }

    private fun ligne(app: OmniContactsApp, forme: Int, id: String, nom: String) = RemoteViews(app.packageName, forme).apply {
        setImageViewBitmap(R.id.widget_portrait, Raccourci.portrait(app, id, nom, PORTRAIT, PORTRAIT))
        setTextViewText(R.id.widget_nom, nom.ifBlank { "(sans nom)" })
        setOnClickFillInIntent(R.id.widget_ligne, Raccourci.complement(id))
    }

    private fun remplie(app: OmniContactsApp, forme: Int, lignes: List<RemoteViews>) = RemoteViews(app.packageName, forme).apply {
        val contenu = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1)
        lignes.forEachIndexed { rang, ligne -> contenu.addItem(rang.toLong(), ligne) }
        setRemoteAdapter(R.id.widget_contenu, contenu.build())
        setEmptyView(R.id.widget_contenu, R.id.widget_vide)
        // Chaque ligne complète ce modèle par sa fiche : il doit donc rester modifiable, et vise la seule application.
        val modele = PendingIntent.getActivity(app, 1, Raccourci.ouvrir(app), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        setPendingIntentTemplate(R.id.widget_contenu, modele)
    }

    /** « Aujourd'hui » change à minuit ; sans réveiller un téléphone en veille. */
    private fun programmerMinuit(app: OmniContactsApp) {
        val minuit = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val reveil = Intent(app, WidgetDates::class.java).setAction(MINUIT)
        app.getSystemService(AlarmManager::class.java)
            .setWindow(AlarmManager.RTC, minuit, FENETRE_MS, PendingIntent.getBroadcast(app, 0, reveil, PendingIntent.FLAG_IMMUTABLE))
    }

    internal const val MINUIT = "fr.lemesre.omnicontacts.MINUIT"
}

/** Un widget se redessine hors du fil principal : la base et les photos se lisent. */
abstract class WidgetContacts : AppWidgetProvider() {
    override fun onUpdate(contexte: Context, gestionnaire: AppWidgetManager, ids: IntArray) = redessiner(contexte)

    protected fun redessiner(contexte: Context) {
        val app = contexte.applicationContext as OmniContactsApp
        val attente = goAsync()
        thread {
            try {
                Widgets.actualiser(app)
            } finally {
                attente.finish()
            }
        }
    }
}

class WidgetProches : WidgetContacts()

class WidgetDates : WidgetContacts() {
    override fun onReceive(contexte: Context, intention: Intent) {
        if (intention.action == Widgets.MINUIT) redessiner(contexte) else super.onReceive(contexte, intention)
    }
}
