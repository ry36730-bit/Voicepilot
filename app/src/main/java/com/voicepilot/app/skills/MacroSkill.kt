package com.voicepilot.app.skills

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.voicepilot.app.core.SkillResult
import com.voicepilot.app.core.VoiceSkill

class MacroSkill : VoiceSkill {

    override val name: String = "Routines"

    override fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult? {
        val device = DeviceControlSkill()
        val apps = AppLauncherSkill()

        return when {
            normalizedText.containsAny("good morning", "morning mode", "subah ho gayi") -> {
                device.setTorch(context, false)
                device.setBrightnessPercent(context, 70)
                device.setMediaVolumePercent(context, 60)
                SkillResult(true, "Good morning routine run: flashlight off, brightness 70%, volume 60%.")
            }

            normalizedText.containsAny("night mode", "sleep mode", "good night", "so jao") -> {
                device.setTorch(context, false)
                device.setBrightnessPercent(context, 10)
                device.setMediaVolumePercent(context, 15)
                val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(alarmIntent) }
                SkillResult(true, "Night mode run: low brightness, low volume, opened alarms.")
            }

            normalizedText.containsAny("driving mode", "drive mode") -> {
                device.setBrightnessPercent(context, 85)
                device.setMediaVolumePercent(context, 90)
                apps.launchByName(context, "maps")
                SkillResult(true, "Driving mode run: high brightness & volume, opened Maps.")
            }

            normalizedText.containsAny("focus mode", "study mode", "work mode") -> {
                device.setMediaVolumePercent(context, 0)
                device.setBrightnessPercent(context, 55)
                SkillResult(true, "Focus mode run: muted media volume, comfortable brightness.")
            }

            else -> null
        }
    }

    private fun String.containsAny(vararg terms: String): Boolean =
        terms.any { this.contains(it) }
}
