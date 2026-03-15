package com.example.appforge.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class ApiKeyRepository(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "appforge_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    // ── API key ──────────────────────────────────────────────────────────────

    fun saveApiKey(key: String) = prefs.edit().putString(KEY_API_KEY, key).apply()
    fun getApiKey(): String? = prefs.getString(KEY_API_KEY, null)
    fun hasApiKey(): Boolean = !getApiKey().isNullOrBlank()

    // ── Build server URL ─────────────────────────────────────────────────────

    fun saveServerUrl(url: String) = prefs.edit().putString(KEY_SERVER_URL, url).apply()
    fun getServerUrl(): String? = prefs.getString(KEY_SERVER_URL, null)
    fun hasServerUrl(): Boolean = !getServerUrl().isNullOrBlank()

    // ── Combined ─────────────────────────────────────────────────────────────

    fun isConfigured(): Boolean = hasApiKey() && hasServerUrl()

    fun clearAll() = prefs.edit().remove(KEY_API_KEY).remove(KEY_SERVER_URL).apply()

    companion object {
        private const val KEY_API_KEY = "anthropic_api_key"
        private const val KEY_SERVER_URL = "build_server_url"
    }
}
