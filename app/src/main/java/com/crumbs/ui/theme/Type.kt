package com.crumbs.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.crumbs.R

/** The shop sign: the wordmark and the crumb itself. */
val Caprasimo = FontFamily(Font(R.font.caprasimo_regular, FontWeight.Normal))

/** The printer: everything else on the receipt and the keys. */
val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
)

object ReceiptType {
    val wordmark = TextStyle(fontFamily = Caprasimo, fontSize = 42.sp, lineHeight = 46.sp, color = Ink)
    val crumb = TextStyle(fontFamily = Caprasimo, fontSize = 104.sp, lineHeight = 104.sp, color = Ink)

    /**
     * Caprasimo leaves 0.28 em empty above its numerals and 0.23 em below the baseline, and a
     * single line ignores lineHeight. These are cut off the [crumb] line so the numeral sits
     * 6sp under whatever is above it and the cent sign's tail still fits.
     */
    val crumbTrimTop = 23.sp
    val crumbTrimBottom = 8.sp
    val crumbFor = TextStyle(fontFamily = Caprasimo, fontSize = 30.sp, lineHeight = 36.sp, color = Ink)

    val line = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp, color = Ink)
    val lineStrong = line.copy(fontWeight = FontWeight.Medium)
    val total = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp, color = Ink)
    val note = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp, color = InkFaded)
    val stamp = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, color = StampRed)

    val key = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
    val keyPrimary = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Ink)
}

/** Material components that Crumbs does not draw itself still print in the receipt face. */
val Typography = Typography().run {
    copy(
        bodyLarge = bodyLarge.copy(fontFamily = PlexMono),
        bodyMedium = bodyMedium.copy(fontFamily = PlexMono),
        bodySmall = bodySmall.copy(fontFamily = PlexMono),
        labelLarge = labelLarge.copy(fontFamily = PlexMono),
        titleMedium = titleMedium.copy(fontFamily = PlexMono),
    )
}
