// Application : un seul cœur, ouvert sur sa base, partagé par les écrans et
// l'adaptateur de synchronisation.
// [impl->req~compte-systeme-dedie~1]
package fr.lemesre.unicontacts

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import fr.lemesre.unicontacts.coeur.Coeur
import fr.lemesre.unicontacts.compte.Compte
import fr.lemesre.unicontacts.photos.PhotosTelephone
import fr.lemesre.unicontacts.sources.ConfigurationsSources
import java.io.File

class UnicontactsApp : Application() {
    val coeur: Coeur by lazy { Coeur.ouvrir(File(filesDir, "referentiel.sqlite").path) }
    val configurations: ConfigurationsSources by lazy { ConfigurationsSources(this) }

    val photos: PhotosTelephone by lazy { PhotosTelephone(contentResolver) }

    /** Dernier échec de synchronisation par source, pour l'écran des sources. */
    val echecs: MutableMap<String, String> = java.util.concurrent.ConcurrentHashMap()

    fun signaler(source: String, message: String) {
        echecs[source] = message
    }

    /** Synchronisations terminées : les écrans qui le lisent se rechargent à chacune. */
    var synchronisations by mutableIntStateOf(0)
        private set

    /** Une synchronisation commence : les échecs de la précédente sont oubliés. */
    fun debuterSynchronisation() = echecs.clear()

    fun terminerSynchronisation() {
        synchronisations++
    }

    override fun onCreate() {
        super.onCreate()
        Compte.assurer(this)
    }
}
