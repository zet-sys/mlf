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
        subtitle = "Klasik MLFinder",
        aliasClassName = "com.example.LauncherDefault",
        previewRes = R.drawable.ic_launcher_art,
    ),
    SPIDER(
        label = "Spider",
        subtitle = "Kustom 1",
        aliasClassName = "com.example.LauncherSpider",
        previewRes = R.drawable.ic_custom_spider,
    ),
    NOIR(
        label = "Noir",
        subtitle = "Kustom 2",
        aliasClassName = "com.example.LauncherNoir",
        previewRes = R.drawable.ic_custom_noir,
    ),
    SKETCH(
        label = "Sketch",
        subtitle = "Kustom 3",
        aliasClassName = "com.example.LauncherSketch",
        previewRes = R.drawable.ic_custom_sketch,
    ),
    SLAYER(
        label = "Slayer",
        subtitle = "Kustom 4",
        aliasClassName = "com.example.LauncherSlayer",
        previewRes = R.drawable.ic_custom_slayer,
    ),
    FLAG(
        label = "Tricolor",
        subtitle = "Kustom 5",
        aliasClassName = "com.example.LauncherFlag",
        previewRes = R.drawable.ic_custom_flag,
    ),
    MONO(
        label = "Mono",
        subtitle = "Kustom 6",
        aliasClassName = "com.example.LauncherMono",
        previewRes = R.drawable.ic_custom_mono,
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
