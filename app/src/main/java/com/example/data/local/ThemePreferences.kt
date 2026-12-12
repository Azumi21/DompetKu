package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dompetKuDataStore: DataStore<Preferences> by preferencesDataStore(name = "dompetku_prefs")

class ThemePreferences(private val context: Context) {

    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val hideBalancesKey = booleanPreferencesKey("hide_balances")
    private val activeProfileIdKey = longPreferencesKey("active_profile_id")

    val themeMode: Flow<ThemeMode> = context.dompetKuDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val hideBalances: Flow<Boolean> = context.dompetKuDataStore.data.map { prefs ->
        prefs[hideBalancesKey] ?: false
    }

    val activeProfileId: Flow<Long?> = context.dompetKuDataStore.data.map { prefs ->
        prefs[activeProfileIdKey]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dompetKuDataStore.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.dompetKuDataStore.edit { it[hideBalancesKey] = hide }
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.dompetKuDataStore.edit { it[activeProfileIdKey] = profileId }
    }
}
