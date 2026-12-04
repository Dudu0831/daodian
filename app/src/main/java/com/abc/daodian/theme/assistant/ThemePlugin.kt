package com.abc.daodian.theme.assistant

import android.content.Context
import androidx.compose.runtime.Composable
import com.abc.daodian.assistant.plugin.AssistantPlugin
import com.abc.daodian.assistant.plugin.ToolTrace
import com.abc.daodian.assistant.plugin.TraceText
import com.abc.daodian.assistant.plugin.TraceView
import com.abc.daodian.runtime.kit.Kit
import com.abc.daodian.runtime.tool.Tool
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeState
import com.abc.daodian.shared.theme.ThemeStore
import com.abc.daodian.theme.ThemeModule

/**
 * 主题模块给助手的那一份：收在工具包 `theme` 里，配一套就在正文里挂一张预览卡片（[ThemePreviewCard]）。
 * 同一轮配了几版（「再浓一点」）每版都挂：他要对着比，点哪张用哪张。
 */
object ThemePlugin : AssistantPlugin {

    override val id = ThemeModule.ID

    override fun tools(context: Context): List<Tool> = emptyList()

    override fun kits(context: Context): List<Kit> {
        val app = context.applicationContext
        return listOf(
            ThemeTools.kit(object : ThemeDesk {
                override fun currentState(): ThemeState {
                    ThemeStore.init(app)
                    return ThemeStore.state.value
                }
            })
        )
    }

    override fun trace(call: ToolTrace): TraceView? {
        if (call.tool != ThemeTools.PROPOSE) return null
        val name = specOf(call)?.name
            ?: call.output?.lineSequence()?.firstOrNull()?.substringAfter('「', "")?.substringBefore('」').orEmpty()
        return TraceView(
            working = "在配色",
            settled = if (call.failed) "没配成" else "配色",
            text = if (call.failed) TraceText.reasonOf(call.output, "没出卡片。") else name
        )
    }

    override fun hasTraceBody(call: ToolTrace): Boolean =
        call.tool == ThemeTools.PROPOSE && call.ok && specOf(call) != null

    @Composable
    override fun TraceBody(call: ToolTrace) {
        val spec = specOf(call) ?: return
        ThemePreviewCard(spec = spec)
    }

    private fun specOf(call: ToolTrace): ThemeSpec? =
        (ThemeTools.parseProposal(call.arguments) as? ThemeTools.ParseResult.Ok)?.spec
}
