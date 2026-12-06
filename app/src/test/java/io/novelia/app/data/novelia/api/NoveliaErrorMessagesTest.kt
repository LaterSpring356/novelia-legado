package io.novelia.app.data.novelia.api

import android.app.Application
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import io.novelia.app.R
import java.io.IOException
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NoveliaErrorMessagesTest {

    @Test
    fun connectionResetUsesEnglishResources() {
        val resources = resources(Locale.ENGLISH)

        val message = IOException("Connection reset by peer").toUserMessage(resources, "fallback")

        assertEquals(
            resources.getString(R.string.novelia_error_connection_reset),
            message,
        )
    }

    @Test
    fun connectionResetUsesChineseResources() {
        val resources = resources(Locale.SIMPLIFIED_CHINESE)

        val message = IOException("Connection reset by peer").toUserMessage(resources, "fallback")

        assertEquals(
            resources.getString(R.string.novelia_error_connection_reset),
            message,
        )
    }

    @Test
    fun chineseServerMessageIsNotLeakedIntoEnglishUi() {
        val message = IOException("账号受限").toUserMessage(resources(Locale.ENGLISH), "fallback")

        assertEquals("fallback", message)
    }

    @Test
    fun chineseServerMessageIsPreservedInChineseUi() {
        val message = IOException("账号受限").toUserMessage(
            resources(Locale.SIMPLIFIED_CHINESE),
            "fallback",
        )

        assertEquals("账号受限", message)
    }

    private fun resources(locale: Locale): Resources {
        val context = RuntimeEnvironment.getApplication()
        val configuration = Configuration(context.resources.configuration).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
        }
        return context.createConfigurationContext(configuration).resources
    }
}
