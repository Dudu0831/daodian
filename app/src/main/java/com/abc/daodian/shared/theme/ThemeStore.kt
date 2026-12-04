package com.abc.daodian.shared.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 用哪套主题。每套主题只有一面；「跟随系统」= 白天一套、晚上一套（[dayId]、[nightId]，默认内置浅色 / 深色）；
 * 不跟随就一直用 [activeId] 那套。
 *
 * 点一套主题换的是「眼下正显示的那一格」（[use]）：跟随时按系统此刻是白天还是晚上换那一格，不跟随就直接换，
 * 开关不动（用户 12-03 定的）。
 */
data class ThemeState(
    val followSystem: Boolean = true,
    val dayId: String = ThemePresets.LIGHT_ID,
    val nightId: String = ThemePresets.DARK_ID,
    val activeId: String = ThemePresets.LIGHT_ID,
    val customThemes: List<ThemeSpec> = emptyList()
) {
    val allThemes: List<ThemeSpec> get() = ThemePresets.ALL + customThemes

    fun find(id: String): ThemeSpec? = allThemes.firstOrNull { it.id == id }

    /** 眼下正显示的是哪一套 */
    fun shownId(systemDark: Boolean): String =
        if (followSystem) (if (systemDark) nightId else dayId) else activeId

    fun shown(systemDark: Boolean): ThemeSpec =
        find(shownId(systemDark)) ?: if (followSystem && systemDark) ThemePresets.DARK else ThemePresets.LIGHT

    fun resolve(systemDark: Boolean): DaodianPalette = shown(systemDark).resolve()

    /** 给导出诊断、list_themes 的一行 */
    fun describe(): String = if (followSystem) {
        "跟随系统：白天「${find(dayId)?.name}」、晚上「${find(nightId)?.name}」"
    } else {
        "一直用「${find(activeId)?.name}」"
    }

    /** 点了 [id] 那套：换眼下那一格 */
    fun use(id: String, systemDark: Boolean): ThemeState {
        if (find(id) == null) return this
        return when {
            !followSystem -> copy(activeId = id)
            systemDark -> copy(nightId = id)
            else -> copy(dayId = id)
        }
    }

    /** 开关跟随系统。关掉时停在眼下这套上，不跳 */
    fun follow(enabled: Boolean, systemDark: Boolean): ThemeState =
        if (enabled) copy(followSystem = true)
        else copy(followSystem = false, activeId = shownId(systemDark))

    /** 删一套自定义的：用着它的那一格退回内置的（白天浅色、晚上深色，一直用的那格看它本身深浅） */
    fun without(id: String): ThemeState {
        val gone = customThemes.firstOrNull { it.id == id } ?: return this
        val fallback = if (gone.isDark) ThemePresets.DARK_ID else ThemePresets.LIGHT_ID
        return copy(
            dayId = if (dayId == id) ThemePresets.LIGHT_ID else dayId,
            nightId = if (nightId == id) ThemePresets.DARK_ID else nightId,
            activeId = if (activeId == id) fallback else activeId,
            customThemes = customThemes.filterNot { it.id == id }
        )
    }

    /** 存一套（新建或改）。id 空的或撞了内置的给个新 id。返回新状态和存下的那套 */
    fun saved(spec: ThemeSpec): Pair<ThemeState, ThemeSpec> {
        val id = if (spec.id.isBlank() || spec.builtIn || ThemePresets.byId(spec.id) != null) ThemeCodec.newId() else spec.id
        val clean = spec.copy(id = id, name = spec.name.trim().ifBlank { "自选" }.take(24), knobs = spec.knobs.clean(), builtIn = false)
        val idx = customThemes.indexOfFirst { it.id == id }
        val list = if (idx >= 0) customThemes.toMutableList().apply { this[idx] = clean } else listOf(clean) + customThemes
        return copy(customThemes = list) to clean
    }

    /** 和 [spec] 同名同色的那套自定义（对话里的卡片点过「用这套」没有） */
    fun same(spec: ThemeSpec): ThemeSpec? =
        customThemes.firstOrNull { it.name == spec.name && it.knobs == spec.knobs.clean() && it.overrides == spec.overrides }
}

/**
 * 主题本地存储与全局状态源。SharedPreferences 同步读，冷启动第一帧就是选好的主题，不闪。
 */
object ThemeStore {

    private const val PREFS = "daodian_theme"
    private const val KEY_FOLLOW_SYSTEM = "follow_system"
    private const val KEY_DAY = "day_id"
    private const val KEY_NIGHT = "night_id"
    private const val KEY_ACTIVE_ID = "active_id"
    private const val KEY_CUSTOM = "custom_themes"

    private val _state = MutableStateFlow(ThemeState())
    val state: StateFlow<ThemeState> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val p = prefs(context)
            val custom = ThemeCodec.decodeList(p.getString(KEY_CUSTOM, null))
            fun valid(id: String?, fallback: String): String =
                id?.takeIf { ThemePresets.byId(it) != null || custom.any { c -> c.id == it } } ?: fallback
            _state.value = ThemeState(
                followSystem = p.getBoolean(KEY_FOLLOW_SYSTEM, true),
                dayId = valid(p.getString(KEY_DAY, null), ThemePresets.LIGHT_ID),
                nightId = valid(p.getString(KEY_NIGHT, null), ThemePresets.DARK_ID),
                activeId = valid(p.getString(KEY_ACTIVE_ID, null), ThemePresets.LIGHT_ID),
                customThemes = custom
            )
            loaded = true
        }
    }

    fun use(context: Context, id: String, systemDark: Boolean) = update(context) { it.use(id, systemDark) }

    fun setFollowSystem(context: Context, enabled: Boolean, systemDark: Boolean) =
        update(context) { it.follow(enabled, systemDark) }

    fun setDay(context: Context, id: String) = update(context) { if (it.find(id) != null) it.copy(dayId = id) else it }

    fun setNight(context: Context, id: String) = update(context) { if (it.find(id) != null) it.copy(nightId = id) else it }

    /** 存一套；[use] 时顺手换眼下那一格。返回存下的那套（带上新 id） */
    fun save(context: Context, spec: ThemeSpec, use: Boolean = false, systemDark: Boolean = false): ThemeSpec {
        init(context)
        val (next, clean) = _state.value.saved(spec)
        set(context, if (use) next.use(clean.id, systemDark) else next)
        return clean
    }

    /** 删一套自定义的。返回删之前的状态，撤销时交回 [restore] */
    fun delete(context: Context, id: String): ThemeState {
        init(context)
        val before = _state.value
        set(context, before.without(id))
        return before
    }

    fun restore(context: Context, state: ThemeState) = set(context, state)

    private fun update(context: Context, change: (ThemeState) -> ThemeState) {
        init(context)
        set(context, change(_state.value))
    }

    private fun set(context: Context, next: ThemeState) {
        _state.value = next
        prefs(context).edit()
            .putBoolean(KEY_FOLLOW_SYSTEM, next.followSystem)
            .putString(KEY_DAY, next.dayId)
            .putString(KEY_NIGHT, next.nightId)
            .putString(KEY_ACTIVE_ID, next.activeId)
            .putString(KEY_CUSTOM, ThemeCodec.encodeList(next.customThemes))
            .apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
