package com.carlos.estante.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.carlos.estante.R
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppIconStyle

object AppIconManager {
    private val aliasMap: Map<Pair<AppIconStyle, AppColorPalette>, String> = mapOf(
        // Monograma e. (ícone principal da marca)
        (AppIconStyle.MONOGRAM to AppColorPalette.INDIGO_INK) to "com.carlos.estante.LauncherIndigo",
        (AppIconStyle.MONOGRAM to AppColorPalette.EMERALD_OBSIDIAN) to "com.carlos.estante.LauncherEmerald",
        (AppIconStyle.MONOGRAM to AppColorPalette.AMETHYST_SLATE) to "com.carlos.estante.LauncherAmethyst",
        (AppIconStyle.MONOGRAM to AppColorPalette.CARBON_AMBER) to "com.carlos.estante.LauncherAmber",
        // Estante Editorial
        (AppIconStyle.SHELF to AppColorPalette.INDIGO_INK) to "com.carlos.estante.LauncherShelfIndigo",
        (AppIconStyle.SHELF to AppColorPalette.EMERALD_OBSIDIAN) to "com.carlos.estante.LauncherShelfEmerald",
        (AppIconStyle.SHELF to AppColorPalette.AMETHYST_SLATE) to "com.carlos.estante.LauncherShelfAmethyst",
        (AppIconStyle.SHELF to AppColorPalette.CARBON_AMBER) to "com.carlos.estante.LauncherShelfEink",
        // Livro Aberto
        (AppIconStyle.OPEN_BOOK to AppColorPalette.INDIGO_INK) to "com.carlos.estante.LauncherBookIndigo",
        (AppIconStyle.OPEN_BOOK to AppColorPalette.EMERALD_OBSIDIAN) to "com.carlos.estante.LauncherBookEmerald",
        (AppIconStyle.OPEN_BOOK to AppColorPalette.AMETHYST_SLATE) to "com.carlos.estante.LauncherBookAmethyst",
        (AppIconStyle.OPEN_BOOK to AppColorPalette.CARBON_AMBER) to "com.carlos.estante.LauncherBookEink"
    )

    @DrawableRes
    fun previewDrawableRes(style: AppIconStyle, palette: AppColorPalette): Int = when (style) {
        AppIconStyle.MONOGRAM -> when (palette) {
            AppColorPalette.INDIGO_INK -> R.drawable.ic_launcher_indigo
            AppColorPalette.EMERALD_OBSIDIAN -> R.drawable.ic_launcher_emerald
            AppColorPalette.AMETHYST_SLATE -> R.drawable.ic_launcher_amethyst
            AppColorPalette.CARBON_AMBER -> R.drawable.ic_launcher_amber
        }
        AppIconStyle.SHELF -> when (palette) {
            AppColorPalette.INDIGO_INK -> R.drawable.ic_launcher_shelf_indigo
            AppColorPalette.EMERALD_OBSIDIAN -> R.drawable.ic_launcher_shelf_emerald
            AppColorPalette.AMETHYST_SLATE -> R.drawable.ic_launcher_shelf_amethyst
            AppColorPalette.CARBON_AMBER -> R.drawable.ic_launcher_shelf_eink
        }
        AppIconStyle.OPEN_BOOK -> when (palette) {
            AppColorPalette.INDIGO_INK -> R.drawable.ic_launcher_book_indigo
            AppColorPalette.EMERALD_OBSIDIAN -> R.drawable.ic_launcher_book_emerald
            AppColorPalette.AMETHYST_SLATE -> R.drawable.ic_launcher_book_amethyst
            AppColorPalette.CARBON_AMBER -> R.drawable.ic_launcher_book_eink
        }
    }

    fun applyIcon(
        context: Context,
        palette: AppColorPalette,
        style: AppIconStyle = AppIconStyle.MONOGRAM
    ) {
        val pm = context.packageManager
        val targetAlias = aliasMap[style to palette] ?: return
        val defaultAlias = aliasMap[AppIconStyle.MONOGRAM to AppColorPalette.INDIGO_INK]

        fun isEffectivelyEnabled(alias: String): Boolean {
            val state = runCatching { pm.getComponentEnabledSetting(ComponentName(context, alias)) }
                .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            return when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> alias == defaultAlias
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
