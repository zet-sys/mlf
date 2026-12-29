package com.example.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R

enum class AppIconStyle(
    val label: String,
    val subtitle: String,
    val aliasClassName: String,
    @param:DrawableRes val previewRes: Int,
) {
    DEFAULT(
        label = "Bawaan",
        subtitle = "ZyeGram Tools",
        aliasClassName = "com.example.LauncherDefault",
        previewRes = R.drawable.ic_launcher_art,
    ),
}

object AppIconManager {
    fun getActiveIcon(context: Context): AppIconStyle {
        val pm = context.packageManager
        val pkg = context.packageName
        return AppIconStyle.entries.firstOrNull { style ->
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, style.aliasClassName))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIconStyle.DEFAULT
    }

    fun applyAppIcon(context: Context, selected: AppIconStyle) {
        val pm = context.packageManager
        val pkg = context.packageName
        AppIconStyle.entries.forEach { style ->
            val component = ComponentName(pkg, style.aliasClassName)
            val newState = if (style == selected) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            val current = pm.getComponentEnabledSetting(component)
            if (current != newState) {
                pm.setComponentEnabledSetting(
                    component,
                    newState,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
