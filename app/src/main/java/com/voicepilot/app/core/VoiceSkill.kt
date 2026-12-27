package com.voicepilot.app.core

import android.content.Context

data class SkillResult(
    val handled: Boolean,
    val message: String,
    val success: Boolean = true,
    val skillName: String = ""
)

interface VoiceSkill {
    val name: String
    fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult?
}
