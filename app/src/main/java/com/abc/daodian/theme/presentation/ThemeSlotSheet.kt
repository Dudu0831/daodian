package com.abc.daodian.theme.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abc.daodian.shared.theme.DaodianColors
import com.abc.daodian.shared.theme.DaodianType
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeState
import com.abc.daodian.shared.theme.paperFill
import com.abc.daodian.shared.ui.GroupRule
import com.abc.daodian.shared.ui.PaperGroup
import kotlinx.coroutines.launch

/**
 * 点「白天」「晚上」那一格弹的底纸：所有主题挑一套；另一格用的是自定义的、深浅又正好反着，
 * 最底下多一格「照白天的『樱朱砂』」配一套反过来的（纸翻到另一边，印色、气泡照旧），点了存下并用上。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemeSlotSheet(
    slot: Slot,
    state: ThemeState,
    onPick: (id: String) -> Unit,
    onTwin: (ThemeSpec) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = DaodianColors.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val current = if (slot == Slot.DAY) state.dayId else state.nightId
    val other = state.find(if (slot == Slot.DAY) state.nightId else state.dayId)
    val otherLabel = if (slot == Slot.DAY) Slot.NIGHT.label else Slot.DAY.label
    val twin = remember(other, slot, state) {
        other?.takeIf { !it.builtIn && it.isDark == (slot == Slot.DAY) }
            ?.twin()
            ?.takeIf { state.same(it) == null }
    }

    fun close(then: () -> Unit) {
        then()
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = colors.paper,
        scrimColor = colors.ink.copy(alpha = 0.32f),
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp, bottom = 14.dp).size(36.dp, 4.dp)
                    .background(colors.rule2, RoundedCornerShape(2.dp))
            )
        }
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                "${slot.label}用",
                style = DaodianType.screenTitle.copy(fontSize = 18.sp),
                color = colors.ink,
                modifier = Modifier.padding(start = 4.dp, bottom = 14.dp)
            )
            PaperGroup {
                state.allThemes.forEachIndexed { idx, spec ->
                    if (idx > 0) GroupRule()
                    ThemeRow(
                        spec = spec,
                        seals = emptyList(),
                        checked = spec.id == current,
                        onSelect = { close { onPick(spec.id) } }
                    )
                }
            }
            if (twin != null && other != null) {
                Spacer(Modifier.height(14.dp))
                PaperGroup {
                    TwinRow(twin = twin, from = "照${otherLabel}的「${other.name}」", onClick = { close { onTwin(twin) } })
                }
            }
        }
    }
}

@Composable
private fun TwinRow(twin: ThemeSpec, from: String, onClick: () -> Unit) {
    val colors = DaodianColors.current
    val p = remember(twin) { twin.resolve() }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 小样：纸、气泡、一行字、印
        Column(
            Modifier
                .size(46.dp)
                .paperFill(p, RoundedCornerShape(5.dp))
                .border(1.dp, p.rule, RoundedCornerShape(5.dp))
                .padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(Modifier.align(Alignment.End).size(20.dp, 7.dp).background(p.solid, RoundedCornerShape(4.dp)))
            Box(Modifier.size(24.dp, 3.dp).background(p.ink2, RoundedCornerShape(2.dp)))
            Box(Modifier.size(5.dp).background(p.accent, CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text(twin.name, style = DaodianType.rowTitle, color = colors.ink)
            Spacer(Modifier.height(3.dp))
            Text(from, style = DaodianType.settingNote, color = colors.muted)
        }
        Spacer(Modifier.width(2.dp))
        Text("用这套", style = DaodianType.bodySmall, color = colors.accent)
    }
}
