package com.abc.daodian.theme.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.abc.daodian.shared.theme.Bubble
import com.abc.daodian.shared.theme.DaodianColors
import com.abc.daodian.shared.theme.DaodianPalette
import com.abc.daodian.shared.theme.DaodianType
import com.abc.daodian.shared.theme.PaletteDerivation
import com.abc.daodian.shared.theme.ThemeKnobs
import com.abc.daodian.shared.theme.ThemeNames
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeStore
import com.abc.daodian.shared.theme.ThemeSwatches
import com.abc.daodian.shared.theme.paperFill
import com.abc.daodian.shared.ui.PaperSwitch
import com.abc.daodian.shared.ui.ScreenTopBar
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 哪一组的色盘开着 */
private enum class Wheel { PAPER, ACCENT, BUBBLE }

/**
 * 新建 / 改一套主题（DESIGN.md §8.6）：顶上钉着实时预览，底下三张卡片 ——
 * 笺纸（亮纸一排、暗纸一排、自选；开了渐变是「上」「下」两格，点哪格底下的纸就填哪格）、印色、气泡。
 * 名字不在页上，点「用这套」才弹窗起名。[preset] 是对话里卡片「再调调」带过来的那一套。
 */
@Composable
internal fun ThemeEditorScreen(
    editId: String?,
    preset: Pair<String?, ThemeKnobs>?,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val colors = DaodianColors.current
    val systemDark = isSystemInDarkTheme()

    // 头一次进来的样子：改存着的那套 > 对话里带来的 > 米纸（晚上是墨纸）、朱砂、墨气泡
    val start = remember {
        val existing = editId?.let { id -> ThemeStore.state.value.customThemes.firstOrNull { it.id == id } }
        Start(existing, preset?.first ?: existing?.name, preset?.second ?: existing?.knobs)
    }
    val k0 = start.knobs ?: ThemeKnobs(
        paper = if (systemDark) ThemeSwatches.DARK_PAPERS[0].second else ThemeSwatches.LIGHT_PAPERS[1].second,
        accent = ThemeSwatches.ACCENTS[0].second
    )

    var top by remember { mutableIntStateOf(k0.paper) }
    var grad by remember { mutableStateOf(k0.paperBottom != null) }
    /** 关了渐变也记着下面那色，再打开还是它 */
    var bottom by remember { mutableIntStateOf(k0.paperBottom ?: ThemeSwatches.pairFor(k0.paper)) }
    /** 开着渐变时，底下的纸填进哪一格；一打开先改「下」 */
    var editingTop by remember { mutableStateOf(false) }
    var accent by remember { mutableIntStateOf(k0.accent) }
    var bubble by remember { mutableStateOf(k0.bubble) }
    var wheel by remember { mutableStateOf<Wheel?>(null) }
    var naming by remember { mutableStateOf(false) }

    val knobs = ThemeKnobs(top, accent, bubble, bottom.takeIf { grad }).clean()
    val palette = remember(knobs) { PaletteDerivation.fromKnobs(knobs) }
    val dark = knobs.dark
    val fillsTop = !grad || editingTop
    val editingPaper = if (fillsTop) top else bottom

    fun setPaper(c: Int) {
        if (fillsTop) {
            // 上面换到了另一边：下面跟着换成同一边的，不然字在一头看不清
            if (PaletteDerivation.isDarkColor(c) != PaletteDerivation.isDarkColor(bottom)) bottom = ThemeSwatches.pairFor(c)
            top = c
        } else if (PaletteDerivation.isDarkColor(c) == dark) {
            bottom = c
        }
    }

    Column(Modifier.fillMaxSize().paperFill(colors).imePadding()) {
        ScreenTopBar(title = if (start.existing != null) "改主题" else "新建主题", onBack = onDone)

        // 实时预览钉在顶上，底下滚
        ThemeMiniPreview(palette = palette, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 笺纸
            Card {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CardTitle("笺纸", Modifier.weight(1f))
                    Text("渐变", style = DaodianType.caption, color = colors.ink2)
                    Spacer(Modifier.width(6.dp))
                    PaperSwitch(checked = grad, onCheckedChange = {
                        grad = it
                        editingTop = false
                    })
                }
                if (grad) {
                    Spacer(Modifier.height(8.dp))
                    GradientEnds(
                        top = top, bottom = bottom, editingTop = editingTop,
                        onTop = { editingTop = true }, onBottom = { editingTop = false },
                        onSwap = { val t = top; top = bottom; bottom = t }
                    )
                }
                Spacer(Modifier.height(12.dp))
                // 改「下」那格时，另一边的纸挑不了
                val lockOther = !fillsTop
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ThemeSwatches.LIGHT_PAPERS.forEach { (n, c) ->
                        PaperSheet(n, c, selected = editingPaper == c, enabled = !(lockOther && dark)) { setPaper(c); wheel = null }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ThemeSwatches.DARK_PAPERS.forEach { (n, c) ->
                        PaperSheet(n, c, selected = editingPaper == c, enabled = !(lockOther && !dark)) { setPaper(c); wheel = null }
                    }
                    OwnTile(
                        label = "自选纸色",
                        custom = ThemeSwatches.PAPERS.none { it.second == editingPaper },
                        open = wheel == Wheel.PAPER,
                        color = Color(editingPaper),
                        modifier = Modifier.size(width = 36.dp, height = 44.dp),
                        shape = RoundedCornerShape(7.dp)
                    ) { wheel = if (wheel == Wheel.PAPER) null else Wheel.PAPER }
                }
                if (wheel == Wheel.PAPER) {
                    val hsl = PaletteDerivation.rgbToHsl(editingPaper)
                    HueWheel(
                        h = hsl[0], v = (hsl[1] / PAPER_SAT).coerceIn(0f, 1f), ring = PAPER_RING, center = PAPER_CENTER,
                        marker = Color(editingPaper),
                        // 自选的纸只挑色相和浓淡，深浅跟着眼下这一边：亮纸很浅、暗纸很深
                        onPick = { h, v -> setPaper(PaletteDerivation.hslToRgb(h, v * PAPER_SAT, if (dark) 0.10f else 0.92f)) },
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp).size(148.dp)
                    )
                }
            }

            // 印色：方印泥
            Card {
                CardTitle("印色")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    ThemeSwatches.ACCENTS.forEach { (n, c) -> Seal(n, Color(c), selected = accent == c) { accent = c; wheel = null } }
                    OwnTile(
                        label = "自选印色",
                        custom = ThemeSwatches.ACCENTS.none { it.second == accent },
                        open = wheel == Wheel.ACCENT,
                        color = Color(accent),
                        modifier = Modifier.size(34.dp),
                        shape = RoundedCornerShape(7.dp)
                    ) { wheel = if (wheel == Wheel.ACCENT) null else Wheel.ACCENT }
                }
                if (wheel == Wheel.ACCENT) {
                    val (h, v) = vividPoint(accent)
                    HueWheel(
                        h = h, v = v, ring = VIVID_RING, center = VIVID_CENTER, marker = Color(accent),
                        onPick = { nh, nv -> accent = vividColor(nh, nv) },
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp).size(148.dp)
                    )
                }
            }

            // 气泡：小气泡
            Card {
                CardTitle("气泡")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val inkP = remember(knobs) { PaletteDerivation.fromKnobs(knobs.copy(bubble = Bubble.Ink)) }
                    BubbleChip("墨", inkP.solid, inkP.onSolid, selected = bubble == Bubble.Ink) { bubble = Bubble.Ink; wheel = null }
                    BubbleChip("随印", palette.accent, onColor(palette.accent), selected = bubble == Bubble.Accent) { bubble = Bubble.Accent; wheel = null }
                    ThemeSwatches.BUBBLES.forEach { (n, c) ->
                        BubbleChip(n, Color(c), onColor(Color(c)), selected = bubble == Bubble.Custom(c)) { bubble = Bubble.Custom(c); wheel = null }
                    }
                    val own = (bubble as? Bubble.Custom)?.color?.takeIf { c -> ThemeSwatches.BUBBLES.none { it.second == c } }
                    OwnTile(
                        label = "自选气泡色",
                        custom = own != null,
                        open = wheel == Wheel.BUBBLE,
                        color = palette.solid,
                        modifier = Modifier.size(width = 30.dp, height = 28.dp),
                        shape = BubbleShape
                    ) { wheel = if (wheel == Wheel.BUBBLE) null else Wheel.BUBBLE }
                }
                if (wheel == Wheel.BUBBLE) {
                    val cur = (bubble as? Bubble.Custom)?.color ?: accent
                    val (h, v) = vividPoint(cur)
                    HueWheel(
                        h = h, v = v, ring = VIVID_RING, center = VIVID_CENTER, marker = palette.solid,
                        onPick = { nh, nv -> bubble = Bubble.Custom(vividColor(nh, nv)) },
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp).size(148.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // 底栏只有一颗按钮，颜色就是你挑的气泡；名字存的时候再起
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.paperBottom)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.solid)
                    .clickable(role = Role.Button) { wheel = null; naming = true }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(if (start.existing != null) "存下" else "用这套", style = DaodianType.bodySmall, color = palette.onSolid)
            }
        }
    }

    if (naming) {
        val editing = start.existing != null
        NameDialog(
            palette = palette,
            initial = start.name ?: ThemeNames.auto(knobs),
            confirm = if (editing) "存下" else "存下并用上",
            onDismiss = { naming = false },
            onSave = { name ->
                val spec = ThemeSpec(
                    id = start.existing?.id.orEmpty(),
                    name = name.ifBlank { ThemeNames.auto(knobs) },
                    knobs = knobs,
                    overrides = start.existing?.overrides.orEmpty()
                )
                ThemeStore.save(context, spec, use = !editing, systemDark = systemDark)
                naming = false
                onDone()
            }
        )
    }
}

