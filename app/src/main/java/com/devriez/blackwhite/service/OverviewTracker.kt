package com.devriez.blackwhite.service

/** Only a transition from a protected app can start a grace period. */
internal class OverviewTracker {
    var source: String? = null
        private set
    private var leftAppAt: Long? = null
    private var enteredAt: Long? = null
    private var missingSince: Long? = null
    val watching get() = leftAppAt != null
    val confirmed get() = enteredAt != null

    fun reset(app: String? = null) {
        source = app
        leftAppAt = null
        enteredAt = null
        missingSince = null
    }

    // A launcher can appear before its task cards. Never darken an unconfirmed screen.
    fun observe(now: Long, overviewVisible: Boolean): Boolean {
        if (source == null) return false
        if (leftAppAt == null) leftAppAt = now
        if (!overviewVisible) {
            if (missingSince == null) missingSince = now
            if (now - missingSince!! >= if (confirmed) 400L else 1_200L) reset()
            return false
        }
        missingSince = null
        if (enteredAt == null) enteredAt = now
        return true
    }

    fun remaining(now: Long): Long = enteredAt?.let { (it + 5_000L - now).coerceAtLeast(0L) } ?: 0L
}

internal fun isOverviewHost(pkg: String, home: String?): Boolean = pkg == home ||
    pkg.contains("launcher", ignoreCase = true) ||
    pkg == "com.android.systemui" ||
    pkg == "com.miui.home" ||
    pkg == "com.oplus.quickstep" ||
    pkg == "com.android.quickstep" ||
    pkg == "com.huawei.android.launcher" ||
    pkg == "com.sec.android.app.launcher"

internal class OverviewSignals {
    private var activity = false
    private var panel = false
    private var task = false
    private var actions = false
    private var home = false
    private var recentsClass = false

    fun activityHint(name: String?) {
        activity = name?.substringAfterLast('.') in setOf("RecentsActivity", "OverviewActivity")
    }

    fun add(id: String?, className: String?) {
        when (id?.substringAfterLast('/')) {
            "overview_panel", "recents_view", "recents_view_container", "recents_panel",
            "recents_container", "recents_pager", "recent_apps_container" -> panel = true
            "snapshot", "task_thumbnail", "task_view", "task_snapshot", "task_view_thumbnail",
            "task_stack_view", "recents_task_view" -> task = true
            "overview_actions_view", "overview_actions", "clear_all", "clear_all_button",
            "close_all_button", "recents_clear_all", "clear_anim_view" -> actions = true
            "workspace", "hotseat", "apps_view" -> home = true
        }
        when (className?.substringAfterLast('.')) {
            "RecentsView", "LauncherRecentsView", "RecentsActivity", "OverviewPanel",
            "RecentsContainer", "RecentsViewContainer" -> recentsClass = true
        }
    }

    val evidence: String? get() = when {
        home && !task -> null
        activity && (task || actions) -> "RecentsActivity + карточки"
        panel -> "панель недавних"
        recentsClass -> "RecentsView"
        task && actions -> "карточка + действия"
        else -> null
    }
}
