package com.voicepilot.app.skills

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import com.voicepilot.app.core.SkillResult
import com.voicepilot.app.core.VoiceSkill

class MediaWebSkill : VoiceSkill {

    override val name: String = "Media & Web"

    override fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult? {
        // Media controls
        val mediaKey = when (normalizedText) {
            "play", "resume", "play music", "pause", "pause music", "stop music", "gaana roko", "gaana bajao" ->
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Toggled media play/pause."
            "next song", "next track", "skip", "skip song", "agla gaana" ->
                KeyEvent.KEYCODE_MEDIA_NEXT to "Skipped to next track."
            "previous song", "previous track", "pichla gaana" ->
                KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Went to previous track."
            else -> null
        }
        if (mediaKey != null) {
            sendMediaKey(context, mediaKey.first)
            return SkillResult(true, mediaKey.second)
        }

        // YouTube search
        val ytQuery = Regex("^(?:search youtube for|youtube search|play on youtube|youtube par)\\s+(.+)$")
            .find(normalizedText)?.groupValues?.get(1)
        if (!ytQuery.isNullOrBlank()) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(ytQuery)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return SkillResult(true, "Searching YouTube for \"$ytQuery\".")
        }

        // Navigation in Google Maps
        val navQuery = Regex("^(?:navigate to|directions to|take me to|route to)\\s+(.+)$")
            .find(normalizedText)?.groupValues?.get(1)
        if (!navQuery.isNullOrBlank()) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(navQuery)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            if (!launched) {
                val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/${Uri.encode(navQuery)}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(web) }
            }
            return SkillResult(true, "Navigating to $navQuery.")
        }

        // Google web search
        val searchQuery = Regex("^(?:search for|search google for|google|search|find)\\s+(.+)$")
            .find(normalizedText)?.groupValues?.get(1)
        if (!searchQuery.isNullOrBlank()) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(searchQuery)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return SkillResult(true, "Searching Google for \"$searchQuery\".")
        }

        return null
    }

    private fun sendMediaKey(context: Context, keyCode: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
