package app.openvoice

import android.content.Context

object Prefs {
    const val KEY_STATUS = "status_bar"
    const val KEY_STATUS_ALWAYS = "status_always"
    const val KEY_FX = "gesture_fx"
    const val KEY_EXTERNAL = "allow_external"
    const val KEY_GRID = "grid_mode"
    const val KEY_ANIM = "animations"
    const val KEY_SYS_MODE = "system_mode"
    const val KEY_AI_MODE = "ai_mode"
    const val KEY_AI_PLAN = "ai_show_plan"
    private const val KEY_AI_MODEL = "ai_model"
    private const val KEY_AI_SENS = "ai_sensitivity"
    const val KEY_AI_RULES_FIRST = "ai_rules_first"
    const val KEY_AI_SHARE_APPS = "ai_share_apps"
    const val KEY_AI_SHARE_SCREEN = "ai_share_screen"
    const val KEY_AI_SHELL = "ai_shell"
    const val KEY_WEB_FLOAT = "web_float"
    private const val KEY_AI_SOURCE = "ai_source"
    private const val KEY_AI_SHELL_MODE = "ai_shell_mode"
    private const val KEY_WEB_AI = "web_ai_id"
    private const val KEY_DISABLED = "disabled_builtins"

    private fun sp(c: Context) = c.getSharedPreferences("open_voice", Context.MODE_PRIVATE)

    fun get(c: Context, key: String, def: Boolean = true): Boolean = sp(c).getBoolean(key, def)
    fun set(c: Context, key: String, value: Boolean) = sp(c).edit().putBoolean(key, value).apply()

    fun statusBar(c: Context) = get(c, KEY_STATUS)
    /** true = top bar always visible while listening; false = only while speaking. */
    fun statusAlways(c: Context) = get(c, KEY_STATUS_ALWAYS, false)
    fun gestureFx(c: Context) = get(c, KEY_FX)
    fun allowExternal(c: Context) = get(c, KEY_EXTERNAL, false)
    fun animations(c: Context) = get(c, KEY_ANIM, true)

    fun gridMode(c: Context): GridMode = GridMode.from(sp(c).getString(KEY_GRID, null))
    fun setGridMode(c: Context, m: GridMode) = sp(c).edit().putString(KEY_GRID, m.name).apply()

    /** How Wi-Fi, Bluetooth, brightness... are changed: Normal (accessibility), Root or Shizuku. */
    fun sysMode(c: Context): Mode = try {
        Mode.valueOf(sp(c).getString(KEY_SYS_MODE, "NORMAL") ?: "NORMAL")
    } catch (e: Exception) {
        Mode.NORMAL
    }

    fun setSysMode(c: Context, m: Mode) = sp(c).edit().putString(KEY_SYS_MODE, m.name).apply()

    /** Assistant mode: false = Normal (exact phrases), true = AI (understands everyday wording, multi-step). */
    fun aiMode(c: Context) = get(c, KEY_AI_MODE, false)
    fun aiShowPlan(c: Context) = get(c, KEY_AI_PLAN, true)
    fun aiModel(c: Context): String = sp(c).getString(KEY_AI_MODEL, "") ?: ""
    fun setAiModel(c: Context, id: String) = sp(c).edit().putString(KEY_AI_MODEL, id).apply()

    /** 0 = strict, 1 = balanced, 2 = loose */
    fun aiSensitivity(c: Context): Int = sp(c).getInt(KEY_AI_SENS, 1)
    fun setAiSensitivity(c: Context, v: Int) = sp(c).edit().putInt(KEY_AI_SENS, v).apply()
    fun aiThreshold(c: Context): Float = when (aiSensitivity(c)) {
        0 -> 0.66f
        2 -> 0.44f
        else -> 0.54f
    }

    /** Which brain AI mode uses: "local", "api" or "web". */
    fun aiSource(c: Context): String = sp(c).getString(KEY_AI_SOURCE, "local") ?: "local"
    fun setAiSource(c: Context, v: String) = sp(c).edit().putString(KEY_AI_SOURCE, v).apply()
    fun aiRulesFirst(c: Context) = get(c, KEY_AI_RULES_FIRST, true)
    fun aiShareApps(c: Context) = get(c, KEY_AI_SHARE_APPS, true)
    fun aiShareScreen(c: Context) = get(c, KEY_AI_SHARE_SCREEN, false)
    fun aiShell(c: Context) = get(c, KEY_AI_SHELL, false)
    fun aiShellMode(c: Context): Mode = try {
        Mode.valueOf(sp(c).getString(KEY_AI_SHELL_MODE, "SHIZUKU") ?: "SHIZUKU")
    } catch (e: Exception) {
        Mode.SHIZUKU
    }
    fun setAiShellMode(c: Context, m: Mode) = sp(c).edit().putString(KEY_AI_SHELL_MODE, m.name).apply()

