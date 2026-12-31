package com.example.data

import com.example.model.DayOfWeekKey
import com.example.model.DayType
import com.example.model.EquipmentCategory
import com.example.model.EquipmentItem
import com.example.model.EquipmentTag
import com.example.model.Exercise
import com.example.model.ExperienceLevel
import com.example.model.FitnessGoal
import com.example.model.Gender
import com.example.model.MuscleGroup
import com.example.model.PersonalRecord
import com.example.model.PlannedExercise
import com.example.model.UserProfile
import com.example.model.WorkoutDay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class NutritionTargets(
    val bmr: Int,
    val tdee: Int,
    val targetCalories: Int,
    val suggestedProteinGrams: Int,
    val suggestedCarbsGrams: Int,
    val suggestedFatGrams: Int,
)

data class OverloadSuggestion(
    val exerciseId: String,
    val exerciseNameAr: String,
    val messageAr: String,
    val suggestedWeightKg: Double,
    val suggestedReps: Int,
)

object FitnessCalculator {

    private val dateKeyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFormatter = SimpleDateFormat("HH:mm", Locale.US)

    fun todayDateKey(): String = dateKeyFormatter.format(Date())

    fun currentTimeText(): String = timeFormatter.format(Date())

    fun formatDateArabic(dateKey: String): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val months = listOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
        )
        val monthIdx = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12) - 1
        val day = parts[2].toIntOrNull() ?: 1
        return "$day ${months[monthIdx]} ${parts[0]}"
    }

    fun currentDayOfWeekKey(): DayOfWeekKey {
        val cal = java.util.Calendar.getInstance()
        return when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.SATURDAY -> DayOfWeekKey.SAT
            java.util.Calendar.SUNDAY -> DayOfWeekKey.SUN
            java.util.Calendar.MONDAY -> DayOfWeekKey.MON
            java.util.Calendar.TUESDAY -> DayOfWeekKey.TUE
            java.util.Calendar.WEDNESDAY -> DayOfWeekKey.WED
            java.util.Calendar.THURSDAY -> DayOfWeekKey.THU
            java.util.Calendar.FRIDAY -> DayOfWeekKey.FRI
            else -> DayOfWeekKey.SAT
        }
    }

    fun calculateNutritionTargets(profile: UserProfile): NutritionTargets {
        val weight = profile.weightKg.coerceIn(20.0, 300.0)
        val height = profile.heightCm.coerceIn(100, 250)
        val age = profile.age.coerceIn(10, 100)

        // Mifflin-St Jeor equation
        val genderOffset = if (profile.genderEnum == Gender.MALE) 5.0 else -161.0
        val bmr = ((10.0 * weight) + (6.25 * height) - (5.0 * age) + genderOffset).roundToInt().coerceAtLeast(900)
        val tdee = (bmr * profile.experienceEnum.activityFactor).roundToInt()
        val targetCalories = (tdee * profile.goalEnum.calorieMultiplier).roundToInt().coerceAtLeast(1200)

        val protein = (weight * profile.goalEnum.proteinPerKg).roundToInt()
        val fat = ((targetCalories * 0.25) / 9.0).roundToInt()
        val remainingCals = (targetCalories - (protein * 4) - (fat * 9)).coerceAtLeast(100)
        val carbs = (remainingCals / 4.0).roundToInt()

        return NutritionTargets(
            bmr = bmr,
            tdee = tdee,
            targetCalories = targetCalories,
            suggestedProteinGrams = protein,
            suggestedCarbsGrams = carbs,
            suggestedFatGrams = fat,
        )
    }

    fun calculateStepDistanceMeters(steps: Int, strideMeters: Double = 0.75): Double =
        (steps.coerceAtLeast(0) * strideMeters.coerceIn(0.3, 1.5))

    fun calculateStepCalories(steps: Int, weightKg: Double): Double {
        val w = if (weightKg > 0) weightKg else 70.0
        return steps.coerceAtLeast(0) * 0.04 * (w / 70.0)
    }

    fun calculateStepActiveMinutes(steps: Int): Int =
        (steps.coerceAtLeast(0) / 100.0).roundToInt()

    fun calculateWorkoutCalories(
        weightKg: Double,
        durationMinutes: Int,
        averageMet: Double,
        averageRpe: Double? = null,
    ): Double {
        val w = if (weightKg > 0) weightKg else 70.0
        val intensityBonus = if (averageRpe != null) (averageRpe / 10.0) * 1.2 else 1.0
        val hours = durationMinutes.coerceAtLeast(1) / 60.0
        return (averageMet * intensityBonus.coerceIn(0.8, 1.3) * w * hours)
    }

    fun roundWeightStep(weightKg: Double): Double =
        (weightKg * 2.0).roundToInt() / 2.0

    fun buildOverloadSuggestion(
        exercise: Exercise,
        record: PersonalRecord?,
        lastUsedWeightKg: Double,
        lastReps: Int,
    ): OverloadSuggestion? {
        if (record == null || record.consecutiveSuccessSessions < 2) return null
        val nextWeight = if (lastUsedWeightKg > 0.0) {
            val increased = lastUsedWeightKg * 1.05
            val rounded = roundWeightStep(increased).coerceAtLeast(lastUsedWeightKg + 0.5)
            rounded
        } else {
            0.0
        }
        val nextReps = if (lastUsedWeightKg <= 0.0) lastReps + 1 else lastReps
        val message = if (nextWeight > lastUsedWeightKg) {
            "أداء ممتاز! جرب زيادة الوزن إلى ${formatDecimal(nextWeight)} كجم في ${exercise.nameAr} المرة القادمة."
        } else {
            "أداء ممتاز! جرب زيادة التكرارات إلى $nextReps تكراراً في ${exercise.nameAr} المرة القادمة."
        }
        return OverloadSuggestion(
            exerciseId = exercise.id,
            exerciseNameAr = exercise.nameAr,
            messageAr = message,
            suggestedWeightKg = nextWeight,
            suggestedReps = nextReps,
        )
    }

    fun formatDecimal(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    /**
     * Generates a complete Saturday-Friday weekly plan matching user days, equipment, goal & experience.
     */
    fun generateWeeklyPlan(
        userId: String,
        daysPerWeek: Int,
        experience: ExperienceLevel,
        goal: FitnessGoal,
        equipment: List<EquipmentItem>,
        catalog: List<Exercise>,
    ): List<WorkoutDay> {
        val availableTags = deriveEquipmentTags(equipment)
        val maxDumbbellKg = equipment
            .filter { it.available && it.categoryEnum == EquipmentCategory.WEIGHTS }
            .mapNotNull { it.weightKg }
            .maxOrNull() ?: 5.0

        val splitByDayOrder: Map<Int, Pair<DayType, List<MuscleGroup>>> = when (daysPerWeek.coerceIn(1, 7)) {
            1 -> mapOf(0 to (DayType.MIXED to listOf(MuscleGroup.LEGS, MuscleGroup.CHEST, MuscleGroup.BACK)))
            2 -> mapOf(
                0 to (DayType.LEGS to listOf(MuscleGroup.LEGS, MuscleGroup.ABS)),
                3 to (DayType.MIXED to listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS)),
            )
            3 -> mapOf(
                0 to (DayType.LEGS to listOf(MuscleGroup.LEGS)),
                2 to (DayType.CHEST to listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS)),
                4 to (DayType.BACK to listOf(MuscleGroup.BACK, MuscleGroup.BICEPS)),
            )
            4 -> mapOf(
                0 to (DayType.LEGS to listOf(MuscleGroup.LEGS)),
                1 to (DayType.CHEST to listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS)),
                3 to (DayType.BACK to listOf(MuscleGroup.BACK, MuscleGroup.BICEPS)),
                5 to (DayType.SHOULDERS to listOf(MuscleGroup.SHOULDERS, MuscleGroup.ABS)),
            )
            5 -> mapOf(
                0 to (DayType.LEGS to listOf(MuscleGroup.LEGS)),
                1 to (DayType.CHEST to listOf(MuscleGroup.CHEST)),
                2 to (DayType.BACK to listOf(MuscleGroup.BACK)),
                4 to (DayType.SHOULDERS to listOf(MuscleGroup.SHOULDERS, MuscleGroup.ABS)),
                5 to (DayType.CARDIO to listOf(MuscleGroup.CARDIO, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)),
            )
            6 -> mapOf(
                0 to (DayType.CHEST to listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)),
                1 to (DayType.BACK to listOf(MuscleGroup.BACK, MuscleGroup.BICEPS)),
                2 to (DayType.LEGS to listOf(MuscleGroup.LEGS, MuscleGroup.ABS)),
                3 to (DayType.CHEST to listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)),
                4 to (DayType.BACK to listOf(MuscleGroup.BACK, MuscleGroup.BICEPS)),
                5 to (DayType.LEGS to listOf(MuscleGroup.LEGS, MuscleGroup.CARDIO)),
            )
            else -> mapOf(
                0 to (DayType.LEGS to listOf(MuscleGroup.LEGS)),
                1 to (DayType.CHEST to listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS)),
                2 to (DayType.BACK to listOf(MuscleGroup.BACK, MuscleGroup.BICEPS)),
                3 to (DayType.CARDIO to listOf(MuscleGroup.CARDIO)),
                4 to (DayType.SHOULDERS to listOf(MuscleGroup.SHOULDERS, MuscleGroup.ABS)),
                5 to (DayType.MIXED to listOf(MuscleGroup.LEGS, MuscleGroup.CHEST)),
                6 to (DayType.CARDIO to listOf(MuscleGroup.CARDIO, MuscleGroup.ABS)),
            )
        }

        val warmups = catalog.filter { it.muscleGroup == MuscleGroup.WARMUP }.take(2)
        val cooldowns = catalog.filter { it.muscleGroup == MuscleGroup.COOLDOWN }.take(2)

        return DayOfWeekKey.entries.map { day ->
            val spec = splitByDayOrder[day.order]
            if (spec == null) {
                WorkoutDay(
                    id = day.name,
                    userId = userId,
                    dayOfWeek = day.name,
                    dayOrder = day.order,
                    dayType = DayType.REST.name,
                    customTitle = DayType.REST.labelAr,
                    exercises = emptyList(),
                )
            } else {
                val (dayType, muscles) = spec
                val planned = mutableListOf<PlannedExercise>()
                var idx = 0

                warmups.forEach { w ->
                    planned.add(
                        PlannedExercise(
                            exerciseId = w.id,
                            sets = 1,
                            reps = w.defaultReps,
                            weightKg = 0.0,
                            restSeconds = 20,
                            tempo = w.tempo,
                            order = idx++,
                            warmup = true,
                            cooldown = false,
                        )
                    )
                }

                val perMuscleCount = if (muscles.size == 1) 4 else if (muscles.size == 2) 3 else 2
                muscles.forEach { m ->
                    val candidates = catalog.filter { ex ->
                        ex.muscleGroup == m && isExerciseSupported(ex, availableTags)
                    }.ifEmpty {
                        catalog.filter { ex ->
                            ex.muscleGroup == m && EquipmentTag.BODYWEIGHT in ex.equipmentRequired
                        }
                    }

                    candidates.take(perMuscleCount).forEach { ex ->
                        val usesWeight = ex.equipmentRequired.any {
                            it == EquipmentTag.DUMBBELL || it == EquipmentTag.LIGHT_PLATES || it == EquipmentTag.BARBELL
                        }
                        val defaultW = if (usesWeight) {
                            when (experience) {
                                ExperienceLevel.BEGINNER -> minOf(3.0, maxDumbbellKg)
                                ExperienceLevel.INTERMEDIATE -> minOf(5.0, maxDumbbellKg)
                                ExperienceLevel.ADVANCED -> maxDumbbellKg
                            }
                        } else {
                            0.0
                        }
                        val targetSets = when (experience) {
                            ExperienceLevel.BEGINNER -> ex.defaultSets.coerceAtMost(3)
                            ExperienceLevel.INTERMEDIATE -> ex.defaultSets
                            ExperienceLevel.ADVANCED -> (ex.defaultSets + 1).coerceAtMost(5)
                        }
                        val targetReps = when (goal) {
                            FitnessGoal.CUT, FitnessGoal.LOSE_WEIGHT -> ex.defaultReps + 2
                            FitnessGoal.BULK -> ex.defaultReps
                            FitnessGoal.GENERAL_FITNESS -> ex.defaultReps
                        }
                        planned.add(
                            PlannedExercise(
                                exerciseId = ex.id,
                                sets = targetSets,
                                reps = targetReps,
                                weightKg = defaultW,
                                restSeconds = ex.defaultRestSeconds,
                                tempo = ex.tempo,
                                order = idx++,
                                warmup = false,
                                cooldown = false,
                            )
                        )
                    }
                }

                cooldowns.forEach { c ->
                    planned.add(
                        PlannedExercise(
                            exerciseId = c.id,
                            sets = 1,
                            reps = c.defaultReps,
                            weightKg = 0.0,
                            restSeconds = 15,
                            tempo = c.tempo,
                            order = idx++,
                            warmup = false,
                            cooldown = true,
                        )
                    )
                }

                val title = when {
                    muscles.size == 1 -> dayType.labelAr
                    dayType == DayType.CHEST && MuscleGroup.TRICEPS in muscles -> "صدر + تراي"
                    dayType == DayType.BACK && MuscleGroup.BICEPS in muscles -> "ظهر + باي"
                    dayType == DayType.SHOULDERS && MuscleGroup.ABS in muscles -> "أكتاف + بطن"
                    else -> muscles.joinToString(" + ") { it.labelAr }
                }

                WorkoutDay(
                    id = day.name,
                    userId = userId,
                    dayOfWeek = day.name,
                    dayOrder = day.order,
                    dayType = dayType.name,
                    customTitle = title,
                    exercises = planned,
                )
            }
        }
    }

    fun deriveEquipmentTags(equipment: List<EquipmentItem>): Set<EquipmentTag> {
        val tags = mutableSetOf(EquipmentTag.BODYWEIGHT)
        equipment.filter { it.available }.forEach { item ->
            val n = item.nameAr
            when {
                "سير" in n || item.categoryEnum == EquipmentCategory.CARDIO -> tags.add(EquipmentTag.TREADMILL)
                "دمبل" in n -> tags.add(EquipmentTag.DUMBBELL)
                "أوزان" in n || "حديد" in n || "كيلو" in n || "كجم" in n -> tags.add(EquipmentTag.LIGHT_PLATES)
                "مطاط" in n -> tags.add(EquipmentTag.RESISTANCE_BAND)
                "كرسي" in n -> tags.add(EquipmentTag.CHAIR)
                "سجادة" in n -> tags.add(EquipmentTag.MAT)
                "بار" in n -> tags.add(EquipmentTag.BARBELL)
                "حبل" in n -> tags.add(EquipmentTag.JUMP_ROPE)
            }
        }
        return tags
    }

    fun isExerciseSupported(exercise: Exercise, availableTags: Set<EquipmentTag>): Boolean {
        if (exercise.equipmentRequired.isEmpty()) return true
        return exercise.equipmentRequired.all { req ->
            req == EquipmentTag.BODYWEIGHT ||
                req in availableTags ||
                (req == EquipmentTag.LIGHT_PLATES && EquipmentTag.DUMBBELL in availableTags) ||
                (req == EquipmentTag.DUMBBELL && EquipmentTag.LIGHT_PLATES in availableTags)
        }
    }
}
