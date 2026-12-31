package com.mystify.android.core

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.util.Locale

/**
 * Centralized runtime locale helper so every Activity, Application, and Service resolves
 * the exact same language tag (including cleanly reverting to true OS default when cleared).
 */
object LocaleHelper {
    private const val PREFS_NAME = "mystify_ui_prefs"
    private const val KEY_LANGUAGE = "app_language"

    /**
     * Returns [savedTag] when non-blank, otherwise falls back to [systemTag].
     */
    fun resolveEffectiveLocaleTag(savedTag: String?, systemTag: String?): String {
        val saved = savedTag?.trim().orEmpty()
        if (saved.isNotEmpty()) return saved
        val sys = systemTag?.trim().orEmpty()
        return sys.ifEmpty { "en" }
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
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