private class Start(val existing: ThemeSpec?, val name: String?, val knobs: ThemeKnobs?)

private val BubbleShape = RoundedCornerShape(12.dp, 12.dp, 3.dp, 12.dp)

/** 气泡上的字：亮的底配墨字，暗的配白字 */
private fun onColor(c: Color): Color =
    if (PaletteDerivation.relativeLuminance(c.toArgb()) > 0.42) Color(0xFF171412) else Color(0xFFFAF8F5)

/** 印色、气泡色的色盘：色相 + 鲜艳，明暗固定一档 */
private fun vividColor(h: Float, v: Float): Int = PaletteDerivation.hslToRgb(h, 0.15f + 0.75f * v, 0.42f)

private fun vividPoint(color: Int): Pair<Float, Float> {
    val hsl = PaletteDerivation.rgbToHsl(color)
    return hsl[0] to ((hsl[1] - 0.15f) / 0.75f).coerceIn(0f, 1f)
}

/** 纸的色盘最多到这么浓 */
private const val PAPER_SAT = 0.45f

/** 色盘的颜色压过一档，展开时不抢顶上预览 */
private val VIVID_RING: List<Color> = (0..12).map { Color(PaletteDerivation.hslToRgb(it * 30f % 360f, 0.42f, 0.57f)) }
private val VIVID_CENTER = Color(PaletteDerivation.hslToRgb(36f, 0.10f, 0.70f))
private val PAPER_RING: List<Color> = (0..12).map { Color(PaletteDerivation.hslToRgb(it * 30f % 360f, 0.36f, 0.83f)) }
private val PAPER_CENTER = Color(PaletteDerivation.hslToRgb(40f, 0.10f, 0.96f))

