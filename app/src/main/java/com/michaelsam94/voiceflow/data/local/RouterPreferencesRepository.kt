package com.michaelsam94.voiceflow.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.routerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "inkvoice_router_prefs"
)

enum class RoutingMode(val title: String, val subtitle: String) {
    HYBRID_LOCAL_FIRST(
        title = "Smart Hybrid (Local-First)",
        subtitle = "Runs on-device Gemini Nano when available, with automatic Firebase Gemini fallback."
    ),
    STRICT_ON_DEVICE(
        title = "Strict Offline Shield",
        subtitle = "100% on-device only. Blocks all cloud calls; saves raw notes if Gemini Nano is unavailable."
    ),
    CLOUD_PREFERRED(
        title = "Cloud First (Long Meetings)",
        subtitle = "Uses Firebase Gemini immediately for long transcripts and complex multi-intent parsing."
    )
}

data class RouterSettings(
    val routingMode: RoutingMode = RoutingMode.HYBRID_LOCAL_FIRST,
    val preferOfflineSpeech: Boolean = true,
    val defaultCurrency: String = "USD"
)

class RouterPreferencesRepository(private val context: Context) {

    private object Keys {
        val ROUTING_MODE = stringPreferencesKey("routing_mode")
        val PREFER_OFFLINE_SPEECH = booleanPreferencesKey("prefer_offline_speech")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
    }

    val settingsFlow: Flow<RouterSettings> = context.routerDataStore.data.map { prefs ->
        val modeName = prefs[Keys.ROUTING_MODE] ?: RoutingMode.HYBRID_LOCAL_FIRST.name
        val mode = RoutingMode.entries.firstOrNull { it.name == modeName }
            ?: RoutingMode.HYBRID_LOCAL_FIRST
        RouterSettings(
            routingMode = mode,
            preferOfflineSpeech = prefs[Keys.PREFER_OFFLINE_SPEECH] ?: true,
            defaultCurrency = prefs[Keys.DEFAULT_CURRENCY] ?: "USD"
        )
    }

    suspend fun setRoutingMode(mode: RoutingMode) {
        context.routerDataStore.edit { it[Keys.ROUTING_MODE] = mode.name }
    }

    suspend fun setPreferOfflineSpeech(preferOffline: Boolean) {
        context.routerDataStore.edit { it[Keys.PREFER_OFFLINE_SPEECH] = preferOffline }
    }

    suspend fun setDefaultCurrency(currency: String) {
        val normalized = currency.trim().uppercase().ifBlank { "USD" }
        context.routerDataStore.edit { it[Keys.DEFAULT_CURRENCY] = normalized }
    }
}
