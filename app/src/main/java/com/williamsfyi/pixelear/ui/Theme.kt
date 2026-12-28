/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** On a Pixel, the system's own Google Sans; elsewhere the default sans-serif. */
private val PixelSans = FontFamily(
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Normal),
    Font(DeviceFontFamilyName("google-sans-medium"), FontWeight.Medium),
    Font(DeviceFontFamilyName("google-sans-bold"), FontWeight.Bold),
)
private val PixelSansText = FontFamily(
    Font(DeviceFontFamilyName("google-sans-text"), FontWeight.Normal),
    Font(DeviceFontFamilyName("google-sans-text-medium"), FontWeight.Medium),
)

private val PixelType = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = PixelSans), displayMedium = t.displayMedium.copy(fontFamily = PixelSans),
        displaySmall = t.displaySmall.copy(fontFamily = PixelSans), headlineLarge = t.headlineLarge.copy(fontFamily = PixelSans),
        headlineMedium = t.headlineMedium.copy(fontFamily = PixelSans), headlineSmall = t.headlineSmall.copy(fontFamily = PixelSans),
        titleLarge = t.titleLarge.copy(fontFamily = PixelSans), titleMedium = t.titleMedium.copy(fontFamily = PixelSans, fontWeight = FontWeight.Medium),
        titleSmall = t.titleSmall.copy(fontFamily = PixelSans, fontWeight = FontWeight.Medium),
        bodyLarge = t.bodyLarge.copy(fontFamily = PixelSansText), bodyMedium = t.bodyMedium.copy(fontFamily = PixelSansText),
        bodySmall = t.bodySmall.copy(fontFamily = PixelSansText), labelLarge = t.labelLarge.copy(fontFamily = PixelSansText, fontWeight = FontWeight.Medium),
        labelMedium = t.labelMedium.copy(fontFamily = PixelSansText), labelSmall = t.labelSmall.copy(fontFamily = PixelSansText),
    )
}

// Without wallpaper colours (screenshots, older phones): a calm teal palette of Pixel Ear's own.
private val Light = lightColorScheme(
    primary = Color(0xFF00696B), onPrimary = Color.White, primaryContainer = Color(0xFF9CF1F2), onPrimaryContainer = Color(0xFF002020),
    secondary = Color(0xFF4A6363), secondaryContainer = Color(0xFFCCE8E7), onSecondaryContainer = Color(0xFF051F1F),
    tertiary = Color(0xFF4B607C), tertiaryContainer = Color(0xFFD3E4FF), onTertiaryContainer = Color(0xFF041C35),
    surface = Color(0xFFF4FBFA), surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEEF5F4),
    surfaceContainer = Color(0xFFE9EFEE), surfaceContainerHigh = Color(0xFFE3E9E9), surfaceContainerHighest = Color(0xFFDDE4E3),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF80D4D5), onPrimary = Color(0xFF003738), primaryContainer = Color(0xFF004F51), onPrimaryContainer = Color(0xFF9CF1F2),
    secondary = Color(0xFFB0CCCB), secondaryContainer = Color(0xFF324B4B), onSecondaryContainer = Color(0xFFCCE8E7),
    tertiary = Color(0xFFB3C8E8), tertiaryContainer = Color(0xFF334863), onTertiaryContainer = Color(0xFFD3E4FF),
    surface = Color(0xFF0E1515), surfaceContainerLowest = Color(0xFF090F0F), surfaceContainerLow = Color(0xFF161D1D),
    surfaceContainer = Color(0xFF1A2121), surfaceContainerHigh = Color(0xFF252B2B), surfaceContainerHighest = Color(0xFF2F3636),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelEarTheme(dark: Boolean = isSystemInDarkTheme(), dynamic: Boolean = true, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), typography = PixelType, content = content)
}
