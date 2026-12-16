package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val OrbitronFamily = FontFamily(Font(R.font.orbitron, FontWeight.ExtraBold))
val PoppinsFamily = FontFamily(Font(R.font.poppins, FontWeight.SemiBold))
val BodyJakartaFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))

fun buildShopTypography(fontScale: Float = 1.0f): Typography {
    val s = fontScale.coerceIn(0.85f, 1.25f)
    return Typography(
        displaySmall = TextStyle(
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (28 * s).sp,
            letterSpacing = 1.2.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22 * s).sp,
            lineHeight = (28 * s).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18 * s).sp,
            lineHeight = (24 * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17 * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15 * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = BodyJakartaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13.5 * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = BodyJakartaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15 * s).sp,
            lineHeight = (21 * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = BodyJakartaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5 * s).sp,
            lineHeight = (19 * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = BodyJakartaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12 * s).sp,
            lineHeight = (16 * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13 * s).sp
        ),
        labelMedium = TextStyle(
            fontFamily = BodyJakartaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11.5 * s).sp
        ),
        labelSmall = TextStyle(
            fontFamily = BodyJakartaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (10.5 * s).sp
        )
    )
}
