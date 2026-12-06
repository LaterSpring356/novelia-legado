package io.novelia.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadAloudFollowPolicyTest {

    @Test
    fun `not running or speech driven never participates`() {
        assertEquals(
            ReadAloudFollowPolicy.NavAction.None,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = false, speechDrivingNavigation = false,
                reminderEnabled = false, wasFollowing = true, backOnSpeechPage = false,
            )
        )
        assertEquals(
            ReadAloudFollowPolicy.NavAction.None,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true, speechDrivingNavigation = true,
                reminderEnabled = true, wasFollowing = true, backOnSpeechPage = false,
            )
        )
    }

    @Test
    fun `follow mode restarts reading at new page regardless of position`() {
        assertEquals(
            ReadAloudFollowPolicy.NavAction.FollowRestart,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true, speechDrivingNavigation = false,
                reminderEnabled = false, wasFollowing = true, backOnSpeechPage = false,
            )
        )
        assertEquals(
            ReadAloudFollowPolicy.NavAction.FollowRestart,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true, speechDrivingNavigation = false,
                reminderEnabled = false, wasFollowing = false, backOnSpeechPage = true,
            )
        )
    }

    @Test
    fun `detach mode detaches on manual turn`() {
        assertEquals(
            ReadAloudFollowPolicy.NavAction.Detach,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true, speechDrivingNavigation = false,
                reminderEnabled = true, wasFollowing = true, backOnSpeechPage = false,
            )
        )
    }

    @Test
    fun `detach mode restores when back on speech page`() {
        assertEquals(
            ReadAloudFollowPolicy.NavAction.Restore,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true, speechDrivingNavigation = false,
                reminderEnabled = true, wasFollowing = false, backOnSpeechPage = true,
            )
        )
    }

    @Test
    fun `detach mode stays detached when away from speech page`() {
        assertEquals(
            ReadAloudFollowPolicy.NavAction.Detach,
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true, speechDrivingNavigation = false,
                reminderEnabled = true, wasFollowing = false, backOnSpeechPage = false,
            )
        )
    }
}
