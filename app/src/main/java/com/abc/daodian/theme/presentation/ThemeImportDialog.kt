package com.abc.daodian.theme.presentation

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.abc.daodian.shared.theme.DaodianColors
import com.abc.daodian.shared.theme.DaodianType
import com.abc.daodian.shared.theme.ThemeCodec
import com.abc.daodian.shared.theme.ThemeSpec

/**
 * 导入主题弹窗：粘贴分享码（或整段聊天消息）或原始 JSON，认出来就画小样，存下或直接用上。
 */
@Composable
internal fun ThemeImportDialog(
    onDismiss: () -> Unit,
    onImport: (spec: ThemeSpec, use: Boolean) -> Unit
) {
    val context = LocalContext.current
    val colors = DaodianColors.current
    var raw by remember { mutableStateOf("") }

    val decoded = remember(raw) {
        if (raw.isBlank()) null else ThemeCodec.decode(raw)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, colors.rule, RoundedCornerShape(14.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("导入分享码", style = DaodianType.screenTitle.copy(fontSize = 18.sp), color = colors.ink)
                Text(
                    "粘贴剪贴板",
                    style = DaodianType.caption,
                    color = colors.accent,
                    modifier = Modifier
                        .clickable(role = Role.Button) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) raw = clip
                        }
                        .padding(vertical = 4.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp, max = 140.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.paper)
                    .border(1.dp, colors.rule2, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                if (raw.isEmpty()) {
                    Text(
                        "「淡樱」 #daodian-theme:v1:…#",
                        style = DaodianType.bodySmall.copy(fontSize = 12.5.sp),
                        color = colors.hint
                    )
                }
                BasicTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    textStyle = DaodianType.toolName.copy(color = colors.ink, fontSize = 12.sp),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            when (decoded) {
                is ThemeCodec.Result.Err -> {
                    Spacer(Modifier.height(8.dp))
                    Text(decoded.message, style = DaodianType.caption, color = colors.red)
                }
                is ThemeCodec.Result.Ok -> {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "预览：${decoded.spec.name}",
                        style = DaodianType.caption,
                        color = colors.ink2
                    )
                    Spacer(Modifier.height(6.dp))
                    ThemeMiniPreview(palette = decoded.spec.resolve())
                }
                null -> Unit
            }

            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shape = RoundedCornerShape(8.dp)
                Box(
                    Modifier
                        .clip(shape)
                        .border(1.dp, colors.rule2, shape)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("取消", style = DaodianType.caption, color = colors.ink2)
                }
                if (decoded is ThemeCodec.Result.Ok) {
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Box(
                        Modifier
                            .clip(shape)
                            .border(1.dp, colors.rule2, shape)
                            .clickable(role = Role.Button) {
                                onImport(decoded.spec, false)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("存下", style = DaodianType.caption, color = colors.ink)
                    }
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Box(
                        Modifier
                            .clip(shape)
                            .background(colors.solid)
                            .clickable(role = Role.Button) {
                                onImport(decoded.spec, true)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("用这套", style = DaodianType.caption, color = colors.onSolid)
                    }
                }
            }
        }
    }
}