/** 一张卡片：纸色略亮的底、细边、14dp 圆角 */
@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val colors = DaodianColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(1.dp, colors.rule, shape)
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
        content = content
    )
}

@Composable
private fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = DaodianType.rowTitle.copy(fontSize = 15.sp), color = DaodianColors.current.ink, modifier = modifier)
}

/** 选中的一圈：隔 2dp 再描 1.5dp 墨边 */
@Composable
private fun Modifier.ring(selected: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val colors = DaodianColors.current
    return if (selected) this.border(1.5.dp, colors.ink, shape).padding(3.dp) else this.padding(3.dp)
}

/** 一张折角的笺纸，底下写名字 */
@Composable
private fun PaperSheet(name: String, color: Int, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = Color(color)
    val darkSheet = PaletteDerivation.isDarkColor(color)
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.3f)
            .ring(selected, RoundedCornerShape(9.dp))
            .size(width = 34.dp, height = 44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(c)
            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name + "纸" },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.align(Alignment.TopEnd).size(10.dp)) {
            val p = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); close() }
            drawPath(p, Color.Black.copy(alpha = 0.13f))
        }
        Text(
            name,
            style = DaodianType.seal.copy(fontSize = 12.sp, lineHeight = 12.sp),
            color = if (darkSheet) Color(0xFFEAE4DA) else Color(0xFF574F45),
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}

