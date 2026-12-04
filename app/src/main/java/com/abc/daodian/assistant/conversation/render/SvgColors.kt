package com.abc.daodian.assistant.conversation.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.abc.daodian.shared.theme.DaodianPalette
import com.abc.daodian.shared.theme.LightPalette
import com.abc.daodian.shared.theme.isDark

/**
 * 模型画的图按当前主题上色（DESIGN.md §6.8「颜色」）。提示词让它不画背景、字和线用 currentColor、
 * 数据只用浅色色板里的几种；切到深色或自定义主题下，在交给 WebView 之前把它写死的颜色按当前色板换一遍（[WidgetBlock]）。
 */
internal object SvgColors {

    private val HEX = Regex("#[0-9a-fA-F]{6}(?![0-9a-fA-F])|#[0-9a-fA-F]{3}(?![0-9a-fA-F])")

    /** 颜色名只认写在属性值、样式值里的（fill="white"、color: black），图里文字里的 white 不动 */
    private val NAMED = Regex("([=:]\\s{0,2}[\"']?)(black|white)(?![\\w-])", RegexOption.IGNORE_CASE)
    private val CURRENT_COLOR = Regex("currentColor", RegexOption.IGNORE_CASE)
    private val ROOT = Regex("<svg\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ROOT_FILL = Regex("\\sfill\\s*=", RegexOption.IGNORE_CASE)

    fun hex(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)

    /**
     * 按当前色板构造换色表：浅色墨宋里的语义色换成当前色板对应的那个；
     * 暗底主题再把模型不听话写的纯黑、深灰换成墨色，纯白换成纸色 —— 不然字会沉进深色的底里。
     */
    private fun swapsFor(target: DaodianPalette): Map<String, String> {
        val l = LightPalette
        val palette = listOf(
            l.ink to target.ink, l.ink2 to target.ink2, l.muted to target.muted, l.hint to target.hint,
            l.rule to target.rule, l.rule2 to target.rule2, l.ruleSoft to target.ruleSoft, l.accent to target.accent,
            l.red to target.red, l.amber to target.amber, l.paper to target.paper, l.surface to target.surface, l.surfaceAlt to target.surfaceAlt
        ).associate { (a, b) -> hex(a).lowercase() to hex(b) }
        if (!target.isDark) return palette
        val ink = hex(target.ink)
        val paper = hex(target.paper)
        return palette +
            listOf("#000000", "#000", "#111111", "#111", "#222222", "#222", "#333333", "#333", "black").associateWith { ink } +
            listOf("#ffffff", "#fff", "white").associateWith { paper }
    }

    /**
     * currentColor 换成墨色；根 <svg> 上没写 fill 的补一个墨色（SVG 默认填黑，深色下看不见）；
     * 非默认浅色墨宋时按 [swapsFor] 换一遍。
     */
    fun themed(source: String, colors: DaodianPalette): String {
        val ink = hex(colors.ink)
        var s = CURRENT_COLOR.replace(source, ink)
        if (colors != LightPalette) {
            val swaps = swapsFor(colors)
            s = HEX.replace(s) { m -> swaps[m.value.lowercase()] ?: m.value }
            s = NAMED.replace(s) { m -> m.groupValues[1] + (swaps[m.groupValues[2].lowercase()] ?: m.groupValues[2]) }
        }
        val root = ROOT.find(s) ?: return s
        if (ROOT_FILL.containsMatchIn(root.value)) return s
        return s.substring(0, root.range.first) + "<svg fill=\"$ink\"" + s.substring(root.range.first + 4)
    }
}
