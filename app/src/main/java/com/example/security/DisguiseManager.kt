package com.example.security

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object DisguiseManager {
    private const val SETUP_ALIAS_CLASS = "com.example.LauncherSetupAlias"
    private const val CLOCK_ALIAS_CLASS = "com.example.LauncherClockAlias"

    fun enableClockDisguise(context: Context) {
        val pm = context.packageManager
        val clockAlias = ComponentName(context, CLOCK_ALIAS_CLASS)
        val setupAlias = ComponentName(context, SETUP_ALIAS_CLASS)

        pm.setComponentEnabledSetting(
            clockAlias,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            setupAlias,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }

    fun restoreSecretIcon(context: Context) {
        val pm = context.packageManager
        val clockAlias = ComponentName(context, CLOCK_ALIAS_CLASS)
        val setupAlias = ComponentName(context, SETUP_ALIAS_CLASS)

        pm.setComponentEnabledSetting(
            setupAlias,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            clockAlias,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }

    fun isClockDisguised(context: Context): Boolean {
        val pm = context.packageManager
        val clockAlias = ComponentName(context, CLOCK_ALIAS_CLASS)
        val state = pm.getComponentEnabledSetting(clockAlias)
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }
}
