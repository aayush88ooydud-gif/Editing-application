package com.example.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CaptionFontOption

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val MontserratFamily = FontFamily(
    Font(R.font.montserrat, FontWeight.Normal),
    Font(R.font.montserrat, FontWeight.Bold)
)

val BangersFamily = FontFamily(
    Font(R.font.bangers, FontWeight.Normal),
    Font(R.font.bangers, FontWeight.Bold)
)

val AntonFamily = FontFamily(Font(R.font.anton, FontWeight.Normal), Font(R.font.anton, FontWeight.Bold))
val BebasNeueFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal), Font(R.font.bebas_neue, FontWeight.Bold))
val PoppinsFamily = FontFamily(Font(R.font.poppins, FontWeight.Normal), Font(R.font.poppins, FontWeight.Bold))
val OswaldFamily = FontFamily(Font(R.font.oswald, FontWeight.Normal), Font(R.font.oswald, FontWeight.Bold))
val InterFamily = FontFamily(Font(R.font.inter, FontWeight.Normal), Font(R.font.inter, FontWeight.Bold))
val RobotoFamily = FontFamily(Font(R.font.roboto, FontWeight.Normal), Font(R.font.roboto, FontWeight.Bold))
val LeagueSpartanFamily = FontFamily(Font(R.font.league_spartan, FontWeight.Normal), Font(R.font.league_spartan, FontWeight.Bold))
val ArchivoBlackFamily = FontFamily(Font(R.font.archivo_black, FontWeight.Normal), Font(R.font.archivo_black, FontWeight.Bold))
val BarlowCondensedFamily = FontFamily(Font(R.font.barlow_condensed, FontWeight.Normal), Font(R.font.barlow_condensed, FontWeight.Bold))
val TekoFamily = FontFamily(Font(R.font.teko, FontWeight.Normal), Font(R.font.teko, FontWeight.Bold))
val FredokaFamily = FontFamily(Font(R.font.fredoka, FontWeight.Normal), Font(R.font.fredoka, FontWeight.Bold))
val PlayfairDisplayFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal), Font(R.font.playfair_display, FontWeight.Bold))
val CaveatFamily = FontFamily(Font(R.font.caveat, FontWeight.Normal), Font(R.font.caveat, FontWeight.Bold))
val NotoSansDevanagariFamily = FontFamily(
    Font(R.font.noto_sans_devanagari, FontWeight.Normal),
    Font(R.font.noto_sans_devanagari, FontWeight.Bold)
)

fun containsDevanagari(text: String): Boolean = text.any { ch -> ch in '\u0900'..'\u097F' }

@FontRes
fun CaptionFontOption.toFontResId(forText: String = ""): Int {
    if (forText.isNotEmpty() && containsDevanagari(forText) && !supportsDevanagari) {
        return R.font.noto_sans_devanagari
    }
    return when (this) {
        CaptionFontOption.ANTON -> R.font.anton
        CaptionFontOption.BEBAS_NEUE -> R.font.bebas_neue
        CaptionFontOption.MONTSERRAT -> R.font.montserrat
        CaptionFontOption.POPPINS -> R.font.poppins
        CaptionFontOption.OSWALD -> R.font.oswald
        CaptionFontOption.INTER -> R.font.inter
        CaptionFontOption.ROBOTO -> R.font.roboto
        CaptionFontOption.LEAGUE_SPARTAN -> R.font.league_spartan
        CaptionFontOption.ARCHIVO_BLACK -> R.font.archivo_black
        CaptionFontOption.BARLOW_CONDENSED -> R.font.barlow_condensed
        CaptionFontOption.TEKO -> R.font.teko
        CaptionFontOption.PLUS_JAKARTA -> R.font.plus_jakarta_sans
        CaptionFontOption.SPACE_GROTESK -> R.font.space_grotesk
        CaptionFontOption.BANGERS -> R.font.bangers
        CaptionFontOption.FREDOKA -> R.font.fredoka
        CaptionFontOption.PLAYFAIR_DISPLAY -> R.font.playfair_display
        CaptionFontOption.CAVEAT -> R.font.caveat
        CaptionFontOption.JETBRAINS_MONO -> R.font.jetbrains_mono
        CaptionFontOption.NOTO_SANS_DEVANAGARI -> R.font.noto_sans_devanagari
    }
}

fun CaptionFontOption.toComposeFontFamily(forText: String = ""): FontFamily {
    if (forText.isNotEmpty() && containsDevanagari(forText) && !supportsDevanagari) {
        return NotoSansDevanagariFamily
    }
    return when (this) {
        CaptionFontOption.ANTON -> AntonFamily
        CaptionFontOption.BEBAS_NEUE -> BebasNeueFamily
        CaptionFontOption.MONTSERRAT -> MontserratFamily
        CaptionFontOption.POPPINS -> PoppinsFamily
        CaptionFontOption.OSWALD -> OswaldFamily
        CaptionFontOption.INTER -> InterFamily
        CaptionFontOption.ROBOTO -> RobotoFamily
        CaptionFontOption.LEAGUE_SPARTAN -> LeagueSpartanFamily
        CaptionFontOption.ARCHIVO_BLACK -> ArchivoBlackFamily
        CaptionFontOption.BARLOW_CONDENSED -> BarlowCondensedFamily
        CaptionFontOption.TEKO -> TekoFamily
        CaptionFontOption.PLUS_JAKARTA -> PlusJakartaFamily
        CaptionFontOption.SPACE_GROTESK -> SpaceGroteskFamily
        CaptionFontOption.BANGERS -> BangersFamily
        CaptionFontOption.FREDOKA -> FredokaFamily
        CaptionFontOption.PLAYFAIR_DISPLAY -> PlayfairDisplayFamily
        CaptionFontOption.CAVEAT -> CaveatFamily
        CaptionFontOption.JETBRAINS_MONO -> JetBrainsMonoFamily
        CaptionFontOption.NOTO_SANS_DEVANAGARI -> NotoSansDevanagariFamily
    }
}

val ClipGenTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
)
