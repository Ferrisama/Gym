package com.asmitghosh.gym.health

enum class HealthAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthDiagnosticSummary(
    val todaySteps: Long,
    val todayDistanceKm: Double,
    val todayTotalCaloriesKcal: Double,
    val exerciseCount: Int,
    val exerciseMinutes: Long,
    val averageHeartRateBpm: Long?,
    val maximumHeartRateBpm: Long?,
    val averageSpeedKph: Double?,
    val sleepHours: Double,
    val sourcePackages: List<String>,
)

data class HealthSessionImport(
    val sourceRecordId: String,
    val activityType: String,
    val startedAt: String,
    val endedAt: String,
    val durationMinutes: Long,
    val distanceKm: Double?,
    val totalCaloriesKcal: Double?,
    val averageHeartRateBpm: Long?,
    val maximumHeartRateBpm: Long?,
    val averageSpeedKph: Double?,
    val dataOrigin: String,
    val sourceDevice: String?,
    val lastModifiedAt: String,
)

data class HealthUiState(
    val availability: HealthAvailability? = null,
    val grantedPermissions: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isImporting: Boolean = false,
    val summary: HealthDiagnosticSummary? = null,
    val errorMessage: String? = null,
    val importMessage: String? = null,
) {
    val hasAllPermissions: Boolean
        get() = grantedPermissions.containsAll(HealthConnectPermissions.required)
}

sealed interface HealthReadResult {
    data class Success(val summary: HealthDiagnosticSummary) : HealthReadResult
    data class Failure(val message: String) : HealthReadResult
}

sealed interface HealthHistoryResult {
    data class Success(val sessions: List<HealthSessionImport>) : HealthHistoryResult
    data class Failure(val message: String) : HealthHistoryResult
}
