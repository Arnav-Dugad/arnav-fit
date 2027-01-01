package com.arnavdugad.fit.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Google Sans Flex (SIL Open Font License, see assets/licenses). */
@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, width: Float = 100f, round: Float = 0f) = FontFamily(
    Font(
        R.font.google_sans_flex,
        FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(width),
            FontVariation.Setting("ROND", round),
        ),
    ),
)

private fun style(family: FontFamily, weight: Int, size: TextUnit, line: TextUnit) =
    TextStyle(fontFamily = family, fontWeight = FontWeight(weight), fontSize = size, lineHeight = line)

private val Body = flex(400)
private val Label = flex(550)
private val Title = flex(600, width = 104f, round = 40f)
private val Number = flex(750, width = 125f, round = 60f)

/** Big numbers are wide and heavy, with digits that keep their width while they change. */
val NumberStyle = style(Number, 750, 64.sp, 68.sp).copy(fontFeatureSettings = "tnum", letterSpacing = (-1).sp)

/** The same wide numerals for cards and lists. */
val MetricStyle = style(Number, 750, 30.sp, 34.sp).copy(fontFeatureSettings = "tnum", letterSpacing = (-0.4).sp)
internal val CountStyle = NumberStyle.copy(fontSize = 150.sp, lineHeight = 160.sp)
internal val RankStyle = style(flex(650, width = 110f, round = 40f), 650, 17.sp, 22.sp).copy(fontFeatureSettings = "tnum")
internal val InitialStyle = style(flex(700, width = 105f, round = 60f), 700, 14.sp, 14.sp)

internal val FitTypography = Typography(
    headlineLarge = style(Title, 600, 34.sp, 40.sp),
    titleLarge = style(Title, 600, 22.sp, 28.sp),
    titleMedium = style(Title, 600, 17.sp, 24.sp),
    bodyLarge = style(Body, 400, 16.sp, 24.sp),
    bodyMedium = style(Body, 400, 14.sp, 20.sp),
    labelLarge = style(Label, 550, 16.sp, 22.sp),
    labelMedium = style(Label, 550, 13.sp, 18.sp),
)
