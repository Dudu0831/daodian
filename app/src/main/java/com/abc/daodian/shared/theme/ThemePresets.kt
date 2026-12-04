package com.abc.daodian.shared.theme

import androidx.compose.ui.graphics.toArgb

/**
 * 内置主题：只有一浅一深两套原味「墨宋」，色板就是 [LightPalette]、[DarkPalette] 本身，不经旋钮推。
 * 旋钮那份只在列表上画小圆点、拿它「配一套反过来的」时用。
 */
object ThemePresets {

    const val LIGHT_ID = "builtin_light"
    const val DARK_ID = "builtin_dark"

    val LIGHT = ThemeSpec(
        id = LIGHT_ID,
        name = "浅色",
        knobs = ThemeKnobs(paper = LightPalette.paper.toArgb(), accent = LightPalette.accent.toArgb()),
        builtIn = true
    )

    val DARK = ThemeSpec(
        id = DARK_ID,
        name = "深色",
        knobs = ThemeKnobs(paper = DarkPalette.paper.toArgb(), accent = DarkPalette.accent.toArgb()),
        builtIn = true
    )

    val ALL: List<ThemeSpec> = listOf(LIGHT, DARK)

    fun byId(id: String): ThemeSpec? = ALL.firstOrNull { it.id == id }
}
