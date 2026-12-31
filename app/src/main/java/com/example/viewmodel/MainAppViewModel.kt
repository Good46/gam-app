package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExerciseCatalog
import com.example.data.FitnessCalculator
import com.example.data.FitnessRepository
import com.example.data.MealAnalysisResult
import com.example.data.NutritionAiRepository
import com.example.model.DayOfWeekKey
import com.example.model.DayType
import com.example.model.EquipmentItem
import com.example.model.Exercise
import com.example.model.ExperienceLevel
import com.example.model.FitnessGoal
import com.example.model.Gender
import com.example.model.MealFoodItem
import com.example.model.MealLog
import com.example.model.MealSource
import com.example.model.MealType
import com.example.model.PersonalRecord
import com.example.model.PlannedExercise
import com.example.model.StepLog
import com.example.model.UserProfile
import com.example.model.WeightEntry
import com.example.model.WorkoutDay
import com.example.model.WorkoutSession
import com.example.notifications.ReminderScheduler
import com.example.sensors.LiveStepState
import com.example.sensors.StepCounterManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Ready<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface AiNutritionUiState {
    data object Idle : AiNutritionUiState
    data object Loading : AiNutritionUiState
    data class Success(val result: MealAnalysisResult) : AiNutritionUiState
    data class Error(val message: String) : AiNutritionUiState
}

