package io.novelia.app.help

import android.content.ComponentName
import android.content.pm.PackageManager
import io.novelia.app.ui.main.Launcher0
import io.novelia.app.ui.main.LauncherB
import io.novelia.app.ui.main.Launcher1
import io.novelia.app.ui.main.Launcher2
import io.novelia.app.ui.main.Launcher3
import io.novelia.app.ui.main.Launcher4
import io.novelia.app.ui.main.Launcher5
import io.novelia.app.ui.main.Launcher6
import io.novelia.app.ui.main.LauncherW
import io.novelia.app.ui.main.MainActivity
import splitties.init.appCtx

/**
 * Created by GKF on 2018/2/27.
 * 更换图标
 */
object LauncherIconHelp {
    private val packageManager: PackageManager = appCtx.packageManager
    private val componentNames = arrayListOf(
        ComponentName(appCtx, LauncherB::class.java.name),
        ComponentName(appCtx, LauncherW::class.java.name),
        ComponentName(appCtx, Launcher0::class.java.name),
        ComponentName(appCtx, Launcher1::class.java.name),
        ComponentName(appCtx, Launcher2::class.java.name),
        ComponentName(appCtx, Launcher3::class.java.name),
        ComponentName(appCtx, Launcher4::class.java.name),
        ComponentName(appCtx, Launcher5::class.java.name),
        ComponentName(appCtx, Launcher6::class.java.name)
    )

    fun changeIcon(icon: String?) {
        if (icon.isNullOrEmpty()) return
        val target = when (icon) {
            "ic_launcher" -> ComponentName(appCtx, LauncherB::class.java)
            "launcherw" -> ComponentName(appCtx, LauncherW::class.java)
            "launcher0" -> ComponentName(appCtx, Launcher0::class.java)
            "launcher1" -> ComponentName(appCtx, Launcher1::class.java)
            "launcher2" -> ComponentName(appCtx, Launcher2::class.java)
            "launcher3" -> ComponentName(appCtx, Launcher3::class.java)
            "launcher4" -> ComponentName(appCtx, Launcher4::class.java)
            "launcher5" -> ComponentName(appCtx, Launcher5::class.java)
            "launcher6" -> ComponentName(appCtx, Launcher6::class.java)
            else -> null
        }
        componentNames.forEach {
            val desiredState = if (it == target) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            setComponentEnabledIfNeeded(it, desiredState)
        }
        setComponentEnabledIfNeeded(
            ComponentName(appCtx, MainActivity::class.java.name),
            if (target == null) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
        )
    }

    private fun setComponentEnabledIfNeeded(component: ComponentName, desiredState: Int) {
        if (packageManager.getComponentEnabledSetting(component) == desiredState) {
            return
        }
        packageManager.setComponentEnabledSetting(
            component,
            desiredState,
            PackageManager.DONT_KILL_APP,
        )
    }

}

