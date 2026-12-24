package com.codepotro.borno.data.prefs

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.codepotro.borno.common.model.LegacyLayoutIds

/**
 * One-time move of the saved settings from the old Borno+ names to the স্বাধীন names:
 * the layout id (primary, enabled list, order), the per-layout extra-row switches and the
 * "remember my suggestion choice" switch. Nothing is lost: values are copied, then the old keys are removed.
 */
internal object SwadhinRenameMigration : DataMigration<Preferences> {
    private const val PRIMARY = "pref_primary_layout_id"
    private const val ENABLED = "pref_enabled_layout_ids"
    private const val ORDER = "pref_enabled_layout_order"

    override suspend fun shouldMigrate(currentData: Preferences): Boolean = needsRename(currentData)

    override suspend fun migrate(currentData: Preferences): Preferences = rename(currentData)

    override suspend fun cleanUp() {}

    fun needsRename(prefs: Preferences): Boolean = prefs.asMap().any { (key, value) ->
        LegacyLayoutIds.canonicalKeyName(key.name) != key.name || when (key.name) {
            PRIMARY -> value is String && LegacyLayoutIds.canonical(value) != value
            ENABLED -> (value as? Set<*>)?.any { it is String && LegacyLayoutIds.canonical(it) != it } == true
            ORDER -> value is String && value.split(",").any { LegacyLayoutIds.canonical(it.trim()) != it.trim() }
            else -> false
        }
    }

    fun rename(prefs: Preferences): Preferences {
        val out = prefs.toMutablePreferences()
        for ((key, value) in prefs.asMap()) {
            val newName = LegacyLayoutIds.canonicalKeyName(key.name)
            if (newName != key.name) {
                out.remove(key)
                // a value already saved under the new name wins
                if (prefs.asMap().keys.none { it.name == newName }) copyTo(out, newName, value)
            }
        }
        (prefs[stringPreferencesKey(PRIMARY)])?.let { out[stringPreferencesKey(PRIMARY)] = LegacyLayoutIds.canonical(it) }
        (prefs[stringSetPreferencesKey(ENABLED)])?.let { out[stringSetPreferencesKey(ENABLED)] = LegacyLayoutIds.canonicalAll(it) }
        (prefs[stringPreferencesKey(ORDER)])?.let { order ->
            out[stringPreferencesKey(ORDER)] = order.split(",")
                .map { LegacyLayoutIds.canonical(it.trim()) }
                .joinToString(",")
        }
        return out.toPreferences()
    }

    @Suppress("UNCHECKED_CAST")
    private fun copyTo(out: MutablePreferences, name: String, value: Any) {
        when (value) {
            is Boolean -> out[booleanPreferencesKey(name)] = value
            is String -> out[stringPreferencesKey(name)] = value
            is Int -> out[intPreferencesKey(name)] = value
            is Long -> out[longPreferencesKey(name)] = value
            is Float -> out[floatPreferencesKey(name)] = value
            is Double -> out[doublePreferencesKey(name)] = value
            is Set<*> -> out[stringSetPreferencesKey(name)] = value as Set<String>
        }
    }
}
