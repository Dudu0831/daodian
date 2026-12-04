package com.abc.daodian.theme

import android.content.Context
import com.abc.daodian.module.Module
import com.abc.daodian.shared.theme.ThemeStore
import com.abc.daodian.theme.assistant.ThemePlugin
import com.abc.daodian.theme.presentation.ThemeShell

/**
 * 配色主题模块的接头：
 * - 给壳：设置页「外观与主题」、手动配色编辑器、主题码导入与分享（[ThemeShell]）
 * - 给助手：收着的工具包 `theme` 与对话预览卡片（[ThemePlugin]）
 * - 冷启动同步读入已存主题，避免首帧闪烁。
 */
object ThemeModule : Module {

    const val ID = "theme"
    const val LABEL = "主题"

    override val id = ID
    override val label = LABEL
    override val assistant get() = ThemePlugin
    override val shell get() = ThemeShell

    override fun onAppStart(context: Context) {
        ThemeStore.init(context)
    }
}
