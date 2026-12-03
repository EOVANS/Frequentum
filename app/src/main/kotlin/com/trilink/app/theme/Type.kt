package com.trilink.app.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/**
 * CJK-friendly type scale: every body style keeps lineHeight >= 1.4 x fontSize
 * (AI_RULES R4.3) and includeFontPadding stays false (Compose default).
 */
private val Base = Typography()

val FrequentumTypography =
    Base.copy(
        displaySmall =
            Base.displaySmall.copy(
                fontSize = 36.sp,
                lineHeight = 44.sp,
            ),
        headlineMedium =
            Base.headlineMedium.copy(
                fontSize = 28.sp,
                lineHeight = 36.sp,
            ),
        headlineSmall =
            Base.headlineSmall.copy(
                fontSize = 24.sp,
                lineHeight = 32.sp,
            ),
        titleLarge =
            Base.titleLarge.copy(
                fontSize = 22.sp,
                lineHeight = 30.sp,
            ),
        titleMedium =
            Base.titleMedium.copy(
                fontSize = 16.sp,
                lineHeight = 24.sp,
            ),
        bodyLarge =
            Base.bodyLarge.copy(
                fontSize = 16.sp,
                lineHeight = 24.sp,
            ),
        bodyMedium =
            Base.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 21.sp,
            ),
        bodySmall =
            Base.bodySmall.copy(
                fontSize = 12.sp,
                lineHeight = 18.sp,
            ),
        labelLarge =
            Base.labelLarge.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
    )

/** Monospaced, tabular figures for RSSI / frequency / capacity values. */
val NumericTextStyle: TextStyle =
    TextStyle(
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        fontFeatureSettings = "tnum",
    )
