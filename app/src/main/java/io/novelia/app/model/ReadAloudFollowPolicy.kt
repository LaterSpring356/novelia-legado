package io.novelia.app.model

/**
 * 朗读跟随/脱离状态机的纯决策逻辑（上游 c3e1f7e9a0 行为重写，backlog 4.6）。
 *
 * 双态语义（`readAloudDetachReminderEnabled`，默认关=跟随页面）：
 * - 关（跟随）：手动翻页后朗读从新页面位置重启（页面领导朗读）；
 * - 开（脱离提示）：手动翻页页面与朗读位置解耦；翻回朗读所在页自动恢复跟随。
 */
object ReadAloudFollowPolicy {

    enum class NavAction {
        /** 朗读未运行或页面移动由朗读自身驱动：不参与状态机 */
        None,
        /** 页面脱离朗读位置（出「回到朗读位置」悬浮条，朗读原地继续） */
        Detach,
        /** 翻回朗读所在页，自动恢复跟随（悬浮条消失） */
        Restore,
        /** 跟随模式：朗读从新页面位置重启（页面领导朗读） */
        FollowRestart,
    }

    fun manualNavAction(
        isRun: Boolean,
        speechDrivingNavigation: Boolean,
        reminderEnabled: Boolean,
        wasFollowing: Boolean,
        backOnSpeechPage: Boolean,
    ): NavAction = when {
        !isRun || speechDrivingNavigation -> NavAction.None
        !reminderEnabled -> NavAction.FollowRestart
        backOnSpeechPage -> NavAction.Restore
        else -> NavAction.Detach
    }
}
