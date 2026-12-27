package com.voicepilot.app.skills

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.voicepilot.app.core.SkillResult
import com.voicepilot.app.core.VoiceSkill

class DeviceControlSkill : VoiceSkill {

    override val name: String = "Device Control"

    override fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult? {
        // 1. Flashlight / Torch
        if (normalizedText.containsAny("flashlight", "torch", "flash light", "light")) {
            return when {
                normalizedText.containsAny("on", "chalu", "start", "enable", "turn on") -> {
                    val ok = setTorch(context, true)
                    SkillResult(true, if (ok) "Flashlight turned ON." else "No flashlight available.", ok)
                }
                normalizedText.containsAny("off", "band", "stop", "disable", "turn off") -> {
                    val ok = setTorch(context, false)
                    SkillResult(true, if (ok) "Flashlight turned OFF." else "No flashlight available.", ok)
                }
                else -> null
            }
        }

        // 2. Volume
        if (normalizedText.containsAny("volume", "sound", "awaz", "mute", "unmute")) {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val pct = Regex("(\\d{1,3})\\s*%?").find(normalizedText)?.groupValues?.get(1)?.toIntOrNull()
            return when {
                normalizedText.contains("unmute") -> {
                    setMediaVolumePercent(context, 60)
                    SkillResult(true, "Unmuted (volume set to 60%).")
                }
                normalizedText.contains("mute") || normalizedText.contains("silent") -> {
                    setMediaVolumePercent(context, 0)
                    SkillResult(true, "Volume muted.")
                }
                normalizedText.containsAny("max", "full", "100") -> {
                    setMediaVolumePercent(context, 100)
                    SkillResult(true, "Volume set to 100%.")
                }
                pct != null -> {
                    val clamped = pct.coerceIn(0, 100)
                    setMediaVolumePercent(context, clamped)
                    SkillResult(true, "Volume set to $clamped%.")
                }
                normalizedText.containsAny("up", "increase", "badhao", "high", "louder") -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    SkillResult(true, "Volume increased.")
                }
                normalizedText.containsAny("down", "decrease", "kam", "low", "quieter") -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    SkillResult(true, "Volume decreased.")
                }
                else -> null
            }
        }

        // 3. Brightness
        if (normalizedText.containsAny("brightness", "roshni", "screen light")) {
            if (!Settings.System.canWrite(context)) {
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
                return SkillResult(true, "Allow 'Modify system settings' to control brightness.", success = false)
            }
            val pct = Regex("(\\d{1,3})\\s*%?").find(normalizedText)?.groupValues?.get(1)?.toIntOrNull()
            return when {
                pct != null -> {
                    val clamped = pct.coerceIn(1, 100)
                    setBrightnessPercent(context, clamped)
                    SkillResult(true, "Brightness set to $clamped%.")
                }
                normalizedText.containsAny("max", "full", "100") -> {
                    setBrightnessPercent(context, 100)
                    SkillResult(true, "Brightness set to 100%.")
                }
                normalizedText.containsAny("min", "low", "dim") -> {
                    setBrightnessPercent(context, 10)
                    SkillResult(true, "Brightness set to 10%.")
                }
                normalizedText.containsAny("up", "increase", "badhao", "brighter") -> {
                    adjustBrightness(context, +20)
                    SkillResult(true, "Brightness increased.")
                }
                normalizedText.containsAny("down", "decrease", "kam", "darker") -> {
                    adjustBrightness(context, -20)
                    SkillResult(true, "Brightness decreased.")
                }
                else -> null
            }
        }

        // 4. Settings panels (safe official Android intents)
        val settingsAction = when {
            normalizedText.containsAny("wifi", "wi-fi", "wi fi") -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi settings"
            normalizedText.contains("bluetooth") -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth settings"
            normalizedText.containsAny("hotspot", "tethering") -> Settings.ACTION_WIRELESS_SETTINGS to "Wireless settings"
            normalizedText.containsAny("airplane", "flight mode") -> Settings.ACTION_AIRPLANE_MODE_SETTINGS to "Airplane mode settings"
            normalizedText.containsAny("display setting", "dark mode") -> Settings.ACTION_DISPLAY_SETTINGS to "Display settings"
            normalizedText.containsAny("battery", "power saver") -> Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery saver settings"
            normalizedText.contains("accessibility") -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility settings"
            normalizedText.contains("location") || normalizedText.contains("gps") -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location settings"
            normalizedText == "open settings" || normalizedText == "settings" -> Settings.ACTION_SETTINGS to "Settings"
            else -> null
        }
        if (settingsAction != null) {
            val intent = Intent(settingsAction.first).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return SkillResult(true, "Opened ${settingsAction.second}.")
        }

        // 5. Alarm / Timer
        if (normalizedText.containsAny("set alarm", "alarm lagao", "wake me up")) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(normalizedText)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val ampm = timeMatch.groupValues[3]
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                    putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return if (runCatching { context.startActivity(intent) }.isSuccess) {
                    SkillResult(true, "Opening alarm for %02d:%02d.".format(hour, minute))
                } else {
                    SkillResult(true, "No clock app found to set alarm.", success = false)
                }
            }
        }

        if (normalizedText.containsAny("set timer", "timer lagao")) {
            val mins = Regex("(\\d+)\\s*(?:min|minute|minutes)").find(normalizedText)?.groupValues?.get(1)?.toIntOrNull()
            val secs = Regex("(\\d+)\\s*(?:sec|second|seconds)").find(normalizedText)?.groupValues?.get(1)?.toIntOrNull()
            val totalSeconds = (mins ?: 0) * 60 + (secs ?: 0)
            if (totalSeconds > 0) {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, totalSeconds)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
                return SkillResult(true, "Timer set for $totalSeconds seconds.")
            }
        }

        // 6. Camera shortcuts
        if (normalizedText.containsAny("take a photo", "take photo", "take selfie", "photo lo", "click photo")) {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return SkillResult(true, "Opened camera.")
        }

        if (normalizedText.containsAny("record video", "take video", "video banao")) {
            val intent = Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return SkillResult(true, "Opened video camera.")
        }

        return null
    }

    fun setTorch(context: Context, enabled: Boolean): Boolean {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            manager.setTorchMode(cameraId, enabled)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun setMediaVolumePercent(context: Context, percent: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt()
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
    }

    fun setBrightnessPercent(context: Context, percent: Int): Boolean {
        if (!Settings.System.canWrite(context)) return false
        val value = ((percent.coerceIn(1, 100) / 100f) * 255f).toInt().coerceIn(1, 255)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        return true
    }

    private fun adjustBrightness(context: Context, deltaPercent: Int) {
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)
        val currentPercent = ((current / 255f) * 100f).toInt()
        setBrightnessPercent(context, (currentPercent + deltaPercent).coerceIn(5, 100))
    }

    private fun String.containsAny(vararg terms: String): Boolean =
        terms.any { this.contains(it) }
}
