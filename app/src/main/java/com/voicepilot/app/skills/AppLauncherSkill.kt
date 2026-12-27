package com.voicepilot.app.skills

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.voicepilot.app.core.SkillResult
import com.voicepilot.app.core.VoiceSkill

class AppLauncherSkill : VoiceSkill {

    override val name: String = "App Launcher"

    override fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult? {
        val appName = Regex("^(?:open|launch|start)\\s+(.+)$").find(normalizedText)?.groupValues?.get(1)
            ?: Regex("^(.+?)\\s+(?:kholo|open karo|chalu karo)$").find(normalizedText)?.groupValues?.get(1)
            ?: return null

        val target = appName.trim()
        if (target.isEmpty()) return null

        val launchedLabel = launchByName(context, target)
        return if (launchedLabel != null) {
            SkillResult(true, "Opening $launchedLabel.")
        } else {
            SkillResult(true, "Couldn't find an installed app matching \"$target\".", success = false)
        }
    }

    fun launchByName(context: Context, query: String): String? {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val q = query.lowercase().replace(" ", "")

        // Exact normalized match first
        val exact = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase().replace(" ", "")
            label == q
        }
        val chosen = exact ?: apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase().replace(" ", "")
            label.contains(q) || q.contains(label)
        } ?: return null

        val launchIntent = pm.getLaunchIntentForPackage(chosen.activityInfo.packageName) ?: return null
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return chosen.loadLabel(pm).toString()
    }
}
