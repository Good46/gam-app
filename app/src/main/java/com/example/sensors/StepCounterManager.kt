package com.example.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.FitnessCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private val Context.stepDataStore by preferencesDataStore(name = "tamreen_step_prefs")

data class LiveStepState(
    val todaySteps: Int = 0,
    val sensorAvailable: Boolean = true,
    val usingAccelerometerFallback: Boolean = false,
    val isTracking: Boolean = false,
)

class StepCounterManager(private val context: Context) : SensorEventListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepCounterSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val KEY_DATE = stringPreferencesKey("step_date_key")
    private val KEY_BASELINE = intPreferencesKey("step_counter_baseline")
    private val KEY_TODAY_STEPS = intPreferencesKey("today_steps")
    private val KEY_NOTIFIED_DATE = stringPreferencesKey("step_goal_notified_date")

    private val _state = MutableStateFlow(
        LiveStepState(
            sensorAvailable = stepCounterSensor != null || accelSensor != null,
            usingAccelerometerFallback = stepCounterSensor == null && accelSensor != null,
        )
    )
    val state: StateFlow<LiveStepState> = _state.asStateFlow()

    private var lastAccelMag = 9.8f
    private var lastStepTimeMs = 0L
    private var onStepsUpdatedCallback: ((Int) -> Unit)? = null

    init {
        scope.launch {
            loadOrResetToday()
        }
    }

    private suspend fun loadOrResetToday(): Int {
        val today = FitnessCalculator.todayDateKey()
        val prefs = context.stepDataStore.data.first()
        val storedDate = prefs[KEY_DATE]
        val savedSteps = if (storedDate == today) prefs[KEY_TODAY_STEPS] ?: 0 else 0
        if (storedDate != today) {
            context.stepDataStore.edit {
                it[KEY_DATE] = today
                it[KEY_BASELINE] = -1
                it[KEY_TODAY_STEPS] = 0
            }
        }
        _state.value = _state.value.copy(todaySteps = savedSteps)
        return savedSteps
    }

    fun startListening(onStepsUpdated: (Int) -> Unit) {
        onStepsUpdatedCallback = onStepsUpdated
        val activeSensor = stepCounterSensor ?: accelSensor
        if (sensorManager == null || activeSensor == null) {
            _state.value = _state.value.copy(sensorAvailable = false, isTracking = false)
            return
        }
        sensorManager.unregisterListener(this)
        val registered = sensorManager.registerListener(
            this,
            activeSensor,
            SensorManager.SENSOR_DELAY_NORMAL
        )
        _state.value = _state.value.copy(
            sensorAvailable = true,
            usingAccelerometerFallback = stepCounterSensor == null,
            isTracking = registered,
        )
    }

    fun stopListening() {
        sensorManager?.unregisterListener(this)
        _state.value = _state.value.copy(isTracking = false)
    }

    fun setManualSteps(steps: Int) {
        val clean = steps.coerceIn(0, 200_000)
        scope.launch {
            val today = FitnessCalculator.todayDateKey()
            context.stepDataStore.edit {
                it[KEY_DATE] = today
                it[KEY_TODAY_STEPS] = clean
            }
            _state.value = _state.value.copy(todaySteps = clean)
            onStepsUpdatedCallback?.invoke(clean)
        }
    }

    suspend fun shouldSendGoalNotification(): Boolean {
        val today = FitnessCalculator.todayDateKey()
        val prefs = context.stepDataStore.data.first()
        return prefs[KEY_NOTIFIED_DATE] != today
    }

    suspend fun markGoalNotificationSent() {
        val today = FitnessCalculator.todayDateKey()
        context.stepDataStore.edit { it[KEY_NOTIFIED_DATE] = today }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val today = FitnessCalculator.todayDateKey()
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val totalSinceBoot = event.values.firstOrNull()?.toInt() ?: return
                scope.launch {
                    val prefs = context.stepDataStore.data.first()
                    val storedDate = prefs[KEY_DATE]
                    var baseline = prefs[KEY_BASELINE] ?: -1
                    var stepsToday = prefs[KEY_TODAY_STEPS] ?: 0
                    if (storedDate != today || baseline < 0 || totalSinceBoot < baseline) {
                        baseline = totalSinceBoot - if (storedDate == today) stepsToday else 0
                        if (baseline < 0) baseline = totalSinceBoot
                    }
                    stepsToday = (totalSinceBoot - baseline).coerceAtLeast(0)
                    context.stepDataStore.edit {
                        it[KEY_DATE] = today
                        it[KEY_BASELINE] = baseline
                        it[KEY_TODAY_STEPS] = stepsToday
                    }
                    _state.value = _state.value.copy(todaySteps = stepsToday)
                    onStepsUpdatedCallback?.invoke(stepsToday)
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)
                val delta = mag - lastAccelMag
                lastAccelMag = mag
                val now = System.currentTimeMillis()
                if (delta > 3.2f && now - lastStepTimeMs > 320L) {
                    lastStepTimeMs = now
                    val updated = _state.value.todaySteps + 1
                    _state.value = _state.value.copy(todaySteps = updated)
                    scope.launch {
                        context.stepDataStore.edit {
                            it[KEY_DATE] = today
                            it[KEY_TODAY_STEPS] = updated
                        }
                        onStepsUpdatedCallback?.invoke(updated)
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
