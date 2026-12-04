package io.novelia.app.ui.book.read

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class EyeProtectionTest {

    @Test
    fun `零强度不改变颜色`() {
        assertArrayEquals(
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
            EyeProtection.matrixValuesForIntensity(0),
            0f,
        )
    }

    @Test
    fun `强度限制在有效范围`() {
        assertArrayEquals(
            EyeProtection.matrixValuesForIntensity(0),
            EyeProtection.matrixValuesForIntensity(-1),
            0f,
        )
        assertArrayEquals(
            EyeProtection.matrixValuesForIntensity(100),
            EyeProtection.matrixValuesForIntensity(101),
            0f,
        )
    }

    private fun activeAt(
        hour: Int,
        minute: Int = 0,
        enabled: Boolean = true,
        autoNight: Boolean = false,
        isDark: Boolean = false,
        schedule: Boolean = true,
        start: String = "22:00",
        end: String = "07:00",
    ) = EyeProtection.isActiveAt(
        enabled, autoNight, isDark, schedule, start, end, LocalTime.of(hour, minute)
    )

    @Test
    fun `手动开关与跟随深色模式独立决定是否生效`() {
        // 手动开启后，浅色模式下（未启用定时）仍然生效
        assertTrue(activeAt(12, enabled = true, isDark = false, schedule = false))
        // 手动关闭时仅跟随深色模式生效
        assertFalse(activeAt(12, enabled = false, autoNight = true, isDark = false, schedule = false))
        assertTrue(activeAt(12, enabled = false, autoNight = true, isDark = true, schedule = false))
        assertFalse(activeAt(12, enabled = false, autoNight = false, isDark = true, schedule = false))
    }

    @Test
    fun `跨零点时段在边界生效`() {
        // 22:00–07:00：23 点生效，7 点整不生效（左闭右开），12 点不生效
        assertTrue(activeAt(23))
        assertFalse(activeAt(7))
        assertFalse(activeAt(12))
        assertTrue(activeAt(22))
        // 06:59 生效
        assertTrue(activeAt(6, minute = 59))
    }

    @Test
    fun `同向时段按区间判定`() {
        // 09:00–12:00 同向区间
        assertTrue(activeAt(10, schedule = true, start = "09:00", end = "12:00"))
        assertFalse(activeAt(13, schedule = true, start = "09:00", end = "12:00"))
    }

    @Test
    fun `时间无法解析时退化为不看时段`() {
        assertTrue(activeAt(12, start = "bad", end = "time"))
    }

    @Test
    fun `起止相等视为全天生效`() {
        assertTrue(activeAt(12, start = "07:00", end = "07:00"))
    }
}
