package com.example.data

import android.content.Context
import com.example.R
import com.example.model.EquipmentItem
import com.example.model.LoggedSet
import com.example.model.MealFoodItem
import com.example.model.MealLog
import com.example.model.PersonalRecord
import com.example.model.PlannedExercise
import com.example.model.StepLog
import com.example.model.UserProfile
import com.example.model.WeightEntry
import com.example.model.WorkoutDay
import com.example.model.WorkoutSession
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class FitnessRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ).apply {
            try {
                firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(persistentCacheSettings {})
                }
            } catch (_: Exception) {
                // Settings already configured on existing instance
            }
        }
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب جوجل أولاً.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSubcollectionFlow(
        path: String,
        query: Query,
        mapper: (DocumentSnapshot) -> T?,
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            query.snapshots()
                .map { snap -> snap.documents.mapNotNull(mapper) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeWeightEntries(): Flow<List<WeightEntry>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/weightEntries",
            query = userDoc(uid).collection("weightEntries").orderBy("dateKey", Query.Direction.DESCENDING),
        ) { doc ->
            doc.toObject(WeightEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeEquipment(): Flow<List<EquipmentItem>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/equipment",
            query = userDoc(uid).collection("equipment"),
        ) { doc ->
            doc.toObject(EquipmentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeWorkoutDays(): Flow<List<WorkoutDay>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/workoutDays",
            query = userDoc(uid).collection("workoutDays").orderBy("dayOrder", Query.Direction.ASCENDING),
        ) { doc ->
            doc.toObject(WorkoutDay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeWorkoutSessions(): Flow<List<WorkoutSession>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/workoutSessions",
            query = userDoc(uid).collection("workoutSessions").orderBy("startedAtMillis", Query.Direction.DESCENDING),
        ) { doc ->
            doc.toObject(WorkoutSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observePersonalRecords(): Flow<List<PersonalRecord>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/personalRecords",
            query = userDoc(uid).collection("personalRecords"),
        ) { doc ->
            doc.toObject(PersonalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeMealLogs(): Flow<List<MealLog>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/mealLogs",
            query = userDoc(uid).collection("mealLogs").orderBy("dateKey", Query.Direction.DESCENDING),
        ) { doc ->
            doc.toObject(MealLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeStepLogs(): Flow<List<StepLog>> {
        val uid = auth.currentUser?.uid.orEmpty()
        return safeSubcollectionFlow(
            path = "users/$uid/stepLogs",
            query = userDoc(uid).collection("stepLogs").orderBy("dateKey", Query.Direction.DESCENDING),
        ) { doc ->
            doc.toObject(StepLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    // --- Mutations (1:1 parity with firestore.rules) ---

    suspend fun saveProfile(profile: UserProfile): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val exists = ref.get().await().exists()
            val mutableFields = mapOf(
                "name" to profile.name.trim().take(60),
                "age" to profile.age.coerceIn(10, 100),
                "gender" to profile.gender,
                "heightCm" to profile.heightCm.coerceIn(100, 250),
                "weightKg" to profile.weightKg.coerceIn(20.0, 300.0),
                "goal" to profile.goal,
                "experience" to profile.experience,
                "workoutDaysPerWeek" to profile.workoutDaysPerWeek.coerceIn(1, 7),
                "dailyStepGoal" to profile.dailyStepGoal.coerceIn(1000, 50000),
                "strideLengthMeters" to profile.strideLengthMeters.coerceIn(0.3, 1.5),
                "stepsEnabled" to profile.stepsEnabled,
                "stepGoalNotifyEnabled" to profile.stepGoalNotifyEnabled,
                "addWorkoutCaloriesToDaily" to profile.addWorkoutCaloriesToDaily,
                "addStepCaloriesToDaily" to profile.addStepCaloriesToDaily,
                "reduceMotion" to profile.reduceMotion,
                "remindersEnabled" to profile.remindersEnabled,
                "reminderHour" to profile.reminderHour.coerceIn(0, 23),
                "reminderMinute" to profile.reminderMinute.coerceIn(0, 59),
                "onboardingCompleted" to profile.onboardingCompleted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exists) {
                ref.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                ref.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addWeightEntry(weightKg: Double, dateKey: String, note: String? = null): Result<Unit> {
        var path = "users/weightEntries"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("weightEntries").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "weightKg" to weightKg.coerceIn(20.0, 300.0),
                "dateKey" to dateKey,
                "note" to note?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWeightEntry(entryId: String): Result<Unit> {
        var path = "users/weightEntries/$entryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("weightEntries").document(entryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultEquipmentIfEmpty(existing: List<EquipmentItem>): Result<Unit> {
        if (existing.isNotEmpty()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("equipment")
            val snap = col.limit(1).get().await()
            if (!snap.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            ExerciseCatalog.defaultEquipmentSeed(uid).forEach { item ->
                val ref = col.document(item.id)
                val payload = mapOf(
                    "userId" to uid,
                    "nameAr" to item.nameAr,
                    "category" to item.category,
                    "weightKg" to item.weightKg,
                    "available" to item.available,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(ref, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/equipment")
            Result.failure(e)
        }
    }

    suspend fun saveEquipment(item: EquipmentItem): Result<Unit> {
        var path = "users/equipment"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("equipment")
            val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
            path = ref.path
            val exists = item.id.isNotBlank() && ref.get().await().exists()
            val mutable = mutableMapOf<String, Any>(
                "nameAr" to item.nameAr.trim().take(80),
                "category" to item.category,
                "available" to item.available,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (item.weightKg != null) {
                mutable["weightKg"] = item.weightKg.coerceIn(0.0, 300.0)
            }
            if (exists) {
                ref.update(mutable).await()
            } else {
                mutable["userId"] = uid
                mutable["createdAt"] = FieldValue.serverTimestamp()
                ref.set(mutable).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEquipment(equipmentId: String): Result<Unit> {
        var path = "users/equipment/$equipmentId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("equipment").document(equipmentId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWorkoutDay(day: WorkoutDay): Result<Unit> {
        var path = "users/workoutDays/${day.dayOfWeek}"
        return try {
            val uid = requireUserId()
            val docId = day.id.ifBlank { day.dayOfWeek }
            val ref = userDoc(uid).collection("workoutDays").document(docId)
            path = ref.path
            val exists = ref.get().await().exists()
            val exerciseMaps = day.exercises.take(35).mapIndexed { index, ex ->
                mapOf(
                    "exerciseId" to ex.exerciseId,
                    "sets" to ex.sets.coerceIn(1, 15),
                    "reps" to ex.reps.coerceIn(1, 300),
                    "weightKg" to ex.weightKg.coerceIn(0.0, 500.0),
                    "restSeconds" to ex.restSeconds.coerceIn(5, 600),
                    "tempo" to ex.tempo.ifBlank { "2-0-2" },
                    "order" to index,
                    "warmup" to ex.warmup,
                    "cooldown" to ex.cooldown,
                )
            }
            val mutable = mapOf(
                "dayOfWeek" to day.dayOfWeek,
                "dayOrder" to day.dayOrder.coerceIn(0, 6),
                "dayType" to day.dayType,
                "customTitle" to day.customTitle.trim().ifBlank { "يوم تمرين" }.take(80),
                "exercises" to exerciseMaps,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exists) {
                ref.update(mutable).await()
            } else {
                ref.set(mutable + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWeeklyPlan(days: List<WorkoutDay>): Result<Unit> {
        return try {
            for (day in days) {
                val res = saveWorkoutDay(day)
                if (res.isFailure) return res
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveWorkoutSession(session: WorkoutSession): Result<Unit> {
        var path = "users/workoutSessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workoutSessions").document()
            path = ref.path
            val setMaps = session.sets.take(150).map { s ->
                mapOf(
                    "exerciseId" to s.exerciseId,
                    "exerciseNameAr" to s.exerciseNameAr,
                    "muscleGroup" to s.muscleGroup,
                    "setNumber" to s.setNumber,
                    "plannedReps" to s.plannedReps,
                    "actualReps" to s.actualReps,
                    "plannedWeightKg" to s.plannedWeightKg,
                    "actualWeightKg" to s.actualWeightKg,
                    "rpe" to s.rpe,
                    "rir" to s.rir,
                    "completed" to s.completed,
                    "skippedReason" to s.skippedReason?.takeIf { it.isNotBlank() },
                    "notes" to s.notes?.takeIf { it.isNotBlank() },
                ).filterValues { it != null }
            }
            val payload = mapOf(
                "userId" to uid,
                "dayId" to session.dayId.ifBlank { "QUICK" }.take(64),
                "dayTitle" to session.dayTitle.ifBlank { "جلسة تمرين" }.take(80),
                "dateKey" to session.dateKey,
                "startedAtMillis" to session.startedAtMillis,
                "endedAtMillis" to session.endedAtMillis.coerceAtLeast(session.startedAtMillis),
                "durationMinutes" to session.durationMinutes.coerceIn(0, 600),
                "totalVolumeKg" to session.totalVolumeKg.coerceAtLeast(0.0),
                "totalSets" to session.totalSets.coerceIn(0, 300),
                "exerciseCount" to session.exerciseCount.coerceIn(0, 50),
                "estimatedCaloriesBurned" to session.estimatedCaloriesBurned.coerceAtLeast(0.0),
                "notes" to session.notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "sets" to setMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkoutSession(sessionId: String): Result<Unit> {
        var path = "users/workoutSessions/$sessionId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workoutSessions").document(sessionId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPersonalRecord(record: PersonalRecord): Result<Unit> {
        var path = "users/personalRecords/${record.exerciseId}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("personalRecords").document(record.exerciseId)
            path = ref.path
            val exists = ref.get().await().exists()
            val mutable = mapOf(
                "exerciseNameAr" to record.exerciseNameAr.take(100),
                "maxWeightKg" to record.maxWeightKg.coerceIn(0.0, 500.0),
                "bestReps" to record.bestReps.coerceIn(0, 500),
                "bestVolumeKg" to record.bestVolumeKg.coerceAtLeast(0.0),
                "consecutiveSuccessSessions" to record.consecutiveSuccessSessions.coerceAtLeast(0),
                "dateKey" to record.dateKey,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exists) {
                ref.update(mutable).await()
            } else {
                ref.set(
                    mutable + mapOf(
                        "userId" to uid,
                        "exerciseId" to record.exerciseId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMealLog(meal: MealLog): Result<Unit> {
        var path = "users/mealLogs"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("mealLogs")
            val ref = if (meal.id.isBlank()) col.document() else col.document(meal.id)
            path = ref.path
            val exists = meal.id.isNotBlank() && ref.get().await().exists()
            val itemsMaps = meal.items.take(30).map { item ->
                mapOf(
                    "name" to item.name.take(120),
                    "quantity" to item.quantity.coerceAtLeast(0.0),
                    "unit" to item.unit.take(24),
                    "calories" to item.calories.coerceAtLeast(0.0),
                    "protein" to item.protein.coerceAtLeast(0.0),
                    "carbs" to item.carbs.coerceAtLeast(0.0),
                    "fat" to item.fat.coerceAtLeast(0.0),
                    "confidence" to item.confidence.coerceIn(0.0, 1.0),
                )
            }
            val totalCal = meal.items.sumOf { it.calories }.coerceIn(0.0, 20000.0)
            val totalPro = meal.items.sumOf { it.protein }.coerceIn(0.0, 2000.0)
            val totalCarb = meal.items.sumOf { it.carbs }.coerceIn(0.0, 2000.0)
            val totalFat = meal.items.sumOf { it.fat }.coerceIn(0.0, 2000.0)

            if (exists) {
                ref.update(
                    mapOf(
                        "mealType" to meal.mealType,
                        "timeText" to meal.timeText.take(16),
                        "items" to itemsMaps,
                        "totalCalories" to totalCal,
                        "totalProtein" to totalPro,
                        "totalCarbs" to totalCarb,
                        "totalFat" to totalFat,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to meal.dateKey,
                        "mealType" to meal.mealType,
                        "timeText" to meal.timeText.take(16),
                        "source" to meal.source,
                        "items" to itemsMaps,
                        "totalCalories" to totalCal,
                        "totalProtein" to totalPro,
                        "totalCarbs" to totalCarb,
                        "totalFat" to totalFat,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMealLog(mealId: String): Result<Unit> {
        var path = "users/mealLogs/$mealId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("mealLogs").document(mealId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertStepLog(log: StepLog): Result<Unit> {
        var path = "users/stepLogs/${log.dateKey}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("stepLogs").document(log.dateKey)
            path = ref.path
            val exists = ref.get().await().exists()
            val mutable = mapOf(
                "steps" to log.steps.coerceIn(0, 200000),
                "goal" to log.goal.coerceIn(500, 100000),
                "distanceMeters" to log.distanceMeters.coerceAtLeast(0.0),
                "activeMinutes" to log.activeMinutes.coerceAtLeast(0),
                "estimatedCalories" to log.estimatedCalories.coerceAtLeast(0.0),
                "manualOverride" to log.manualOverride,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exists) {
                ref.update(mutable).await()
            } else {
                ref.set(
                    mutable + mapOf(
                        "userId" to uid,
                        "dateKey" to log.dateKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        profile: UserProfile?,
        weights: List<WeightEntry>,
        equipment: List<EquipmentItem>,
        days: List<WorkoutDay>,
        sessions: List<WorkoutSession>,
        meals: List<MealLog>,
        steps: List<StepLog>,
    ): String {
        val root = JSONObject()
        root.put("app", "تمرين البيت")
        root.put("exportedAt", FitnessCalculator.todayDateKey())
        profile?.let { p ->
            root.put(
                "profile",
                JSONObject().apply {
                    put("name", p.name)
                    put("age", p.age)
                    put("gender", p.gender)
                    put("heightCm", p.heightCm)
                    put("weightKg", p.weightKg)
                    put("goal", p.goal)
                    put("experience", p.experience)
                    put("workoutDaysPerWeek", p.workoutDaysPerWeek)
                    put("dailyStepGoal", p.dailyStepGoal)
                    put("strideLengthMeters", p.strideLengthMeters)
                }
            )
        }
        root.put(
            "weights",
            JSONArray().apply {
                weights.forEach { w ->
                    put(JSONObject().put("dateKey", w.dateKey).put("weightKg", w.weightKg).put("note", w.note ?: ""))
                }
            }
        )
        root.put(
            "equipment",
            JSONArray().apply {
                equipment.forEach { eq ->
                    put(JSONObject().put("nameAr", eq.nameAr).put("category", eq.category).put("weightKg", eq.weightKg).put("available", eq.available))
                }
            }
        )
        root.put(
            "workoutDays",
            JSONArray().apply {
                days.forEach { d ->
                    put(JSONObject().put("dayOfWeek", d.dayOfWeek).put("dayType", d.dayType).put("customTitle", d.customTitle).put("exercisesCount", d.exercises.size))
                }
            }
        )
        root.put("sessionsCount", sessions.size)
        root.put("mealsCount", meals.size)
        root.put(
            "steps",
            JSONArray().apply {
                steps.forEach { s ->
                    put(JSONObject().put("dateKey", s.dateKey).put("steps", s.steps).put("goal", s.goal))
                }
            }
        )
        return root.toString(2)
    }
}
