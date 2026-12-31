// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import io.novelia.app.base.resolveComposeAppDarkTheme
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.book.read.ReadBookInputHandler
import io.novelia.app.ui.book.read.ReadBookRouteHost
import io.novelia.app.feature.reader.core.model.PageDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MainSystemBarPolicyTest {

    @Test
    fun `playback overlay takes precedence over reader and app shell`() {
        assertEquals(
            MainSystemBarMode.PlaybackOverlay,
            resolveMainSystemBarMode(
                currentRoute = MainRouteReadBook(bookUrl = "book://a"),
                isPlaybackOverlayVisible = true,
                hasForegroundReadBookHost = true,
            ),
        )
        assertEquals(
            MainSystemBarMode.ReadBook,
            resolveMainSystemBarMode(
                currentRoute = MainRouteReadBook(bookUrl = "book://a"),
                isPlaybackOverlayVisible = false,
                hasForegroundReadBookHost = true,
            ),
        )
        assertEquals(
            MainSystemBarMode.AppShell,
            resolveMainSystemBarMode(
                currentRoute = MainRouteHome,
                isPlaybackOverlayVisible = false,
                hasForegroundReadBookHost = true,
            ),
        )
    }

    @Test
    fun `read book host registry keeps earlier reader after newer reader disposes`() {
        val registry = ReadBookHostRegistry()
        val routeA = MainRouteReadBook(bookUrl = "book://a")
        val routeB = MainRouteReadBook(bookUrl = "book://b")
        val hostA = FakeHost()
        val hostB = FakeHost()

        registry.register(routeA, hostA)
        registry.register(routeB, hostB)
        assertTrue(registry.hasActive)
        assertSame(hostB, registry.foregroundHandler(routeB, false))
        assertFalse(registry.isForeground(hostA, routeB, false))
        assertNull(registry.foregroundHandler(routeB, true))
        assertFalse(registry.isForeground(hostB, routeB, true))

        registry.unregister(routeB, hostB)
        assertSame(routeA, registry.lastActiveRoute)
        assertSame(hostA, registry.foregroundHandler(routeA, false))
        assertTrue(registry.isForeground(hostA, routeA, false))

        registry.unregister(routeA, hostA)
        assertFalse(registry.hasActive)
        assertNull(registry.lastActiveRoute)
    }

    @Test
    fun `late dispose does not remove replacement host for same route`() {
        val registry = ReadBookHostRegistry()
        val route = MainRouteReadBook(bookUrl = "book://a")
        val oldHost = FakeHost()
        val newHost = FakeHost()
        registry.register(route, oldHost)
        registry.register(route, newHost)
        registry.unregister(route, oldHost)
        assertSame(newHost, registry.foregroundHandler(route, false))
    }

    @Test
    fun `compose dark theme honors explicit override and latest system mode`() {
        val follow = AppUiConfiguration(
            appShell = AppShellSettings(themeMode = "0"),
            isSystemDarkTheme = false,
        )
        assertTrue(resolveComposeAppDarkTheme(follow, latestSystemDarkTheme = true))
        assertFalse(resolveComposeAppDarkTheme(follow, latestSystemDarkTheme = false))

        val forcedDark = AppUiConfiguration(
            appShell = AppShellSettings(themeMode = "2"),
            isSystemDarkTheme = false,
        )
        assertTrue(resolveComposeAppDarkTheme(forcedDark, latestSystemDarkTheme = false))

        val forcedLight = AppUiConfiguration(
            appShell = AppShellSettings(themeMode = "1"),
            isSystemDarkTheme = true,
        )
        assertFalse(resolveComposeAppDarkTheme(forcedLight, latestSystemDarkTheme = true))
    }

    private class FakeHost : ReadBookInputHandler, ReadBookRouteHost {
        override val isInMultiWindowModeCompat = false
        override fun closeReadBook() = Unit
        override fun upSystemUiVisibility() = Unit
        override fun upSystemUiVisibility(isInMultiWindow: Boolean, toolBarHide: Boolean) = Unit
        override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent) = false
        override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent) = false
        override fun mouseWheelPage(direction: PageDirection) = Unit
        override fun handleKeyPage(direction: PageDirection, longPress: Boolean) = Unit
        override fun toggleMenu() = Unit
    }
}
