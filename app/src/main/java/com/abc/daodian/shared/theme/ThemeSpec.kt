package com.abc.daodian.shared.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.min

/** 色板的 18 个槽位。界面上不露，只有分享码里可能带几样覆盖（[ThemeSpec.overrides]） */
enum class PaletteSlot(
    val key: String,
    val label: String,
    val hasAlpha: Boolean = false
) {
    PAPER("paper", "页面纸底"),
    SURFACE("surface", "卡片底面"),
    SURFACE_ALT("surfaceAlt", "次级块面"),
    INK("ink", "主文字"),
    INK2("ink2", "次文字"),
    MUTED("muted", "弱说明"),
    HINT("hint", "占位提示"),
    RULE("rule", "分隔线"),
    RULE2("rule2", "描边"),
    RULE_SOFT("ruleSoft", "细分隔线"),
    ACCENT("accent", "点缀色"),
    SOLID("solid", "实心色块"),
    ON_SOLID("onSolid", "实心块字色"),
    SKELETON("skeleton", "骨架底色"),
    SKELETON_HI("skeletonHi", "骨架高光"),
    RED("red", "告警红"),
    AMBER("amber", "提示琥珀"),
    SCRIM("scrim", "弹窗遮罩", hasAlpha = true);

    fun read(palette: DaodianPalette): Color = when (this) {
        PAPER -> palette.paper
        SURFACE -> palette.surface
        SURFACE_ALT -> palette.surfaceAlt
        INK -> palette.ink
        INK2 -> palette.ink2
        MUTED -> palette.muted
        HINT -> palette.hint
        RULE -> palette.rule
        RULE2 -> palette.rule2
        RULE_SOFT -> palette.ruleSoft
        ACCENT -> palette.accent
        SOLID -> palette.solid
        ON_SOLID -> palette.onSolid
        SKELETON -> palette.skeleton
        SKELETON_HI -> palette.skeletonHi
        RED -> palette.red
        AMBER -> palette.amber
        SCRIM -> palette.scrim
    }

    companion object {
        fun of(key: String?): PaletteSlot? = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

/**
 * 推色时的中间一步：纸、墨、印、实心块四样定下来，其余 14 样由 [PaletteDerivation.derive] 照着配。
 * 不存、不交给人和模型 —— 存的是 [ThemeKnobs]。
 */
data class PaletteSeed(
    val paper: Int,
    val ink: Int,
    val accent: Int,
    val solid: Int? = null,
    val surface: Int? = null,
    val overrides: Map<PaletteSlot, Int> = emptyMap()
)

/** 你的气泡和实心按钮：墨色、跟印色走、或者自己挑的一个颜色 */
sealed interface Bubble {
    val key: String

    data object Ink : Bubble { override val key = "ink" }
    data object Accent : Bubble { override val key = "accent" }
    data class Custom(val color: Int) : Bubble {
        override val key: String get() = PaletteDerivation.formatHex(color)
    }

    companion object {
        /** "ink" / "accent" / "#RRGGBB"；以前存的 "color"（按钮用主色）也认成跟印色走 */
        fun of(raw: String?): Bubble? = when (raw?.trim()?.lowercase()) {
            null, "" -> null
            "ink" -> Ink
            "accent", "color", "sync" -> Accent
            else -> PaletteDerivation.parseHex(raw)?.let { Custom(PaletteDerivation.opaque(it)) }
        }
    }
}

/**
 * 一套主题就是这几样（新建页上的三组、AI 配色的参数、分享码里存的都是它）：
 * 纸（[paper]；开了渐变就是上面那一色，[paperBottom] 是往下变成的那一色）、印色、气泡。
 * 亮底暗底不单独存，看纸本身深不深（[dark]）；渐变两头只能同是亮的或同是暗的，不然字在一头看不清。
 * 字、线、告警色都不给选，照纸推（[PaletteDerivation.fromKnobs]）。
 */
data class ThemeKnobs(
    val paper: Int,
    val accent: Int,
    val bubble: Bubble = Bubble.Ink,
    val paperBottom: Int? = null
) {
    val dark: Boolean get() = PaletteDerivation.isDarkColor(paper)

    val gradient: Boolean get() = paperBottom != null

    /** 不透明；渐变两头跨了亮暗、或者两头一样的，渐变作废 */
    fun clean(): ThemeKnobs {
        val p = PaletteDerivation.opaque(paper)
        val b = paperBottom?.let(PaletteDerivation::opaque)
            ?.takeIf { it != p && PaletteDerivation.isDarkColor(it) == PaletteDerivation.isDarkColor(p) }
        return copy(
            paper = p,
            accent = PaletteDerivation.opaque(accent),
            paperBottom = b,
            bubble = (bubble as? Bubble.Custom)?.let { Bubble.Custom(PaletteDerivation.opaque(it.color)) } ?: bubble
        )
    }
}

/**
 * 新建页上那几排现成的：亮纸一排、暗纸一排、六种印色、四种气泡色（再加墨、随印两样）。
 * 起名、「照白天的配一套晚上的」、给模型的说明都照这几张表。
 */
object ThemeSwatches {
    val LIGHT_PAPERS: List<Pair<String, Int>> = listOf(
        "白" to 0xFFFBFBF9.toInt(), "米" to 0xFFF2EFE6.toInt(), "樱" to 0xFFF1DCE2.toInt(), "杏" to 0xFFF3E0C8.toInt(),
        "楮" to 0xFFEAE0CE.toInt(), "青" to 0xFFDCEBE4.toInt(), "天" to 0xFFDCE6F3.toInt()
    )
    val DARK_PAPERS: List<Pair<String, Int>> = listOf(
        "墨" to 0xFF141821.toInt(), "漆" to 0xFF0D0D0D.toInt(), "绛" to 0xFF33161D.toInt(), "夜" to 0xFF16223F.toInt()
    )
    val PAPERS = LIGHT_PAPERS + DARK_PAPERS

    val ACCENTS: List<Pair<String, Int>> = listOf(
        "朱砂" to 0xFFB52815.toInt(), "梅红" to 0xFFA81856.toInt(), "琥珀" to 0xFFB27A0E.toInt(),
        "青瓷" to 0xFF199B6B.toInt(), "湖蓝" to 0xFF1E86A8.toInt(), "靛蓝" to 0xFF1F49A8.toInt()
    )
    val BUBBLES: List<Pair<String, Int>> = listOf(
        "朱" to 0xFFB52815.toInt(), "青" to 0xFF199B6B.toInt(), "靛" to 0xFF1F49A8.toInt(), "金" to 0xFFA67312.toInt()
    )

    /** 亮纸翻到暗纸、暗纸翻回亮纸（晚上那格「照白天的」） */
    private val FLIP: Map<Int, Int> = mapOf(
        0xFFFBFBF9.toInt() to 0xFF0D0D0D.toInt(), 0xFFF2EFE6.toInt() to 0xFF141821.toInt(),
        0xFFF1DCE2.toInt() to 0xFF33161D.toInt(), 0xFFF3E0C8.toInt() to 0xFF33161D.toInt(),
        0xFFEAE0CE.toInt() to 0xFF141821.toInt(), 0xFFDCEBE4.toInt() to 0xFF16223F.toInt(),
        0xFFDCE6F3.toInt() to 0xFF16223F.toInt(),
        0xFF141821.toInt() to 0xFFF2EFE6.toInt(), 0xFF0D0D0D.toInt() to 0xFFFBFBF9.toInt(),
        0xFF33161D.toInt() to 0xFFF1DCE2.toInt(), 0xFF16223F.toInt() to 0xFFDCE6F3.toInt()
    )

    fun flip(paper: Int): Int = FLIP[paper] ?: run {
        val hsl = PaletteDerivation.rgbToHsl(paper)
        if (PaletteDerivation.isDarkColor(paper)) PaletteDerivation.hslToRgb(hsl[0], min(hsl[1], 0.4f), 0.93f)
        else PaletteDerivation.hslToRgb(hsl[0], min(hsl[1], 0.4f), 0.10f)
    }

    /** 上面那色换到了另一边时，下面那色配同一边的哪张 */
    fun pairFor(paper: Int): Int =
        if (PaletteDerivation.isDarkColor(paper)) (if (paper == 0xFF33161D.toInt()) 0xFF141821.toInt() else 0xFF33161D.toInt())
        else (if (paper == 0xFFF1DCE2.toInt()) 0xFFF3E0C8.toInt() else 0xFFF1DCE2.toInt())

    fun paperName(color: Int): String? = PAPERS.firstOrNull { it.second == color }?.first
    fun accentName(color: Int): String? = ACCENTS.firstOrNull { it.second == color }?.first
}

/**
 * 一套主题。每套只有一面：粉色就是粉色，不拆深浅；「跟随系统」是白天、晚上各挑一套（[ThemeState]）。
 * [overrides] 只有分享码里可能带，界面上不露。
 */
data class ThemeSpec(
    val id: String,
    val name: String,
    val knobs: ThemeKnobs,
    val overrides: Map<PaletteSlot, Int> = emptyMap(),
    val builtIn: Boolean = false
) {
    fun resolve(): DaodianPalette {
        if (builtIn) {
            if (id == ThemePresets.LIGHT_ID) return LightPalette
            if (id == ThemePresets.DARK_ID) return DarkPalette
        }
        return PaletteDerivation.fromKnobs(knobs, overrides)
    }

    val isDark: Boolean get() = resolve().isDark

    /** 同样的印色、气泡配一套反过来的（晚上那格的「照白天的『…』」）：纸翻到另一边，渐变两头一起翻 */
    fun twin(): ThemeSpec {
        val k = knobs.copy(
            paper = ThemeSwatches.flip(knobs.paper),
            paperBottom = knobs.paperBottom?.let(ThemeSwatches::flip)
        ).clean()
        return ThemeSpec(id = "", name = ThemeNames.auto(k), knobs = k)
    }
}

/** 起名：新建页存的时候弹窗里先填好的那个，和 AI 没给名字时 */
object ThemeNames {
    /** 色相 → 颜色名（色盘挑的颜色起名用） */
    private val HUES = listOf(
        0f to "红", 18f to "朱", 32f to "橙", 48f to "琥珀", 62f to "黄", 95f to "苔", 130f to "绿",
        165f to "青", 195f to "湖", 220f to "蓝", 250f to "靛", 278f to "紫", 305f to "藕", 330f to "粉", 360f to "红"
    )

    /** 一个颜色叫什么：灰得看不出色相的叫「灰」 */
    fun hue(color: Int): String {
        val hsl = PaletteDerivation.rgbToHsl(color)
        if (hsl[1] < 0.22f) return "灰"
        return HUES.minBy { kotlin.math.abs(it.first - hsl[0]) }.second
    }

    /** 纸叫什么：现成的叫它的名字，自选的暗纸叫「暗」，亮的照色相（太淡看不出的叫「素」） */
    fun paper(color: Int): String = ThemeSwatches.paperName(color) ?: when {
        PaletteDerivation.isDarkColor(color) -> "暗"
        PaletteDerivation.rgbToHsl(color)[1] < 0.12f -> "素"
        else -> hue(color)
    }

    fun accent(color: Int): String = ThemeSwatches.accentName(color) ?: hue(color)

    /** 上面的纸 + 下面的纸（渐变时）+ 印色：「樱朱砂」「米樱朱砂」「夜湖蓝」 */
    fun auto(k: ThemeKnobs): String = paper(k.paper) + (k.paperBottom?.let(::paper) ?: "") + accent(k.accent)
}

/** 判断一套色板整体偏暗还是偏亮（用于状态栏图标明暗、图表换色） */
val DaodianPalette.isDark: Boolean
    get() = PaletteDerivation.isDarkColor(paper.toArgb())
