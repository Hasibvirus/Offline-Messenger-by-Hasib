package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LanguageMode
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "offline_messenger_prefs")

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val LANGUAGE_MODE = stringPreferencesKey("language_mode")
    val AUTO_ACCEPT_TRUSTED = booleanPreferencesKey("auto_accept_trusted")
    val PREFER_HIGH_BANDWIDTH_WIFI = booleanPreferencesKey("prefer_high_bandwidth_wifi")
    val SOS_VIBRATE = booleanPreferencesKey("sos_vibrate")
  }

  val onboardingCompleted: Flow<Boolean> =
    context.dataStore.data.map { it[Keys.ONBOARDING_COMPLETED] ?: false }

  val themeMode: Flow<ThemeMode> =
    context.dataStore.data.map { prefs ->
      runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
        .getOrDefault(ThemeMode.DARK)
    }

  val languageMode: Flow<LanguageMode> =
    context.dataStore.data.map { prefs ->
      runCatching { LanguageMode.valueOf(prefs[Keys.LANGUAGE_MODE] ?: LanguageMode.ENGLISH.name) }
        .getOrDefault(LanguageMode.ENGLISH)
    }

  val autoAcceptTrusted: Flow<Boolean> =
    context.dataStore.data.map { it[Keys.AUTO_ACCEPT_TRUSTED] ?: true }

  val preferHighBandwidthWifi: Flow<Boolean> =
    context.dataStore.data.map { it[Keys.PREFER_HIGH_BANDWIDTH_WIFI] ?: true }

  val sosVibrate: Flow<Boolean> =
    context.dataStore.data.map { it[Keys.SOS_VIBRATE] ?: true }

  suspend fun setOnboardingCompleted(done: Boolean) {
    context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setLanguageMode(mode: LanguageMode) {
    context.dataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
  }

  suspend fun setAutoAcceptTrusted(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_ACCEPT_TRUSTED] = enabled }
  }

  suspend fun setPreferHighBandwidthWifi(enabled: Boolean) {
    context.dataStore.edit { it[Keys.PREFER_HIGH_BANDWIDTH_WIFI] = enabled }
  }

  suspend fun setSosVibrate(enabled: Boolean) {
    context.dataStore.edit { it[Keys.SOS_VIBRATE] = enabled }
  }
}
