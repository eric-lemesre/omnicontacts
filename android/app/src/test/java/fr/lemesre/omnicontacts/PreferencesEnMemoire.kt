// Exigence servie : req~comptes-du-telephone~2
package fr.lemesre.omnicontacts

import android.content.SharedPreferences

/** Préférences sans Android, pour les tests : textes seulement, écrits aussitôt. */
class PreferencesEnMemoire : SharedPreferences, SharedPreferences.Editor {
    private val valeurs = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = valeurs.toMutableMap()
    override fun getString(cle: String, defaut: String?): String? = valeurs[cle] as String? ?: defaut
    override fun contains(cle: String): Boolean = cle in valeurs
    override fun edit(): SharedPreferences.Editor = this

    override fun putString(cle: String, valeur: String?) = apply { valeurs[cle] = valeur }
    override fun remove(cle: String) = apply { valeurs.remove(cle) }
    override fun clear() = apply { valeurs.clear() }
    override fun commit(): Boolean = true
    override fun apply() = Unit

    override fun getStringSet(cle: String, defaut: MutableSet<String>?) = error("non prévu")
    override fun getInt(cle: String, defaut: Int) = error("non prévu")
    override fun getLong(cle: String, defaut: Long) = error("non prévu")
    override fun getFloat(cle: String, defaut: Float) = error("non prévu")
    override fun getBoolean(cle: String, defaut: Boolean) = error("non prévu")
    override fun putStringSet(cle: String, valeurs: MutableSet<String>?) = error("non prévu")
    override fun putInt(cle: String, valeur: Int) = error("non prévu")
    override fun putLong(cle: String, valeur: Long) = error("non prévu")
    override fun putFloat(cle: String, valeur: Float) = error("non prévu")
    override fun putBoolean(cle: String, valeur: Boolean) = error("non prévu")
    override fun registerOnSharedPreferenceChangeListener(ecouteur: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(ecouteur: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
}
