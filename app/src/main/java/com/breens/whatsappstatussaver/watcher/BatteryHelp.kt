package com.breens.whatsappstatussaver.watcher

import android.content.Context
import android.os.Build
import android.os.PowerManager

/**
 * Battery help for new-status notifications (spec §5: OEM battery killers stop the watcher).
 * Phone makers that stop background apps aggressively each hide the setting somewhere else.
 */
enum class BatteryBrand {
    Samsung,
    Xiaomi,

    /** Tecno, Infinix and itel. */
    Transsion,

    /** Oppo, Realme and OnePlus. */
    Oppo,
    Other,
    ;

    companion object {
        fun of(manufacturer: String): BatteryBrand = when (manufacturer.lowercase()) {
            "samsung" -> Samsung
            "xiaomi", "redmi", "poco" -> Xiaomi
            "tecno", "infinix", "itel", "tecno mobile limited", "infinix mobility limited" -> Transsion
            "oppo", "realme", "oneplus" -> Oppo
            else -> Other
        }

        fun current(): BatteryBrand = of(Build.MANUFACTURER)
    }
}

/** False when Android may pause the app in the background to save battery. */
fun runsUnrestricted(context: Context): Boolean {
    val power = context.getSystemService(PowerManager::class.java) ?: return true
    return power.isIgnoringBatteryOptimizations(context.packageName)
}
