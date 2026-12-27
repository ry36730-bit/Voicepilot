package com.voicepilot.app.core

import android.content.Context
import com.voicepilot.app.skills.AccessibilityControlSkill
import com.voicepilot.app.skills.AppLauncherSkill
import com.voicepilot.app.skills.CommunicationSkill
import com.voicepilot.app.skills.DeviceControlSkill
import com.voicepilot.app.skills.MacroSkill
import com.voicepilot.app.skills.MediaWebSkill

class CommandRouter(context: Context) {

    private val historyStore = CommandHistoryStore(context.applicationContext)

    private val skills: List<VoiceSkill> = listOf(
        MacroSkill(),
        AccessibilityControlSkill(),
        DeviceControlSkill(),
        CommunicationSkill(),
        MediaWebSkill(),
        AppLauncherSkill()
    )

    fun route(context: Context, rawText: String): SkillResult {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            return SkillResult(false, "Didn't catch any command.", success = false, skillName = "Router")
        }

        val normalized = normalize(cleaned)
        for (skill in skills) {
            val result = skill.tryExecute(context, normalized, cleaned)
            if (result != null && result.handled) {
                val finalResult = result.copy(skillName = skill.name)
                historyStore.addEntry(
                    CommandEntry(
                        spokenText = cleaned,
                        resultMessage = finalResult.message,
                        skillName = finalResult.skillName,
                        success = finalResult.success,
                        timestamp = System.currentTimeMillis()
                    )
                )
                return finalResult
            }
        }

        val fallback = SkillResult(
            handled = false,
            message = "No matching skill for \"$cleaned\". Try: \"open YouTube\", \"flashlight on\", \"scroll down\", or \"call Mom\".",
            success = false,
            skillName = "Unmatched"
        )
        historyStore.addEntry(
            CommandEntry(
                spokenText = cleaned,
                resultMessage = fallback.message,
                skillName = fallback.skillName,
                success = false,
                timestamp = System.currentTimeMillis()
            )
        )
        return fallback
    }

    private fun normalize(input: String): String {
        return input
            .lowercase()
            .replace(Regex("^(hey |ok |okay |please |pls |zara |bhai |bro )+"), "")
            .replace(Regex("[,.;!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
