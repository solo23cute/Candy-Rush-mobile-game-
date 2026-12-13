package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val TitanOneFontFamily = FontFamily(
    Font(R.font.titan_one, FontWeight.Normal)
)

val Baloo2FontFamily = FontFamily(
    Font(R.font.baloo_2, FontWeight.Normal),
    Font(R.font.baloo_2, FontWeight.Bold)
)

val FredokaFontFamily = FontFamily(
    Font(R.font.fredoka, FontWeight.Normal),
    Font(R.font.fredoka, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

object CandyPalette {
    val SkyTop = Color(0xFFFFD4E9)
    val SkyMid = Color(0xFFFFB3D9)
    val SkyBottom = Color(0xFFC9B8FF)
    val NavyCard = Color(0xEB0C2C4E)
    val NavyDark = Color(0xF20C2C4E)
    val MakerBg = Color(0xFF101A2B)
    val CodeBg = Color(0xFF070D18)
    val TealBright = Color(0xFF2FE0D2)
    val TealDeep = Color(0xFF0FA6BD)
    val TealText = Color(0xFF033A44)
    val PinkBright = Color(0xFFFF8FC2)
    val PinkDeep = Color(0xFFE0457F)
    val GoldTop = Color(0xFFFFE98A)
    val GoldBottom = Color(0xFFFFC93D)
    val MintEquipped = Color(0xFF7EF7DD)
    val MintText = Color(0xFF9DFFE9)
    val IceBlue = Color(0xFFBFE6FF)
    val MutedBlue = Color(0xFF9FB4C9)
    val GoldHighlight = Color(0xFFFDE047)
}

private val CandyColorScheme = lightColorScheme(
    primary = CandyPalette.TealBright,
    onPrimary = CandyPalette.TealText,
    secondary = CandyPalette.PinkBright,
    onSecondary = Color.White,
    tertiary = CandyPalette.GoldBottom,
    background = CandyPalette.SkyTop,
    onBackground = Color.White,
    surface = CandyPalette.NavyCard,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF144078),
    onSurfaceVariant = CandyPalette.IceBlue,
    outline = Color.White
)

val CandyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.4.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = 0.25.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 17.sp
    )
)

val CandyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun CandyRushTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CandyColorScheme,
        typography = CandyTypography,
        shapes = CandyShapes,
        content = content
    )
}
