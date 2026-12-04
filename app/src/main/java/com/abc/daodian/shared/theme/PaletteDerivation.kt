package com.abc.daodian.shared.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 纯 Kotlin 色彩数学与色板自动派生引擎。
 * 不依赖 android.graphics.Color，JVM 单测可直接验证。
 */
object PaletteDerivation {

    private val HEX_3 = Regex("^#?[0-9a-fA-F]{3}$")
    private val HEX_6 = Regex("^#?[0-9a-fA-F]{6}$")
    private val HEX_8 = Regex("^#?[0-9a-fA-F]{8}$")

    /** 解析 `#RGB`、`#RRGGBB` 或 `#AARRGGBB`；不合法返回 null */
    fun parseHex(raw: String?): Int? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        val body = s.removePrefix("#")
        return when {
            HEX_3.matches(s) -> {
                val r = body[0].digitToInt(16) * 17
                val g = body[1].digitToInt(16) * 17
                val b = body[2].digitToInt(16) * 17
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            HEX_6.matches(s) -> (0xFF shl 24) or body.toInt(16)
            HEX_8.matches(s) -> body.toLong(16).toInt()
            else -> null
        }
    }

    /** 格式化为 `#RRGGBB`（或 `#AARRGGBB`） */
    fun formatHex(argb: Int, includeAlpha: Boolean = false): String =
        if (includeAlpha) "#%08X".format(argb) else "#%06X".format(argb and 0xFFFFFF)

    fun alpha(argb: Int): Int = (argb ushr 24) and 0xFF
    fun red(argb: Int): Int = (argb ushr 16) and 0xFF
    fun green(argb: Int): Int = (argb ushr 8) and 0xFF
    fun blue(argb: Int): Int = argb and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    fun opaque(argb: Int): Int = argb or (0xFF shl 24)

    fun withAlpha(argb: Int, a: Int): Int = ((a and 0xFF) shl 24) or (argb and 0xFFFFFF)

