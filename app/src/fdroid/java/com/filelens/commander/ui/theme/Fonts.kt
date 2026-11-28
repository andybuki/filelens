package com.filelens.commander.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.com.filelens.R

// =============================================================================
// Fonts (F-Droid build)
// Same families and weights as the Play build, but bundled in the APK instead
// of downloaded through the Google Fonts provider (which needs Play services).
// Both files are variable fonts (one file per family, weight axis), licensed
// under the SIL Open Font License 1.1; the licence texts ship in
// assets/licenses/. Variable font axes are honoured from API 26 = minSdk.
//   res/font/roboto_variable.ttf       Roboto 3.015      (wght 100–900, wdth)
//   res/font/roboto_mono_variable.ttf  Roboto Mono 3.001 (wght 100–700)
// =============================================================================

// FontVariation via res fonts is still @ExperimentalTextApi in Compose UI 1.7.
@OptIn(ExperimentalTextApi::class)
private fun robotoFont(weight: FontWeight) = Font(
    resId = R.font.roboto_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

@OptIn(ExperimentalTextApi::class)
private fun robotoMonoFont(weight: FontWeight) = Font(
    resId = R.font.roboto_mono_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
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
