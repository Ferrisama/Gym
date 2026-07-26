package com.asmitghosh.gym.health

import java.time.Instant
import com.asmitghosh.gym.data.GymResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HealthConnectViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `unavailable provider does not request records`() = runTest {
        val gateway = FakeHealthGateway(availability = HealthAvailability.UNAVAILABLE)
        val viewModel = HealthConnectViewModel(gateway)

        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(HealthAvailability.UNAVAILABLE, viewModel.uiState.value.availability)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun `missing permissions exposes access state without reading`() = runTest {
        val gateway = FakeHealthGateway(granted = emptySet())
        val viewModel = HealthConnectViewModel(gateway)

        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasAllPermissions)
        assertNull(viewModel.uiState.value.summary)
        assertEquals(0, gateway.readCalls)
    }

    @Test
    fun `granted permissions expose diagnostic summary`() = runTest {
        val expected = summary()
        val gateway = FakeHealthGateway(
            granted = HealthConnectPermissions.required,
            readResult = HealthReadResult.Success(expected),
        )
        val viewModel = HealthConnectViewModel(gateway)

        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasAllPermissions)
        assertEquals(expected, viewModel.uiState.value.summary)
        assertEquals(1, gateway.readCalls)
    }

    @Test
    fun `read failure is retryable and retains permission state`() = runTest {
        val gateway = FakeHealthGateway(
            granted = HealthConnectPermissions.required,
            readResult = HealthReadResult.Failure("permission revoked"),
        )
        val viewModel = HealthConnectViewModel(gateway)

        viewModel.refresh()
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasAllPermissions)
        assertEquals("permission revoked", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `history import persists sessions and reports completion`() = runTest {
        val session = session()
        val gateway = FakeHealthGateway(
            granted = HealthConnectPermissions.required,
            historyResult = HealthHistoryResult.Success(listOf(session)),
        )
        var imported = emptyList<HealthSessionImport>()
        var refreshCalls = 0
        val viewModel = HealthConnectViewModel(
            gateway = gateway,
            importActivities = {
                imported = it
                GymResult.Success(it.size)
            },
            onImported = { refreshCalls += 1 },
        )
        viewModel.onPermissionsResult(HealthConnectPermissions.required)
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.importHistory()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(session), imported)
        assertEquals("1 sessions synced to History", viewModel.uiState.value.importMessage)
        assertEquals(1, refreshCalls)
        assertFalse(viewModel.uiState.value.isImporting)
    }

    private fun summary() = HealthDiagnosticSummary(
        todaySteps = 5_000,
        todayDistanceKm = 3.5,
        todayTotalCaloriesKcal = 1_200.0,
        exerciseCount = 1,
        exerciseMinutes = 30,
        averageHeartRateBpm = 120,
        maximumHeartRateBpm = 155,
        averageSpeedKph = 7.5,
        sleepHours = 7.25,
        sourcePackages = listOf("com.nothing.smartcenter"),
    )

    private fun session() = HealthSessionImport(
        sourceRecordId = "record-1",
        activityType = "Running",
        startedAt = "2026-07-25T06:00:00Z",
        endedAt = "2026-07-25T06:30:00Z",
        durationMinutes = 30,
        distanceKm = 5.0,
        totalCaloriesKcal = 350.0,
        averageHeartRateBpm = 145,
        maximumHeartRateBpm = 170,
        averageSpeedKph = 10.0,
        dataOrigin = "com.nothing.smartcenter",
        sourceDevice = "Nothing Watch",
        lastModifiedAt = "2026-07-25T06:31:00Z",
    )
}

private class FakeHealthGateway(
    private val availability: HealthAvailability = HealthAvailability.AVAILABLE,
    private val granted: Set<String> = emptySet(),
    private val readResult: HealthReadResult = HealthReadResult.Failure("unused"),
    private val historyResult: HealthHistoryResult = HealthHistoryResult.Failure("unused"),
) : HealthGateway {
    var readCalls = 0

    override fun availability() = availability

    override suspend fun grantedPermissions() = granted

    override suspend fun readDiagnostic(now: Instant): HealthReadResult {
        readCalls += 1
        return readResult
    }


    override suspend fun readHistoricalSessions(now: Instant, days: Long): HealthHistoryResult {
        return historyResult
    }
}