    /** WCAG 2.1 相对亮度（0.0 = 纯黑，1.0 = 纯白） */
    fun relativeLuminance(argb: Int): Double {
        fun lin(c: Int): Double {
            val v = c / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(red(argb)) + 0.7152 * lin(green(argb)) + 0.0722 * lin(blue(argb))
    }

    /** 按相对亮度判断底色是否偏暗 */
    fun isDarkColor(argb: Int): Boolean = relativeLuminance(argb) < 0.35

    /** WCAG 对比度（1.0 ~ 21.0） */
    fun contrastRatio(c1: Int, c2: Int): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** RGB 线性混合：[ratioC2] = 0 返回 c1，1 返回 c2 */
    fun blend(c1: Int, c2: Int, ratioC2: Float): Int {
        val t = ratioC2.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (red(c1) * inv + red(c2) * t).roundToInt().coerceIn(0, 255)
        val g = (green(c1) * inv + green(c2) * t).roundToInt().coerceIn(0, 255)
        val b = (blue(c1) * inv + blue(c2) * t).roundToInt().coerceIn(0, 255)
        return argb(0xFF, r, g, b)
    }

    /** ARGB 转 HSL：h ∈ [0, 360), s ∈ [0, 1], l ∈ [0, 1] */
    fun rgbToHsl(argb: Int): FloatArray {
        val r = red(argb) / 255f
        val g = green(argb) / 255f
        val b = blue(argb) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        val l = (mx + mn) / 2f
        val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
        val h = when {
            d == 0f -> 0f
            mx == r -> 60f * (((g - b) / d) % 6f)
            mx == g -> 60f * (((b - r) / d) + 2f)
            else -> 60f * (((r - g) / d) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    /** HSL 转 ARGB */
    fun hslToRgb(h: Float, s: Float, l: Float, a: Int = 0xFF): Int {
        val hh = ((h % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f)
        val ll = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * ll - 1f)) * ss
        val x = c * (1f - abs((hh / 60f) % 2f - 1f))
        val m = ll - c / 2f
        val (r1, g1, b1) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return argb(
            a,
            ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    /**
     * 对比度保底：当 [fg] 在 [bg] 上的对比度低于 [minRatio] 时，
     * 尽量保持色相不变，通过调整明度（必要时向纯白/纯黑靠拢）拉到可读。
     */
    fun ensureContrast(fg: Int, bg: Int, minRatio: Double): Int {
        val cleanFg = opaque(fg)
        val cleanBg = opaque(bg)
        if (contrastRatio(cleanFg, cleanBg) >= minRatio) return cleanFg

        val darkBg = isDarkColor(cleanBg)
        val hsl = rgbToHsl(cleanFg)
        val target = if (darkBg) 1f else 0f

        // 沿明度方向二分，找离原始明度最近且达标的值
        val extreme = hslToRgb(hsl[0], hsl[1], target)
        if (contrastRatio(extreme, cleanBg) >= minRatio) {
            var lo = hsl[2]
            var hi = target
            repeat(18) {
                val mid = (lo + hi) / 2f
                val cand = hslToRgb(hsl[0], hsl[1], mid)
                if (contrastRatio(cand, cleanBg) >= minRatio) hi = mid else lo = mid
            }
            return hslToRgb(hsl[0], hsl[1], hi)
        }

        // 极端明度还不够（例如深灰底配高饱和色），向白或黑混色
        val pole = if (darkBg) 0xFFFFFFFF.toInt() else 0xFF101010.toInt()
        var lo = 0f
        var hi = 1f
        repeat(18) {
            val mid = (lo + hi) / 2f
            val cand = blend(cleanFg, pole, mid)
            if (contrastRatio(cand, cleanBg) >= minRatio) hi = mid else lo = mid
        }
        return blend(cleanFg, pole, hi)
    }

    /**
     * 纸、印色、气泡 → 一整套色板（[ThemeKnobs]）。字、线、卡片都照纸推；开了渐变照两头的正中那一色推，
     * 两头同是亮的或同是暗的（[ThemeKnobs.clean] 保证），中间那色上够得着的对比两头也够。对比度都在 [derive] 里保底。
     */
    fun fromKnobs(knobs: ThemeKnobs, overrides: Map<PaletteSlot, Int> = emptyMap()): DaodianPalette {
        val k = knobs.clean()
        val top = k.paper
        val bottom = k.paperBottom ?: top
        val mid = blend(top, bottom, 0.5f)
        val dark = isDarkColor(top)
        val ph = rgbToHsl(mid)
        // 墨里只带一点纸的色相，纸越艳带得越多（最多三成）
        val tint = min(ph[1], 0.3f)
        val ink = hslToRgb(ph[0], tint * 0.6f, if (dark) 0.90f else 0.13f)
        val solid = when (val b = k.bubble) {
            Bubble.Ink -> if (dark) hslToRgb(ph[0], tint * 0.5f, 0.86f) else ink
            Bubble.Accent -> ensureContrast(k.accent, mid, 3.0)
            is Bubble.Custom -> b.color
        }
        // 彩色气泡上的字黑白二选一：两样都不够清楚（中间亮度的金、黄）就把气泡压深，让白字够得着
        val light = 0xFFF7F6F2.toInt()
        val inked = 0xFF14130F.toInt()
        val bubble = when {
            k.bubble == Bubble.Ink -> ensureContrast(solid, mid, 7.0)
            contrastRatio(light, solid) >= 4.5 || contrastRatio(inked, solid) >= 4.5 -> solid
            else -> ensureContrast(solid, light, 4.5)
        }
        val seed = PaletteSeed(
            paper = mid,
            ink = ensureContrast(ink, mid, 10.0),
            accent = k.accent,
            solid = bubble,
            overrides = overrides
        )
        val p = derive(seed, isDark = dark)
        val paperTop = overrides[PaletteSlot.PAPER]?.let(::opaque) ?: top
        return p.copy(
            paper = androidx.compose.ui.graphics.Color(paperTop),
            paperBottom = androidx.compose.ui.graphics.Color(if (PaletteSlot.PAPER in overrides) paperTop else bottom)
        )
    }

    /**
     * 从种子派生完整的 18 槽位 [DaodianPalette]。
     * 显式写入 [PaletteSeed.overrides] 的槽位按用户/AI 指定原样生效；其余自动推算并保证可读。
     */
    fun derive(seed: PaletteSeed, isDark: Boolean): DaodianPalette {
        val ov = seed.overrides
        val paper = opaque(ov[PaletteSlot.PAPER] ?: seed.paper)
        val darkSurface = isDarkColor(paper)

        val rawInk = opaque(ov[PaletteSlot.INK] ?: seed.ink)
        val ink = if (PaletteSlot.INK in ov) rawInk else ensureContrast(rawInk, paper, 4.5)

        val surface = opaque(
            ov[PaletteSlot.SURFACE]
                ?: seed.surface
                ?: if (darkSurface) {
                    blend(paper, 0xFFFFFFFF.toInt(), 0.042f)
                } else {
                    // 浅纸上卡片比纸稍亮；纸已近纯白时略微保持纯白
                    if (relativeLuminance(paper) > 0.94) 0xFFFFFFFF.toInt()
                    else blend(paper, 0xFFFFFFFF.toInt(), 0.48f)
                }
        )

        val surfaceAlt = opaque(
            ov[PaletteSlot.SURFACE_ALT]
                ?: if (darkSurface) {
                    blend(paper, 0xFFFFFFFF.toInt(), 0.085f)
                } else {
                    blend(paper, ink, 0.048f)
                }
        )

        val ink2 = opaque(
            ov[PaletteSlot.INK2]
                ?: ensureContrast(blend(ink, paper, if (darkSurface) 0.20f else 0.16f), paper, 4.5)
        )

        val muted = opaque(
            ov[PaletteSlot.MUTED]
                ?: ensureContrast(blend(ink, paper, if (darkSurface) 0.50f else 0.48f), paper, 3.0)
        )

        val hint = opaque(
            ov[PaletteSlot.HINT]
                ?: blend(ink, paper, if (darkSurface) 0.60f else 0.64f)
        )

        val rule = opaque(
            ov[PaletteSlot.RULE]
                ?: blend(paper, ink, if (darkSurface) 0.12f else 0.10f)
        )

        val rule2 = opaque(
            ov[PaletteSlot.RULE2]
                ?: blend(paper, ink, if (darkSurface) 0.19f else 0.19f)
        )

        val ruleSoft = opaque(
            ov[PaletteSlot.RULE_SOFT]
                ?: blend(paper, ink, if (darkSurface) 0.085f else 0.068f)
        )

        val rawAccent = opaque(ov[PaletteSlot.ACCENT] ?: seed.accent)
        val accent = if (PaletteSlot.ACCENT in ov) rawAccent else ensureContrast(rawAccent, surface, 3.0)

        val solid = opaque(ov[PaletteSlot.SOLID] ?: seed.solid ?: ink)

        val onSolid = opaque(
            ov[PaletteSlot.ON_SOLID] ?: run {
                when {
                    contrastRatio(paper, solid) >= 4.5 -> paper
                    contrastRatio(0xFFF7F6F2.toInt(), solid) >= contrastRatio(0xFF14130F.toInt(), solid) ->
                        0xFFF7F6F2.toInt()
                    else -> 0xFF14130F.toInt()
                }
            }
        )

        val skeleton = opaque(
            ov[PaletteSlot.SKELETON]
                ?: blend(paper, ink, if (darkSurface) 0.09f else 0.075f)
        )

        val skeletonHi = opaque(
            ov[PaletteSlot.SKELETON_HI]
                ?: blend(paper, ink, if (darkSurface) 0.18f else 0.165f)
        )

        val red = opaque(
            ov[PaletteSlot.RED]
                ?: ensureContrast(if (darkSurface || isDark) 0xFFD6786A.toInt() else 0xFFB0533F.toInt(), surface, 3.5)
        )

        val amber = opaque(
            ov[PaletteSlot.AMBER]
                ?: ensureContrast(if (darkSurface || isDark) 0xFFD7AC5C.toInt() else 0xFF8A6A24.toInt(), surface, 3.5)
        )

        val scrim = ov[PaletteSlot.SCRIM]
            ?: if (darkSurface) 0x9E000000.toInt() else withAlpha(ink, 0x73)

        return DaodianPalette(
            paper = androidx.compose.ui.graphics.Color(paper),
            surface = androidx.compose.ui.graphics.Color(surface),
            surfaceAlt = androidx.compose.ui.graphics.Color(surfaceAlt),
            ink = androidx.compose.ui.graphics.Color(ink),
            ink2 = androidx.compose.ui.graphics.Color(ink2),
            muted = androidx.compose.ui.graphics.Color(muted),
            hint = androidx.compose.ui.graphics.Color(hint),
            rule = androidx.compose.ui.graphics.Color(rule),
            rule2 = androidx.compose.ui.graphics.Color(rule2),
            ruleSoft = androidx.compose.ui.graphics.Color(ruleSoft),
            accent = androidx.compose.ui.graphics.Color(accent),
            solid = androidx.compose.ui.graphics.Color(solid),
            onSolid = androidx.compose.ui.graphics.Color(onSolid),
            skeleton = androidx.compose.ui.graphics.Color(skeleton),
            skeletonHi = androidx.compose.ui.graphics.Color(skeletonHi),
            red = androidx.compose.ui.graphics.Color(red),
            amber = androidx.compose.ui.graphics.Color(amber),
            scrim = androidx.compose.ui.graphics.Color(scrim)
        )
    }
}