/** 渐变的两头：上、下两格 + 中间一条横着的色带 + 对调；点哪格就是在改哪格 */
@Composable
private fun GradientEnds(
    top: Int,
    bottom: Int,
    editingTop: Boolean,
    onTop: () -> Unit,
    onBottom: () -> Unit,
    onSwap: () -> Unit
) {
    val colors = DaodianColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EndBox("上", top, editingTop, onTop)
        Box(
            Modifier
                .weight(1f)
                .padding(bottom = 18.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Brush.horizontalGradient(listOf(Color(top), Color(bottom))))
                .border(1.dp, colors.rule, RoundedCornerShape(7.dp))
        )
        Box(
            Modifier
                .padding(bottom = 18.dp)
                .size(28.dp)
                .clip(CircleShape)
                .border(1.dp, colors.rule2, CircleShape)
                .clickable(role = Role.Button, onClick = onSwap)
                .semantics { contentDescription = "上下对调" },
            contentAlignment = Alignment.Center
        ) {
            val ink = colors.ink2
            Canvas(Modifier.size(14.dp)) {
                val w = size.width
                val s = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round)
                drawPath(Path().apply { moveTo(w * 0.15f, w * 0.38f); lineTo(w * 0.85f, w * 0.38f); lineTo(w * 0.65f, w * 0.18f) }, ink, style = s)
                drawPath(Path().apply { moveTo(w * 0.85f, w * 0.62f); lineTo(w * 0.15f, w * 0.62f); lineTo(w * 0.35f, w * 0.82f) }, ink, style = s)
            }
        }
        EndBox("下", bottom, !editingTop, onBottom)
    }
}

@Composable
private fun EndBox(label: String, color: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = DaodianColors.current
    Column(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${label}面的颜色" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .ring(selected, RoundedCornerShape(12.dp))
                .size(40.dp)
                .background(Color(color), RoundedCornerShape(9.dp))
                .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(9.dp))
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "$label · ${ThemeNames.paper(color)}",
            style = DaodianType.caption,
            color = if (selected) colors.ink else colors.muted
        )
    }
}

/** 一方印泥：没选是淡淡一层印色描边，选了就是实心 */
@Composable
private fun Seal(name: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .ring(selected, RoundedCornerShape(10.dp))
            .size(34.dp)
            .clip(shape)
            .background(if (selected) color else color.copy(alpha = 0.08f))
            .border(1.5.dp, color, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        Text("点", style = DaodianType.seal.copy(fontSize = 13.sp, lineHeight = 13.sp), color = if (selected) Color(0xFFFAF8F5) else color)
    }
}

