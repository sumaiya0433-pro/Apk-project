package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.model.ShopThemeId

object ShopColors {
    val EmeraldIn = Color(0xFF34C759)   // --success from styles.css
    val CrimsonOut = Color(0xFFFF3B30)  // --danger from styles.css
    val AmberWarn = Color(0xFFF59E0B)   // --accent from styles.css
    val CyanInfo = Color(0xFF0A84FF)    // --info from styles.css
    val IndigoAccent = Color(0xFF6366F1)
}

fun buildShopColorScheme(themeId: ShopThemeId): ColorScheme = when (themeId) {
    // Exact :root amber OLED dark palette from asi-shop.vercel.app/styles.css
    ShopThemeId.AMBER -> darkColorScheme(
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF000000),
        primaryContainer = Color(0xFF3D2800),
        onPrimaryContainer = Color(0xFFFDE68A),
        secondary = Color(0xFF0A84FF),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF0A2E52),
        onSecondaryContainer = Color(0xFFBBE0FF),
        tertiary = Color(0xFF34C759),
        background = Color(0xFF000000),
        onBackground = Color(0xFFF2F2F7),
        surface = Color(0xFF1C1C1E),
        onSurface = Color(0xFFF2F2F7),
        surfaceVariant = Color(0xFF2C2C2E),
        onSurfaceVariant = Color(0xFFAEAEB2),
        outline = Color(0xFF3A3A3C),
        error = Color(0xFFFF3B30)
    )
    ShopThemeId.CYAN -> darkColorScheme(
        primary = Color(0xFF06B6D4),
        onPrimary = Color(0xFF001F26),
        primaryContainer = Color(0xFF083344),
        onPrimaryContainer = Color(0xFFA5F3FC),
        secondary = Color(0xFF0A84FF),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF0D2E47),
        onSecondaryContainer = Color(0xFFBAE6FD),
        tertiary = Color(0xFF34C759),
        background = Color(0xFF020B14),
        onBackground = Color(0xFFECFEFF),
        surface = Color(0xFF0A1E30),
        onSurface = Color(0xFFECFEFF),
        surfaceVariant = Color(0xFF061522),
        onSurfaceVariant = Color(0xFF99F6E4),
        outline = Color(0xFF155E75),
        error = Color(0xFFFF3B30)
    )
    ShopThemeId.GREEN -> darkColorScheme(
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF002116),
        primaryContainer = Color(0xFF064E3B),
        onPrimaryContainer = Color(0xFFA7F3D0),
        secondary = Color(0xFF0A84FF),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF0B3B2B),
        onSecondaryContainer = Color(0xFFD1FAE5),
        tertiary = Color(0xFF34C759),
        background = Color(0xFF03140D),
        onBackground = Color(0xFFF0FDF4),
        surface = Color(0xFF0C2D20),
        onSurface = Color(0xFFF0FDF4),
        surfaceVariant = Color(0xFF041811),
        onSurfaceVariant = Color(0xFFA7F3D0),
        outline = Color(0xFF065F46),
        error = Color(0xFFFF3B30)
    )
    ShopThemeId.PURPLE -> darkColorScheme(
        primary = Color(0xFFA855F7),
        onPrimary = Color(0xFF210042),
        primaryContainer = Color(0xFF3B0764),
        onPrimaryContainer = Color(0xFFE9D5FF),
        secondary = Color(0xFF0A84FF),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF2E164D),
        onSecondaryContainer = Color(0xFFF3E8FF),
        tertiary = Color(0xFF34C759),
        background = Color(0xFF12061F),
        onBackground = Color(0xFFFAF5FF),
        surface = Color(0xFF231038),
        onSurface = Color(0xFFFAF5FF),
        surfaceVariant = Color(0xFF140821),
        onSurfaceVariant = Color(0xFFE9D5FF),
        outline = Color(0xFF581C87),
        error = Color(0xFFFF3B30)
    )
    ShopThemeId.DAYLIGHT -> lightColorScheme(
        primary = Color(0xFF007AFF),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0F0FF),
        onPrimaryContainer = Color(0xFF003B7A),
        secondary = Color(0xFFF59E0B),
        onSecondary = Color.Black,
        secondaryContainer = Color(0xFFFEF3C7),
        onSecondaryContainer = Color(0xFF78350F),
        tertiary = Color(0xFF34C759),
        background = Color(0xFFF2F2F7),
        onBackground = Color(0xFF000000),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF000000),
        surfaceVariant = Color(0xFFF2F2F7),
        onSurfaceVariant = Color(0xFF6C6C70),
        outline = Color(0xFFD1D1D6),
        error = Color(0xFFFF3B30)
    )
    ShopThemeId.VELVET -> darkColorScheme(
        primary = Color(0xFFF43F5E),
        onPrimary = Color(0xFF2A000A),
        primaryContainer = Color(0xFF4C0519),
        onPrimaryContainer = Color(0xFFFFE4E6),
        secondary = Color(0xFFF59E0B),
        onSecondary = Color(0xFF000000),
        secondaryContainer = Color(0xFF451A03),
        onSecondaryContainer = Color(0xFFFEF3C7),
        tertiary = Color(0xFF34C759),
        background = Color(0xFF0A060B),
        onBackground = Color(0xFFFFF1F2),
        surface = Color(0xFF160E17),
        onSurface = Color(0xFFFFF1F2),
        surfaceVariant = Color(0xFF271829),
        onSurfaceVariant = Color(0xFFBE95BE),
        outline = Color(0xFF432846),
        error = Color(0xFFFF3B30)
    )
}
