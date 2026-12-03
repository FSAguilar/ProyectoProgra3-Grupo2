package com.example.vamospues.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.vamospues.R

private val Manrope = FontFamily(
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

private val Roboto = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
)

private fun honeyMistTextStyle(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
)

val BrandTypography = honeyMistTextStyle(Manrope, FontWeight.ExtraBold, 28, 36)

// En los roles sin medidas en Figma se conserva la escala de Material 3.
private val MaterialTypography = Typography()

val Typography = Typography(
    displayLarge = MaterialTypography.displayLarge.copy(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
    ),
    displayMedium = honeyMistTextStyle(Manrope, FontWeight.ExtraBold, 34, 42),
    displaySmall = MaterialTypography.displaySmall.copy(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
    ),
    headlineLarge = honeyMistTextStyle(Manrope, FontWeight.Bold, 28, 36),
    headlineMedium = honeyMistTextStyle(Manrope, FontWeight.Bold, 26, 34),
    headlineSmall = honeyMistTextStyle(Manrope, FontWeight.Bold, 24, 32),
    titleLarge = honeyMistTextStyle(Manrope, FontWeight.SemiBold, 20, 28),
    titleMedium = honeyMistTextStyle(Manrope, FontWeight.SemiBold, 16, 24),
    titleSmall = MaterialTypography.titleSmall.copy(
        fontFamily = Manrope,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = honeyMistTextStyle(Roboto, FontWeight.Normal, 16, 24),
    bodyMedium = honeyMistTextStyle(Roboto, FontWeight.Normal, 14, 20),
    bodySmall = honeyMistTextStyle(Roboto, FontWeight.Normal, 12, 16),
    labelLarge = honeyMistTextStyle(Manrope, FontWeight.Bold, 14, 20),
    labelMedium = honeyMistTextStyle(Roboto, FontWeight.Medium, 12, 16),
    labelSmall = honeyMistTextStyle(Roboto, FontWeight.Medium, 11, 16),
)
