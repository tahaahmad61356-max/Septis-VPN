package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R

enum class LauncherIconPreset(
    val aliasClassName: String,
    val displayName: String,
    val subtitle: String,
    @DrawableRes val previewRes: Int
) {
    PURPLE_MUSIC(
        aliasClassName = "com.example.LauncherMusicPurple",
        displayName = "SEPTIS Music (Purple Neon)",
        subtitle = "3D Neon Headphones & Equalizer",
        previewRes = R.drawable.logo_music_player
    ),
    BLUE_NEUTRAL(
        aliasClassName = "com.example.LauncherBlueNeutral",
        displayName = "Blue Neutral Wave",
        subtitle = "Electric Blue Audio Spectrum",
        previewRes = R.drawable.ic_blue_neutral_foreground
    ),
    ROYAL_GOLD(
        aliasClassName = "com.example.LauncherRoyalGold",
        displayName = "Royal Gold Crest",
        subtitle = "Classic Gold Audio Emblem",
        previewRes = R.drawable.sheru_crest_icon_1796283532359
    )
}

object LauncherIconManager {

    fun getActivePreset(context: Context): LauncherIconPreset {
        val pm = context.packageManager
        val pkg = context.packageName
        return LauncherIconPreset.entries.firstOrNull { preset ->
            val component = ComponentName(pkg, preset.aliasClassName)
            val state = runCatching { pm.getComponentEnabledSetting(component) }
                .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && preset == LauncherIconPreset.PURPLE_MUSIC)
        } ?: LauncherIconPreset.PURPLE_MUSIC
    }

    fun applyIconPreset(context: Context, selected: LauncherIconPreset): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            LauncherIconPreset.entries.forEach { preset ->
                val component = ComponentName(pkg, preset.aliasClassName)
                val targetState = if (preset == selected) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(
                    component,
                    targetState,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        }.getOrDefault(false)
    }
}
