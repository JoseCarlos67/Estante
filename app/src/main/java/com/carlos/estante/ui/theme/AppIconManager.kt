package com.carlos.estante.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.carlos.estante.data.local.AppColorPalette

object AppIconManager {
    private val aliasMap = mapOf(
        AppColorPalette.INDIGO_INK to "com.carlos.estante.LauncherIndigo",
        AppColorPalette.EMERALD_OBSIDIAN to "com.carlos.estante.LauncherEmerald",
        AppColorPalette.AMETHYST_SLATE to "com.carlos.estante.LauncherAmethyst",
        AppColorPalette.CARBON_AMBER to "com.carlos.estante.LauncherAmber"
    )

    fun applyPaletteIcon(context: Context, palette: AppColorPalette) {
        val pm = context.packageManager
        val targetAlias = aliasMap[palette] ?: return

        // Enable target first so launcher always has at least one active icon
        val targetComponent = ComponentName(context, targetAlias)
        if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        aliasMap.values.filter { it != targetAlias }.forEach { otherAlias ->
            val component = ComponentName(context, otherAlias)
            if (pm.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
