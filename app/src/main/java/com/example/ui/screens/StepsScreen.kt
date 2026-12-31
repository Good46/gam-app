package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.FitnessCalculator
import com.example.model.StepLog
import com.example.model.UserProfile
import com.example.sensors.LiveStepState
import com.example.ui.components.AthleticCard
import com.example.ui.components.ChartPoint
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.components.StatMetricTile
import com.example.ui.components.VerticalBarChart
import kotlin.math.roundToInt

@Composable
fun StepsScreen(
    profile: UserProfile,
    stepLogs: List<StepLog>,
    liveStepState: LiveStepState,
    onPermissionGranted: () -> Unit,
    onSetManualTodaySteps: (Int) -> Unit,
    onSavePastDaySteps: (String, Int) -> Unit,
) {
    val context = LocalContext.current
    val todayKey = remember { FitnessCalculator.todayDateKey() }

    val needsActivityPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    var hasActivityPerm by remember {
        mutableStateOf(
            !needsActivityPerm || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasActivityPerm = granted
        if (granted) onPermissionGranted()
    }

    val todayLog = stepLogs.firstOrNull { it.dateKey == todayKey }
    val stepsCount = if (todayLog?.manualOverride == true) {
        todayLog.steps
    } else {
        maxOf(liveStepState.todaySteps, todayLog?.steps ?: 0)
    }

    val goal = profile.dailyStepGoal.coerceAtLeast(500)
    val distanceMeters = FitnessCalculator.calculateStepDistanceMeters(stepsCount, profile.strideLengthMeters)
    val activeMinutes = FitnessCalculator.calculateStepActiveMinutes(stepsCount)
    val calories = FitnessCalculator.calculateStepCalories(stepsCount, profile.weightKg).roundToInt()

    var showMonthly by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualDateKey by remember { mutableStateOf(todayKey) }
    var manualStepsInput by remember { mutableStateOf(stepsCount.toString()) }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("تعديل أو إدخال الخطوات يدوياً") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualDateKey,
                        onValueChange = { manualDateKey = it },
                        label = { Text("التاريخ (YYYY-MM-DD)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = manualStepsInput,
                        onValueChange = { manualStepsInput = it.filter(Char::isDigit).take(6) },
                        label = { Text("عدد الخطوات") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = manualStepsInput.toIntOrNull() ?: 0
                    if (manualDateKey == todayKey) {
                        onSetManualTodaySteps(v)
                    } else {
                        onSavePastDaySteps(manualDateKey, v)
                    }
                    showManualDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("إلغاء") }
            },
        )
    }

    val recentLogs = remember(stepLogs, showMonthly) {
        stepLogs.take(if (showMonthly) 30 else 7).reversed()
    }
    val averageSteps = if (stepLogs.isNotEmpty()) stepLogs.map { it.steps }.average().roundToInt() else stepsCount
    val bestDay = stepLogs.maxByOrNull { it.steps }
    val streak = remember(stepLogs, goal) {
        var count = 0
        for (item in stepLogs) {
            if (item.steps >= goal) count++ else break
        }
        count
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "عدّاد الخطوات اليومي",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        if (!hasActivityPerm) {
            item {
                AthleticCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Text("تفعيل الحساب التلقائي للخطوات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اسمح بصلاحية النشاط البدني ليحسب التطبيق خطواتك تلقائياً في الخلفية من حساسات الجوال.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (needsActivityPerm) permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        },
                        modifier = Modifier.testTag("steps_grant_permission_button"),
                    ) {
                        Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("منح صلاحية الحساس")
                    }
                }
            }
        } else if (!liveStepState.sensorAvailable) {
            item {
                MedicalDisclaimerCard(
                    text = "لا يتوفر حساس عدّاد خطوات مدمج في هذا الجهاز، يمكنك تسجيل خطواتك يدوياً بالأسفل."
                )
            }
        }

        // Large circular ring
        item {
            AthleticCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val progress = (stepsCount.toFloat() / goal).coerceIn(0f, 1f)
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    val ringColor = if (stepsCount >= goal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary

                    Canvas(modifier = Modifier.size(188.dp)) {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 24f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 24f, cap = StrokeCap.Round),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = "خطوات اليوم",
                            tint = ringColor,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "$stepsCount",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "من أصل $goal خطوة (${(progress * 100).roundToInt()}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        manualDateKey = todayKey
                        manualStepsInput = stepsCount.toString()
                        showManualDialog = true
                    },
                    modifier = Modifier.fillMaxWidth().testTag("steps_manual_edit_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تعديل أو إدخال الخطوات يدوياً")
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMetricTile(
                    title = "المسافة",
                    value = if (distanceMeters >= 1000) "${FitnessCalculator.formatDecimal(distanceMeters / 1000.0)} كم" else "${distanceMeters.roundToInt()} م",
                    subtitle = "طول الخطوة ${FitnessCalculator.formatDecimal(profile.strideLengthMeters)} م",
                    icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                StatMetricTile(
                    title = "السعرات والوقت",
                    value = "$calories سعرة",
                    subtitle = "$activeMinutes دقيقة مشي",
                    icon = Icons.Default.LocalFireDepartment,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            AthleticCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("سجل الخطوات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !showMonthly, onClick = { showMonthly = false }, label = { Text("أسبوعي") })
                        FilterChip(selected = showMonthly, onClick = { showMonthly = true }, label = { Text("شهري") })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val points = recentLogs.map {
                    ChartPoint(label = it.dateKey.takeLast(5), value = it.steps.toFloat())
                }
                VerticalBarChart(
                    bars = points,
                    goalLine = goal.toFloat(),
                )
            }
        }

        item {
            AthleticCard {
                Text("إحصائيات المشي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("المتوسط اليومي:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$averageSteps خطوة", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("أفضل يوم:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (bestDay != null) "${bestDay.steps} (${FitnessCalculator.formatDateArabic(bestDay.dateKey)})" else "$stepsCount",
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("سلسلة تحقيق الهدف:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$streak أيام متتالية", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
