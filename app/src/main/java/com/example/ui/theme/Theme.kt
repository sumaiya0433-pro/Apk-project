package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.model.ShopThemeId

val ShopShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SumaiyaTelecomTheme(
    themeId: ShopThemeId = ShopThemeId.AMBER,
    useDynamicColor: Boolean = false,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkSys = isSystemInDarkTheme()
    val scheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkSys && themeId.darkScheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        buildShopColorScheme(themeId)
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = buildShopTypography(fontScale),
        shapes = ShopShapes,
        content = content
    )
}
