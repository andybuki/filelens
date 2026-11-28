package com.filelens.commander.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import app.com.filelens.R

// =============================================================================
// Fonts (Google Play build)
// The minimal design tokens (min/tokens.css) call for Roboto + Roboto Mono so
// the Android build matches the web preview. Stock Android resolves
// FontFamily.Default to Roboto, but OEM skins (Samsung One UI, Xiaomi MIUI…)
// substitute their own house font — same goes for FontFamily.Monospace which
// is almost never Roboto Mono. To avoid that drift we pull both families from
// Google Fonts' downloadable provider so every device renders identically.
// The fdroid flavour bundles the same families instead (src/fdroid/).
// =============================================================================

private val GoogleFontsProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private fun robotoFont(weight: FontWeight) = Font(
    googleFont = GoogleFont("Roboto"),
    fontProvider = GoogleFontsProvider,
    weight = weight
)

private fun robotoMonoFont(weight: FontWeight) = Font(
    googleFont = GoogleFont("Roboto Mono"),
    fontProvider = GoogleFontsProvider,
    weight = weight
)

val Roboto: FontFamily = FontFamily(
    robotoFont(FontWeight.Normal),
    robotoFont(FontWeight.Medium),
    robotoFont(FontWeight.SemiBold),
    robotoFont(FontWeight.Bold),
    robotoFont(FontWeight.Black)
)

val RobotoMono: FontFamily = FontFamily(
    robotoMonoFont(FontWeight.Normal),
    robotoMonoFont(FontWeight.Medium),
    robotoMonoFont(FontWeight.SemiBold)
)
