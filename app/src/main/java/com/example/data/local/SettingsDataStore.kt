package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.settingsDataStore by preferencesDataStore(name = "aircore_business_settings")

data class BusinessSettings(
    val businessName: String = DEFAULT_BUSINESS_NAME,
    val businessSubtitle: String = DEFAULT_BUSINESS_SUBTITLE,
    val businessAddress: String = DEFAULT_BUSINESS_ADDRESS,
    val businessPhone: String = "",
    val customLogoPath: String = "",
    val lastCloudSyncMillis: Long = 0L
) {
    companion object {
        const val DEFAULT_BUSINESS_NAME = "Friends Trading"
        const val DEFAULT_BUSINESS_SUBTITLE = "Sales, Marketing & Services"
        const val DEFAULT_BUSINESS_ADDRESS = "Plot-36, Row-11, Sub Block-G, Nazimabad No. 3, Karachi, Pakistan"
    }
}

class SettingsDataStore(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_SUBTITLE = stringPreferencesKey("business_subtitle")
        val BUSINESS_ADDRESS = stringPreferencesKey("business_address")
        val BUSINESS_PHONE = stringPreferencesKey("business_phone")
        val CUSTOM_LOGO_PATH = stringPreferencesKey("custom_logo_path")
        val LAST_CLOUD_SYNC_MILLIS = longPreferencesKey("last_cloud_sync_millis")
    }

    val settingsFlow: Flow<BusinessSettings> = appContext.settingsDataStore.data.map { prefs ->
        BusinessSettings(
            businessName = prefs[Keys.BUSINESS_NAME]?.takeIf { it.isNotBlank() }
                ?: BusinessSettings.DEFAULT_BUSINESS_NAME,
            businessSubtitle = prefs[Keys.BUSINESS_SUBTITLE]
                ?: BusinessSettings.DEFAULT_BUSINESS_SUBTITLE,
            businessAddress = prefs[Keys.BUSINESS_ADDRESS]
                ?: BusinessSettings.DEFAULT_BUSINESS_ADDRESS,
            businessPhone = prefs[Keys.BUSINESS_PHONE] ?: "",
            customLogoPath = prefs[Keys.CUSTOM_LOGO_PATH] ?: "",
            lastCloudSyncMillis = prefs[Keys.LAST_CLOUD_SYNC_MILLIS] ?: 0L
        )
    }

    suspend fun updateBusinessProfile(
        businessName: String,
        businessSubtitle: String,
        businessAddress: String,
        businessPhone: String
    ) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[Keys.BUSINESS_NAME] = businessName.trim().ifBlank { BusinessSettings.DEFAULT_BUSINESS_NAME }
            prefs[Keys.BUSINESS_SUBTITLE] = businessSubtitle.trim()
            prefs[Keys.BUSINESS_ADDRESS] = businessAddress.trim()
            prefs[Keys.BUSINESS_PHONE] = businessPhone.trim()
        }
    }

    suspend fun saveCustomLogoFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val destFile = File(appContext.filesDir, "custom_business_logo.png")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        val path = destFile.absolutePath
        appContext.settingsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_LOGO_PATH] = path
        }
        path
    }

    suspend fun clearCustomLogo() = withContext(Dispatchers.IO) {
        val destFile = File(appContext.filesDir, "custom_business_logo.png")
        if (destFile.exists()) {
            destFile.delete()
        }
        appContext.settingsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_LOGO_PATH] = ""
        }
    }

    suspend fun updateLastCloudSync(timestampMillis: Long) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_SYNC_MILLIS] = timestampMillis
        }
    }
}
