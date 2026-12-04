package com.abc.daodian.theme.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abc.daodian.shared.theme.DaodianColors
import com.abc.daodian.shared.theme.DaodianPalette
import com.abc.daodian.shared.theme.DaodianPaletteScope
import com.abc.daodian.shared.theme.DaodianType
import com.abc.daodian.shared.ui.CheckIcon
import com.abc.daodian.shared.ui.ChevronRightIcon
import com.abc.daodian.shared.ui.MenuIcon
import com.abc.daodian.shared.ui.MicIcon
import com.abc.daodian.shared.ui.PlusIcon
import com.abc.daodian.shared.theme.paperFill

/**
 * 照真实对话页（`ConversationTopBar`、`UserBubble`、`AssistantTurnRow`、`TurnImprintPill`、`ConversationInputBar`）
 * 按比例缩出来的实时预览：换色时所见即真实聊天窗口的样子。
 */
@Composable
fun ThemeMiniPreview(
    palette: DaodianPalette,
    modifier: Modifier = Modifier
) {
    DaodianPaletteScope(palette) {
        val c = DaodianColors.current
        val frameShape = RoundedCornerShape(10.dp)
        Column(
            modifier
                .fillMaxWidth()
                .clip(frameShape)
                .paperFill(c)
                .border(1.dp, c.rule, frameShape)
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            // 1. 真实顶栏：左抽屉键，右 22dp 朱砂描边小印（圆角 3dp）
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuIcon(size = 16.dp, tint = c.ink2)
                Box(
                    Modifier
                        .size(19.dp)
                        .background(lerp(c.paper, c.accent, 0.22f), RoundedCornerShape(3.dp))
                        .border(1.dp, c.accent, RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "点",
                        style = DaodianType.seal.copy(fontSize = 10.sp, lineHeight = 10.sp),
                        color = c.accent
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 2. 真实用户气泡：右对齐，右下角 5dp 小尖角
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "明早八点提醒我带伞",
                    style = DaodianType.body.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                    color = c.onSolid,
                    modifier = Modifier
                        .background(c.solid, RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            // 3. 真实助手回合抬头：左「· 到点」，右伴随印胶囊「✓ 提醒 · 明天 08:00 ›」
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(Modifier.size(4.5.dp).background(c.accent, CircleShape))
                    Text("到点", style = DaodianType.speakerTag.copy(fontSize = 9.5.sp), color = c.muted)
                }
                Row(
                    Modifier
                        .background(c.surface, RoundedCornerShape(999.dp))
                        .border(1.dp, c.rule, RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CheckIcon(size = 9.dp, tint = c.accent)
                    Text(
                        "提醒 · 明天 08:00",
                        style = DaodianType.caption.copy(fontSize = 10.sp),
                        color = c.muted
                    )
                    ChevronRightIcon(size = 8.dp, tint = c.hint)
                }
            }

            Spacer(Modifier.height(6.dp))

            // 4. 真实助手正文：缩进 12dp 直接排在纸面上
            Text(
                "好，明早八点准时叫你。",
                style = DaodianType.prose.copy(fontSize = 13.sp, lineHeight = 20.sp),
                color = c.ink,
                modifier = Modifier.padding(start = 12.dp)
            )

            Spacer(Modifier.height(12.dp))

            // 5. 真实底部输入条：＋ | 占位字 | 麦克风
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.surface, RoundedCornerShape(20.dp))
                    .border(1.dp, c.rule, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlusIcon(size = 14.dp, tint = c.ink2, strokeWidth = 1.2.dp)
                    Text(
                        "说说要记什么",
                        style = DaodianType.body.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = c.hint
                    )
                }
                MicIcon(size = 14.dp, tint = c.ink2)
            }
        }
    }
}

/** 一排圆形色点（列表项共用） */
@Composable
fun SwatchDots(colors: List<Color>, border: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        colors.forEach { color ->
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(0.8.dp, border, CircleShape)
            )
        }
    }
}
