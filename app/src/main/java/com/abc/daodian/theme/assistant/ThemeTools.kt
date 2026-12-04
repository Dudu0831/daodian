package com.abc.daodian.theme.assistant

import com.abc.daodian.runtime.kit.Kit
import com.abc.daodian.runtime.tool.Tool
import com.abc.daodian.runtime.tool.ToolContext
import com.abc.daodian.runtime.tool.ToolEffect
import com.abc.daodian.runtime.tool.ToolOutcome
import com.abc.daodian.shared.theme.Bubble
import com.abc.daodian.shared.theme.PaletteDerivation
import com.abc.daodian.shared.theme.ThemeKnobs
import com.abc.daodian.shared.theme.ThemeNames
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeState
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper

/** 主题工具背后要的读口。真机上是 ThemeStore，测试里可以是假的 —— 工具不要 Context */
interface ThemeDesk {
    fun currentState(): ThemeState
}

/**
 * 配色主题工具包 `theme`（DESIGN.md §6.11、§8.6）：
 * 平时收着，他要换配色、照图片配色、在一套上微调时 `open_kit("theme")` 打开。
 * `propose_theme` 的参数就是新建页上那几样（纸、渐变往下的纸、印色、气泡）；只出预览卡片，不换当前主题 —— 由他在卡片上点「用这套」。
 */
object ThemeTools {

    const val KIT = "theme"
    const val LIST = "list_themes"
    const val PROPOSE = "propose_theme"

    val NAMES = setOf(LIST, PROPOSE)

    const val SUMMARY = "配色主题（配一套颜色、照他发的图片配色、在上一套上微调）。" +
        "他想换 app 的配色、问现在用的什么配色时开"

    fun kit(desk: ThemeDesk): Kit = Kit(
        name = KIT,
        summary = SUMMARY,
        guide = ThemeGuide.GUIDE,
        tools = listOf(ListThemesTool(desk), ProposeThemeTool())
    )

    internal val mapper = ObjectMapper()

    internal fun parse(arguments: String): JsonNode? =
        runCatching { mapper.readTree(arguments) }.getOrNull()?.takeIf { it.isObject }

    /** 从 `propose_theme` 的参数里读出 [ThemeSpec]（执行时校验、对话里画卡片、重建历史共用） */
    fun parseProposal(arguments: String): ParseResult {
        val o = parse(arguments) ?: return ParseResult.Bad("参数不是合法的 JSON。")
        val name = o.get("name")?.asText()?.trim().orEmpty()
        if (name.isBlank()) return ParseResult.Bad("缺主题名字（name）。")
        fun hexOrNull(key: String): Pair<Boolean, Int?> {
            val n = o.get(key)
            if (n == null || n.isNull || n.asText().isBlank()) return true to null
            return (PaletteDerivation.parseHex(n.asText())?.let { true to it }) ?: (false to null)
        }
        val paper = PaletteDerivation.parseHex(o.get("paper")?.asText())
            ?: return ParseResult.Bad("纸色 paper 要写成 #RRGGBB。")
        val (bottomOk, bottom) = hexOrNull("paper_bottom")
        if (!bottomOk) return ParseResult.Bad("paper_bottom 要写成 #RRGGBB，不渐变填 null。")
        if (bottom != null && PaletteDerivation.isDarkColor(bottom) != PaletteDerivation.isDarkColor(paper)) {
            return ParseResult.Bad("paper 和 paper_bottom 一个亮一个暗，字会在一头看不清。两头要同是浅色或同是深色。")
        }
        val accent = PaletteDerivation.parseHex(o.get("accent")?.asText())
            ?: return ParseResult.Bad("印色 accent 要写成 #RRGGBB。")
        val bubble = Bubble.of(o.get("bubble")?.asText())
            ?: return ParseResult.Bad("bubble 只能是 ink、accent 或 #RRGGBB。")
        val knobs = ThemeKnobs(paper, accent, bubble, bottom).clean()
        if (PaletteDerivation.contrastRatio(knobs.accent, paper) < 1.6) {
            return ParseResult.Bad("印色和纸太接近，印章会融进纸里。换个印色或者纸。")
        }
        return ParseResult.Ok(ThemeSpec(id = "", name = name.take(24), knobs = knobs))
    }

