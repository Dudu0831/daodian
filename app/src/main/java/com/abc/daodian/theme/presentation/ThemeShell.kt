package com.abc.daodian.theme.presentation

import android.content.Context
import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.abc.daodian.shared.theme.Bubble
import com.abc.daodian.shared.theme.PaletteDerivation
import com.abc.daodian.shared.theme.ThemeKnobs
import com.abc.daodian.shared.theme.ThemeSpec
import com.abc.daodian.shared.theme.ThemeStore
import com.abc.daodian.shell.entry.AppNav
import com.abc.daodian.shell.entry.SettingsEntry
import com.abc.daodian.shell.entry.ShellEntry
import com.abc.daodian.theme.ThemeModule

object ThemeRoutes {
    const val HOME = "theme/home"
    const val EDIT = "theme/edit"
    private val ARGS = listOf("id", "name", "paper", "bottom", "accent", "bubble")
    val EDIT_PATTERN = EDIT + "?" + ARGS.joinToString("&") { "$it={$it}" }
    internal val EDIT_ARGS get() = ARGS

    /** 新建；[editId] 改存着的那套 */
    fun edit(editId: String? = null): String =
        if (editId.isNullOrBlank()) EDIT else "$EDIT?id=$editId"

    /** 新建页带着一套现成的打开（对话里卡片的「再调调」）。[editId] 不空就是改存着的那套 */
    fun tune(spec: ThemeSpec, editId: String? = null): String {
        val k = spec.knobs
        val q = buildList {
            editId?.let { add("id=$it") }
            add("name=" + Uri.encode(spec.name))
            add("paper=" + PaletteDerivation.formatHex(k.paper).removePrefix("#"))
            k.paperBottom?.let { add("bottom=" + PaletteDerivation.formatHex(it).removePrefix("#")) }
            add("accent=" + PaletteDerivation.formatHex(k.accent).removePrefix("#"))
            add("bubble=" + k.bubble.key.removePrefix("#"))
        }
        return "$EDIT?" + q.joinToString("&")
    }

    /** 路由参数读回一套（没给纸或印色就是 null） */
    internal fun knobsOf(arg: (String) -> String?): Pair<String?, ThemeKnobs>? {
        val paper = PaletteDerivation.parseHex(arg("paper")) ?: return null
        val accent = PaletteDerivation.parseHex(arg("accent")) ?: return null
        val bubble = arg("bubble")?.let { b -> Bubble.of(b) ?: Bubble.of("#$b") } ?: Bubble.Ink
        val knobs = ThemeKnobs(paper, accent, bubble, PaletteDerivation.parseHex(arg("bottom"))).clean()
        return arg("name") to knobs
    }
}

/** 主题模块给壳的那一份：设置页「外观」、外观页与新建页路由、导出诊断那一行 */
object ThemeShell : ShellEntry {

    override val id = ThemeModule.ID
    override val label = ThemeModule.LABEL

    override val settingsEntries = listOf(SettingsEntry("外观", ThemeRoutes.HOME))

    override fun NavGraphBuilder.routes(nav: AppNav) {
        composable(ThemeRoutes.HOME) {
            ThemeHomeScreen(
                onBack = nav::back,
                onCreate = { nav.open(ThemeRoutes.edit()) },
                onEdit = { editId -> nav.open(ThemeRoutes.edit(editId)) },
                onAskAi = { nav.assistant("帮我配一套颜色，") }
            )
        }
        composable(
            route = ThemeRoutes.EDIT_PATTERN,
            arguments = ThemeRoutes.EDIT_ARGS.map { name ->
                navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null }
            }
        ) { entry ->
            val args = entry.arguments
            ThemeEditorScreen(
                editId = args?.getString("id"),
                preset = ThemeRoutes.knobsOf { args?.getString(it) },
                onDone = nav::back
            )
        }
    }

    override suspend fun diagnostics(context: Context): String {
        ThemeStore.init(context)
        val s = ThemeStore.state.value
        return (if (s.followSystem) "跟随系统" else "固定一套") + " · 自定义 ${s.customThemes.size} 套"
    }
}
