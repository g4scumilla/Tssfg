package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kuafiDataStore: DataStore<Preferences> by preferencesDataStore(name = "kuafi_phone_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PREFERRED_SIM_ID = stringPreferencesKey("preferred_sim_id")
    }

    val themeMode: Flow<ThemeMode> = context.kuafiDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val preferredSimId: Flow<String?> = context.kuafiDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_SIM_ID]?.takeIf { it.isNotBlank() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.kuafiDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setPreferredSimId(simId: String?) {
        context.kuafiDataStore.edit { prefs ->
            if (simId.isNullOrBlank()) {
                prefs.remove(Keys.PREFERRED_SIM_ID)
            } else {
                prefs[Keys.PREFERRED_SIM_ID] = simId
            }
        }
    }
}