class MainAppViewModel(
    private val appContext: Context,
    private val userId: String,
    private val repository: FitnessRepository,
    private val nutritionAi: NutritionAiRepository,
    val stepCounterManager: StepCounterManager,
) : ViewModel() {

    private fun <T> Flow<T>.toSafeState(initial: DataState<T> = DataState.Loading): StateFlow<DataState<T>> =
        this.map<T, DataState<T>> { DataState.Ready(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                emit(DataState.Error(root.localizedMessage ?: "تعذر تحميل البيانات من السحابة"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = initial,
            )

    val profileState: StateFlow<DataState<UserProfile?>> = repository.observeProfile().toSafeState()
    val weightsState: StateFlow<List<WeightEntry>> = repository.observeWeightEntries()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val equipmentState: StateFlow<List<EquipmentItem>> = repository.observeEquipment()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val workoutDaysState: StateFlow<List<WorkoutDay>> = repository.observeWorkoutDays()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sessionsState: StateFlow<List<WorkoutSession>> = repository.observeWorkoutSessions()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val personalRecordsState: StateFlow<List<PersonalRecord>> = repository.observePersonalRecords()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mealLogsState: StateFlow<List<MealLog>> = repository.observeMealLogs()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stepLogsState: StateFlow<List<StepLog>> = repository.observeStepLogs()
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liveStepState: StateFlow<LiveStepState> = stepCounterManager.state

    private val _aiNutritionState = MutableStateFlow<AiNutritionUiState>(AiNutritionUiState.Idle)
    val aiNutritionState: StateFlow<AiNutritionUiState> = _aiNutritionState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var lastSyncedStepCount = -1

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun startStepTrackingIfEnabled() {
        val profile = (profileState.value as? DataState.Ready)?.data
        if (profile?.stepsEnabled == false) return
        stepCounterManager.startListening { steps ->
            syncTodaySteps(steps, manualOverride = false)
        }
    }

    fun syncTodaySteps(steps: Int, manualOverride: Boolean) {
        if (!manualOverride && steps == lastSyncedStepCount) return
        lastSyncedStepCount = steps
        viewModelScope.launch {
            val profile = (profileState.value as? DataState.Ready)?.data
            val goal = profile?.dailyStepGoal ?: 8000
            val stride = profile?.strideLengthMeters ?: 0.75
            val weight = profile?.weightKg ?: 70.0
            val dateKey = FitnessCalculator.todayDateKey()
            val log = StepLog(
                id = dateKey,
                userId = userId,
                dateKey = dateKey,
                steps = steps,
                goal = goal,
                distanceMeters = FitnessCalculator.calculateStepDistanceMeters(steps, stride),
                activeMinutes = FitnessCalculator.calculateStepActiveMinutes(steps),
                estimatedCalories = FitnessCalculator.calculateStepCalories(steps, weight),
                manualOverride = manualOverride,
            )
            repository.upsertStepLog(log)

            if (steps >= goal && (profile?.stepGoalNotifyEnabled != false)) {
                if (stepCounterManager.shouldSendGoalNotification()) {
                    ReminderScheduler.showStepGoalAchieved(appContext, steps)
                    stepCounterManager.markGoalNotificationSent()
                }
            }
        }
    }

    fun savePastDaySteps(dateKey: String, steps: Int) {
        viewModelScope.launch {
            val profile = (profileState.value as? DataState.Ready)?.data
            val goal = profile?.dailyStepGoal ?: 8000
            val stride = profile?.strideLengthMeters ?: 0.75
            val weight = profile?.weightKg ?: 70.0
            val res = repository.upsertStepLog(
                StepLog(
                    id = dateKey,
                    userId = userId,
                    dateKey = dateKey,
                    steps = steps,
                    goal = goal,
                    distanceMeters = FitnessCalculator.calculateStepDistanceMeters(steps, stride),
                    activeMinutes = FitnessCalculator.calculateStepActiveMinutes(steps),
                    estimatedCalories = FitnessCalculator.calculateStepCalories(steps, weight),
                    manualOverride = true,
                )
            )
            _statusMessage.value = if (res.isSuccess) "تم تحديث سجل الخطوات" else "تعذر حفظ الخطوات"
        }
    }

    fun completeOnboarding(
        name: String,
        age: Int,
        gender: Gender,
        heightCm: Int,
        weightKg: Double,
        goal: FitnessGoal,
        experience: ExperienceLevel,
        workoutDaysPerWeek: Int,
        dailyStepGoal: Int,
    ) {
        viewModelScope.launch {
            val newProfile = UserProfile(
                id = userId,
                userId = userId,
                name = name.trim(),
                age = age,
                gender = gender.name,
                heightCm = heightCm,
                weightKg = weightKg,
                goal = goal.name,
                experience = experience.name,
                workoutDaysPerWeek = workoutDaysPerWeek,
                dailyStepGoal = dailyStepGoal,
                onboardingCompleted = true,
            )
            val profileRes = repository.saveProfile(newProfile)
            if (profileRes.isFailure) {
                _statusMessage.value = "تعذر حفظ البيانات، تأكد من الاتصال وحاول مجدداً"
                return@launch
            }
            repository.addWeightEntry(weightKg, FitnessCalculator.todayDateKey(), "الوزن المبدئي")
            repository.seedDefaultEquipmentIfEmpty(equipmentState.value)

            val seededEquipment = ExerciseCatalog.defaultEquipmentSeed(userId)
            val generatedPlan = FitnessCalculator.generateWeeklyPlan(
                userId = userId,
                daysPerWeek = workoutDaysPerWeek,
                experience = experience,
                goal = goal,
                equipment = seededEquipment,
                catalog = ExerciseCatalog.allExercises,
            )
            repository.saveWeeklyPlan(generatedPlan)
        }
    }

    fun updateProfile(updated: UserProfile) {
        viewModelScope.launch {
            val res = repository.saveProfile(updated)
            ReminderScheduler.scheduleDailyReminder(
                appContext,
                updated.remindersEnabled,
                updated.reminderHour,
                updated.reminderMinute,
            )
            if (!updated.stepsEnabled) {
                stepCounterManager.stopListening()
            } else {
                startStepTrackingIfEnabled()
            }
            _statusMessage.value = if (res.isSuccess) "تم حفظ الإعدادات بنجاح" else "تعذر حفظ التغييرات"
        }
    }

    fun logBodyWeight(weightKg: Double, note: String?) {
        if (weightKg !in 20.0..300.0) {
            _statusMessage.value = "يرجى إدخال وزن صحيح بين 20 و 300 كجم"
            return
        }
        viewModelScope.launch {
            val res = repository.addWeightEntry(weightKg, FitnessCalculator.todayDateKey(), note)
            val profile = (profileState.value as? DataState.Ready)?.data
            if (profile != null) {
                repository.saveProfile(profile.copy(weightKg = weightKg))
            }
            _statusMessage.value = if (res.isSuccess) "تم تسجيل الوزن: ${FitnessCalculator.formatDecimal(weightKg)} كجم" else "فشل حفظ الوزن"
        }
    }

    fun deleteWeightEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteWeightEntry(entryId)
        }
    }

    fun saveEquipmentItem(item: EquipmentItem) {
        viewModelScope.launch {
            val res = repository.saveEquipment(item.copy(userId = userId))
            _statusMessage.value = if (res.isSuccess) "تم حفظ الأداة" else "تعذر حفظ الأداة"
        }
    }

    fun deleteEquipmentItem(id: String) {
        viewModelScope.launch {
            repository.deleteEquipment(id)
        }
    }

    fun generateAutoWeeklyPlan(daysPerWeek: Int, goal: FitnessGoal, experience: ExperienceLevel) {
        viewModelScope.launch {
            val eq = equipmentState.value.ifEmpty { ExerciseCatalog.defaultEquipmentSeed(userId) }
            val plan = FitnessCalculator.generateWeeklyPlan(
                userId = userId,
                daysPerWeek = daysPerWeek,
                experience = experience,
                goal = goal,
                equipment = eq,
                catalog = ExerciseCatalog.allExercises,
            )
            val res = repository.saveWeeklyPlan(plan)
            _statusMessage.value = if (res.isSuccess) "تم توليد جدول أسبوعي مناسب لأدواتك" else "تعذر توليد الجدول"
        }
    }

    fun saveWorkoutDay(day: WorkoutDay) {
        viewModelScope.launch {
            val res = repository.saveWorkoutDay(day.copy(userId = userId))
            _statusMessage.value = if (res.isSuccess) "تم تحديث جدول ${day.dayEnum.labelAr}" else "تعذر حفظ اليوم"
        }
    }

    fun addExerciseToDay(dayKey: DayOfWeekKey, exercise: Exercise) {
        viewModelScope.launch {
            val existing = workoutDaysState.value.firstOrNull { it.dayOfWeek == dayKey.name }
                ?: WorkoutDay(
                    id = dayKey.name,
                    userId = userId,
                    dayOfWeek = dayKey.name,
                    dayOrder = dayKey.order,
                    dayType = DayType.MIXED.name,
                    customTitle = "يوم مخصص",
                    exercises = emptyList(),
                )
            val usesWeight = exercise.equipmentRequired.any {
                it.name in listOf("DUMBBELL", "LIGHT_PLATES", "BARBELL")
            }
            val nextItem = PlannedExercise(
                exerciseId = exercise.id,
                sets = exercise.defaultSets,
                reps = exercise.defaultReps,
                weightKg = if (usesWeight) 3.0 else 0.0,
                restSeconds = exercise.defaultRestSeconds,
                tempo = exercise.tempo,
                order = existing.exercises.size,
                warmup = exercise.muscleGroup.name == "WARMUP",
                cooldown = exercise.muscleGroup.name == "COOLDOWN",
            )
            val updatedType = if (existing.dayTypeEnum == DayType.REST) DayType.MIXED.name else existing.dayType
            val updatedTitle = if (existing.dayTypeEnum == DayType.REST) exercise.muscleGroup.labelAr else existing.customTitle
            val res = repository.saveWorkoutDay(
                existing.copy(
                    dayType = updatedType,
                    customTitle = updatedTitle,
                    exercises = existing.exercises + nextItem,
                )
            )
            _statusMessage.value = if (res.isSuccess) {
                "تمت إضافة «${exercise.nameAr}» إلى ${dayKey.labelAr}"
            } else {
                "تعذر إضافة التمرين"
            }
        }
    }

    fun deleteWorkoutSession(sessionId: String) {
        viewModelScope.launch {
            val res = repository.deleteWorkoutSession(sessionId)
            _statusMessage.value = if (res.isSuccess) "تم حذف الجلسة" else "تعذر الحذف"
        }
    }

    fun repeatSessionToToday(session: WorkoutSession) {
        viewModelScope.launch {
            val todayKey = FitnessCalculator.currentDayOfWeekKey()
            val uniqueExercises = session.sets
                .groupBy { it.exerciseId }
                .values
                .mapIndexed { idx, group ->
                    val first = group.first()
                    PlannedExercise(
                        exerciseId = first.exerciseId,
                        sets = group.size,
                        reps = first.plannedReps,
                        weightKg = first.actualWeightKg,
                        restSeconds = 60,
                        tempo = "2-0-2",
                        order = idx,
                    )
                }
            val day = WorkoutDay(
                id = todayKey.name,
                userId = userId,
                dayOfWeek = todayKey.name,
                dayOrder = todayKey.order,
                dayType = DayType.MIXED.name,
                customTitle = session.dayTitle,
                exercises = uniqueExercises,
            )
            val res = repository.saveWorkoutDay(day)
            _statusMessage.value = if (res.isSuccess) "تم نسخ الجلسة إلى جدول اليوم (${todayKey.labelAr})" else "تعذر النسخ"
        }
    }

    fun analyzeMealByText(description: String) {
        if (description.isBlank()) {
            _aiNutritionState.value = AiNutritionUiState.Error("يرجى كتابة اسم الوجبة أو وصفها أولاً")
            return
        }
        viewModelScope.launch {
            _aiNutritionState.value = AiNutritionUiState.Loading
            try {
                val res = nutritionAi.analyzeByText(description.trim())
                _aiNutritionState.value = AiNutritionUiState.Success(res)
            } catch (e: TimeoutCancellationException) {
                _aiNutritionState.value = AiNutritionUiState.Error("انتهت مهلة التحليل. تأكد من الاتصال وحاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiNutritionState.value = AiNutritionUiState.Error(e.localizedMessage ?: "تعذر تحليل الوجبة حالياً")
            }
        }
    }

    fun analyzeMealByImage(bitmap: Bitmap, hint: String) {
        viewModelScope.launch {
            _aiNutritionState.value = AiNutritionUiState.Loading
            try {
                val res = nutritionAi.analyzeByImage(bitmap, hint)
                _aiNutritionState.value = AiNutritionUiState.Success(res)
            } catch (e: TimeoutCancellationException) {
                _aiNutritionState.value = AiNutritionUiState.Error("انتهت مهلة تحليل الصورة. جرب صورة أوضح أو وصفاً نصياً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiNutritionState.value = AiNutritionUiState.Error(e.localizedMessage ?: "تعذر تحليل الصورة حالياً")
            }
        }
    }

    fun resetAiNutritionState() {
        _aiNutritionState.value = AiNutritionUiState.Idle
    }

    fun saveMeal(mealType: MealType, source: MealSource, items: List<MealFoodItem>, existingId: String = "") {
        if (items.isEmpty()) {
            _statusMessage.value = "أضف عنصراً واحداً على الأقل"
            return
        }
        viewModelScope.launch {
            val meal = MealLog(
                id = existingId,
                userId = userId,
                dateKey = FitnessCalculator.todayDateKey(),
                mealType = mealType.name,
                timeText = FitnessCalculator.currentTimeText(),
                source = source.name,
                items = items,
                totalCalories = items.sumOf { it.calories },
                totalProtein = items.sumOf { it.protein },
                totalCarbs = items.sumOf { it.carbs },
                totalFat = items.sumOf { it.fat },
            )
            val res = repository.saveMealLog(meal)
            _statusMessage.value = if (res.isSuccess) "تم حفظ الوجبة في السجل" else "تعذر حفظ الوجبة"
        }
    }

    fun deleteMeal(mealId: String) {
        viewModelScope.launch {
            val res = repository.deleteMealLog(mealId)
            _statusMessage.value = if (res.isSuccess) "تم حذف الوجبة" else "تعذر حذف الوجبة"
        }
    }

    fun exportBackupJson(): String {
        val profile = (profileState.value as? DataState.Ready)?.data
        return repository.buildBackupJson(
            profile = profile,
            weights = weightsState.value,
            equipment = equipmentState.value,
            days = workoutDaysState.value,
            sessions = sessionsState.value,
            meals = mealLogsState.value,
            steps = stepLogsState.value,
        )
    }
}
