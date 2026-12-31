package com.example.data

import com.example.model.DemoAngle
import com.example.model.DifficultyLevel
import com.example.model.EquipmentCategory
import com.example.model.EquipmentItem
import com.example.model.EquipmentTag
import com.example.model.Exercise
import com.example.model.ExerciseAnimationKey
import com.example.model.ExerciseType
import com.example.model.MovementPattern
import com.example.model.MuscleGroup

internal fun buildExercise(
    id: String,
    nameAr: String,
    nameEn: String,
    muscle: MuscleGroup,
    secondary: List<MuscleGroup> = emptyList(),
    equipment: List<EquipmentTag> = listOf(EquipmentTag.BODYWEIGHT),
    difficulty: DifficultyLevel = DifficultyLevel.BEGINNER,
    type: ExerciseType = ExerciseType.STRENGTH,
    pattern: MovementPattern = MovementPattern.ISOLATION,
    steps: List<String>,
    breathing: String,
    cues: List<String>,
    mistakes: List<String>,
    safety: List<String>,
    sets: Int = 3,
    reps: Int = 12,
    rest: Int = 60,
    tempo: String = "2-0-2",
    alternatives: List<String> = emptyList(),
    progression: String,
    regression: String,
    animationKey: ExerciseAnimationKey,
    angles: List<DemoAngle> = listOf(DemoAngle.SIDE, DemoAngle.FRONT, DemoAngle.START_END),
): Exercise = Exercise(
    id = id,
    nameAr = nameAr,
    nameEn = nameEn,
    muscleGroup = muscle,
    secondaryMuscles = secondary,
    equipmentRequired = equipment,
    difficulty = difficulty,
    exerciseType = type,
    movementPattern = pattern,
    steps = steps,
    breathing = breathing,
    formCues = cues,
    commonMistakes = mistakes,
    safetyNotes = safety,
    defaultSets = sets,
    defaultReps = reps,
    defaultRestSeconds = rest,
    tempo = tempo,
    alternatives = alternatives,
    progressionNotes = progression,
    regressionNotes = regression,
    animationKey = animationKey,
    demoAngles = angles,
    altTextAr = "عرض مرئي تفاعلي يوضح خطوات أداء تمرين $nameAr للتركيز على عضلة ${muscle.labelAr}",
)

object ExerciseCatalog {

    val allExercises: List<Exercise> by lazy {
        exerciseSeedPart1 + exerciseSeedPart2 + exerciseSeedPart3
    }

    private val byIdMap: Map<String, Exercise> by lazy {
        allExercises.associateBy { it.id }
    }

    fun getById(id: String): Exercise? = byIdMap[id]

    fun getAlternatives(exercise: Exercise): List<Exercise> {
        val explicit = exercise.alternatives.mapNotNull { byIdMap[it] }
        if (explicit.isNotEmpty()) return explicit
        return allExercises
            .filter { it.id != exercise.id && it.muscleGroup == exercise.muscleGroup }
            .take(4)
    }

    fun getSimilar(exercise: Exercise): List<Exercise> =
        allExercises
            .filter {
                it.id != exercise.id &&
                    it.muscleGroup == exercise.muscleGroup &&
                    it.id !in exercise.alternatives
            }
            .take(5)

    fun defaultEquipmentSeed(userId: String): List<EquipmentItem> = listOf(
        EquipmentItem(id = "eq_treadmill", userId = userId, nameAr = "سير كهربائي", category = EquipmentCategory.CARDIO.name, weightKg = null, available = true),
        EquipmentItem(id = "eq_dumbbell_5", userId = userId, nameAr = "دمبل 5 كجم", category = EquipmentCategory.WEIGHTS.name, weightKg = 5.0, available = true),
        EquipmentItem(id = "eq_iron_4", userId = userId, nameAr = "وزن حديد 4 كجم", category = EquipmentCategory.WEIGHTS.name, weightKg = 4.0, available = true),
        EquipmentItem(id = "eq_iron_3", userId = userId, nameAr = "وزن حديد 3 كجم", category = EquipmentCategory.WEIGHTS.name, weightKg = 3.0, available = true),
        EquipmentItem(id = "eq_iron_2", userId = userId, nameAr = "وزن حديد 2 كجم", category = EquipmentCategory.WEIGHTS.name, weightKg = 2.0, available = true),
        EquipmentItem(id = "eq_iron_1", userId = userId, nameAr = "وزن حديد 1 كجم", category = EquipmentCategory.WEIGHTS.name, weightKg = 1.0, available = true),
        EquipmentItem(id = "eq_mat", userId = userId, nameAr = "سجادة تمرين", category = EquipmentCategory.ACCESSORY.name, weightKg = null, available = true),
        EquipmentItem(id = "eq_chair", userId = userId, nameAr = "كرسي تمرين ثابت", category = EquipmentCategory.ACCESSORY.name, weightKg = null, available = true),
    )
}
