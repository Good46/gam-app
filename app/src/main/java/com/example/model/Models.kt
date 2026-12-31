package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val age: Int = 28,
    val gender: String = Gender.MALE.name,
    val heightCm: Int = 175,
    val weightKg: Double = 0.0,
    val goal: String = FitnessGoal.GENERAL_FITNESS.name,
    val experience: String = ExperienceLevel.BEGINNER.name,
    val workoutDaysPerWeek: Int = 4,
    val dailyStepGoal: Int = 8000,
    val strideLengthMeters: Double = 0.75,
    val stepsEnabled: Boolean = true,
    val stepGoalNotifyEnabled: Boolean = true,
    val addWorkoutCaloriesToDaily: Boolean = true,
    val addStepCaloriesToDaily: Boolean = true,
    val reduceMotion: Boolean = false,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val onboardingCompleted: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val genderEnum: Gender get() = Gender.fromName(gender)
    val goalEnum: FitnessGoal get() = FitnessGoal.fromName(goal)
    val experienceEnum: ExperienceLevel get() = ExperienceLevel.fromName(experience)
}

@Keep
@IgnoreExtraProperties
data class WeightEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weightKg: Double = 0.0,
    val dateKey: String = "",
    val note: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EquipmentItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nameAr: String = "",
    val category: String = EquipmentCategory.WEIGHTS.name,
    val weightKg: Double? = null,
    val available: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val categoryEnum: EquipmentCategory get() = EquipmentCategory.fromName(category)
}

@Keep
@IgnoreExtraProperties
data class PlannedExercise(
    val exerciseId: String = "",
    val sets: Int = 3,
    val reps: Int = 12,
    val weightKg: Double = 0.0,
    val restSeconds: Int = 60,
    val tempo: String = "2-0-2",
    val order: Int = 0,
    val warmup: Boolean = false,
    val cooldown: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class WorkoutDay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: String = DayOfWeekKey.SAT.name,
    val dayOrder: Int = 0,
    val dayType: String = DayType.REST.name,
    val customTitle: String = DayType.REST.labelAr,
    val exercises: List<PlannedExercise> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val dayEnum: DayOfWeekKey get() = DayOfWeekKey.fromName(dayOfWeek)
    val dayTypeEnum: DayType get() = DayType.fromName(dayType)
}

@Keep
@IgnoreExtraProperties
data class LoggedSet(
    val exerciseId: String = "",
    val exerciseNameAr: String = "",
    val muscleGroup: String = MuscleGroup.LEGS.name,
    val setNumber: Int = 1,
    val plannedReps: Int = 12,
    val actualReps: Int = 12,
    val plannedWeightKg: Double = 0.0,
    val actualWeightKg: Double = 0.0,
    val rpe: Int? = null,
    val rir: Int? = null,
    val completed: Boolean = true,
    val skippedReason: String? = null,
    val notes: String? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkoutSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayId: String = "",
    val dayTitle: String = "",
    val dateKey: String = "",
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val durationMinutes: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val totalSets: Int = 0,
    val exerciseCount: Int = 0,
    val estimatedCaloriesBurned: Double = 0.0,
    val notes: String? = null,
    val sets: List<LoggedSet> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PersonalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val exerciseId: String = "",
    val exerciseNameAr: String = "",
    val maxWeightKg: Double = 0.0,
    val bestReps: Int = 0,
    val bestVolumeKg: Double = 0.0,
    val consecutiveSuccessSessions: Int = 0,
    val dateKey: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MealFoodItem(
    val name: String = "",
    val quantity: Double = 100.0,
    val unit: String = "جم",
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val confidence: Double = 1.0,
)

@Keep
@IgnoreExtraProperties
data class MealLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val mealType: String = MealType.LUNCH.name,
    val timeText: String = "",
    val source: String = MealSource.MANUAL.name,
    val items: List<MealFoodItem> = emptyList(),
    val totalCalories: Double = 0.0,
    val totalProtein: Double = 0.0,
    val totalCarbs: Double = 0.0,
    val totalFat: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val mealTypeEnum: MealType get() = MealType.fromName(mealType)
    val sourceEnum: MealSource get() = MealSource.fromName(source)
}

@Keep
@IgnoreExtraProperties
data class StepLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val steps: Int = 0,
    val goal: Int = 8000,
    val distanceMeters: Double = 0.0,
    val activeMinutes: Int = 0,
    val estimatedCalories: Double = 0.0,
    val manualOverride: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

/**
 * Full Exercise schema including Section 20 visual demonstration fields.
 */
data class Exercise(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val muscleGroup: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val equipmentRequired: List<EquipmentTag> = listOf(EquipmentTag.BODYWEIGHT),
    val difficulty: DifficultyLevel = DifficultyLevel.BEGINNER,
    val exerciseType: ExerciseType = ExerciseType.STRENGTH,
    val movementPattern: MovementPattern = MovementPattern.ISOLATION,
    val steps: List<String>,
    val breathing: String,
    val formCues: List<String>,
    val commonMistakes: List<String>,
    val safetyNotes: List<String>,
    val defaultSets: Int = 3,
    val defaultReps: Int = 12,
    val defaultRestSeconds: Int = 60,
    val tempo: String = "2-0-2",
    val alternatives: List<String> = emptyList(),
    val progressionNotes: String,
    val regressionNotes: String,
    // Section 20: Visual Demonstration fields
    val animationKey: ExerciseAnimationKey,
    val gifUrl: String? = null,
    val gifLocalPath: String? = null,
    val videoUrl: String? = null,
    val videoLocalPath: String? = null,
    val muscleMapUrl: String? = null,
    val startEndImageUrl: String? = null,
    val demoAngles: List<DemoAngle> = listOf(DemoAngle.SIDE, DemoAngle.FRONT, DemoAngle.START_END),
    val demoDurationSeconds: Int = 3,
    val demoSource: String = "رسوم حركية مدمجة (تعمل دون إنترنت)",
    val demoLicense: String = "محتوى أصلي مدمج داخل التطبيق",
    val hasVisualDemo: Boolean = true,
    val altTextAr: String = "عرض مرئي متحرك يوضح طريقة أداء تمرين $nameAr",
)
