package com.atol.meetary.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light mode: Warm Paper & Ink (verified WCAG AA contrast >= 4.5:1 on text pairs)
val PaperLight = Color(0xFFF9F6F0)
val SheetLight = Color(0xFFFFFDF9)
val SheetTintedLight = Color(0xFFEFE9DE)
val InkLight = Color(0xFF1C1917)
val InkMutedLight = Color(0xFF57524C)
val RuleLight = Color(0xFFDBD3C6)
val SlateInkLight = Color(0xFF2F4858)
val OnSlateInkLight = Color(0xFFFFFDF9)
val TerracottaLight = Color(0xFFB83B2A)
val OnTerracottaLight = Color(0xFFFFFDF9)
val SuccessLight = Color(0xFF2A6B4F)
val WarningLight = Color(0xFF9A5B13)
val ErrorLight = Color(0xFFB42318)
val ErrorContainerLight = Color(0xFFFCEBE9)
val SuccessContainerLight = Color(0xFFE7F4EE)
val WarningContainerLight = Color(0xFFFBF2E3)

// Dark mode: Warm Charcoal & Parchment (independently contrast-checked)
val PaperDark = Color(0xFF151311)
val SheetDark = Color(0xFF1F1C19)
val SheetTintedDark = Color(0xFF2A2622)
val InkDark = Color(0xFFF2EDE4)
val InkMutedDark = Color(0xFFB8B0A4)
val RuleDark = Color(0xFF3A342E)
val SlateInkDark = Color(0xFF8FB3C9)
val OnSlateInkDark = Color(0xFF151311)
val TerracottaDark = Color(0xFFE26350)
val OnTerracottaDark = Color(0xFF151311)
val SuccessDark = Color(0xFF6BC49A)
val WarningDark = Color(0xFFE5A956)
val ErrorDark = Color(0xFFF07167)
val ErrorContainerDark = Color(0xFF3B1E1B)
val SuccessContainerDark = Color(0xFF1B3328)
val WarningContainerDark = Color(0xFF362916)

@Immutable
data class EditorialColors(
    val paper: Color,
    val sheet: Color,
    val sheetTinted: Color,
    val ink: Color,
    val inkMuted: Color,
    val rule: Color,
    val slateInk: Color,
    val onSlateInk: Color,
    val terracotta: Color,
    val onTerracotta: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val isDark: Boolean
)

val LightEditorialColors = EditorialColors(
    paper = PaperLight,
    sheet = SheetLight,
    sheetTinted = SheetTintedLight,
    ink = InkLight,
    inkMuted = InkMutedLight,
    rule = RuleLight,
    slateInk = SlateInkLight,
    onSlateInk = OnSlateInkLight,
    terracotta = TerracottaLight,
    onTerracotta = OnTerracottaLight,
    success = SuccessLight,
    successContainer = SuccessContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    isDark = false
)

val DarkEditorialColors = EditorialColors(
    paper = PaperDark,
    sheet = SheetDark,
    sheetTinted = SheetTintedDark,
    ink = InkDark,
    inkMuted = InkMutedDark,
    rule = RuleDark,
    slateInk = SlateInkDark,
    onSlateInk = OnSlateInkDark,
    terracotta = TerracottaDark,
    onTerracotta = OnTerracottaDark,
    success = SuccessDark,
    successContainer = SuccessContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    isDark = true
)
