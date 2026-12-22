package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface CommandOutcome {
    data class Handled(
        val reply: String,
        val tag: String,
        val speak: Boolean = true
    ) : CommandOutcome

    data class RememberFact(val fact: String) : CommandOutcome
    data object StopSpeaking : CommandOutcome
    data object Sleep : CommandOutcome
    data object RequestClearHistory : CommandOutcome
    data object RequestShutdown : CommandOutcome
    data object ForwardToAi : CommandOutcome
}

object JarvisCommandHandler {

    fun processCommand(
        context: Context,
        rawInput: String,
        locationLabel: String
    ): CommandOutcome {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.ROOT)

        return when {
            lower == "stop speaking" || lower == "stop audio" || lower == "be quiet" || lower == "chup ho jao" || lower == "stop" ->
                CommandOutcome.StopSpeaking

            lower.contains("go to sleep") || lower == "sleep mode" || lower == "standby" || lower == "shutdown" || lower == "shut down" ->
                if (lower.contains("shut")) CommandOutcome.RequestShutdown else CommandOutcome.Sleep

            lower.contains("clear history") || lower.contains("delete history") || lower.contains("clear conversation") ->
                CommandOutcome.RequestClearHistory

            lower.startsWith("remember that ") ->
                CommandOutcome.RememberFact(text.substring("remember that ".length).trim())

            lower.startsWith("remember this ") ->
                CommandOutcome.RememberFact(text.substring("remember this ".length).trim())

            lower.startsWith("remember ") ->
                CommandOutcome.RememberFact(text.substring("remember ".length).trim())

            lower.contains("what time is it") || lower == "time" || lower.contains("current time") || lower.contains("time kya hai") -> {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                CommandOutcome.Handled("It is currently $timeStr, Sir.", "TIME")
            }

            lower.contains("today's date") || lower.contains("what date") || lower == "date" || lower.contains("aaj ki date") -> {
                val dateStr = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
                CommandOutcome.Handled("Today is $dateStr, Sir.", "DATE")
            }

            lower.contains("open youtube") || lower == "youtube kholo" -> {
                val opened = openUrl(context, "https://www.youtube.com")
                CommandOutcome.Handled(
                    reply = if (opened) "Certainly, Sir. Opening YouTube." else "Unable to launch YouTube on this device.",
                    tag = "OPEN_YOUTUBE"
                )
            }

            lower.contains("open google") || lower == "google kholo" -> {
                val opened = openUrl(context, "https://www.google.com")
                CommandOutcome.Handled(
                    reply = if (opened) "Certainly, Sir. Opening Google." else "Unable to open Google right now.",
                    tag = "OPEN_GOOGLE"
                )
            }

            lower.startsWith("search the internet for ") || lower.startsWith("search google for ") || lower.startsWith("search for ") || lower.startsWith("search ") -> {
                val query = text
                    .replaceFirst(Regex("(?i)^search (the internet |google )?(for )?"), "")
                    .trim()
                if (query.isEmpty()) {
                    CommandOutcome.Handled("What would you like me to search for, Sir?", "SEARCH")
                } else {
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    val opened = openUrl(context, "https://www.google.com/search?q=$encoded")
                    CommandOutcome.Handled(
                        reply = if (opened) "Searching the web for $query, Sir." else "Unable to launch browser search.",
                        tag = "SEARCH"
                    )
                }
            }

            lower.contains("weather") -> {
                val encoded = URLEncoder.encode("weather in $locationLabel", "UTF-8")
                openUrl(context, "https://www.google.com/search?q=$encoded")
                CommandOutcome.Handled(
                    reply = "Pulling live weather telemetry for $locationLabel, Sir.",
                    tag = "WEATHER"
                )
            }

            else -> CommandOutcome.ForwardToAi
        }
    }

    fun openUrl(context: Context, url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openEmail(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDeviceSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