    /** 卡片底下那行小字：「米纸 · 朱砂 · 墨气泡」；渐变写「米 → 樱」 */
    fun knobsLine(knobs: ThemeKnobs): String {
        val paper = knobs.paperBottom?.let { ThemeNames.paper(knobs.paper) + " → " + ThemeNames.paper(it) }
            ?: (ThemeNames.paper(knobs.paper) + "纸")
        val bubble = when (val b = knobs.bubble) {
            Bubble.Ink -> "墨"
            Bubble.Accent -> "随印"
            is Bubble.Custom -> ThemeNames.hue(b.color)
        } + "气泡"
        return "$paper · ${ThemeNames.accent(knobs.accent)} · $bubble"
    }

    sealed interface ParseResult {
        data class Ok(val spec: ThemeSpec) : ParseResult
        data class Bad(val reason: String) : ParseResult
    }

    internal fun obj(vararg props: Pair<String, Any?>): Map<String, Any?> = mapOf(
        "type" to "object",
        "properties" to linkedMapOf(*props),
        "required" to props.map { it.first },
        "additionalProperties" to false
    )
}

internal class ListThemesTool(private val desk: ThemeDesk) : Tool {
    override val name = ThemeTools.LIST
    override val effect = ToolEffect.READ
    override val description = "看他现在用的配色（跟不跟随系统、白天晚上各用哪套），和存着的每一套的纸、印色、气泡。"
    override val parameters = ThemeTools.obj()

    override suspend fun execute(arguments: String, context: ToolContext): ToolOutcome {
        val state = desk.currentState()
        val sb = StringBuilder()
        sb.appendLine(state.describe())
        sb.appendLine("存着的：")
        state.allThemes.forEach { t ->
            val k = t.knobs
            val kind = if (t.builtIn) "内置" else "自定义"
            sb.appendLine(
                "- 「${t.name}」($kind) paper ${PaletteDerivation.formatHex(k.paper)}" +
                    (k.paperBottom?.let { " · paper_bottom ${PaletteDerivation.formatHex(it)}" } ?: "") +
                    " · accent ${PaletteDerivation.formatHex(k.accent)} · bubble ${k.bubble.key}"
            )
        }
        return ToolOutcome(sb.toString().trim(), ok = true)
    }
}

internal class ProposeThemeTool : Tool {
    override val name = ThemeTools.PROPOSE
    override val effect = ToolEffect.WRITE
    override val description = "配一套颜色，在对话里出一张预览卡片（不换他当前的配色，他点卡片上的「用这套」才换）。"

    override val parameters = ThemeTools.obj(
        "name" to mapOf("type" to "string", "description" to "两到六个字，照东西起：淡樱、抹茶、夜海"),
        "paper" to mapOf("type" to "string", "description" to "纸色 #RRGGBB；浅纸就是浅色底，深纸就是深色底"),
        "paper_bottom" to mapOf("type" to listOf("string", "null"), "description" to "渐变往下变成的纸色 #RRGGBB，和 paper 同是浅色或同是深色；不渐变填 null"),
        "accent" to mapOf("type" to "string", "description" to "印色 #RRGGBB：印章、圆点、对勾"),
        "bubble" to mapOf("type" to "string", "description" to "他的气泡和按钮：ink（墨色）、accent（跟印色一样）或 #RRGGBB")
    )

    override suspend fun execute(arguments: String, context: ToolContext): ToolOutcome =
        when (val r = ThemeTools.parseProposal(arguments)) {
            is ThemeTools.ParseResult.Bad -> ToolOutcome("没出卡片。${r.reason}直接改好再调一次，不用问他。", ok = false)
            is ThemeTools.ParseResult.Ok -> {
                // 不把色值回给它：回了它就往话里念（真机上念过「#D98CA0、渗色 22」）
                ToolOutcome("已出卡片「${r.spec.name}」，他看得到。还没换，他点卡片上的「用这套」才换。", ok = true)
            }
        }
}
