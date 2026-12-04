package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.PrivateKey

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "onespace_secure_prefs")

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val language: AppLanguage = AppLanguage.BENGALI,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val screenshotProtection: Boolean = true,
    val blockCopyPaste: Boolean = true,
    val hideNotificationPreviews: Boolean = true,
    val lowBandwidthMode: Boolean = false,
    val sessionEpoch: Long = 1L,
    val publicKeyBase64: String = "",
    val onboardingSeen: Boolean = false
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val BLOCK_COPY = booleanPreferencesKey("block_copy")
        val HIDE_NOTIF_PREVIEW = booleanPreferencesKey("hide_notif_preview")
        val LOW_BANDWIDTH = booleanPreferencesKey("low_bandwidth")
        val SESSION_EPOCH = longPreferencesKey("session_epoch")
        val PUBLIC_KEY = stringPreferencesKey("ecdh_public_key")
        val SEALED_PRIVATE_KEY = stringPreferencesKey("ecdh_sealed_private_key")
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.BENGALI.code
        val themeStr = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        UserPreferences(
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.BENGALI,
            themePreference = ThemePreference.entries.firstOrNull { it.name == themeStr } ?: ThemePreference.SYSTEM,
            screenshotProtection = prefs[Keys.SCREENSHOT_PROTECTION] ?: true,
            blockCopyPaste = prefs[Keys.BLOCK_COPY] ?: true,
            hideNotificationPreviews = prefs[Keys.HIDE_NOTIF_PREVIEW] ?: true,
            lowBandwidthMode = prefs[Keys.LOW_BANDWIDTH] ?: false,
            sessionEpoch = prefs[Keys.SESSION_EPOCH] ?: 1L,
            publicKeyBase64 = prefs[Keys.PUBLIC_KEY] ?: "",
            onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setScreenshotProtection(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCREENSHOT_PROTECTION] = enabled }
    }

    suspend fun setBlockCopyPaste(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_COPY] = enabled }
    }

    suspend fun setHideNotificationPreviews(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_NOTIF_PREVIEW] = enabled }
    }

    suspend fun setLowBandwidthMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOW_BANDWIDTH] = enabled }
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_SEEN] = seen }
    }

    suspend fun updateSessionEpoch(epoch: Long) {
        context.dataStore.edit { it[Keys.SESSION_EPOCH] = epoch }
    }

    suspend fun getOrCreateIdentityKeys(): Pair<String, PrivateKey> {
        val prefs = context.dataStore.data.first()
        val existingPub = prefs[Keys.PUBLIC_KEY].orEmpty()
        val existingSealedPriv = prefs[Keys.SEALED_PRIVATE_KEY].orEmpty()
        if (existingPub.isNotBlank() && existingSealedPriv.isNotBlank()) {
            val privBase64 = CryptoManager.unsealLocalSecret(existingSealedPriv)
            if (!privBase64.isNullOrBlank()) {
                runCatching { return existingPub to CryptoManager.decodePrivateKey(privBase64) }
            }
        }
        val keyPair = CryptoManager.generateIdentityKeyPair()
        val pubB64 = CryptoManager.encodePublicKey(keyPair.public)
        val privB64 = CryptoManager.encodePrivateKey(keyPair.private)
        val sealedPriv = CryptoManager.sealLocalSecret(privB64)
        context.dataStore.edit {
            it[Keys.PUBLIC_KEY] = pubB64
            it[Keys.SEALED_PRIVATE_KEY] = sealedPriv
        }
        return pubB64 to keyPair.private
    }
}
