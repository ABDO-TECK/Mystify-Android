package com.mystify.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mystify.android.R

/**
 * Bundled `Spotify Mix UI` fonts matching upstream `assets/fonts/` and `themes.rs`.
 */
val SpotifyMixUiFontFamily = FontFamily(
    Font(R.font.spotify_mix_ui_regular, weight = FontWeight.Normal),
    Font(R.font.spotify_mix_ui_regular, weight = FontWeight.Medium),
    Font(R.font.spotify_mix_ui_bold, weight = FontWeight.SemiBold),
    Font(R.font.spotify_mix_ui_bold, weight = FontWeight.Bold),
)

val SpotifyMixTitleFontFamily = FontFamily(
    Font(R.font.spotify_mix_ui_title_bold, weight = FontWeight.Bold),
    Font(R.font.spotify_mix_ui_title_extrabold, weight = FontWeight.ExtraBold),
)

/**
 * Bundled `IBM Plex Sans Arabic` (SIL OFL 1.1) — closest legal open-source counterpart
 * to Apple's SF Arabic for clean, high-legibility iOS-style Arabic typography.
 */
val ArabicUiFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, weight = FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, weight = FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, weight = FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.Bold),
)

val ArabicTitleFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_semibold, weight = FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.Bold),
    Font(R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.ExtraBold),
)

/**
 * Returns `true` when [text] contains any Arabic script characters (including presentation forms).
 */
fun hasArabicScript(text: String): Boolean =
    text.any { ch ->
        val code = ch.code
        code in 0x0600..0x06FF ||
            code in 0x0750..0x077F ||
            code in 0x08A0..0x08FF ||
            code in 0xFB50..0xFDFF ||
            code in 0xFE70..0xFEFF
    }

/**
 * Automatically switches any media title/artist/playlist/lyric [TextStyle] to the crisp
 * iPhone-style `IBM Plex Sans Arabic` font when [text] contains Arabic characters, even
 * if the app UI language is set to English or any other language.
 */
fun TextStyle.withArabicScriptFallback(text: String, isTitle: Boolean = false): TextStyle =
    if (hasArabicScript(text)) {
        copy(fontFamily = if (isTitle) ArabicTitleFontFamily else ArabicUiFontFamily)
    } else {
        this
    }

/**
 * Returns `true` when [languageTag] uses Arabic script (e.g. `"ar"`, `"ar-EG"`, `"ar_SA"`).
 */
fun shouldUseArabicTypography(languageTag: String?): Boolean {
    if (languageTag.isNullOrBlank()) return false
    val primary = languageTag.trim().lowercase().replace('_', '-').substringBefore('-')
    return primary == "ar"
}

/**
 * Builds Mystify's [Typography] scale using `IBM Plex Sans Arabic` with expanded line heights
 * in Arabic so diacritics and descenders render cleanly without clipping.
 */
fun mystifyTypography(isArabic: Boolean): Typography {
    val bodyFamily = if (isArabic) ArabicUiFontFamily else SpotifyMixUiFontFamily
    val titleFamily = if (isArabic) ArabicTitleFontFamily else SpotifyMixTitleFontFamily
    return Typography(
        displaySmall = TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = if (isArabic) 40.sp else 36.sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = titleFamily,
            fontWeight = if (isArabic) FontWeight.Bold else FontWeight.ExtraBold,
            fontSize = 26.sp,
            lineHeight = if (isArabic) 36.sp else 32.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = if (isArabic) 28.sp else 24.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = if (isArabic) 25.sp else 22.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = if (isArabic) 23.sp else 20.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = if (isArabic) 21.sp else 18.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = if (isArabic) 19.sp else 16.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = if (isArabic) 17.sp else 14.sp,
        ),
    )
}

val MystifyTypography: Typography = mystifyTypography(isArabic = false)
