package com.example.model

enum class Gender(val labelAr: String) {
    MALE("ذكر"),
    FEMALE("أنثى");

    companion object {
        fun fromName(raw: String?): Gender =
            entries.firstOrNull { it.name == raw } ?: MALE
    }
}

enum class FitnessGoal(val labelAr: String, val calorieMultiplier: Double, val proteinPerKg: Double) {
    CUT("تنشيف وحرق دهون", 0.82, 2.0),
    LOSE_WEIGHT("خسارة وزن", 0.85, 1.8),
    BULK("تضخيم وبناء عضل", 1.12, 2.0),
    GENERAL_FITNESS("لياقة عامة وصحة", 1.0, 1.6);

    companion object {
        fun fromName(raw: String?): FitnessGoal =
            entries.firstOrNull { it.name == raw } ?: GENERAL_FITNESS
    }
}

enum class ExperienceLevel(val labelAr: String, val activityFactor: Double, val defaultSets: Int) {
    BEGINNER("مبتدئ", 1.375, 3),
    INTERMEDIATE("متوسط", 1.55, 4),
    ADVANCED("متقدم", 1.725, 4);

    companion object {
        fun fromName(raw: String?): ExperienceLevel =
            entries.firstOrNull { it.name == raw } ?: BEGINNER
    }
}

enum class MuscleGroup(val labelAr: String, val metValue: Double) {
    LEGS("أرجل", 6.0),
    CHEST("صدر", 5.0),
    BACK("ظهر", 5.0),
    BICEPS("باي", 4.0),
    TRICEPS("تراي", 4.0),
    SHOULDERS("أكتاف", 4.5),
    ABS("بطن", 4.5),
    CARDIO("كارديو", 7.5),
    WARMUP("إحماء", 3.5),
    COOLDOWN("تهدئة", 2.5);

    companion object {
        fun fromName(raw: String?): MuscleGroup =
            entries.firstOrNull { it.name == raw } ?: LEGS
    }
}

enum class EquipmentCategory(val labelAr: String) {
    CARDIO("كارديو"),
    WEIGHTS("أوزان"),
    BODYWEIGHT("وزن الجسم"),
    ACCESSORY("ملحقات");

    companion object {
        fun fromName(raw: String?): EquipmentCategory =
            entries.firstOrNull { it.name == raw } ?: WEIGHTS
    }
}

enum class EquipmentTag(val labelAr: String) {
    BODYWEIGHT("جسم فقط"),
    TREADMILL("سير"),
    DUMBBELL("دمبل"),
    LIGHT_PLATES("أوزان حديد خفيفة"),
    RESISTANCE_BAND("مطاط مقاومة"),
    CHAIR("كرسي"),
    MAT("سجادة"),
    BARBELL("بار"),
    JUMP_ROPE("حبل قفز")
}

enum class DifficultyLevel(val labelAr: String, val rank: Int) {
    BEGINNER("مبتدئ", 1),
    INTERMEDIATE("متوسط", 2),
    ADVANCED("متقدم", 3)
}

enum class ExerciseType(val labelAr: String) {
    STRENGTH("قوة"),
    CARDIO("كارديو"),
    FLEXIBILITY("مرونة"),
    BALANCE("توازن")
}

enum class MovementPattern(val labelAr: String) {
    SQUAT("قرفصاء"),
    HINGE("رفعة وانحناء"),
    HORIZONTAL_PUSH("دفع أفقي"),
    VERTICAL_PUSH("دفع عمودي"),
    HORIZONTAL_PULL("سحب أفقي"),
    ISOLATION("عزل عضلي"),
    CORE("ثبات وجذع"),
    LOCOMOTION("حركة وكارديو"),
    MOBILITY("إطالة وحركة")
}

enum class DemoAngle(val labelAr: String) {
    SIDE("جانبي"),
    FRONT("أمامي"),
    START_END("بداية ونهاية")
}

enum class ExerciseAnimationKey {
    SQUAT,
    LUNGE,
    HIP_HINGE,
    GLUTE_BRIDGE,
    CALF_RAISE,
    PUSH_UP,
    FLOOR_PRESS,
    CHEST_FLY,
    ROW,
    SUPERMAN,
    BICEP_CURL,
    TRICEP_DIP,
    TRICEP_OVERHEAD,
    OVERHEAD_PRESS,
    LATERAL_RAISE,
    CRUNCH,
    PLANK,
    MOUNTAIN_CLIMBER,
    TREADMILL,
    JUMPING_JACK,
    ARM_CIRCLES,
    STRETCH,
    DEEP_BREATHING
}

enum class DayOfWeekKey(val labelAr: String, val shortAr: String, val order: Int) {
    SAT("السبت", "سبت", 0),
    SUN("الأحد", "أحد", 1),
    MON("الإثنين", "إثنين", 2),
    TUE("الثلاثاء", "ثلاثاء", 3),
    WED("الأربعاء", "أربعاء", 4),
    THU("الخميس", "خميس", 5),
    FRI("الجمعة", "جمعة", 6);

    companion object {
        fun fromName(raw: String?): DayOfWeekKey =
            entries.firstOrNull { it.name == raw } ?: SAT
    }
}

enum class DayType(val labelAr: String) {
    LEGS("يوم أرجل"),
    CHEST("يوم صدر"),
    BACK("يوم ظهر"),
    BICEPS("يوم باي"),
    TRICEPS("يوم تراي"),
    SHOULDERS("يوم أكتاف"),
    ABS("يوم بطن"),
    CARDIO("يوم كارديو"),
    REST("يوم راحة"),
    MIXED("يوم مختلط");

    companion object {
        fun fromName(raw: String?): DayType =
            entries.firstOrNull { it.name == raw } ?: MIXED
    }
}

enum class MealType(val labelAr: String) {
    BREAKFAST("فطور"),
    LUNCH("غداء"),
    DINNER("عشاء"),
    SNACK("سناك");

    companion object {
        fun fromName(raw: String?): MealType =
            entries.firstOrNull { it.name == raw } ?: LUNCH
    }
}

enum class MealSource(val labelAr: String) {
    AI_TEXT("تحليل بالاسم"),
    AI_PHOTO("تحليل بالصورة"),
    MANUAL("إدخال يدوي");

    companion object {
        fun fromName(raw: String?): MealSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}
