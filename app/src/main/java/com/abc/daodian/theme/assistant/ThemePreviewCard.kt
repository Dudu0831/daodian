package com.abc.daodian.theme.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abc.daodian.shared.navigation.Launch
import com.abc.daodian.shared.theme.DaodianColors
import com.abc.daodian.shared.theme.DaodianType
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeStore
import com.abc.daodian.theme.presentation.SlotSeal
import com.abc.daodian.theme.presentation.ThemeMiniPreview
import com.abc.daodian.theme.presentation.ThemeRoutes

/**
 * 对话正文里挂的配色卡片：照真对话页缩出来的小样、名字、四个旋钮的值，「再调调」「用这套」。
 * 点「用这套」才存进主题库、换眼下那一格；用着的那张换成「白天 / 晚上」小印加「在用」。
 */
@Composable
internal fun ThemePreviewCard(spec: ThemeSpec) {
    val context = LocalContext.current
    val colors = DaodianColors.current
    val state by ThemeStore.state.collectAsState()
    val systemDark = isSystemInDarkTheme()

    val saved = remember(state, spec) { state.same(spec) }
    val inUse = saved != null && state.shownId(systemDark) == saved.id
    val preview = remember(spec) { spec.resolve() }
    val shape = RoundedCornerShape(5.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.rule, shape)
            .padding(10.dp)
    ) {
        ThemeMiniPreview(palette = preview)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(spec.name, style = DaodianType.rowTitle, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    ThemeTools.knobsLine(spec.knobs),
                    style = DaodianType.caption,
                    color = colors.muted,
                    maxLines = 1
                )
            }
            Text(
                "再调调",
                style = DaodianType.bodySmall,
                color = colors.ink2,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) {
                        context.startActivity(Launch.intent(context, route = ThemeRoutes.tune(spec, editId = saved?.id)))
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            )
            if (inUse) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.followSystem) SlotSeal(if (systemDark) "晚上" else "白天")
                    Text("在用", style = DaodianType.bodySmall, color = colors.muted)
                }
            } else {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.solid)
                        .clickable(role = Role.Button) {
                            if (saved != null) ThemeStore.use(context, saved.id, systemDark)
                            else ThemeStore.save(context, spec, use = true, systemDark = systemDark)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("用这套", style = DaodianType.bodySmall, color = colors.onSolid)
                }
            }
        }
    }
}
