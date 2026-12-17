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

        fun isEffectivelyEnabled(alias: String): Boolean {
            val state = runCatching { pm.getComponentEnabledSetting(ComponentName(context, alias)) }
                .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            return when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> alias == aliasMap[AppColorPalette.INDIGO_INK]
            }
        }

        // Skip Binder IPC if target alias is already active and all others are already disabled
        if (isEffectivelyEnabled(targetAlias) &&
            aliasMap.values.filter { it != targetAlias }.none { isEffectivelyEnabled(it) }
        ) {
            return
        }

        runCatching {
            // Enable target first so launcher always has at least one active icon
            val targetComponent = ComponentName(context, targetAlias)
            if (!isEffectivelyEnabled(targetAlias)) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }

            aliasMap.values.filter { it != targetAlias }.forEach { otherAlias ->
                if (isEffectivelyEnabled(otherAlias)) {
                    pm.setComponentEnabledSetting(
                        ComponentName(context, otherAlias),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