@Composable
private fun BubbleChip(name: String, bg: Color, fg: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .ring(selected, RoundedCornerShape(14.dp, 14.dp, 5.dp, 14.dp))
            .height(28.dp)
            .defaultMinSize(minWidth = 34.dp)
            .clip(BubbleShape)
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(name, style = DaodianType.caption, color = fg)
    }
}

/** 「自选」：没用自选时是一圈淡淡的色环；用着自选就是那个颜色，带选中圈。点了展开 / 收起色盘 */
@Composable
private fun OwnTile(
    label: String,
    custom: Boolean,
    open: Boolean,
    color: Color,
    modifier: Modifier,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .ring(custom || open, shape)
            .then(modifier)
            .clip(shape)
            .then(
                if (custom) Modifier.background(color)
                else Modifier.background(Brush.sweepGradient(VIVID_RING))
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    )
}

/** 色盘：转一圈换色相，从圆心往外更浓；点、拖都行 */
@Composable
private fun HueWheel(
    h: Float,
    v: Float,
    ring: List<Color>,
    center: Color,
    marker: Color,
    onPick: (Float, Float) -> Unit,
    modifier: Modifier
) {
    fun pick(o: Offset, size: IntSize) {
        val r = min(size.width, size.height) / 2f
        val x = o.x - size.width / 2f
        val y = o.y - size.height / 2f
        var deg = Math.toDegrees(atan2(y, x).toDouble()).toFloat()
        if (deg < 0) deg += 360f
        onPick(deg, (sqrt(x * x + y * y) / r).coerceIn(0f, 1f))
    }
    Canvas(
        modifier
            .semantics { contentDescription = "色盘" }
            .pointerInput(Unit) { detectTapGestures { pick(it, size) } }
            .pointerInput(Unit) { detectDragGestures(onDragStart = { pick(it, size) }) { change, _ -> pick(change.position, size) } }
    ) {
        val r = size.minDimension / 2f
        drawCircle(Brush.sweepGradient(ring, this.center), radius = r)
        drawCircle(Brush.radialGradient(listOf(center, center.copy(alpha = 0f)), this.center, r), radius = r)
        val rad = Math.toRadians(h.toDouble())
        val p = Offset(this.center.x + (cos(rad) * v * r).toFloat(), this.center.y + (sin(rad) * v * r).toFloat())
        drawCircle(marker, radius = 8.dp.toPx(), center = p)
        drawCircle(Color.White, radius = 8.dp.toPx(), center = p, style = Stroke(2.5.dp.toPx()))
        drawCircle(Color.Black.copy(alpha = 0.3f), radius = 9.5.dp.toPx(), center = p, style = Stroke(1.dp.toPx()))
    }
}

/** 点「用这套」弹的起名小窗：左边这套的小样，输入框里先填好照纸和印色起的名字 */
@Composable
private fun NameDialog(
    palette: DaodianPalette,
    initial: String,
    confirm: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = DaodianColors.current
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, colors.rule, RoundedCornerShape(14.dp))
                .padding(start = 20.dp, end = 14.dp, top = 20.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .paperFill(palette)
                        .border(1.dp, palette.rule, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(16.dp).border(1.dp, palette.accent, RoundedCornerShape(3.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("点", style = DaodianType.seal.copy(fontSize = 9.sp, lineHeight = 9.sp), color = palette.accent)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text("给这套起个名字", style = DaodianType.screenTitle.copy(fontSize = 17.sp), color = colors.ink)
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .padding(end = 6.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.paper)
                    .border(1.dp, colors.rule2, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                BasicTextField(
                    value = field,
                    onValueChange = { field = it.copy(text = it.text.take(12)) },
                    singleLine = true,
                    textStyle = DaodianType.rowTitle.copy(fontSize = 18.sp, color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "取消",
                    style = DaodianType.bodySmall,
                    color = colors.ink2,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.solid)
                        .clickable(role = Role.Button) { onSave(field.text.trim()) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(confirm, style = DaodianType.bodySmall, color = colors.onSolid)
                }
            }
        }
    }
}
