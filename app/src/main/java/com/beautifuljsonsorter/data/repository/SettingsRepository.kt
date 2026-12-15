package com.beautifuljsonsorter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.beautifuljsonsorter.core.security.SecretCipher
import com.beautifuljsonsorter.data.model.AccentColorPreset
import com.beautifuljsonsorter.data.model.AppSettings
import com.beautifuljsonsorter.data.model.AuthType
import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.ImageSourceMode
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.data.model.SavedDatasetState
import com.beautifuljsonsorter.data.model.ThemeMode
import com.beautifuljsonsorter.data.model.ViewLayoutMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "beautiful_json_sorter_prefs")

class SettingsRepository(
    private val context: Context,
    private val secretCipher: SecretCipher
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT_COLOR_PRESET = stringPreferencesKey("accent_color_preset")
        val CUSTOM_ACCENT_HUE = floatPreferencesKey("custom_accent_hue")
        val VIEW_LAYOUT = stringPreferencesKey("view_layout")
        val DEFAULT_HIDE_EMPTY = booleanPreferencesKey("default_hide_empty")
        val AUTO_CLUB_OBVIOUS = booleanPreferencesKey("auto_club_obvious")
        val CUSTOM_CLUB_RULES = stringPreferencesKey("custom_club_rules")

        val IMAGES_ENABLED = booleanPreferencesKey("img_enabled")
        val SOURCE_MODE = stringPreferencesKey("img_source_mode")
        val BASE_URL = stringPreferencesKey("img_base_url")
        val URL_TEMPLATE = stringPreferencesKey("img_url_template")
        val DEFAULT_EXT = stringPreferencesKey("img_default_ext")
        val ID_FIELD_OVERRIDE = stringPreferencesKey("img_id_field_override")
        val REWRITE_GITHUB_BLOB = booleanPreferencesKey("img_rewrite_github_blob")
        val AUTH_TYPE = stringPreferencesKey("img_auth_type")
        val BEARER_TOKEN_ENC = stringPreferencesKey("img_bearer_token_enc")
        val BASIC_USER = stringPreferencesKey("img_basic_user")
        val BASIC_PASS_ENC = stringPreferencesKey("img_basic_pass_enc")
        val CUSTOM_HEADER_NAME = stringPreferencesKey("img_custom_header_name")
        val CUSTOM_HEADER_VALUE_ENC = stringPreferencesKey("img_custom_header_value_enc")
        val ALLOW_CLEARTEXT_HTTP = booleanPreferencesKey("img_allow_http")
        val ALLOW_SELF_SIGNED = booleanPreferencesKey("img_allow_self_signed")
        val CONFIG_VERSION = longPreferencesKey("img_config_version")
        val ACTIVE_DATASET_ID = stringPreferencesKey("active_dataset_id")
        val OPEN_DATASET_IDS = stringPreferencesKey("open_dataset_ids")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            accentColorPreset = parseEnum(prefs[Keys.ACCENT_COLOR_PRESET], AccentColorPreset.INDIGO),
            customAccentHue = prefs[Keys.CUSTOM_ACCENT_HUE] ?: 200f,
            viewLayoutMode = parseEnum(prefs[Keys.VIEW_LAYOUT], ViewLayoutMode.CARDS),
            defaultHideEmptyRecords = prefs[Keys.DEFAULT_HIDE_EMPTY] ?: true,
            autoClubObvious = prefs[Keys.AUTO_CLUB_OBVIOUS] ?: true,
            customClubRules = prefs[Keys.CUSTOM_CLUB_RULES]?.let { raw ->
                runCatching {
                    json.decodeFromString(ListSerializer(CustomClubRule.serializer()), raw)
                }.getOrNull()
            } ?: emptyList(),
            imageServer = PrivateImageServerConfig(
                imagesEnabled = prefs[Keys.IMAGES_ENABLED] ?: false,
                sourceMode = parseEnum(prefs[Keys.SOURCE_MODE], ImageSourceMode.AUTO_SMART),
                baseUrl = prefs[Keys.BASE_URL] ?: "",
                urlTemplate = prefs[Keys.URL_TEMPLATE] ?: "{baseUrl}/{id}.{ext}",
                defaultExtension = prefs[Keys.DEFAULT_EXT] ?: "jpeg",
                idFieldOverride = prefs[Keys.ID_FIELD_OVERRIDE] ?: "",
                rewriteGithubBlobToRaw = prefs[Keys.REWRITE_GITHUB_BLOB] ?: true,
                authType = parseEnum(prefs[Keys.AUTH_TYPE], AuthType.NONE),
                bearerToken = prefs[Keys.BEARER_TOKEN_ENC]?.let(secretCipher::decrypt) ?: "",
                basicUsername = prefs[Keys.BASIC_USER] ?: "",
                basicPassword = prefs[Keys.BASIC_PASS_ENC]?.let(secretCipher::decrypt) ?: "",
                customHeaderName = prefs[Keys.CUSTOM_HEADER_NAME] ?: "X-API-Key",
                customHeaderValue = prefs[Keys.CUSTOM_HEADER_VALUE_ENC]?.let(secretCipher::decrypt) ?: "",
                allowCleartextHttp = prefs[Keys.ALLOW_CLEARTEXT_HTTP] ?: true,
                allowSelfSignedCerts = prefs[Keys.ALLOW_SELF_SIGNED] ?: false,
                configVersion = prefs[Keys.CONFIG_VERSION] ?: 1L
            )
        )
    }

    val activeDatasetIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_DATASET_ID]
    }

    val openDatasetIdsFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.OPEN_DATASET_IDS] ?: return@map emptyList()
        runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    suspend fun setActiveDatasetId(datasetId: String?) {
        context.dataStore.edit { prefs ->
            if (datasetId == null) {
                prefs.remove(Keys.ACTIVE_DATASET_ID)
            } else {
                prefs[Keys.ACTIVE_DATASET_ID] = datasetId
            }
        }
    }

    suspend fun setOpenDatasetIds(datasetIds: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OPEN_DATASET_IDS] = json.encodeToString(
                ListSerializer(String.serializer()),
                datasetIds.distinct()
            )
        }
    }

    suspend fun updateAppearance(
        themeMode: ThemeMode? = null,
        dynamicColor: Boolean? = null,
        accentColorPreset: AccentColorPreset? = null,
        customAccentHue: Float? = null,
        viewLayoutMode: ViewLayoutMode? = null,
        defaultHideEmptyRecords: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            themeMode?.let { prefs[Keys.THEME_MODE] = it.name }
            dynamicColor?.let { prefs[Keys.DYNAMIC_COLOR] = it }
            accentColorPreset?.let { prefs[Keys.ACCENT_COLOR_PRESET] = it.name }
            customAccentHue?.let { prefs[Keys.CUSTOM_ACCENT_HUE] = it.coerceIn(0f, 360f) }
            viewLayoutMode?.let { prefs[Keys.VIEW_LAYOUT] = it.name }
            defaultHideEmptyRecords?.let { prefs[Keys.DEFAULT_HIDE_EMPTY] = it }
        }
    }

    suspend fun saveClubbingConfig(
        autoClubObvious: Boolean,
        customClubRules: List<CustomClubRule>
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_CLUB_OBVIOUS] = autoClubObvious
            prefs[Keys.CUSTOM_CLUB_RULES] = json.encodeToString(
                ListSerializer(CustomClubRule.serializer()),
                customClubRules
            )
        }
    }

    suspend fun saveImageServerConfig(config: PrivateImageServerConfig) {
        context.dataStore.edit { prefs ->
            val nextVersion = (prefs[Keys.CONFIG_VERSION] ?: 1L) + 1L
            prefs[Keys.IMAGES_ENABLED] = config.imagesEnabled
            prefs[Keys.SOURCE_MODE] = config.sourceMode.name
            prefs[Keys.BASE_URL] = config.baseUrl.trim()
            prefs[Keys.URL_TEMPLATE] = config.urlTemplate.trim().ifEmpty { "{baseUrl}/{id}.{ext}" }
            prefs[Keys.DEFAULT_EXT] = config.defaultExtension.trim().trimStart('.').ifEmpty { "jpeg" }
            prefs[Keys.ID_FIELD_OVERRIDE] = config.idFieldOverride.trim()
            prefs[Keys.REWRITE_GITHUB_BLOB] = config.rewriteGithubBlobToRaw
            prefs[Keys.AUTH_TYPE] = config.authType.name
            prefs[Keys.BEARER_TOKEN_ENC] = secretCipher.encrypt(config.bearerToken.trim())
            prefs[Keys.BASIC_USER] = config.basicUsername.trim()
            prefs[Keys.BASIC_PASS_ENC] = secretCipher.encrypt(config.basicPassword)
            prefs[Keys.CUSTOM_HEADER_NAME] = config.customHeaderName.trim().ifEmpty { "X-API-Key" }
            prefs[Keys.CUSTOM_HEADER_VALUE_ENC] = secretCipher.encrypt(config.customHeaderValue)
            prefs[Keys.ALLOW_CLEARTEXT_HTTP] = config.allowCleartextHttp
            prefs[Keys.ALLOW_SELF_SIGNED] = config.allowSelfSignedCerts
            prefs[Keys.CONFIG_VERSION] = nextVersion
        }
    }

    suspend fun setImagesEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IMAGES_ENABLED] = enabled
            prefs[Keys.CONFIG_VERSION] = (prefs[Keys.CONFIG_VERSION] ?: 1L) + 1L
        }
    }

    suspend fun loadSavedDatasetState(datasetId: String, schemaFingerprint: String): SavedDatasetState? {
        val prefs = context.dataStore.data.first()
        val exactKey = stringPreferencesKey("dataset_state_$datasetId")
        val exactRaw = prefs[exactKey]
        if (exactRaw != null) {
            return runCatching { json.decodeFromString(SavedDatasetState.serializer(), exactRaw) }.getOrNull()
        }
        val schemaKey = stringPreferencesKey("schema_roles_$schemaFingerprint")
        val rolesRaw = prefs[schemaKey] ?: return null
        val roles = runCatching { json.decodeFromString(CardRoleConfig.serializer(), rolesRaw) }.getOrNull()
        return roles?.let { SavedDatasetState(cardRoles = it) }
    }

    suspend fun saveDatasetState(
        datasetId: String,
        schemaFingerprint: String,
        state: SavedDatasetState
    ) {
        context.dataStore.edit { prefs ->
            val exactKey = stringPreferencesKey("dataset_state_$datasetId")
            prefs[exactKey] = json.encodeToString(SavedDatasetState.serializer(), state)
            state.cardRoles?.let { roles ->
                val schemaKey = stringPreferencesKey("schema_roles_$schemaFingerprint")
                prefs[schemaKey] = json.encodeToString(CardRoleConfig.serializer(), roles)
            }
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
