package com.singhsec.nestlog.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val imperial: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reminderEnabled: Boolean = false,
    val reminderHours: Float = 3f,
    val appLock: Boolean = false,
    val onboarded: Boolean = false,
    val selectedChildId: Long = 0,
    /** Last known Pro entitlement, for widget/watch display. Billing is authoritative. */
    val proCached: Boolean = false,
    val lastBottleMl: Double = 120.0
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val imperial = booleanPreferencesKey("imperial")
        val theme = stringPreferencesKey("theme")
        val reminderEnabled = booleanPreferencesKey("reminder_enabled")
        val reminderHours = floatPreferencesKey("reminder_hours")
        val appLock = booleanPreferencesKey("app_lock")
        val onboarded = booleanPreferencesKey("onboarded")
        val selectedChildId = longPreferencesKey("selected_child_id")
        val proCached = booleanPreferencesKey("pro_cached")
        val lastBottleMl = floatPreferencesKey("last_bottle_ml")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    private fun androidx.datastore.preferences.core.Preferences.toSettings(): AppSettings =
        AppSettings(
            imperial = this[Keys.imperial] ?: false,
            themeMode = runCatching { ThemeMode.valueOf(this[Keys.theme] ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            reminderEnabled = this[Keys.reminderEnabled] ?: false,
            reminderHours = this[Keys.reminderHours] ?: 3f,
            appLock = this[Keys.appLock] ?: false,
            onboarded = this[Keys.onboarded] ?: false,
            selectedChildId = this[Keys.selectedChildId] ?: 0,
            proCached = this[Keys.proCached] ?: false,
            lastBottleMl = (this[Keys.lastBottleMl] ?: 120f).toDouble()
        )

    /**
     * Atomic read-transform-write inside the DataStore edit, so concurrent
     * updates (billing cache, bottle amount, child selection) cannot clobber
     * each other from stale snapshots.
     */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val next = transform(p.toSettings())
            p[Keys.imperial] = next.imperial
            p[Keys.theme] = next.themeMode.name
            p[Keys.reminderEnabled] = next.reminderEnabled
            p[Keys.reminderHours] = next.reminderHours
            p[Keys.appLock] = next.appLock
            p[Keys.onboarded] = next.onboarded
            p[Keys.selectedChildId] = next.selectedChildId
            p[Keys.proCached] = next.proCached
            p[Keys.lastBottleMl] = next.lastBottleMl.toFloat()
        }
    }
}
