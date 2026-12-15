package com.beautifuljsonsorter.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ImageSourceMode(val label: String, val description: String) {
    AUTO_SMART(
        label = "Smart Auto",
        description = "Uses your private Base URL if configured (rewriting JSON image URLs or building {baseUrl}/{id}.{ext}), otherwise falls back to JSON image URLs."
    ),
    BASE_URL_OVERRIDE(
        label = "Private Base URL",
        description = "Extracts the filename from image_url (or falls back to {id}.{ext}) and loads it from your private server URL."
    ),
    URL_TEMPLATE(
        label = "URL Template",
        description = "Constructs every image URL from a template using record fields like {id}, {_key}, {student_id}, or {filename}."
    ),
    JSON_URL_DIRECT(
        label = "JSON URL Direct",
        description = "Loads the exact URL from the JSON record (with optional GitHub blob-to-raw rewrite) using your configured server auth headers."
    )
}

@Serializable
enum class AuthType(val label: String) {
    NONE("No Auth"),
    BEARER_TOKEN("Bearer Token"),
    BASIC_AUTH("Basic Auth"),
    CUSTOM_HEADER("Custom Header")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class AccentColorPreset(val label: String, val previewHex: Long, val hue: Float, val isMonochrome: Boolean = false) {
    INDIGO("Indigo", 0xFF3951B5L, 228f),
    EMERALD("Emerald", 0xFF0F766EL, 174f),
    OCEAN("Ocean", 0xFF0284C7L, 200f),
    VIOLET("Violet", 0xFF6D28D9L, 263f),
    ROSE("Rose", 0xFFBE185DL, 333f),
    CRIMSON("Crimson", 0xFFB91C1CL, 0f),
    AMBER("Amber", 0xFFB45309L, 30f),
    GRAPHITE("Graphite", 0xFF4B5563L, 215f, isMonochrome = true),
    CUSTOM("Custom", 0xFF00897BL, 174f)
}

@Serializable
data class PrivateImageServerConfig(
    val imagesEnabled: Boolean = false,
    val sourceMode: ImageSourceMode = ImageSourceMode.AUTO_SMART,
    val baseUrl: String = "",
    val urlTemplate: String = "{baseUrl}/{id}.{ext}",
    val defaultExtension: String = "jpeg",
    val idFieldOverride: String = "",
    val rewriteGithubBlobToRaw: Boolean = true,
    val authType: AuthType = AuthType.NONE,
    val bearerToken: String = "",
    val basicUsername: String = "",
    val basicPassword: String = "",
    val customHeaderName: String = "X-API-Key",
    val customHeaderValue: String = "",
    val allowCleartextHttp: Boolean = true,
    val allowSelfSignedCerts: Boolean = false,
    val configVersion: Long = 1L
) {
    val isPrivateServerConfigured: Boolean
        get() = when (sourceMode) {
            ImageSourceMode.URL_TEMPLATE -> urlTemplate.isNotBlank() &&
                (!urlTemplate.contains("{baseUrl}") || baseUrl.isNotBlank())
            ImageSourceMode.BASE_URL_OVERRIDE -> baseUrl.isNotBlank()
            ImageSourceMode.AUTO_SMART -> baseUrl.isNotBlank() || authType != AuthType.NONE
            ImageSourceMode.JSON_URL_DIRECT -> true
        }
}

@Serializable
data class CustomClubRule(
    val id: String,
    val targetLabel: String,
    val aliases: List<String>,
    val enabled: Boolean = true
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentColorPreset: AccentColorPreset = AccentColorPreset.INDIGO,
    val customAccentHue: Float = 200f,
    val viewLayoutMode: ViewLayoutMode = ViewLayoutMode.CARDS,
    val defaultHideEmptyRecords: Boolean = true,
    val autoClubObvious: Boolean = true,
    val customClubRules: List<CustomClubRule> = emptyList(),
    val imageServer: PrivateImageServerConfig = PrivateImageServerConfig()
)
