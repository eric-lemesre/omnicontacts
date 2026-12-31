// Verrouillage de l'application et captures d'écran : les deux sont éteints
// au départ. Android vérifie la personne ; l'application n'apprend que l'issue
// et ne voit ni empreinte ni code.
// [impl->req~verrouillage~1]
// [impl->req~captures-interdites~1]
package fr.lemesre.omnicontacts.protection

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.core.content.edit

/** Absence tolérée : le temps d'une photo ou d'un appel lancé d'ici. */
const val ABSENCE_TOLEREE = 60_000L

/** Empreinte ou visage, sinon le code du téléphone. */
private const val MOYENS = Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL

/** Réglage propre à ce téléphone : il ne suit pas les sauvegardes. */
data class ReglageProtection(val verrou: Boolean = false, val sansCapture: Boolean = false) {
    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putBoolean(VERROU, verrou)
        putBoolean(SANS_CAPTURE, sansCapture)
    }

    companion object {
        private const val VERROU = "verrou"
        private const val SANS_CAPTURE = "sansCapture"

        fun lire(preferences: SharedPreferences) = ReglageProtection(preferences.getBoolean(VERROU, false), preferences.getBoolean(SANS_CAPTURE, false))
    }
}

/** Vrai si l'application, quittée à [sortie] et revenue à [retour], se verrouille ; heures depuis le démarrage du téléphone. */
fun verrouillerAuRetour(verrou: Boolean, sortie: Long?, retour: Long): Boolean = verrou && sortie != null && retour - sortie >= ABSENCE_TOLEREE

/**
 * Dernière sortie de l'application. Elle se garde avec l'application, non avec un
 * écran : « Retour » détruit l'écran et laisse l'application en mémoire.
 */
class Absence {
    private var sortie: Long? = null

    fun partir(maintenant: Long) {
        sortie = maintenant
    }

    /** Vrai si la personne est à vérifier ; ce départ ne compte ensuite plus. */
    fun revenir(verrou: Boolean, maintenant: Long): Boolean = verrouillerAuRetour(verrou, sortie, maintenant).also { sortie = null }
}

object Protection {
    /** Vrai si le téléphone a une empreinte, un visage ou un code. Sans eux, verrouiller enfermerait dehors. */
    fun possible(contexte: Context): Boolean =
        contexte.getSystemService(BiometricManager::class.java).canAuthenticate(MOYENS) == BiometricManager.BIOMETRIC_SUCCESS

    /** Demande à Android de vérifier la personne ; [onReussie] n'est appelé que si c'est fait. */
    fun verifier(activite: Activity, titre: String, onReussie: () -> Unit) {
        BiometricPrompt.Builder(activite).setTitle(titre).setAllowedAuthenticators(MOYENS).build().authenticate(
            CancellationSignal(),
            activite.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(resultat: BiometricPrompt.AuthenticationResult) = onReussie()
            },
        )
    }

    /** Applique le réglage à la fenêtre ; verrouillée, l'application n'a pas non plus d'aperçu parmi les récentes. */
    fun appliquer(activite: Activity, reglage: ReglageProtection) {
        activite.window.setFlags(if (reglage.sansCapture) WindowManager.LayoutParams.FLAG_SECURE else 0, WindowManager.LayoutParams.FLAG_SECURE)
        activite.setRecentsScreenshotEnabled(!reglage.verrou)
    }
}
