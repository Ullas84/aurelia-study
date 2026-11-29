package com.aurelia.study.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aurelia_settings",
)

/** Persists the chosen theme locally. No account or network is involved. */
class ThemePreferences(private val context: Context) {

    private val themeIdKey = stringPreferencesKey("app_theme_id")

    val selectedTheme: Flow<AppTheme> = context.themeDataStore.data.map { preferences ->
        AppTheme.fromId(preferences[themeIdKey])
    }

    suspend fun setTheme(theme: AppTheme) {
        context.themeDataStore.edit { preferences ->
            preferences[themeIdKey] = theme.id
        }
    }
}
