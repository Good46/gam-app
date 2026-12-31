package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseCatalog
import com.example.data.FitnessCalculator
import com.example.model.DayOfWeekKey
import com.example.model.DayType
import com.example.model.ExperienceLevel
import com.example.model.FitnessGoal
import com.example.model.PlannedExercise
import com.example.model.UserProfile
import com.example.model.WorkoutDay
import com.example.ui.components.AthleticCard
import com.example.ui.components.TagPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    profile: UserProfile,
    workoutDays: List<WorkoutDay>,
    onGenerateAutoPlan: (Int, FitnessGoal, ExperienceLevel) -> Unit,
    onSaveWorkoutDay: (WorkoutDay) -> Unit,
    onStartWorkoutDay: (WorkoutDay) -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val todayKey = remember { FitnessCalculator.currentDayOfWeekKey() }
    val daysByKey = remember(workoutDays) { workoutDays.associateBy { it.dayOfWeek } }

    var showAutoDialog by remember { mutableStateOf(false) }
    var editingDay by remember { mutableStateOf<WorkoutDay?>(null) }

    if (showAutoDialog) {
        var daysCount by remember { mutableIntStateOf(profile.workoutDaysPerWeek) }
        var goal by remember { mutableStateOf(profile.goalEnum) }
        var exp by remember { mutableStateOf(profile.experienceEnum) }

        AlertDialog(
            onDismissRequest = { showAutoDialog = false },
            title = { Text("توليد جدول أسبوعي تلقائي") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("عدد أيام التمرين في الأسبوع: $daysCount", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..7).forEach { d ->
                            FilterChip(
                                selected = daysCount == d,
                                onClick = { daysCount = d },
                                label = { Text("$d") },
                            )
                        }
                    }
                    Text("الهدف", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FitnessGoal.entries.forEach { g ->
                            FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g.labelAr) })
                        }
                    }
                    Text("المستوى", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExperienceLevel.entries.forEach { e ->
                            FilterChip(selected = exp == e, onClick = { exp = e }, label = { Text(e.labelAr) })
                        }
                    }
                    Text(
                        text = "سيتم اختيار التمارين المناسبة لأدواتك المتوفرة تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGenerateAutoPlan(daysCount, goal, exp)
                        showAutoDialog = false
                    },
                    modifier = Modifier.testTag("confirm_auto_plan_button"),
                ) {
                    Text("توليد الجدول")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoDialog = false }) { Text("إلغاء") }
            },
        )
    }

    editingDay?.let { targetDay ->
        DayEditorDialog(
            initialDay = targetDay,
            onDismiss = { editingDay = null },
            onSave = { updated ->
                onSaveWorkoutDay(updated)
                editingDay = null
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "جدول التمرين الأسبوعي",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "السبت إلى الجمعة • خصص كل يوم كما يناسبك",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { showAutoDialog = true },
                    modifier = Modifier.testTag("schedule_auto_generate_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("توليد ذكي")
                }
            }
        }

        items(DayOfWeekKey.entries) { dayKey ->
            val day = daysByKey[dayKey.name] ?: WorkoutDay(
                id = dayKey.name,
                dayOfWeek = dayKey.name,
                dayOrder = dayKey.order,
                dayType = DayType.REST.name,
                customTitle = DayType.REST.labelAr,
            )
            val isToday = dayKey == todayKey
            val isRest = day.dayTypeEnum == DayType.REST || day.exercises.isEmpty()

            AthleticCard(
                borderColor = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                containerColor = if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = dayKey.labelAr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (isToday) {
                            TagPill(text = "اليوم")
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { editingDay = day },
                            modifier = Modifier.testTag("edit_day_${dayKey.name.lowercase()}"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "تعديل ${dayKey.labelAr}")
                        }
                    }
                }

                Text(
                    text = if (isRest) "يوم راحة واستشفاء" else day.customTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isRest) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )

                if (!isRest) {
                    Spacer(modifier = Modifier.height(8.dp))
                    day.exercises.sortedBy { it.order }.forEach { planned ->
                        val ex = ExerciseCatalog.getById(planned.exerciseId)
                        if (ex != null) {
                            Surface(
                                onClick = { onOpenExercise(ex.id) },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = ex.nameAr,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append("${planned.sets}×${planned.reps}")
                                            if (planned.weightKg > 0) append(" • ${FitnessCalculator.formatDecimal(planned.weightKg)} كجم")
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onStartWorkoutDay(day) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_day_${dayKey.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ابدأ تمرين ${dayKey.labelAr}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayEditorDialog(
    initialDay: WorkoutDay,
    onDismiss: () -> Unit,
    onSave: (WorkoutDay) -> Unit,
) {
    var selectedType by remember { mutableStateOf(initialDay.dayTypeEnum) }
    var customTitle by remember { mutableStateOf(initialDay.customTitle) }
    var exercises by remember { mutableStateOf(initialDay.exercises.sortedBy { it.order }) }
    var showExercisePicker by remember { mutableStateOf(false) }
    var editingIdx by remember { mutableIntStateOf(-1) }

    if (showExercisePicker) {
        var search by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExercisePicker = false },
            title = { Text("اختر تمريناً لإضافته") },
            text = {
                Column(modifier = Modifier.height(380.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("بحث بالاسم...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val filtered = remember(search) {
                        val q = search.trim().lowercase()
                        ExerciseCatalog.allExercises.filter {
                            q.isEmpty() || it.nameAr.lowercase().contains(q) || it.muscleGroup.labelAr.contains(q)
                        }.take(40)
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { ex ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = PlannedExercise(
                                            exerciseId = ex.id,
                                            sets = ex.defaultSets,
                                            reps = ex.defaultReps,
                                            weightKg = if (ex.equipmentRequired.any { t -> t.name in listOf("DUMBBELL", "LIGHT_PLATES", "BARBELL") }) 3.0 else 0.0,
                                            restSeconds = ex.defaultRestSeconds,
                                            tempo = ex.tempo,
                                            order = exercises.size,
                                            warmup = ex.muscleGroup.name == "WARMUP",
                                            cooldown = ex.muscleGroup.name == "COOLDOWN",
                                        )
                                        exercises = exercises + next
                                        if (selectedType == DayType.REST) {
                                            selectedType = DayType.MIXED
                                            customTitle = ex.muscleGroup.labelAr
                                        }
                                        showExercisePicker = false
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(ex.nameAr, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                    Text(ex.muscleGroup.labelAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExercisePicker = false }) { Text("إغلاق") }
            },
        )
    }

    if (editingIdx in exercises.indices) {
        val current = exercises[editingIdx]
        var setsText by remember(editingIdx) { mutableStateOf(current.sets.toString()) }
        var repsText by remember(editingIdx) { mutableStateOf(current.reps.toString()) }
        var weightText by remember(editingIdx) { mutableStateOf(FitnessCalculator.formatDecimal(current.weightKg)) }
        var restText by remember(editingIdx) { mutableStateOf(current.restSeconds.toString()) }
        AlertDialog(
            onDismissRequest = { editingIdx = -1 },
            title = { Text(ExerciseCatalog.getById(current.exerciseId)?.nameAr ?: "تعديل التمرين") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter(Char::isDigit).take(2) },
                        label = { Text("عدد المجموعات") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it.filter(Char::isDigit).take(3) },
                        label = { Text("التكرارات أو الثواني") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("الوزن المستهدف (كجم)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    OutlinedTextField(
                        value = restText,
                        onValueChange = { restText = it.filter(Char::isDigit).take(3) },
                        label = { Text("مدة الراحة (ثانية)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mutable = exercises.toMutableList()
                    mutable[editingIdx] = current.copy(
                        sets = (setsText.toIntOrNull() ?: current.sets).coerceIn(1, 15),
                        reps = (repsText.toIntOrNull() ?: current.reps).coerceIn(1, 300),
                        weightKg = (weightText.replace(",", ".").toDoubleOrNull() ?: current.weightKg).coerceIn(0.0, 500.0),
                        restSeconds = (restText.toIntOrNull() ?: current.restSeconds).coerceIn(5, 600),
                    )
                    exercises = mutable
                    editingIdx = -1
                }) { Text("تطبيق") }
            },
            dismissButton = {
                TextButton(onClick = { editingIdx = -1 }) { Text("إلغاء") }
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل ${initialDay.dayEnum.labelAr}") },
        text = {
            Column(
                modifier = Modifier
                    .height(440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("نوع اليوم", fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DayType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = {
                                selectedType = t
                                customTitle = t.labelAr
                                if (t == DayType.REST) exercises = emptyList()
                            },
                            label = { Text(t.labelAr) },
                        )
                    }
                }

                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = { Text("عنوان اليوم المخصص") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("التمارين (${exercises.size})", fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showExercisePicker = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة تمرين")
                    }
                }

                exercises.forEachIndexed { idx, item ->
                    val name = ExerciseCatalog.getById(item.exerciseId)?.nameAr ?: item.exerciseId
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { editingIdx = idx },
                            ) {
                                Text(name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.sets}×${item.reps} • ${FitnessCalculator.formatDecimal(item.weightKg)} كجم • راحة ${item.restSeconds}ث",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val m = exercises.toMutableList()
                                        val tmp = m[idx - 1]
                                        m[idx - 1] = m[idx]
                                        m[idx] = tmp
                                        exercises = m
                                    }
                                },
                                enabled = idx > 0,
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "تحريك لأعلى", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (idx < exercises.lastIndex) {
                                        val m = exercises.toMutableList()
                                        val tmp = m[idx + 1]
                                        m[idx + 1] = m[idx]
                                        m[idx] = tmp
                                        exercises = m
                                    }
                                },
                                enabled = idx < exercises.lastIndex,
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "تحريك لأسفل", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    val m = exercises.toMutableList()
                                    m.removeAt(idx)
                                    exercises = m
                                },
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف التمرين", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanExercises = exercises.mapIndexed { idx, ex -> ex.copy(order = idx) }
                    onSave(
                        initialDay.copy(
                            dayType = selectedType.name,
                            customTitle = customTitle.trim().ifBlank { selectedType.labelAr },
                            exercises = cleanExercises,
                        )
                    )
                },
                modifier = Modifier.testTag("save_day_editor_button"),
            ) {
                Text("حفظ اليوم")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
