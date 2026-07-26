package com.asmitghosh.gym.data

import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

data class ReconciledActivitySession(
    val reconciliationKey: String,
    val sourceRecordIds: List<String>,
    val activityType: String,
    val category: String,
    val startedAt: String,
    val endedAt: String,
    val durationMinutes: Int,
    val caloriesKcal: Double?,
    val distanceKm: Double?,
    val averageHeartRateBpm: Int?,
    val maximumHeartRateBpm: Int?,
    val primarySource: String?,
    val sourcePackages: List<String>,
)

object HealthActivityReconciler {
    private const val minimumOverlapRatio = 0.70

    fun reconcile(records: List<SavedHealthActivity>): List<ReconciledActivitySession> {
        val parsed = records.mapNotNull(::parse).sortedBy { it.start }
        val groups = mutableListOf<MutableList<Record>>()

        parsed.forEach { record ->
            val match = groups.firstOrNull { group -> canJoin(record, group) }
            if (match == null) groups += mutableListOf(record) else match += record
        }

        return groups.map(::canonicalize).sortedByDescending { it.startedAt }
    }

    private fun canJoin(record: Record, group: List<Record>): Boolean {
        if (group.any { it.source == record.source }) return false
        return group.any { existing ->
            existing.normalizedType == record.normalizedType && overlapRatio(existing, record) >= minimumOverlapRatio
        }
    }

    private fun overlapRatio(first: Record, second: Record): Double {
        val overlapStart = maxOf(first.start, second.start)
        val overlapEnd = minOf(first.end, second.end)
        val overlapMillis = Duration.between(overlapStart, overlapEnd).toMillis().coerceAtLeast(0)
        val shorterMillis = minOf(
            Duration.between(first.start, first.end).toMillis(),
            Duration.between(second.start, second.end).toMillis(),
        ).coerceAtLeast(1)
        return overlapMillis.toDouble() / shorterMillis
    }

    private fun canonicalize(group: List<Record>): ReconciledActivitySession {
        val ranked = group.sortedWith(compareByDescending<Record> { it.qualityScore }.thenByDescending { it.durationMinutes })
        val primary = ranked.first()
        val ids = group.map { it.sourceRecordId }.sorted()
        return ReconciledActivitySession(
            reconciliationKey = ids.sha256(),
            sourceRecordIds = ids,
            activityType = primary.activityType,
            category = primary.category,
            startedAt = primary.start.toString(),
            endedAt = primary.end.toString(),
            durationMinutes = primary.durationMinutes,
            caloriesKcal = ranked.firstNotNullOfOrNull { it.caloriesKcal },
            distanceKm = ranked.firstNotNullOfOrNull { it.distanceKm },
            averageHeartRateBpm = ranked.firstNotNullOfOrNull { it.averageHeartRateBpm },
            maximumHeartRateBpm = ranked.firstNotNullOfOrNull { it.maximumHeartRateBpm },
            primarySource = primary.source,
            sourcePackages = group.mapNotNull { it.source }.distinct().sorted(),
        )
    }

    private fun parse(value: SavedHealthActivity): Record? {
        val start = runCatching { Instant.parse(value.startedAt) }.getOrNull() ?: return null
        val end = value.endedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: start
        if (end.isBefore(start)) return null
        return Record(
            sourceRecordId = value.sourceRecordId,
            activityType = value.activityType,
            normalizedType = value.activityType.trim().lowercase(),
            category = category(value.activityType),
            start = start,
            end = end,
            durationMinutes = value.number("durationMinutes")?.toInt()
                ?: Duration.between(start, end).toMinutes().toInt(),
            caloriesKcal = value.number("totalCaloriesKcal"),
            distanceKm = value.number("distanceKm"),
            averageHeartRateBpm = value.number("averageHeartRateBpm")?.toInt(),
            maximumHeartRateBpm = value.number("maximumHeartRateBpm")?.toInt(),
            source = value.dataOrigin,
        )
    }

    private fun category(activityType: String): String {
        val type = activityType.lowercase()
        return when {
            listOf("strength", "weight", "gym").any(type::contains) -> "strength"
            listOf("walk", "run", "cycl", "rowing", "elliptical", "swim", "hiking")
                .any(type::contains) -> "cardio"
            listOf("yoga", "pilates", "stretch").any(type::contains) -> "mobility"
            else -> "other"
        }
    }

    private fun SavedHealthActivity.number(key: String): Double? {
        return value[key]?.jsonPrimitive?.doubleOrNull
    }

    private fun List<String>.sha256(): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(joinToString("|").toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    private data class Record(
        val sourceRecordId: String,
        val activityType: String,
        val normalizedType: String,
        val category: String,
        val start: Instant,
        val end: Instant,
        val durationMinutes: Int,
        val caloriesKcal: Double?,
        val distanceKm: Double?,
        val averageHeartRateBpm: Int?,
        val maximumHeartRateBpm: Int?,
        val source: String?,
    ) {
        val qualityScore: Int
            get() = listOf(caloriesKcal, distanceKm, averageHeartRateBpm, maximumHeartRateBpm)
                .count { it != null } + if (averageHeartRateBpm != null) 1 else 0
    }
}
