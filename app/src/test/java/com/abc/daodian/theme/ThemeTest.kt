package com.abc.daodian.theme

import androidx.compose.ui.graphics.toArgb
import com.abc.daodian.runtime.tool.ToolContext
import com.abc.daodian.shared.theme.Bubble
import com.abc.daodian.shared.theme.DarkPalette
import com.abc.daodian.shared.theme.LightPalette
import com.abc.daodian.shared.theme.PaletteDerivation
import com.abc.daodian.shared.theme.PaletteSlot
import com.abc.daodian.shared.theme.ThemeCodec
import com.abc.daodian.shared.theme.ThemeKnobs
import com.abc.daodian.shared.theme.ThemeNames
import com.abc.daodian.shared.theme.ThemePresets
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeState
import com.abc.daodian.shared.theme.ThemeSwatches
import com.abc.daodian.shared.theme.isDark
import com.abc.daodian.theme.assistant.ThemeDesk
import com.abc.daodian.theme.assistant.ThemeTools
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    private val ctx = ToolContext(
        now = ZonedDateTime.of(2026, 12, 3, 22, 0, 0, 0, ZoneId.of("Asia/Shanghai")),
        userInput = "配一套颜色"
    )

    private val sakura = 0xFFF1DCE2.toInt()
    private val rice = 0xFFF2EFE6.toInt()
    private val crimson = 0xFF33161D.toInt()
    private val ink = 0xFF141821.toInt()
    private val cinnabar = 0xFFB52815.toInt()
    private val pink = ThemeSpec("p1", "樱朱砂", ThemeKnobs(paper = sakura, accent = cinnabar))
    private val darkPink = ThemeSpec("p2", "绛朱砂", ThemeKnobs(paper = crimson, accent = cinnabar))

    @Test
    fun `built-in themes are the original palettes`() {
        assertEquals(listOf(ThemePresets.LIGHT_ID, ThemePresets.DARK_ID), ThemePresets.ALL.map { it.id })
        assertEquals(LightPalette, ThemePresets.LIGHT.resolve())
        assertEquals(DarkPalette, ThemePresets.DARK.resolve())
    }

    @Test
    fun `following the system uses the day and night slots`() {
        val s = ThemeState(followSystem = true, dayId = pink.id, nightId = darkPink.id, customThemes = listOf(pink, darkPink))
        assertEquals(pink.resolve(), s.resolve(systemDark = false))
        assertEquals(darkPink.resolve(), s.resolve(systemDark = true))
        // 默认还是浅色 / 深色
        assertEquals(LightPalette, ThemeState().resolve(false))
        assertEquals(DarkPalette, ThemeState().resolve(true))
    }

    @Test
    fun `picking a theme changes only the slot that is showing`() {
        val s = ThemeState(customThemes = listOf(pink))
        val byDay = s.use(pink.id, systemDark = false)
        assertTrue(byDay.followSystem)
        assertEquals(pink.id, byDay.dayId)
        assertEquals(ThemePresets.DARK_ID, byDay.nightId)

        val byNight = s.use(pink.id, systemDark = true)
        assertEquals(ThemePresets.LIGHT_ID, byNight.dayId)
        assertEquals(pink.id, byNight.nightId)

        val pinned = s.copy(followSystem = false).use(pink.id, systemDark = true)
        assertFalse(pinned.followSystem)
        assertEquals(pink.id, pinned.activeId)
    }

    @Test
    fun `turning follow off at night stays on what is showing`() {
        val s = ThemeState(followSystem = true, nightId = darkPink.id, customThemes = listOf(darkPink))
        val off = s.follow(enabled = false, systemDark = true)
        assertEquals(darkPink.id, off.activeId)
        assertEquals(darkPink.resolve(), off.resolve(systemDark = false))
    }

    @Test
    fun `deleting a theme puts its slots back on the built-in ones and can be restored`() {
        val s = ThemeState(followSystem = true, dayId = pink.id, nightId = darkPink.id, customThemes = listOf(pink, darkPink))
        val gone = s.without(darkPink.id)
        assertTrue(gone.followSystem)
        assertEquals(pink.id, gone.dayId)
        assertEquals(ThemePresets.DARK_ID, gone.nightId)

        val pinned = ThemeState(followSystem = false, activeId = darkPink.id, customThemes = listOf(darkPink)).without(darkPink.id)
        assertFalse(pinned.followSystem)
        assertEquals(ThemePresets.DARK_ID, pinned.activeId)
    }

    @Test
    fun `every paper, accent and bubble stays readable, gradients too`() {
        val accents = ThemeSwatches.ACCENTS.map { it.second } + listOf(0xFFFFE066.toInt(), 0xFF101010.toInt())
        val bubbles = listOf(Bubble.Ink, Bubble.Accent) + ThemeSwatches.BUBBLES.map { Bubble.Custom(it.second) } + Bubble.Custom(0xFFFFE066.toInt())
        val sides = listOf(ThemeSwatches.LIGHT_PAPERS, ThemeSwatches.DARK_PAPERS)
        for (side in sides) for ((_, top) in side) for (bottom in listOf<Int?>(null) + side.map { it.second }) for (a in accents) for (b in bubbles) {
            val k = ThemeKnobs(top, a, b, bottom)
            val p = PaletteDerivation.fromKnobs(k)
            val what = "${PaletteDerivation.formatHex(top)}→${bottom?.let(PaletteDerivation::formatHex)} ${PaletteDerivation.formatHex(a)} ${b.key}"
            assertEquals(what, k.dark, p.isDark)
            // 渐变两头都要看得清字
            for (end in listOf(p.paper, p.paperBottom)) {
                assertTrue(what, PaletteDerivation.contrastRatio(p.ink.toArgb(), end.toArgb()) >= 7.0)
            }
            assertTrue(what, PaletteDerivation.contrastRatio(p.onSolid.toArgb(), p.solid.toArgb()) >= 4.5)
            assertTrue(what, PaletteDerivation.contrastRatio(p.accent.toArgb(), p.surface.toArgb()) >= 3.0)
        }
    }

    @Test
    fun `a gradient runs from the top paper to the bottom one and never crosses light and dark`() {
        val p = PaletteDerivation.fromKnobs(ThemeKnobs(rice, cinnabar, paperBottom = sakura))
        assertEquals(rice, p.paper.toArgb())
        assertEquals(sakura, p.paperBottom.toArgb())
        val flat = PaletteDerivation.fromKnobs(ThemeKnobs(rice, cinnabar))
        assertEquals(flat.paper, flat.paperBottom)
        // 一亮一暗的渐变作废
        assertNull(ThemeKnobs(rice, cinnabar, paperBottom = ink).clean().paperBottom)
    }

    @Test
    fun `names come from the papers and the seal`() {
        assertEquals("樱朱砂", ThemeNames.auto(ThemeKnobs(sakura, cinnabar)))
        assertEquals("米樱朱砂", ThemeNames.auto(ThemeKnobs(rice, cinnabar, paperBottom = sakura)))
        assertEquals("暗粉", ThemeNames.paper(0xFF2A1A20.toInt()) + ThemeNames.hue(0xFFD46A8C.toInt()))
        // 照白天的配一套晚上的：纸翻到另一边，印色照旧
        val twin = ThemeSpec("x", "米樱朱砂", ThemeKnobs(rice, cinnabar, paperBottom = sakura)).twin()
        assertTrue(twin.knobs.dark)
        assertEquals(ink, twin.knobs.paper)
        assertEquals(crimson, twin.knobs.paperBottom)
        assertEquals(cinnabar, twin.knobs.accent)
        assertEquals("墨绛朱砂", twin.name)
    }

    @Test
    fun `share code round-trips with chat text around it`() {
        val original = ThemeSpec(
            id = "custom_1",
            name = "京都抹茶",
            knobs = ThemeKnobs(0xFFF1F4EC.toInt(), 0xFF4C7A46.toInt(), Bubble.Accent, paperBottom = 0xFFDCEBE4.toInt()),
            overrides = mapOf(PaletteSlot.RED to 0xFFB84438.toInt())
        )
        val wrapped = "送你一套：${ThemeCodec.encodeShareText(original)} 试试"
        val decoded = ThemeCodec.decode(wrapped) as ThemeCodec.Result.Ok
        assertEquals("京都抹茶", decoded.spec.name)
        assertEquals(original.knobs, decoded.spec.knobs)
        assertEquals(original.overrides, decoded.spec.overrides)
        val fromJson = ThemeCodec.decode(ThemeCodec.toJson(original)) as ThemeCodec.Result.Ok
        assertEquals(original.knobs, fromJson.spec.knobs)
        assertTrue(ThemeCodec.decode("") is ThemeCodec.Result.Err)
        assertTrue(ThemeCodec.decode("#daodian-theme:v99:abc#") is ThemeCodec.Result.Err)
        assertTrue(ThemeCodec.decode("{not json") is ThemeCodec.Result.Err)
    }

    @Test
    fun `old saved themes still load`() {
        val old = """[{"id":"custom_9","name":"暗粉","color":"#D46A8C","depth":35,"button":"color","dark":true}]"""
        val spec = ThemeCodec.decodeList(old).single()
        assertTrue(spec.knobs.dark)
        assertEquals(0xFFD46A8C.toInt(), spec.knobs.accent)
        assertEquals(Bubble.Accent, spec.knobs.bubble)
    }

    @Test
    fun `propose_theme reads paper, gradient, seal and bubble and never changes the theme`() = runBlocking {
        val state = ThemeState(customThemes = listOf(pink))
        val kit = ThemeTools.kit(object : ThemeDesk {
            override fun currentState() = state
        })
        val list = kit.tools.first { it.name == ThemeTools.LIST }.execute("{}", ctx)
        assertTrue(list.output.contains("跟随系统"))
        assertTrue(list.output.contains("樱朱砂"))

        val propose = kit.tools.first { it.name == ThemeTools.PROPOSE }
        val ok = """{"name":"晚樱","paper":"#F2EFE6","paper_bottom":"#F1DCE2","accent":"#B52815","bubble":"ink"}"""
        val out = propose.execute(ok, ctx)
        assertTrue(out.output, out.ok)
        assertTrue(out.output.contains("晚樱"))
        val spec = (ThemeTools.parseProposal(ok) as ThemeTools.ParseResult.Ok).spec
        assertEquals(ThemeKnobs(rice, cinnabar, Bubble.Ink, sakura), spec.knobs)
        assertEquals("米 → 樱 · 朱砂 · 墨气泡", ThemeTools.knobsLine(spec.knobs))
        assertEquals("绛纸 · 朱砂 · 随印气泡", ThemeTools.knobsLine(ThemeKnobs(crimson, cinnabar, Bubble.Accent)))

        val flat = """{"name":"x","paper":"#141821","paper_bottom":null,"accent":"#1E86A8","bubble":"#A67312"}"""
        assertTrue(propose.execute(flat, ctx).ok)

        val bad = propose.execute("""{"name":"x","paper":"#F2EFE6","paper_bottom":null,"accent":"pink","bubble":"ink"}""", ctx)
        assertFalse(bad.ok)
        val badBubble = propose.execute("""{"name":"x","paper":"#F2EFE6","paper_bottom":null,"accent":"#B52815","bubble":"red"}""", ctx)
        assertFalse(badBubble.ok)
        val crossing = propose.execute("""{"name":"x","paper":"#F2EFE6","paper_bottom":"#141821","accent":"#B52815","bubble":"ink"}""", ctx)
        assertFalse(crossing.ok)
    }
}
