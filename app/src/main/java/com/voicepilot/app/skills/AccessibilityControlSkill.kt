package com.voicepilot.app.skills

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import com.voicepilot.app.accessibility.VoiceAccessibilityService
import com.voicepilot.app.core.SkillResult
import com.voicepilot.app.core.VoiceSkill

class AccessibilityControlSkill : VoiceSkill {

    override val name: String = "Screen Control"

    override fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult? {
        val actionText = normalizedText

        // Quick check if command targets Accessibility before complaining about service not running
        val isGlobalAction = actionText in setOf(
            "back", "go back", "peeche", "piche",
            "home", "go home", "home screen",
            "recents", "recent apps", "switch apps", "app switcher",
            "notifications", "open notifications", "show notifications",
            "quick settings", "control center", "open quick settings",
            "lock screen", "lock phone", "lock", "screen lock",
            "screenshot", "take screenshot", "take a screenshot",
            "split screen", "toggle split screen"
        )
        val isScroll = actionText.containsAny(
            "scroll down", "swipe down", "neeche scroll", "niche scroll",
            "scroll up", "swipe up", "upar scroll",
            "scroll left", "swipe left",
            "scroll right", "swipe right"
        )
        val tapMatch = Regex("^(?:tap|click|press|hit|daba|dabao)\\s+(?:on\\s+)?(.+)$").find(actionText)
        val typeMatch = Regex("^(?:type|write|likho)\\s+(.+)$", RegexOption.IGNORE_CASE).find(rawText.trim())

        if (!isGlobalAction && !isScroll && tapMatch == null && typeMatch == null) {
            return null
        }

        val service = VoiceAccessibilityService.instance
            ?: return SkillResult(
                handled = true,
                message = "Enable VoicePilot Accessibility Service in Settings to use screen actions.",
                success = false
            )

        if (isGlobalAction) {
            val globalAction = when (actionText) {
                "back", "go back", "peeche", "piche" -> AccessibilityService.GLOBAL_ACTION_BACK
                "home", "go home", "home screen" -> AccessibilityService.GLOBAL_ACTION_HOME
                "recents", "recent apps", "switch apps", "app switcher" -> AccessibilityService.GLOBAL_ACTION_RECENTS
                "notifications", "open notifications", "show notifications" -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                "quick settings", "control center", "open quick settings" -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
                "split screen", "toggle split screen" -> AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
                "lock screen", "lock phone", "lock", "screen lock" -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
                    } else {
                        return SkillResult(true, "Lock screen requires Android 9+.", success = false)
                    }
                }
                "screenshot", "take screenshot", "take a screenshot" -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT
                    } else {
                        return SkillResult(true, "Screenshot requires Android 9+.", success = false)
                    }
                }
                else -> return null
            }
            val ok = service.performGlobalAction(globalAction)
            return SkillResult(true, if (ok) "Done: $actionText" else "Could not perform $actionText", ok)
        }

        if (isScroll) {
            val direction = when {
                actionText.containsAny("scroll down", "swipe down", "neeche scroll", "niche scroll") ->
                    VoiceAccessibilityService.ScrollDirection.DOWN
                actionText.containsAny("scroll up", "swipe up", "upar scroll") ->
                    VoiceAccessibilityService.ScrollDirection.UP
                actionText.containsAny("scroll left", "swipe left") ->
                    VoiceAccessibilityService.ScrollDirection.LEFT
                else -> VoiceAccessibilityService.ScrollDirection.RIGHT
            }
            val ok = service.performScroll(direction)
            return SkillResult(true, if (ok) "Scrolled ${direction.name.lowercase()}" else "Nothing scrollable on screen.", ok)
        }

        if (tapMatch != null) {
            val target = tapMatch.groupValues[1].trim()
            val ok = service.clickByText(target)
            return SkillResult(
                true,
                if (ok) "Tapped \"$target\"" else "Couldn't find \"$target\" on screen.",
                ok
            )
        }

        if (typeMatch != null) {
            val textToType = typeMatch.groupValues[1].trim()
            val ok = service.typeIntoFocusedNode(textToType)
            return SkillResult(
                true,
                if (ok) "Typed: $textToType" else "Tap a text box first, then say type ...",
                ok
            )
        }

        return null
    }

    private fun String.containsAny(vararg terms: String): Boolean =
        terms.any { this.contains(it) }
}
