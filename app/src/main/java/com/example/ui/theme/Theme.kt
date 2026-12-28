package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalAreeThemeSpec = staticCompositionLocalOf { AreeThemes.rosewoodDusk }

private val AreeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun AreeTheme(
    themeSpec: AreeThemeSpec = AreeThemes.rosewoodDusk,
    fontStyle: String = "romantic",
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalAreeThemeSpec provides themeSpec) {
        MaterialTheme(
            colorScheme = themeSpec.colorScheme,
            typography = buildAreeTypography(fontStyle),
            shapes = AreeShapes,
            content = content
        )
    }
}
