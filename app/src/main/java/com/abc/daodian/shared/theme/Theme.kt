package com.abc.daodian.shared.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

private val LocalDaodianPalette = staticCompositionLocalOf { LightPalette }

/** `DaodianColors.current.accent` 之类，随当前用着的那套主题（跟随系统时看白天 / 晚上那一格）切换 */
object DaodianColors {
    val current: DaodianPalette
        @Composable get() = LocalDaodianPalette.current
}

/**
 * 全局主题入口：
 * - [darkTheme] 为 null（默认）：跟 [ThemeStore] 走（用户选的主题 + 跟随系统/浅色/深色）。
 * - [darkTheme] 显式指定（如到点全屏闹钟页固定 `darkTheme = true`）：保持原有墨宋色板不动。
 */
@Composable
fun DaodianTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme != null) {
        if (darkTheme) DarkPalette else LightPalette
    } else {
        val context = LocalContext.current
        remember(context) { ThemeStore.init(context) }
        val state by ThemeStore.state.collectAsState()
        val systemDark = isSystemInDarkTheme()
        remember(state, systemDark) { state.resolve(systemDark) }
    }

    DaodianPaletteScope(palette = palette, content = content)
}

/** 在局部子树（如对话预览卡片、编辑器实时预览）内套用指定色板 */
@Composable
fun DaodianPaletteScope(
    palette: DaodianPalette,
    content: @Composable () -> Unit
) {
    val dark = palette.isDark

    // 只喂给零星几个仍用 Material3 组件（TextField、Switch）的地方，
    // 界面主体都是直接读 DaodianColors 画的自定义 composable。
    val colorScheme = if (dark) {
        darkColorScheme(
            primary = palette.solid,
            onPrimary = palette.onSolid,
            background = palette.paper,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.ink2,
            outline = palette.rule2,
            error = palette.red
        )
    } else {
        lightColorScheme(
            primary = palette.solid,
            onPrimary = palette.onSolid,
            background = palette.paper,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.ink2,
            outline = palette.rule2,
            error = palette.red
        )
    }

    CompositionLocalProvider(LocalDaodianPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
