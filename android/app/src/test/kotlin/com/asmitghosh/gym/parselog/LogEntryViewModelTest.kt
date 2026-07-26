package com.asmitghosh.gym.parselog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import com.asmitghosh.gym.data.GymResult
import com.asmitghosh.gym.data.SavedWorkout
import com.asmitghosh.gym.data.SavedSet
import com.asmitghosh.gym.data.TimelineEntry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogEntryViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `blank input shows validation without calling parser`() = runTest {
        var calls = 0
        val viewModel = createViewModel {
            calls += 1
            ParseLogResult.Success(workoutResult())
        }

        viewModel.onParseClicked()

        assertEquals("Enter a workout or meal first", viewModel.uiState.value.errorMessage)
        assertEquals(0, calls)
    }

    @Test
    fun `successful parse captures current fields and exposes result`() = runTest {
        var capturedRequest: ParseLogRequest? = null
        val parsed = workoutResult()
        val viewModel = createViewModel { request ->
            capturedRequest = request
            ParseLogResult.Success(parsed)
        }
        viewModel.onLogTypeChange(LogType.MEAL)
        viewModel.onDateChange("2026-07-25")
        viewModel.onRawTextChange("dal and rice")

        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(ParseLogRequest(LogType.MEAL, "dal and rice", "2026-07-25"), capturedRequest)
        assertEquals(parsed, viewModel.uiState.value.parseResult)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `failed parse keeps raw text and enables retry`() = runTest {
        var calls = 0
        val viewModel = createViewModel {
            calls += 1
            if (calls == 1) ParseLogResult.Failure("Network error: offline")
            else ParseLogResult.Success(workoutResult())
        }
        viewModel.onRawTextChange("bench 4x8 70kg")

        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("bench 4x8 70kg", viewModel.uiState.value.rawText)
        assertEquals("Network error: offline", viewModel.uiState.value.errorMessage)

        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, calls)
        assertTrue(viewModel.uiState.value.parseResult is ParseResult.Workout)
    }

    @Test
    fun `discard keeps text while confirm clears it`() = runTest {
        val viewModel = createViewModel { ParseLogResult.Success(workoutResult()) }
        viewModel.onRawTextChange("bench 4x8 70kg")
        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.onDiscardResult()
        assertNull(viewModel.uiState.value.parseResult)
        assertEquals("bench 4x8 70kg", viewModel.uiState.value.rawText)

        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.onConfirmResult()
        assertTrue(viewModel.uiState.value.isSaving)
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.parseResult)
        assertEquals("", viewModel.uiState.value.rawText)
        assertTrue(viewModel.uiState.value.confirmed)
    }

    @Test
    fun `failed save keeps parsed result and raw text for retry`() = runTest {
        val viewModel = LogEntryViewModel(
            parseLogService = ParseLogService { ParseLogResult.Success(workoutResult()) },
            parsedLogRepository = ParsedLogRepository {
                SaveParsedLogResult.Failure("Network error: offline")
            },
            initialDate = "2026-07-26",
        )
        viewModel.onRawTextChange("bench 4x8 70kg")
        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.onConfirmResult()
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.parseResult is ParseResult.Workout)
        assertEquals("bench 4x8 70kg", viewModel.uiState.value.rawText)
        assertEquals("Network error: offline", viewModel.uiState.value.saveErrorMessage)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `manual workout creates editable uncertain row`() = runTest {
        val viewModel = createViewModel { ParseLogResult.Failure("offline") }
        viewModel.onRawTextChange("manual workout")

        viewModel.onManualEntry()

        val result = viewModel.uiState.value.parseResult as ParseResult.Workout
        assertEquals(1, result.sets.size)
        assertEquals(Confidence.UNCERTAIN, result.sets.single().confidence)
    }

    @Test
    fun `editing a saved entry updates instead of inserting`() = runTest {
        var updateCalls = 0
        var saveCalls = 0
        val viewModel = LogEntryViewModel(
            parseLogService = ParseLogService { ParseLogResult.Success(workoutResult()) },
            parsedLogRepository = ParsedLogRepository {
                saveCalls += 1
                SaveParsedLogResult.Success("new")
            },
            updateLog = {
                updateCalls += 1
                GymResult.Success(Unit)
            },
            initialDate = "2026-07-26",
        )
        val saved = SavedWorkout(
            id = "existing",
            performedOn = "2026-07-25",
            rawText = "bench",
            notes = null,
            createdAt = "2026-07-25T18:00:00Z",
            sets = listOf(SavedSet("Bench", 70.0, 8, null, Confidence.CONFIDENT)),
        )

        viewModel.editSavedEntry(TimelineEntry.Workout(saved))
        viewModel.onConfirmResult()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, updateCalls)
        assertEquals(0, saveCalls)
        assertTrue(viewModel.uiState.value.confirmed)
    }

    @Test
    fun `structured workout opens editable set without calling parser`() = runTest {
        var parseCalls = 0
        val viewModel = createViewModel {
            parseCalls += 1
            ParseLogResult.Failure("unused")
        }

        viewModel.onStructuredWorkout()

        val workout = viewModel.uiState.value.parseResult as ParseResult.Workout
        assertEquals(1, workout.sets.size)
        assertEquals("Structured workout", viewModel.uiState.value.rawText)
        assertEquals(0, parseCalls)
    }

    private fun createViewModel(
        result: suspend (ParseLogRequest) -> ParseLogResult,
    ): LogEntryViewModel {
        return LogEntryViewModel(
            parseLogService = ParseLogService(result),
            parsedLogRepository = ParsedLogRepository {
                SaveParsedLogResult.Success("saved-id")
            },
            initialDate = "2026-07-26",
        )
    }

    private fun workoutResult(): ParseResult.Workout {
        return ParseResult.Workout(
            sets = listOf(ParsedSet("Bench press", 70.0, 8, null, Confidence.CONFIDENT)),
            notes = null,
        )
    }
}
