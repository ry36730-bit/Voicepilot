package com.voicepilot.app.skills

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.voicepilot.app.core.SkillResult
import com.voicepilot.app.core.VoiceSkill

class CommunicationSkill : VoiceSkill {

    override val name: String = "Calls & Messages"

    override fun tryExecute(context: Context, normalizedText: String, rawText: String): SkillResult? {
        // Call command: "call Mom", "dial 9876543210", "Mom ko call karo"
        val callTarget = Regex("^(?:call|dial|ring|phone)\\s+(.+)$").find(normalizedText)?.groupValues?.get(1)
            ?: Regex("^(.+?)\\s+ko\\s+call\\s+(?:karo|lagao)$").find(normalizedText)?.groupValues?.get(1)

        if (!callTarget.isNullOrBlank()) {
            val cleaned = callTarget.trim()
            val digitsOnly = cleaned.filter { it.isDigit() || it == '+' }
            val number = if (digitsOnly.length >= 6) {
                digitsOnly
            } else {
                findContactNumber(context, cleaned)
            }

            if (number.isNullOrBlank()) {
                return SkillResult(
                    true,
                    "Could not find contact \"$cleaned\". Check Contacts permission.",
                    success = false
                )
            }

            val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                PackageManager.PERMISSION_GRANTED
            val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
            val intent = Intent(action, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            val label = if (hasCallPerm) "Calling $cleaned ($number)" else "Opening dialer for $cleaned ($number)"
            return SkillResult(true, label)
        }

        // WhatsApp message: "whatsapp Rahul saying I am coming"
        val waMatch = Regex("^(?:whatsapp|send whatsapp to|message on whatsapp)\\s+(.+?)\\s+(?:saying|message|text|:)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(rawText.trim())
        if (waMatch != null) {
            val person = waMatch.groupValues[1].trim()
            val body = waMatch.groupValues[2].trim()
            val number = findContactNumber(context, person)?.filter { it.isDigit() }
            if (!number.isNullOrBlank()) {
                val url = "https://api.whatsapp.com/send?phone=$number&text=${Uri.encode(body)}"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
                return SkillResult(true, "Opening WhatsApp chat with $person.")
            } else {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    putExtra(Intent.EXTRA_TEXT, body)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val ok = runCatching { context.startActivity(intent) }.isSuccess
                return SkillResult(
                    true,
                    if (ok) "Opening WhatsApp with your message." else "WhatsApp is not installed.",
                    ok
                )
            }
        }

        // SMS message: "text Mom saying I reached home" / "sms Rahul hello"
        val smsMatch = Regex("^(?:text|sms|send sms to|send message to)\\s+(.+?)\\s+(?:saying|message|that|:)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(rawText.trim())
        if (smsMatch != null) {
            val person = smsMatch.groupValues[1].trim()
            val body = smsMatch.groupValues[2].trim()
            val number = findContactNumber(context, person) ?: person.filter { it.isDigit() || it == '+' }
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return SkillResult(true, "Opening SMS composer for $person.")
        }

        return null
    }

    private fun findContactNumber(context: Context, queryName: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$queryName%")

        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(1) else null
            }
        }.getOrNull()
    }
}
