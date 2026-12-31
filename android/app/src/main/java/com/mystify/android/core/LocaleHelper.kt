package com.mystify.android.core

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Centralized runtime locale helper so every Activity, Application, and Service resolves
 * the exact same language tag (including cleanly reverting to true OS default when cleared).
 */
object LocaleHelper {
    private const val PREFS_NAME = "mystify_ui_prefs"
    private const val KEY_LANGUAGE = "app_language"

    /**
     * Returns `true` when [tag] belongs to a right-to-left script (`ar`, `he`, `iw`, `fa`, `ur`).
     */
    fun isRtlLanguageTag(tag: String?): Boolean {
        if (tag.isNullOrBlank()) return false
        val primary = tag.trim().lowercase().replace('_', '-').substringBefore('-')
        return primary in setOf("ar", "he", "iw", "fa", "ur")
    }

    /**
     * Returns [savedTag] when non-blank, otherwise falls back to [systemTag].
     */
    fun resolveEffectiveLocaleTag(savedTag: String?, systemTag: String?): String {
        val saved = savedTag?.trim().orEmpty()
        if (saved.isNotEmpty()) return saved
        val sys = systemTag?.trim().orEmpty()
        return sys.ifEmpty { "en" }
    }

    /**
     * Builds a localized [Configuration] updating both locale list and layout direction.
     */
    fun buildLocalizedConfiguration(baseConfig: Configuration, tag: String): Configuration {
        val locale = Locale.forLanguageTag(tag.trim().ifEmpty { "en" })
        val config = Configuration(baseConfig)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATION")
            config.setLocale(locale)
        }
        config.setLayoutDirection(locale)
        return config
    }

    private fun readSystemLocaleTag(): String {
        val sysConfig = Resources.getSystem().configuration
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            sysConfig.locales.get(0)?.toLanguageTag().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            sysConfig.locale?.toLanguageTag().orEmpty()
        }
    }

    fun savedLanguageTag(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE, "").orEmpty().trim()
    }

    fun currentLanguageTag(context: Context): String =
        resolveEffectiveLocaleTag(savedLanguageTag(context), readSystemLocaleTag())

    fun wrapContext(base: Context): Context {
        val effectiveTag = resolveEffectiveLocaleTag(
            savedTag = savedLanguageTag(base),
            systemTag = readSystemLocaleTag(),
        )
        val locale = Locale.forLanguageTag(effectiveTag)
        Locale.setDefault(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            LocaleList.setDefault(LocaleList(locale))
        }
        val config = buildLocalizedConfiguration(base.resources.configuration, effectiveTag)
        return base.createConfigurationContext(config)
    }

    /**
     * Synchronizes JVM defaults and the applicationContext resource configuration so OEM-cached
     * resource tables immediately drop the previous language before Activity recreation.
     */
    fun applyLocaleToApplication(context: Context) {
        val appCtx = context.applicationContext ?: context
        val effectiveTag = resolveEffectiveLocaleTag(
            savedTag = savedLanguageTag(appCtx),
            systemTag = readSystemLocaleTag(),
        )
        val locale = Locale.forLanguageTag(effectiveTag)
        Locale.setDefault(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            LocaleList.setDefault(LocaleList(locale))
        }
        val appRes = appCtx.resources
        val updatedConfig = buildLocalizedConfiguration(appRes.configuration, effectiveTag)
        @Suppress("DEPRECATION")
        appRes.updateConfiguration(updatedConfig, appRes.displayMetrics)
    }
}
