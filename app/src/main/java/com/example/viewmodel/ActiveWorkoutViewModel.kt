package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExerciseCatalog
import com.example.data.FitnessCalculator
import com.example.data.FitnessRepository
import com.example.data.OverloadSuggestion
import com.example.model.Exercise
import com.example.model.LoggedSet
import com.example.model.MuscleGroup
import com.example.model.PersonalRecord
import com.example.model.PlannedExercise
import com.example.model.WorkoutDay
import com.example.model.WorkoutSession
import com.example.notifications.WorkoutFeedbackManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ActiveSetRow(
    val setNumber: Int,
    val plannedReps: Int,
    val actualReps: Int,
    val plannedWeightKg: Double,
    val actualWeightKg: Double,
    val rpe: Int? = null,
    val rir: Int? = null,
    val completed: Boolean = false,
)

data class ActiveExerciseBlock(
    val planned: PlannedExercise,
    val exercise: Exercise,
    val sets: MutableList<ActiveSetRow>,
    val skippedReason: String? = null,
    val notes: String = "",
)

data class SessionSummaryData(
    val durationMinutes: Int,
    val exerciseCount: Int,
    val totalSets: Int,
    val totalVolumeKg: Double,
    val estimatedCaloriesBurned: Double,
    val overloadSuggestions: List<OverloadSuggestion>,
    val newPersonalRecords: List<String>,
)

data class ActiveWorkoutUiState(
    val active: Boolean = false,
    val dayId: String = "",
    val dayTitle: String = "",
    val blocks: List<ActiveExerciseBlock> = emptyList(),
    val currentBlockIndex: Int = 0,
    val startedAtMillis: Long = 0L,
    val elapsedSessionSeconds: Int = 0,
    val exerciseTimerSeconds: Int = 45,
    val exerciseTimerRunning: Boolean = false,
    val exerciseTimerCountUp: Boolean = false,
    val restTimerSeconds: Int = 0,
    val restTimerRunning: Boolean = false,
    val hideVisualDemo: Boolean = false,
    val safetyBannerDismissed: Boolean = false,
    val weightWarningMessage: String? = null,
    val restSkipWarningMessage: String? = null,
    val summary: SessionSummaryData? = null,
    val isSaving: Boolean = false,
) {
    val currentBlock: ActiveExerciseBlock? get() = blocks.getOrNull(currentBlockIndex)
    val totalVolumeKg: Double
        get() = blocks.sumOf { block ->
            block.sets.filter { it.completed }.sumOf { it.actualReps * it.actualWeightKg }
        }
    val completedSetsCount: Int
        get() = blocks.sumOf { block -> block.sets.count { it.completed } }
}

