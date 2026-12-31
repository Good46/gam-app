package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FitnessCalculator
import com.example.model.DayType
import com.example.model.MealLog
import com.example.model.StepLog
import com.example.model.UserProfile
import com.example.model.WeightEntry
import com.example.model.WorkoutDay
import com.example.model.WorkoutSession
import com.example.ui.components.AthleticCard
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMetricTile
import com.example.ui.components.TagPill
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    profile: UserProfile,
    workoutDays: List<WorkoutDay>,
    sessions: List<WorkoutSession>,
    weights: List<WeightEntry>,
    meals: List<MealLog>,
    stepLogs: List<StepLog>,
    liveTodaySteps: Int,
    onStartWorkoutDay: (WorkoutDay) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenSteps: () -> Unit,
    onOpenWeightProgress: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
) {
    val todayKey = remember { FitnessCalculator.todayDateKey() }
    val todayDow = remember { FitnessCalculator.currentDayOfWeekKey() }
    val todayWorkout = workoutDays.firstOrNull { it.dayOfWeek == todayDow.name }

    val targets = remember(profile) { FitnessCalculator.calculateNutritionTargets(profile) }
    val todayMeals = remember(meals, todayKey) { meals.filter { it.dateKey == todayKey } }
    val eatenCalories = todayMeals.sumOf { it.totalCalories }.roundToInt()

    val todayStepCount = maxOf(
        liveTodaySteps,
        stepLogs.firstOrNull { it.dateKey == todayKey }?.steps ?: 0
    )
    val stepCalories = FitnessCalculator.calculateStepCalories(todayStepCount, profile.weightKg).roundToInt()
    val todayWorkoutCalories = sessions.filter { it.dateKey == todayKey }.sumOf { it.estimatedCaloriesBurned }.roundToInt()
    val adjustedTarget = targets.targetCalories +
        (if (profile.addStepCaloriesToDaily) stepCalories else 0) +
        (if (profile.addWorkoutCaloriesToDaily) todayWorkoutCalories else 0)

    val latestWeight = weights.firstOrNull()?.weightKg ?: profile.weightKg
    val prevWeight = weights.getOrNull(1)?.weightKg
    val weightSubtitle = if (prevWeight != null) {
        val diff = latestWeight - prevWeight
        val sign = if (diff > 0) "+" else ""
        "التغير: $sign${FitnessCalculator.formatDecimal(diff)} كجم"
    } else {
        "الوزن الحالي مسجّل"
    }

    val weekSessionsCount = sessions.take(20).count {
        val daysAgo = (System.currentTimeMillis() - it.startedAtMillis) / (1000L * 60 * 60 * 24)
        daysAgo in 0..6
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(22.dp)),
            ) {
                DrawableBannerImage(
                    resId = R.drawable.img_hero_home,
                    contentDescription = "صورة التمرين المنزلي",
                    overlayAlpha = 0.64f,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "أهلاً ${profile.name} 👋",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "${todayDow.labelAr} • ${FitnessCalculator.formatDateArabic(todayKey)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDCE6F2),
                            )
                        }
                        TagPill(
                            text = profile.goalEnum.labelAr,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "جلسات هذا الأسبوع: $weekSessionsCount / ${profile.workoutDaysPerWeek}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "${FitnessCalculator.formatDecimal(latestWeight)} كجم",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF7433),
                        )
                    }
                }
            }
        }

        // Today's Workout Hero Card
        item {
            AthleticCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تمرين اليوم (${todayDow.labelAr})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val isRest = todayWorkout == null || todayWorkout.dayTypeEnum == DayType.REST || todayWorkout.exercises.isEmpty()
                        Text(
                            text = if (isRest) "يوم راحة واستشفاء" else todayWorkout!!.customTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isRest) {
                                "حافظ على نشاطك بالمشي الخفيف أو اختر تمريناً من المكتبة."
                            } else {
                                "${todayWorkout!!.exercises.size} تمارين جاهزة بموقت تلقائي"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                val canStart = todayWorkout != null && todayWorkout.dayTypeEnum != DayType.REST && todayWorkout.exercises.isNotEmpty()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (canStart) {
                        Button(
                            onClick = { onStartWorkoutDay(todayWorkout!!) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_start_workout_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ابدأ التمرين", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onOpenLibrary,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_browse_exercises_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصفح التمارين")
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenSchedule,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dashboard_schedule_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("الجدول")
                    }
                }
            }
        }

        // Key metrics 2x2 grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMetricTile(
                        title = "خطوات اليوم",
                        value = "$todayStepCount",
                        subtitle = "الهدف: ${profile.dailyStepGoal} • $stepCalories سعرة",
                        icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenSteps,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_steps_card"),
                    )
                    StatMetricTile(
                        title = "سعرات اليوم",
                        value = "$eatenCalories",
                        subtitle = "من أصل $adjustedTarget سعرة",
                        icon = Icons.Default.Restaurant,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenNutrition,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_calories_card"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMetricTile(
                        title = "الوزن الشخصي",
                        value = "${FitnessCalculator.formatDecimal(latestWeight)} كجم",
                        subtitle = weightSubtitle,
                        icon = Icons.Default.MonitorWeight,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenWeightProgress,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_weight_card"),
                    )
                    StatMetricTile(
                        title = "جلسات الأسبوع",
                        value = "$weekSessionsCount / ${profile.workoutDaysPerWeek}",
                        subtitle = "السجل والإحصائيات",
                        icon = Icons.Default.BarChart,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenStats,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_stats_card"),
                    )
                }
            }
        }

        // Daily step & calorie progress bars
        item {
            AthleticCard {
                Text("تقدّم اليوم", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "الخطوات: $todayStepCount / ${profile.dailyStepGoal}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (todayStepCount.toFloat() / profile.dailyStepGoal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    strokeCap = StrokeCap.Round,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "السعرات المستهلكة: $eatenCalories / $adjustedTarget سعرة",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (eatenCalories.toFloat() / adjustedTarget.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeCap = StrokeCap.Round,
                )
            }
        }

        // Quick Shortcuts
        item {
            SectionHeader(title = "اختصارات سريعة")
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onOpenWeightProgress,
                    label = { Text("تسجيل الوزن (كجم)") },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = onOpenNutrition,
                    label = { Text("حساب وجبة") },
                    leadingIcon = { Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = onOpenHistory,
                    label = { Text("سجل التمارين") },
                    leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = onOpenStats,
                    label = { Text("الإحصائيات الرياضية") },
                    leadingIcon = { Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = onOpenSchedule,
                    label = { Text("تعديل الجدول") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }
    }
}
