package com.lenge.smartai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import java.text.Normalizer
import java.util.Locale

/** Recherche uniquement parmi les applications visibles qui possèdent une icône de lancement. */
object AppLauncher {
    data class LaunchResult(val success: Boolean, val appLabel: String = "", val reason: Reason)
    enum class Reason { OPENED, EMPTY_QUERY, NOT_FOUND, NO_LAUNCH_INTENT, SECURITY_BLOCKED, ERROR }

    private data class Candidate(val label: String, val packageName: String)

    fun launch(context: Context, spokenName: String): LaunchResult {
        val query = normalize(spokenName)
        if (query.isBlank()) return LaunchResult(false, reason = Reason.EMPTY_QUERY)

        return try {
            val candidates = launcherApps(context)
            val aliases = aliasesFor(query)
            val match = candidates
                .map { it to score(query, aliases, normalize(it.label)) }
                .filter { it.second > 0 }
                .maxByOrNull { it.second }
                ?.first
                ?: return LaunchResult(false, reason = Reason.NOT_FOUND)

            val intent = context.packageManager.getLaunchIntentForPackage(match.packageName)
                ?: return LaunchResult(false, match.label, Reason.NO_LAUNCH_INTENT)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            LaunchResult(true, match.label, Reason.OPENED)
        } catch (_: SecurityException) {
            LaunchResult(false, reason = Reason.SECURITY_BLOCKED)
        } catch (_: Exception) {
            LaunchResult(false, reason = Reason.ERROR)
        }
    }

    fun installedLauncherLabels(context: Context): List<String> =
        launcherApps(context).map { it.label }.distinct().sorted()

    private fun launcherApps(context: Context): List<Candidate> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = if (android.os.Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { info ->
            val activity = info.activityInfo ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isBlank()) null else Candidate(label, activity.packageName)
        }.distinctBy { it.packageName }
    }

    private fun aliasesFor(query: String): Set<String> {
        val aliases = mutableSetOf(query)
        val known = mapOf(
            "whatsapp" to setOf("whatsapp", "what s app", "watsapp", "ouatsapp"),
            "youtube" to setOf("youtube", "you tube", "yutub"),
            "chrome" to setOf("chrome", "google chrome", "chrom"),
            "facebook" to setOf("facebook", "face book", "fb"),
            "messenger" to setOf("messenger", "messenger facebook"),
            "instagram" to setOf("instagram", "insta", "instagramme"),
            "tiktok" to setOf("tiktok", "tik tok")
        )
        known.values.firstOrNull { set -> set.any { it == query || query.contains(it) || it.contains(query) } }
            ?.let { aliases.addAll(it) }
        return aliases
    }

    private fun score(query: String, aliases: Set<String>, label: String): Int {
        if (label.isBlank()) return 0
        if (label == query) return 100
        if (label.startsWith(query) || query.startsWith(label)) return 85
        if (label.contains(query) || query.contains(label)) return 75
        if (aliases.any { label == it }) return 95
        if (aliases.any { label.contains(it) || it.contains(label) }) return 70
        val best = aliases.minOfOrNull { levenshtein(it, label) } ?: Int.MAX_VALUE
        val maxAllowed = if (query.length >= 7) 2 else 1
        return if (best <= maxAllowed) 60 - best * 10 else 0
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1)
            current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
