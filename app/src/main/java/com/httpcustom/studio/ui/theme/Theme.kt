package com.httpcustom.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF06060B)
val CardGlass = Color(0xFF10101A)
val BorderSubtle = Color(0xFF26263A)
val VioletPrimary = Color(0xFF8B5CF6)
val VioletDeep = Color(0xFF6D28D9)
val SilverText = Color(0xFFE5E7F5)
val MutedText = Color(0xFF8E92A8)
val ActiveEmerald = Color(0xFF10B981)
val ActiveEmeraldGlow = Color(0x3310B981)

private val DarkPalette = darkColorScheme(
    primary = VioletPrimary,
    secondary = ActiveEmerald,
    background = BgObsidian,
    surface = CardGlass,
    onPrimary = Color.White,
    onBackground = SilverText,
    onSurface = SilverText
)

@Composable
fun HttpCustomTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}
