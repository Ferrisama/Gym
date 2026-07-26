package com.asmitghosh.gym.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

object HealthConnectPermissions {
    val required = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
    )

    fun contract() = PermissionController.createRequestPermissionResultContract()
}

interface HealthGateway {
    fun availability(): HealthAvailability
    suspend fun grantedPermissions(): Set<String>
    suspend fun readDiagnostic(now: Instant = Instant.now()): HealthReadResult
    suspend fun readHistoricalSessions(
        now: Instant = Instant.now(),
        days: Long = 30,
    ): HealthHistoryResult
}

class AndroidHealthGateway(private val context: Context) : HealthGateway {
    private val providerPackage = "com.google.android.apps.healthdata"

    override fun availability(): HealthAvailability = when (
        HealthConnectClient.getSdkStatus(context, providerPackage)
    ) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.UPDATE_REQUIRED
        else -> HealthAvailability.UNAVAILABLE
    }

    override suspend fun grantedPermissions(): Set<String> {
        return client().permissionController.getGrantedPermissions()
    }

    override suspend fun readDiagnostic(now: Instant): HealthReadResult {
        return try {
            val client = client()
            val zone = ZoneId.systemDefault()
            val todayStart = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
            val sevenDaysAgo = now.minus(Duration.ofDays(7))
            val todayRange = TimeRangeFilter.between(todayStart, now)
            val historyRange = TimeRangeFilter.between(sevenDaysAgo, now)

            val today = client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        StepsRecord.COUNT_TOTAL,
                        DistanceRecord.DISTANCE_TOTAL,
                        TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                    ),
                    timeRangeFilter = todayRange,
                ),
            )
            val exercises = client.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, historyRange),
            ).records
            val heartRates = client.readRecords(
                ReadRecordsRequest(HeartRateRecord::class, historyRange),
            ).records
            val sleeps = client.readRecords(
                ReadRecordsRequest(SleepSessionRecord::class, historyRange),
            ).records
            val speeds = client.readRecords(
                ReadRecordsRequest(SpeedRecord::class, historyRange),
            ).records
            val steps = client.readRecords(
                ReadRecordsRequest(StepsRecord::class, historyRange),
            ).records

            val heartSamples = heartRates.flatMap { it.samples }
            val speedSamples = speeds.flatMap { it.samples }
            val sources = buildSet {
                exercises.mapTo(this) { it.metadata.dataOrigin.packageName }
                heartRates.mapTo(this) { it.metadata.dataOrigin.packageName }
                sleeps.mapTo(this) { it.metadata.dataOrigin.packageName }
                speeds.mapTo(this) { it.metadata.dataOrigin.packageName }
                steps.mapTo(this) { it.metadata.dataOrigin.packageName }
            }.filter(String::isNotBlank).sorted()

            HealthReadResult.Success(
                HealthDiagnosticSummary(
                    todaySteps = today[StepsRecord.COUNT_TOTAL] ?: 0L,
                    todayDistanceKm = today[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0,
                    todayTotalCaloriesKcal = today[TotalCaloriesBurnedRecord.ENERGY_TOTAL]
                        ?.inKilocalories ?: 0.0,
                    exerciseCount = exercises.size,
                    exerciseMinutes = exercises.sumOf {
                        Duration.between(it.startTime, it.endTime).toMinutes()
                    },
                    averageHeartRateBpm = heartSamples.takeIf { it.isNotEmpty() }
                        ?.map { it.beatsPerMinute }?.average()?.toLong(),
                    maximumHeartRateBpm = heartSamples.maxOfOrNull { it.beatsPerMinute },
                    averageSpeedKph = speedSamples.takeIf { it.isNotEmpty() }
                        ?.map { it.speed.inKilometersPerHour }?.average(),
                    sleepHours = sleeps.sumOf {
                        Duration.between(it.startTime, it.endTime).toMinutes()
                    } / 60.0,
                    sourcePackages = sources,
                ),
            )
        } catch (exception: SecurityException) {
            HealthReadResult.Failure("Health Connect permission was revoked")
        } catch (exception: Exception) {
            HealthReadResult.Failure(exception.message ?: "Unable to read Health Connect")
        }
    }

    override suspend fun readHistoricalSessions(now: Instant, days: Long): HealthHistoryResult {
        return try {
            val client = client()
            val range = TimeRangeFilter.between(now.minus(Duration.ofDays(days)), now)
            val sessions = client.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, range),
            ).records.map { session ->
                val aggregate = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            DistanceRecord.DISTANCE_TOTAL,
                            TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                            HeartRateRecord.BPM_AVG,
                            HeartRateRecord.BPM_MAX,
                            SpeedRecord.SPEED_AVG,
                        ),
                        timeRangeFilter = TimeRangeFilter.between(
                            session.startTime,
                            session.endTime,
                        ),
                        dataOriginFilter = setOf(session.metadata.dataOrigin),
                    ),
                )
                HealthSessionImport(
                    sourceRecordId = session.metadata.id,
                    activityType = session.activityName(),
                    startedAt = session.startTime.toString(),
                    endedAt = session.endTime.toString(),
                    durationMinutes = Duration.between(session.startTime, session.endTime).toMinutes(),
                    distanceKm = aggregate[DistanceRecord.DISTANCE_TOTAL]?.inKilometers,
                    totalCaloriesKcal = aggregate[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories,
                    averageHeartRateBpm = aggregate[HeartRateRecord.BPM_AVG],
                    maximumHeartRateBpm = aggregate[HeartRateRecord.BPM_MAX],
                    averageSpeedKph = aggregate[SpeedRecord.SPEED_AVG]?.inKilometersPerHour,
                    dataOrigin = session.metadata.dataOrigin.packageName,
                    sourceDevice = session.metadata.device?.let { device ->
                        listOfNotNull(device.manufacturer, device.model)
                            .filter(String::isNotBlank)
                            .joinToString(" ")
                            .ifBlank { null }
                    },
                    lastModifiedAt = session.metadata.lastModifiedTime.toString(),
                )
            }
            HealthHistoryResult.Success(sessions)
        } catch (exception: SecurityException) {
            HealthHistoryResult.Failure("Health Connect permission was revoked")
        } catch (exception: Exception) {
            HealthHistoryResult.Failure(exception.message ?: "Unable to read Health Connect history")
        }
    }

    private fun client(): HealthConnectClient {
        check(availability() == HealthAvailability.AVAILABLE) { "Health Connect is unavailable" }
        return HealthConnectClient.getOrCreate(context, providerPackage)
    }
}

private fun ExerciseSessionRecord.activityName(): String {
    title?.takeIf(String::isNotBlank)?.let { return it }
    return when (exerciseType) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill running"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Stationary cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing machine"
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength training"
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weight training"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Pool swimming"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Open-water swimming"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        else -> "Exercise"
    }
}