class ActiveWorkoutViewModel(
    private val userId: String,
    private val repository: FitnessRepository,
    private val feedbackManager: WorkoutFeedbackManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    private var sessionTickerJob: Job? = null
    private var exerciseTimerJob: Job? = null
    private var restTimerJob: Job? = null

    fun startFromDay(day: WorkoutDay) {
        val blocks = day.exercises.sortedBy { it.order }.mapNotNull { planned ->
            val ex = ExerciseCatalog.getById(planned.exerciseId) ?: return@mapNotNull null
            buildBlock(planned, ex)
        }
        launchSession(day.id.ifBlank { day.dayOfWeek }, day.customTitle, blocks)
    }

    fun startSingleExercise(exercise: Exercise) {
        val usesWeight = exercise.equipmentRequired.any {
            it.name in listOf("DUMBBELL", "LIGHT_PLATES", "BARBELL")
        }
        val planned = PlannedExercise(
            exerciseId = exercise.id,
            sets = exercise.defaultSets,
            reps = exercise.defaultReps,
            weightKg = if (usesWeight) 3.0 else 0.0,
            restSeconds = exercise.defaultRestSeconds,
            tempo = exercise.tempo,
            order = 0,
            warmup = exercise.muscleGroup == MuscleGroup.WARMUP,
            cooldown = exercise.muscleGroup == MuscleGroup.COOLDOWN,
        )
        launchSession("SINGLE_${exercise.id}", exercise.nameAr, listOf(buildBlock(planned, exercise)))
    }

    private fun buildBlock(planned: PlannedExercise, ex: Exercise): ActiveExerciseBlock {
        val rows = (1..planned.sets.coerceAtLeast(1)).map { num ->
            ActiveSetRow(
                setNumber = num,
                plannedReps = planned.reps,
                actualReps = planned.reps,
                plannedWeightKg = planned.weightKg,
                actualWeightKg = planned.weightKg,
            )
        }.toMutableList()
        return ActiveExerciseBlock(planned = planned, exercise = ex, sets = rows)
    }

    private fun launchSession(dayId: String, title: String, blocks: List<ActiveExerciseBlock>) {
        stopAllTimers()
        _uiState.value = ActiveWorkoutUiState(
            active = true,
            dayId = dayId,
            dayTitle = title,
            blocks = blocks,
            currentBlockIndex = 0,
            startedAtMillis = System.currentTimeMillis(),
            exerciseTimerSeconds = if (blocks.firstOrNull()?.planned?.warmup == true) 35 else 45,
        )
        startSessionTicker()
    }

    private fun startSessionTicker() {
        sessionTickerJob?.cancel()
        sessionTickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { it.copy(elapsedSessionSeconds = it.elapsedSessionSeconds + 1) }
            }
        }
    }

    fun selectBlock(index: Int) {
        if (index in _uiState.value.blocks.indices) {
            _uiState.update { it.copy(currentBlockIndex = index, weightWarningMessage = null) }
        }
    }

    fun skipCurrentWarmupOrCooldown() {
        val state = _uiState.value
        val cur = state.currentBlock ?: return
        if (!cur.planned.warmup && !cur.planned.cooldown) return
        val nextIdx = (state.currentBlockIndex + 1).coerceAtMost(state.blocks.lastIndex)
        skipBlock(state.currentBlockIndex, "تم التخطي")
        if (nextIdx != state.currentBlockIndex) {
            selectBlock(nextIdx)
        }
    }

    fun toggleHideVisualDemo() {
        _uiState.update { it.copy(hideVisualDemo = !it.hideVisualDemo) }
    }

    fun dismissSafetyBanner() {
        _uiState.update { it.copy(safetyBannerDismissed = true) }
    }

    fun dismissWarnings() {
        _uiState.update { it.copy(weightWarningMessage = null, restSkipWarningMessage = null) }
    }

    // --- Exercise Timer ---
    fun toggleExerciseTimer() {
        val running = _uiState.value.exerciseTimerRunning
        if (running) {
            exerciseTimerJob?.cancel()
            _uiState.update { it.copy(exerciseTimerRunning = false) }
        } else {
            _uiState.update { it.copy(exerciseTimerRunning = true) }
            exerciseTimerJob?.cancel()
            exerciseTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    val cur = _uiState.value
                    if (cur.exerciseTimerCountUp) {
                        _uiState.update { it.copy(exerciseTimerSeconds = it.exerciseTimerSeconds + 1) }
                    } else {
                        if (cur.exerciseTimerSeconds <= 1) {
                            _uiState.update { it.copy(exerciseTimerSeconds = 0, exerciseTimerRunning = false) }
                            feedbackManager.playTimerFinishedCue()
                            break
                        } else {
                            _uiState.update { it.copy(exerciseTimerSeconds = it.exerciseTimerSeconds - 1) }
                        }
                    }
                }
            }
        }
    }

    fun resetExerciseTimer(seconds: Int = 45) {
        exerciseTimerJob?.cancel()
        _uiState.update {
            it.copy(
                exerciseTimerSeconds = if (it.exerciseTimerCountUp) 0 else seconds,
                exerciseTimerRunning = false,
            )
        }
    }

    fun toggleExerciseTimerMode() {
        exerciseTimerJob?.cancel()
        _uiState.update {
            val nextCountUp = !it.exerciseTimerCountUp
            it.copy(
                exerciseTimerCountUp = nextCountUp,
                exerciseTimerSeconds = if (nextCountUp) 0 else 45,
                exerciseTimerRunning = false,
            )
        }
    }

    // --- Rest Timer ---
    fun startRestTimer(seconds: Int) {
        restTimerJob?.cancel()
        _uiState.update { it.copy(restTimerSeconds = seconds.coerceAtLeast(5), restTimerRunning = true) }
        restTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _uiState.value.restTimerSeconds
                if (cur <= 1) {
                    _uiState.update { it.copy(restTimerSeconds = 0, restTimerRunning = false) }
                    feedbackManager.playTimerFinishedCue()
                    break
                } else {
                    _uiState.update { it.copy(restTimerSeconds = cur - 1) }
                }
            }
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        _uiState.update {
            val next = (it.restTimerSeconds + deltaSeconds).coerceAtLeast(0)
            it.copy(restTimerSeconds = next, restTimerRunning = next > 0 && it.restTimerRunning)
        }
    }

    fun skipRestTimer() {
        val remaining = _uiState.value.restTimerSeconds
        restTimerJob?.cancel()
        _uiState.update {
            it.copy(
                restTimerSeconds = 0,
                restTimerRunning = false,
                restSkipWarningMessage = if (remaining > 15) {
                    "تنبيه: تخطي الراحة قد يقلل جودة الأداء في المجموعة التالية."
                } else null,
            )
        }
    }

    // --- Set Logging ---
    fun updateSetValues(
        blockIndex: Int,
        setIndex: Int,
        reps: Int? = null,
        weightKg: Double? = null,
        rpe: Int? = null,
        rir: Int? = null,
        existingPr: PersonalRecord? = null,
    ) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val block = blocks.getOrNull(blockIndex) ?: return@update state
            val sets = block.sets.toMutableList()
            val row = sets.getOrNull(setIndex) ?: return@update state
            val newWeight = weightKg ?: row.actualWeightKg
            val warn = if (
                weightKg != null &&
                ((existingPr != null && existingPr.maxWeightKg > 0 && newWeight > existingPr.maxWeightKg * 1.25) ||
                    (row.plannedWeightKg > 0 && newWeight > row.plannedWeightKg * 1.4))
            ) {
                "تنبيه أمان: الوزن المختار (${FitnessCalculator.formatDecimal(newWeight)} كجم) أعلى من المعتاد، تأكد من سلامة الأداء."
            } else {
                state.weightWarningMessage
            }

            sets[setIndex] = row.copy(
                actualReps = reps ?: row.actualReps,
                actualWeightKg = newWeight,
                rpe = rpe ?: row.rpe,
                rir = rir ?: row.rir,
            )
            blocks[blockIndex] = block.copy(sets = sets)
            state.copy(blocks = blocks, weightWarningMessage = warn)
        }
    }

    fun completeSet(blockIndex: Int, setIndex: Int) {
        val state = _uiState.value
        val blocks = state.blocks.toMutableList()
        val block = blocks.getOrNull(blockIndex) ?: return
        val sets = block.sets.toMutableList()
        val row = sets.getOrNull(setIndex) ?: return
        val nextCompleted = !row.completed
        sets[setIndex] = row.copy(completed = nextCompleted)
        blocks[blockIndex] = block.copy(sets = sets)
        _uiState.value = state.copy(blocks = blocks)

        if (nextCompleted) {
            feedbackManager.vibrate(70L)
            startRestTimer(block.planned.restSeconds)
        }
    }

    fun addExtraSet(blockIndex: Int) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val block = blocks.getOrNull(blockIndex) ?: return@update state
            val sets = block.sets.toMutableList()
            val last = sets.lastOrNull()
            sets.add(
                ActiveSetRow(
                    setNumber = sets.size + 1,
                    plannedReps = last?.plannedReps ?: block.planned.reps,
                    actualReps = last?.actualReps ?: block.planned.reps,
                    plannedWeightKg = last?.plannedWeightKg ?: block.planned.weightKg,
                    actualWeightKg = last?.actualWeightKg ?: block.planned.weightKg,
                )
            )
            blocks[blockIndex] = block.copy(sets = sets)
            state.copy(blocks = blocks)
        }
    }

    fun updateBlockNotes(blockIndex: Int, notes: String) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val block = blocks.getOrNull(blockIndex) ?: return@update state
            blocks[blockIndex] = block.copy(notes = notes)
            state.copy(blocks = blocks)
        }
    }

    fun skipBlock(blockIndex: Int, reason: String) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val block = blocks.getOrNull(blockIndex) ?: return@update state
            blocks[blockIndex] = block.copy(skippedReason = reason.ifBlank { "تم التخطي" })
            val nextIdx = (blockIndex + 1).coerceAtMost(blocks.lastIndex)
            state.copy(blocks = blocks, currentBlockIndex = nextIdx)
        }
    }

    fun finishWorkout(
        userWeightKg: Double,
        existingRecords: List<PersonalRecord>,
        onFinished: () -> Unit,
    ) {
        val state = _uiState.value
        if (state.isSaving) return
        stopAllTimers()
        _uiState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val endMillis = System.currentTimeMillis()
            val durationMin = (state.elapsedSessionSeconds / 60).coerceAtLeast(1)
            val completedLoggedSets = mutableListOf<LoggedSet>()
            val allLoggedSets = mutableListOf<LoggedSet>()

            state.blocks.forEach { block ->
                if (block.skippedReason != null) {
                    allLoggedSets.add(
                        LoggedSet(
                            exerciseId = block.exercise.id,
                            exerciseNameAr = block.exercise.nameAr,
                            muscleGroup = block.exercise.muscleGroup.name,
                            setNumber = 1,
                            plannedReps = block.planned.reps,
                            actualReps = 0,
                            plannedWeightKg = block.planned.weightKg,
                            actualWeightKg = 0.0,
                            completed = false,
                            skippedReason = block.skippedReason,
                            notes = block.notes.takeIf { it.isNotBlank() },
                        )
                    )
                } else {
                    block.sets.forEach { row ->
                        val logged = LoggedSet(
                            exerciseId = block.exercise.id,
                            exerciseNameAr = block.exercise.nameAr,
                            muscleGroup = block.exercise.muscleGroup.name,
                            setNumber = row.setNumber,
                            plannedReps = row.plannedReps,
                            actualReps = row.actualReps,
                            plannedWeightKg = row.plannedWeightKg,
                            actualWeightKg = row.actualWeightKg,
                            rpe = row.rpe,
                            rir = row.rir,
                            completed = row.completed,
                            notes = block.notes.takeIf { it.isNotBlank() },
                        )
                        allLoggedSets.add(logged)
                        if (row.completed) completedLoggedSets.add(logged)
                    }
                }
            }

            val totalVolume = completedLoggedSets.sumOf { it.actualReps * it.actualWeightKg }
            val avgMet = state.blocks
                .filter { it.skippedReason == null }
                .map { it.exercise.muscleGroup.metValue }
                .average()
                .let { if (it.isNaN()) 4.5 else it }
            val rpes = completedLoggedSets.mapNotNull { it.rpe }
            val avgRpe = if (rpes.isNotEmpty()) rpes.average() else null
            val caloriesBurned = FitnessCalculator.calculateWorkoutCalories(
                weightKg = userWeightKg,
                durationMinutes = durationMin,
                averageMet = avgMet,
                averageRpe = avgRpe,
            )

            val dateKey = FitnessCalculator.todayDateKey()
            val session = WorkoutSession(
                userId = userId,
                dayId = state.dayId,
                dayTitle = state.dayTitle,
                dateKey = dateKey,
                startedAtMillis = state.startedAtMillis,
                endedAtMillis = endMillis,
                durationMinutes = durationMin,
                totalVolumeKg = totalVolume,
                totalSets = completedLoggedSets.size,
                exerciseCount = state.blocks.count { it.skippedReason == null && it.sets.any { s -> s.completed } },
                estimatedCaloriesBurned = caloriesBurned.roundToInt().toDouble(),
                sets = allLoggedSets,
            )

            repository.saveWorkoutSession(session)

            // Update Personal Records & compute Progressive Overload Suggestions
            val recordMap = existingRecords.associateBy { it.exerciseId }
            val suggestions = mutableListOf<OverloadSuggestion>()
            val newPrNames = mutableListOf<String>()

            state.blocks.filter { !it.planned.warmup && !it.planned.cooldown && it.skippedReason == null }
                .forEach { block ->
                    val doneSets = block.sets.filter { it.completed }
                    if (doneSets.isEmpty()) return@forEach

                    val allPlannedHit = doneSets.size >= block.planned.sets &&
                        doneSets.all { it.actualReps >= it.plannedReps }
                    val maxW = doneSets.maxOf { it.actualWeightKg }
                    val maxR = doneSets.maxOf { it.actualReps }
                    val vol = doneSets.sumOf { it.actualReps * it.actualWeightKg }
                    val prev = recordMap[block.exercise.id]
                    val nextStreak = if (allPlannedHit) (prev?.consecutiveSuccessSessions ?: 0) + 1 else 0

                    if (prev == null || maxW > prev.maxWeightKg || (maxW == prev.maxWeightKg && maxR > prev.bestReps)) {
                        newPrNames.add(block.exercise.nameAr)
                    }

                    val updatedPr = PersonalRecord(
                        id = block.exercise.id,
                        userId = userId,
                        exerciseId = block.exercise.id,
                        exerciseNameAr = block.exercise.nameAr,
                        maxWeightKg = maxOf(maxW, prev?.maxWeightKg ?: 0.0),
                        bestReps = maxOf(maxR, prev?.bestReps ?: 0),
                        bestVolumeKg = maxOf(vol, prev?.bestVolumeKg ?: 0.0),
                        consecutiveSuccessSessions = nextStreak,
                        dateKey = dateKey,
                    )
                    repository.upsertPersonalRecord(updatedPr)

                    FitnessCalculator.buildOverloadSuggestion(
                        exercise = block.exercise,
                        record = updatedPr,
                        lastUsedWeightKg = maxW,
                        lastReps = maxR,
                    )?.let { suggestions.add(it) }
                }

            _uiState.update {
                it.copy(
                    isSaving = false,
                    summary = SessionSummaryData(
                        durationMinutes = durationMin,
                        exerciseCount = session.exerciseCount,
                        totalSets = session.totalSets,
                        totalVolumeKg = totalVolume,
                        estimatedCaloriesBurned = session.estimatedCaloriesBurned,
                        overloadSuggestions = suggestions,
                        newPersonalRecords = newPrNames,
                    ),
                )
            }
            onFinished()
        }
    }

    fun clearSession() {
        stopAllTimers()
        _uiState.value = ActiveWorkoutUiState()
    }

    private fun stopAllTimers() {
        sessionTickerJob?.cancel()
        exerciseTimerJob?.cancel()
        restTimerJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        stopAllTimers()
    }
}