    /** Experimental: show the Web AI's browser in a floating, movable window. */
    fun webFloat(c: Context) = get(c, KEY_WEB_FLOAT, false)
    // floating Web AI window look (all live-adjustable)
    private fun fi(c: Context, key: String, def: Int) = sp(c).getInt(key, def)
    private fun setFi(c: Context, key: String, v: Int) = sp(c).edit().putInt(key, v).apply()
    fun floatAlpha(c: Context) = fi(c, "wf_alpha", 100)
    fun setFloatAlpha(c: Context, v: Int) = setFi(c, "wf_alpha", v)
    fun floatZoom(c: Context) = fi(c, "wf_zoom", 100)
    fun setFloatZoom(c: Context, v: Int) = setFi(c, "wf_zoom", v)
    fun floatTitleSp(c: Context) = fi(c, "wf_title_sp", 12)
    fun setFloatTitleSp(c: Context, v: Int) = setFi(c, "wf_title_sp", v)
    fun floatBtnSp(c: Context) = fi(c, "wf_btn_sp", 15)
    fun setFloatBtnSp(c: Context, v: Int) = setFi(c, "wf_btn_sp", v)
    fun floatW(c: Context) = fi(c, "wf_w", 300)
    fun setFloatW(c: Context, v: Int) = setFi(c, "wf_w", v)
    fun floatH(c: Context) = fi(c, "wf_h", 420)
    fun setFloatH(c: Context, v: Int) = setFi(c, "wf_h", v)
    // size of things inside the web page (CSS zoom, 100 = unchanged)
    fun floatPageZoom(c: Context) = fi(c, "wf_page_zoom", 100)
    fun setFloatPageZoom(c: Context, v: Int) = setFi(c, "wf_page_zoom", v)
    fun floatBtnZoom(c: Context) = fi(c, "wf_btn_zoom", 100)
    fun setFloatBtnZoom(c: Context, v: Int) = setFi(c, "wf_btn_zoom", v)
    fun floatIconZoom(c: Context) = fi(c, "wf_icon_zoom", 100)
    fun setFloatIconZoom(c: Context, v: Int) = setFi(c, "wf_icon_zoom", v)
    fun floatItemZoom(c: Context) = fi(c, "wf_item_zoom", 100)
    fun setFloatItemZoom(c: Context, v: Int) = setFi(c, "wf_item_zoom", v)

    /** When on, a small window is look-only: touches can't reach the page (they just move the window). */
    fun floatViewOnlySmall(c: Context) = get(c, "wf_view_only_small", true)

    fun resetFloatLook(c: Context) {
        sp(c).edit()
            .remove("wf_alpha").remove("wf_zoom").remove("wf_title_sp").remove("wf_btn_sp")
            .remove("wf_page_zoom").remove("wf_btn_zoom").remove("wf_icon_zoom").remove("wf_item_zoom")
            .remove("wf_w").remove("wf_h").remove("web_float_x").remove("web_float_y")
            .putBoolean("web_float_collapsed", false)
            .apply()
    }

    fun floatCollapsed(c: Context) = get(c, "web_float_collapsed", false)
    fun setFloatCollapsed(c: Context, v: Boolean) = set(c, "web_float_collapsed", v)
    fun floatX(c: Context): Int = sp(c).getInt("web_float_x", -1)
    fun floatY(c: Context): Int = sp(c).getInt("web_float_y", -1)
    fun setFloatPos(c: Context, x: Int, y: Int) = sp(c).edit().putInt("web_float_x", x).putInt("web_float_y", y).apply()

    fun webAiId(c: Context): String = sp(c).getString(KEY_WEB_AI, "") ?: ""
    fun setWebAiId(c: Context, id: String) = sp(c).edit().putString(KEY_WEB_AI, id).apply()
    fun webSetup(c: Context, id: String) = get(c, "web_setup_$id", false)
    fun setWebSetup(c: Context, id: String, v: Boolean) = set(c, "web_setup_$id", v)

    fun disabledBuiltIns(c: Context): Set<String> =
        HashSet(sp(c).getStringSet(KEY_DISABLED, emptySet()) ?: emptySet())

    fun setBuiltInEnabled(c: Context, id: String, enabled: Boolean) {
        val s = disabledBuiltIns(c).toMutableSet()
        if (enabled) s.remove(id) else s.add(id)
        sp(c).edit().putStringSet(KEY_DISABLED, s).apply()
    }
}
