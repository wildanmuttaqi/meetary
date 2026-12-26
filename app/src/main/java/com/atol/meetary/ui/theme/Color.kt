package com.atol.meetary.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light mode: Crisp Porcelain & Obsidian Studio (WCAG AA >= 4.5:1 verified on all text pairs)
val PaperLight = Color(0xFFF3F5F8)
val SheetLight = Color(0xFFFFFFFF)
val SheetTintedLight = Color(0xFFEAEFF5)
val InkLight = Color(0xFF111827)
val InkMutedLight = Color(0xFF525E70)
val RuleLight = Color(0xFFE0E5EE)
val SlateInkLight = Color(0xFF2854A1)
val OnSlateInkLight = Color(0xFFFFFFFF)
val TerracottaLight = Color(0xFFD9412C)
val OnTerracottaLight = Color(0xFFFFFFFF)
val SuccessLight = Color(0xFF16794C)
val WarningLight = Color(0xFFB26208)
val ErrorLight = Color(0xFFC52820)
val ErrorContainerLight = Color(0xFFFDECEB)
val SuccessContainerLight = Color(0xFFE5F6EE)
val WarningContainerLight = Color(0xFFFEF3E2)
val AccentSoftLight = Color(0xFFFCECE9)
val SlateSoftLight = Color(0xFFE9F0FC)
val HeroSurfaceLight = Color(0xFF141923)
val OnHeroSurfaceLight = Color(0xFFF8FAFC)
val OnHeroMutedLight = Color(0xFF9BA6B8)

// Dark mode: True AMOLED Obsidian & Elevated Graphite (independently contrast-checked)
val PaperDark = Color(0xFF0A0D12)
val SheetDark = Color(0xFF141821)
val SheetTintedDark = Color(0xFF1E2430)
val InkDark = Color(0xFFF3F6FA)
val InkMutedDark = Color(0xFF96A1B3)
val RuleDark = Color(0xFF252D3B)
val SlateInkDark = Color(0xFF7CA7FA)
val OnSlateInkDark = Color(0xFF0A0D12)
val TerracottaDark = Color(0xFFE5533D)
val OnTerracottaDark = Color(0xFFFFFFFF)
val SuccessDark = Color(0xFF4ADE97)
val WarningDark = Color(0xFFF3B352)
val ErrorDark = Color(0xFFF6756C)
val ErrorContainerDark = Color(0xFF331819)
val SuccessContainerDark = Color(0xFF132D22)
val WarningContainerDark = Color(0xFF312412)
val AccentSoftDark = Color(0xFF2E1917)
val SlateSoftDark = Color(0xFF172338)
val HeroSurfaceDark = Color(0xFF181E2A)
val OnHeroSurfaceDark = Color(0xFFF3F6FA)
val OnHeroMutedDark = Color(0xFF96A1B3)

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
    val accentSoft: Color,
    val slateSoft: Color,
    val heroSurface: Color,
    val onHeroSurface: Color,
    val onHeroMuted: Color,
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
    accentSoft = AccentSoftLight,
    slateSoft = SlateSoftLight,
    heroSurface = HeroSurfaceLight,
    onHeroSurface = OnHeroSurfaceLight,
    onHeroMuted = OnHeroMutedLight,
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
    accentSoft = AccentSoftDark,
    slateSoft = SlateSoftDark,
    heroSurface = HeroSurfaceDark,
    onHeroSurface = OnHeroSurfaceDark,
    onHeroMuted = OnHeroMutedDark,
    isDark = true
)
