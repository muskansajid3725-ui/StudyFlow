package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudyFlowDarkColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF232252),
    onPrimaryContainer = Color(0xFFE7E4FF),
    secondary = SecondaryAccent,
    onSecondary = Color(0xFF042630),
    secondaryContainer = Color(0xFF103247),
    onSecondaryContainer = Color(0xFFD6F7FF),
    tertiary = Color(0xFFA78BFA),
    tertiaryContainer = Color(0xFF2B2252),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkPrimarySurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSecondarySurface,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLow = Color(0xFF11182A),
    surfaceContainer = DarkPrimarySurface,
    surfaceContainerHigh = DarkSecondarySurface,
    outline = Color(0x24FFFFFF),
    outlineVariant = DarkSubtleBorder,
    error = StudyDanger,
    onError = Color.White,
    errorContainer = StudyDangerContainerDark,
    onErrorContainer = Color(0xFFFFD8DF)
)

private val StudyFlowLightColorScheme = lightColorScheme(
    primary = PrimaryAccentLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE9FF),
    onPrimaryContainer = Color(0xFF1E1966),
    secondary = SecondaryAccentLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F7FC),
    onSecondaryContainer = Color(0xFF073B4C),
    tertiary = Color(0xFF7C3AED),
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF2E1065),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightPrimarySurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSecondarySurface,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLow = Color(0xFFF8FAFF),
    surfaceContainer = Color(0xFFF1F5FD),
    surfaceContainerHigh = Color(0xFFE6ECF8),
    outline = Color(0x280F172A),
    outlineVariant = LightSubtleBorder,
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = StudyDangerContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val StudyFlowShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class StudySemanticColors(
    val primarySurface: Color,
    val secondarySurface: Color,
    val border: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val missed: Color,
    val missedContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val isDark: Boolean
)

val LocalStudyColors = staticCompositionLocalOf {
    StudySemanticColors(
        primarySurface = DarkPrimarySurface,
        secondarySurface = DarkSecondarySurface,
        border = DarkSubtleBorder,
        primaryAccent = PrimaryAccent,
        secondaryAccent = SecondaryAccent,
        success = StudySuccess,
        successContainer = StudySuccessContainerDark,
        warning = StudyWarning,
        warningContainer = StudyWarningContainerDark,
        missed = StudyDanger,
        missedContainer = StudyDangerContainerDark,
        info = StudyInfo,
        infoContainer = StudyInfoContainerDark,
        glassSurface = Color(0xC810172A),
        glassBorder = Color(0x29FFFFFF),
        isDark = true
    )
}

@Composable
fun StudyFlowTheme(
    darkTheme: Boolean = true,
    useBengaliFont: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudyFlowDarkColorScheme else StudyFlowLightColorScheme
    val semanticColors = if (darkTheme) {
        StudySemanticColors(
            primarySurface = DarkPrimarySurface,
            secondarySurface = DarkSecondarySurface,
            border = DarkSubtleBorder,
            primaryAccent = PrimaryAccent,
            secondaryAccent = SecondaryAccent,
            success = StudySuccess,
            successContainer = StudySuccessContainerDark,
            warning = StudyWarning,
            warningContainer = StudyWarningContainerDark,
            missed = StudyDanger,
            missedContainer = StudyDangerContainerDark,
            info = StudyInfo,
            infoContainer = StudyInfoContainerDark,
            glassSurface = Color(0xCC11182C),
            glassBorder = Color(0x2AFFFFFF),
            isDark = true
        )
    } else {
        StudySemanticColors(
            primarySurface = LightPrimarySurface,
            secondarySurface = LightSecondarySurface,
            border = LightSubtleBorder,
            primaryAccent = PrimaryAccentLight,
            secondaryAccent = SecondaryAccentLight,
            success = Color(0xFF10B981),
            successContainer = StudySuccessContainerLight,
            warning = Color(0xFFF59E0B),
            warningContainer = StudyWarningContainerLight,
            missed = Color(0xFFE11D48),
            missedContainer = StudyDangerContainerLight,
            info = Color(0xFF0EA5E9),
            infoContainer = StudyInfoContainerLight,
            glassSurface = Color(0xD8FFFFFF),
            glassBorder = Color(0x246355F6),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalStudyColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = studyFlowTypography(useBengaliFont),
            shapes = StudyFlowShapes,
            content = content
        )
    }
}
