package com.fincip.nativeapp.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Launcher icon colour variants. Each one is an <activity-alias> in the manifest; exactly one is enabled. */
data class AppIconOption(val id: String, val label: String, val alias: String, val bg: Long, val leaf: Long, val shoot: Long, val bg2: Long = bg, val deco: String = "")

object AppIcons {
    val options = listOf(
        AppIconOption("classic", "Classic", ".IconClassic", 0xFFF6F5EF, 0xFF171717, 0xFFB9F227),
        AppIconOption("forest", "Forest", ".IconForest", 0xFF1F5C3A, 0xFFF6F5EF, 0xFFB9F227),
        AppIconOption("midnight", "Midnight", ".IconMidnight", 0xFF121212, 0xFFF6F5EF, 0xFFB9F227),
        AppIconOption("sunrise", "Sunrise", ".IconSunrise", 0xFFF59E3B, 0xFF171717, 0xFFFFFFFF),
        AppIconOption("ocean", "Ocean", ".IconOcean", 0xFF1E7FD8, 0xFFF6F5EF, 0xFFFFD166),
        AppIconOption("rose", "Rose", ".IconRose", 0xFFF7B6C8, 0xFF5B1530, 0xFFFFFFFF),
        AppIconOption("violet", "Violet", ".IconViolet", 0xFF5B3FD1, 0xFFF6F5EF, 0xFFFFE066),
        AppIconOption("slate", "Slate", ".IconSlate", 0xFF37474F, 0xFFECEFF1, 0xFFB9F227),
        AppIconOption("mint", "Mint", ".IconMint", 0xFFCFF5E7, 0xFF0B3D2E, 0xFFFF7A59),
        AppIconOption("crimson", "Crimson", ".IconCrimson", 0xFFB3261E, 0xFFFFFFFF, 0xFFFFD166),
        AppIconOption("sunsetpop", "Sunset Pop", ".IconSunsetpop", 0xFFFF7A59, 0xFFFFFFFF, 0xFFFFE066, 0xFFFF3D81, "stars"),
        AppIconOption("aurora", "Aurora", ".IconAurora", 0xFF00C9A7, 0xFFFFFFFF, 0xFFFFF176, 0xFF845EC2, "stars"),
        AppIconOption("galaxy", "Galaxy", ".IconGalaxy", 0xFF1B1464, 0xFFFFFFFF, 0xFFFFE066, 0xFF6A11CB, "stars"),
        AppIconOption("candy", "Candy", ".IconCandy", 0xFFFF9A9E, 0xFF7A1E48, 0xFFFFFFFF, 0xFFFAD0C4, "dots"),
        AppIconOption("neon", "Neon Night", ".IconNeon", 0xFF0B0B1A, 0xFF00F5FF, 0xFFFF2E97, 0xFF1A0B3A, "rings"),
        AppIconOption("gold", "Gold Luxe", ".IconGold", 0xFF1C1405, 0xFFFFD76A, 0xFFFFF1B8, 0xFF3B2A08, "glow"),
        AppIconOption("lava", "Lava", ".IconLava", 0xFFFF512F, 0xFFFFFFFF, 0xFFFFE066, 0xFFDD2476, "glow"),
        AppIconOption("ice", "Ice", ".IconIce", 0xFFE0F7FF, 0xFF0B3A66, 0xFFFFFFFF, 0xFF8EC5FC, "stars"),
        AppIconOption("emerald", "Emerald", ".IconEmerald", 0xFF0F9B58, 0xFFF6F5EF, 0xFFB9F227, 0xFF0B3D2E, "glass"),
        AppIconOption("peach", "Peach", ".IconPeach", 0xFFFFECD2, 0xFF6B2D1A, 0xFFFFFFFF, 0xFFFCB69F, "dots"),
        AppIconOption("cyber", "Cyberpunk", ".IconCyber", 0xFFFF00CC, 0xFFFFFFFF, 0xFF00F5FF, 0xFF333399, "rings"),
        AppIconOption("sakura", "Sakura", ".IconSakura", 0xFFFFDDE1, 0xFF5B1530, 0xFFFFFFFF, 0xFFEE9CA7, "petals"),
        AppIconOption("nebula", "Nebula", ".IconNebula", 0xFF3A2A86, 0xFFF6F5EF, 0xFFFF8FC0, 0xFF0E0A33, "glow"),
        AppIconOption("glass", "Glass", ".IconGlass", 0xFF7F7FD5, 0xFFFFFFFF, 0xFFFFE066, 0xFF86A8E7, "glass"),
        AppIconOption("starlight", "Starlight", ".IconStarlight", 0xFF5B3FD1, 0xFFFFFFFF, 0xFFFFE066, 0xFF2A1A7A, "stars"),
        AppIconOption("confetti", "Confetti", ".IconConfetti", 0xFFFFFDF5, 0xFF171717, 0xFFFF5C8A, 0xFFFFF3C9, "dots"),
        AppIconOption("tangerine", "Tangerine", ".IconTangerine", 0xFFFFB347, 0xFFFFFFFF, 0xFFFFF1B8, 0xFFFF6A00, "glow"),
        AppIconOption("mocha", "Mocha", ".IconMocha", 0xFF3E2723, 0xFFF6E7D4, 0xFFFFB74D, 0xFF6D4C41, "glass"),
        AppIconOption("sky", "Sky", ".IconSky", 0xFF4FACFE, 0xFFFFFFFF, 0xFFFFE066, 0xFF00F2FE, "petals"),
        AppIconOption("lime", "Lime Pop", ".IconLime", 0xFFD4FC79, 0xFF0B3D2E, 0xFFFFFFFF, 0xFF96E6A1, "dots"),
        AppIconOption("royal", "Royal", ".IconRoyal", 0xFF141E30, 0xFFFFD700, 0xFFFFFFFF, 0xFF243B55, "stars"),
        AppIconOption("berry", "Berry", ".IconBerry", 0xFF8E2DE2, 0xFFFFFFFF, 0xFFFFB8E6, 0xFF4A00E0, "glow")
    )

    private fun component(c: Context, alias: String) = ComponentName(c.packageName, c.packageName + alias)

    fun current(c: Context): AppIconOption {
        val pm = c.packageManager
        return options.firstOrNull { pm.getComponentEnabledSetting(component(c, it.alias)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }
            ?: options.first()
    }

    fun apply(c: Context, option: AppIconOption) {
        val pm = c.packageManager
        // Enable the new alias first so there is never a moment with no launcher entry.
        pm.setComponentEnabledSetting(component(c, option.alias), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        options.filter { it.id != option.id }.forEach {
            pm.setComponentEnabledSetting(component(c, it.alias), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
