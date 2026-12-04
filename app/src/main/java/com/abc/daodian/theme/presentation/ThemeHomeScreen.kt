package com.abc.daodian.theme.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abc.daodian.shared.theme.DaodianColors
import com.abc.daodian.shared.theme.DaodianType
import com.abc.daodian.shared.theme.ThemeCodec
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeState
import com.abc.daodian.shared.theme.ThemeStore
import com.abc.daodian.shared.ui.CheckIcon
import com.abc.daodian.shared.ui.ChevronRightIcon
import com.abc.daodian.shared.ui.GroupLabel
import com.abc.daodian.shared.ui.GroupRule
import com.abc.daodian.shared.ui.IconTapTarget
import com.abc.daodian.shared.ui.PaperGroup
import com.abc.daodian.shared.ui.PaperSwitch
import com.abc.daodian.shared.ui.PlusIcon
import com.abc.daodian.shared.ui.ScreenTopBar
import com.abc.daodian.shared.ui.SettingRow
import com.abc.daodian.shared.ui.UndoBar
import kotlinx.coroutines.delay
import com.abc.daodian.shared.theme.paperFill

/** 底纸挑的是白天那格还是晚上那格 */
internal enum class Slot(val label: String) { DAY("白天"), NIGHT("晚上") }

/**
 * 外观页（DESIGN.md §8.6）：「跟随系统」开着时底下是白天、晚上两格；主题列表点一下换眼下正显示的那一格。
 * 被白天 / 晚上用着的挂小印，不跟随时用打勾。自定义的「···」里编辑、分享、删除（删了给撤销）。
 */
@Composable
internal fun ThemeHomeScreen(
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (id: String) -> Unit,
    onAskAi: () -> Unit
) {
    val context = LocalContext.current
    val colors = DaodianColors.current
    val state by ThemeStore.state.collectAsState()
    val systemDark = isSystemInDarkTheme()

    var showImport by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Slot?>(null) }
    var undo by remember { mutableStateOf<Pair<String, ThemeState>?>(null) }

    LaunchedEffect(undo) {
        if (undo != null) {
            delay(5000)
            undo = null
        }
    }

    fun share(spec: ThemeSpec) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("到点配色", ThemeCodec.encodeShareText(spec)))
    }

    Box(Modifier.fillMaxSize().paperFill(colors)) {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(title = "外观", onBack = onBack) {
                IconTapTarget(onClick = onCreate) { PlusIcon(tint = colors.ink2) }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(10.dp))
                PaperGroup {
                    SettingRow(
                        title = "跟随系统",
                        onClick = { ThemeStore.setFollowSystem(context, !state.followSystem, systemDark) }
                    ) {
                        PaperSwitch(
                            checked = state.followSystem,
                            onCheckedChange = { ThemeStore.setFollowSystem(context, it, systemDark) }
                        )
                    }
                    if (state.followSystem) {
                        Slot.entries.forEach { slot ->
                            GroupRule()
                            val id = if (slot == Slot.DAY) state.dayId else state.nightId
                            SettingRow(title = slot.label, onClick = { picking = slot }) {
                                Text(state.find(id)?.name.orEmpty(), style = DaodianType.bodySmall, color = colors.ink2)
                                Spacer(Modifier.width(8.dp))
                                ChevronRightIcon(size = 13.dp, tint = colors.hint)
                            }
                        }
                    }
                }

                GroupLabel("主题")
                PaperGroup {
                    state.allThemes.forEachIndexed { idx, spec ->
                        if (idx > 0) GroupRule()
                        ThemeRow(
                            spec = spec,
                            seals = buildList {
                                if (state.followSystem && state.dayId == spec.id) add(Slot.DAY.label)
                                if (state.followSystem && state.nightId == spec.id) add(Slot.NIGHT.label)
                            },
                            checked = !state.followSystem && state.activeId == spec.id,
                            onSelect = { ThemeStore.use(context, spec.id, systemDark) },
                            menuItems = if (spec.builtIn) emptyList() else listOf(
                                "编辑" to { onEdit(spec.id) },
                                "复制分享码" to { share(spec) },
                                "删除" to { undo = "删了「${spec.name}」" to ThemeStore.delete(context, spec.id) }
                            )
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
                PaperGroup {
                    SettingRow(title = "让 AI 配色", onClick = onAskAi) {
                        ChevronRightIcon(size = 13.dp, tint = colors.hint)
                    }
                    GroupRule()
                    SettingRow(title = "导入分享码", onClick = { showImport = true }) {
                        ChevronRightIcon(size = 13.dp, tint = colors.hint)
                    }
                }
                Spacer(Modifier.height(96.dp))
            }
        }

        UndoBar(
            label = undo?.first,
            onUndo = {
                undo?.let { ThemeStore.restore(context, it.second) }
                undo = null
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    picking?.let { slot ->
        ThemeSlotSheet(
            slot = slot,
            state = state,
            onPick = { id ->
                if (slot == Slot.DAY) ThemeStore.setDay(context, id) else ThemeStore.setNight(context, id)
            },
            onTwin = { twin ->
                val saved = ThemeStore.save(context, twin)
                if (slot == Slot.DAY) ThemeStore.setDay(context, saved.id) else ThemeStore.setNight(context, saved.id)
            },
            onDismiss = { picking = null }
        )
    }

    if (showImport) {
        ThemeImportDialog(
            onDismiss = { showImport = false },
            onImport = { spec, use -> ThemeStore.save(context, spec, use = use, systemDark = systemDark) }
        )
    }
}

/** 一套主题一行：名字、白天 / 晚上小印或打勾、三个小圆点（纸、墨、主色）、自定义的「···」 */
@Composable
internal fun ThemeRow(
    spec: ThemeSpec,
    seals: List<String>,
    checked: Boolean,
    onSelect: () -> Unit,
    menuItems: List<Pair<String, () -> Unit>> = emptyList()
) {
    val colors = DaodianColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val p = remember(spec) { spec.resolve() }

    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(start = 18.dp, end = if (menuItems.isNotEmpty()) 6.dp else 16.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            spec.name,
            style = DaodianType.rowTitle,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        seals.forEach {
            SlotSeal(it)
            Spacer(Modifier.width(8.dp))
        }
        if (checked) {
            CheckIcon(size = 12.dp, tint = colors.accent)
            Spacer(Modifier.width(10.dp))
        }
        SwatchDots(colors = listOf(p.paper, p.ink, p.accent), border = colors.rule2)
        if (menuItems.isNotEmpty()) {
            Box {
                Text(
                    "···",
                    style = DaodianType.body.copy(fontSize = 15.sp),
                    color = colors.muted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button) { menuOpen = true }
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = colors.surface
                ) {
                    menuItems.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = {
                                Text(label, style = DaodianType.bodySmall, color = if (label == "删除") colors.red else colors.ink)
                            },
                            onClick = {
                                menuOpen = false
                                action()
                            }
                        )
                    }
                }
            }
        }
    }
}

/** 「白天」「晚上」小印：朱砂描边、宋体（对话里配色卡片上「在用」前面那个也是它） */
@Composable
fun SlotSeal(text: String, color: Color = DaodianColors.current.accent) {
    Text(
        text,
        style = DaodianType.seal.copy(fontSize = 11.sp, lineHeight = 13.sp),
        color = color,
        modifier = Modifier
            .border(1.dp, color, RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}
