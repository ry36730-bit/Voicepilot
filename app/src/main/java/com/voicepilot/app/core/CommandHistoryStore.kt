package com.voicepilot.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CommandEntry(
    val spokenText: String,
    val resultMessage: String,
    val skillName: String,
    val success: Boolean,
    val timestamp: Long
)

class CommandHistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var languageMode: String
        get() = prefs.getString(KEY_LANGUAGE, LANG_EN_IN) ?: LANG_EN_IN
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    var speakReplies: Boolean
        get() = prefs.getBoolean(KEY_SPEAK_REPLIES, true)
        set(value) = prefs.edit().putBoolean(KEY_SPEAK_REPLIES, value).apply()

    fun addEntry(entry: CommandEntry) {
        val current = getEntries().toMutableList()
        current.add(0, entry)
        val trimmed = current.take(MAX_ENTRIES)
        val array = JSONArray()
        for (item in trimmed) {
            array.put(
                JSONObject().apply {
                    put("spoken", item.spokenText)
                    put("result", item.resultMessage)
                    put("skill", item.skillName)
                    put("success", item.success)
                    put("ts", item.timestamp)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    fun getEntries(): List<CommandEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        CommandEntry(
                            spokenText = obj.optString("spoken"),
                            resultMessage = obj.optString("result"),
                            skillName = obj.optString("skill"),
                            success = obj.optBoolean("success", true),
                            timestamp = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clear() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    companion object {
        private const val PREFS_NAME = "voice_pilot_prefs"
        private const val KEY_LANGUAGE = "language_mode"
        private const val KEY_SPEAK_REPLIES = "speak_replies"
        private const val KEY_HISTORY = "command_history"
        private const val MAX_ENTRIES = 40

        const val LANG_EN_IN = "en-IN"
        const val LANG_EN_US = "en-US"
        const val LANG_HI_IN = "hi-IN"
    }
}
