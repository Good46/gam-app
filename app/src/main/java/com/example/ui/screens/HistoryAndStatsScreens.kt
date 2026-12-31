package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FitnessCalculator
import com.example.model.MuscleGroup
import com.example.model.PersonalRecord
import com.example.model.WorkoutSession
import com.example.ui.components.AthleticCard
import com.example.ui.components.ChartPoint
import com.example.ui.components.HorizontalVolumeBars
import com.example.ui.components.TagPill
import com.example.ui.components.TrendLineChart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutHistoryScreen(
    sessions: List<WorkoutSession>,
    onBack: () -> Unit,
    onRepeatToday: (WorkoutSession) -> Unit,
    onDeleteSession: (String) -> Unit,
) {
    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var detailSession by remember { mutableStateOf<WorkoutSession?>(null) }

    val filtered = remember(sessions, selectedMuscle) {
        if (selectedMuscle == null) sessions
        else sessions.filter { s -> s.sets.any { it.muscleGroup == selectedMuscle!!.name } }
    }

    detailSession?.let { session ->
        AlertDialog(
            onDismissRequest = { detailSession = null },
            title = { Text("${session.dayTitle} • ${FitnessCalculator.formatDateArabic(session.dateKey)}") },
            text = {
                Column(
                    modifier = Modifier.height(360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "المدة: ${session.durationMinutes} د • الحجم: ${FitnessCalculator.formatDecimal(session.totalVolumeKg)} كجم • السعرات: ${session.estimatedCaloriesBurned.toInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    session.sets.groupBy { it.exerciseNameAr }.forEach { (exName, sets) ->
                        AthleticCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                            Text(exName, fontWeight = FontWeight.Bold)
                            sets.forEach { s ->
                                val status = if (s.skippedReason != null) "متخطى (${s.skippedReason})"
                                else if (s.completed) "${s.actualReps} تكرار × ${FitnessCalculator.formatDecimal(s.actualWeightKg)} كجم"
                                else "غير مكتمل"
                                Text("• مجموعة ${s.setNumber}: $status", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRepeatToday(session)
                    detailSession = null
                }) {
                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نسخ لجدول اليوم")
                }
            },
            dismissButton = {
                TextButton(onClick = { detailSession = null }) { Text("إغلاق") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("سجل التمارين السابقة") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = selectedMuscle == null, onClick = { selectedMuscle = null }, label = { Text("الكل") })
                    }
                    items(MuscleGroup.entries) { m ->
                        FilterChip(
                            selected = selectedMuscle == m,
                            onClick = { selectedMuscle = if (selectedMuscle == m) null else m },
                            label = { Text(m.labelAr) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    AthleticCard {
                        Text("لا توجد جلسات تمرين محفوظة بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(filtered, key = { it.id }) { session ->
                    AthleticCard(onClick = { detailSession = session }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.dayTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = FitnessCalculator.formatDateArabic(session.dateKey),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row {
                                IconButton(onClick = { onRepeatToday(session) }) {
                                    Icon(Icons.Default.Replay, contentDescription = "تكرار التمرين اليوم")
                                }
                                IconButton(onClick = { onDeleteSession(session.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف الجلسة", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TagPill(text = "${session.durationMinutes} د")
                            TagPill(
                                text = "${FitnessCalculator.formatDecimal(session.totalVolumeKg)} كجم",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            TagPill(
                                text = "${session.totalSets} مجموعات",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AthleticStatsScreen(
    sessions: List<WorkoutSession>,
    personalRecords: List<PersonalRecord>,
    onBack: () -> Unit,
) {
    val now = remember { System.currentTimeMillis() }
    val thisWeek = sessions.filter { (now - it.startedAtMillis) in 0L..(7L * 86_400_000L) }
    val lastWeek = sessions.filter { (now - it.startedAtMillis) in (7L * 86_400_000L + 1)..(14L * 86_400_000L) }
    val totalMinutes = sessions.sumOf { it.durationMinutes }
    val totalVolume = sessions.sumOf { it.totalVolumeKg }

    val muscleVolumes = remember(sessions) {
        val map = mutableMapOf<String, Double>()
        sessions.forEach { s ->
            s.sets.filter { it.completed }.forEach { set ->
                val label = MuscleGroup.fromName(set.muscleGroup).labelAr
                val vol = set.actualReps * set.actualWeightKg
                map[label] = (map[label] ?: 0.0) + vol
            }
        }
        map.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    val topExercises = remember(sessions) {
        sessions.flatMap { it.sets }
            .filter { it.completed }
            .groupingBy { it.exerciseNameAr }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }

    var selectedExerciseId by remember(personalRecords) {
        mutableStateOf(personalRecords.firstOrNull()?.exerciseId.orEmpty())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإحصائيات والتقدم الرياضي") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AthleticCard {
                    Text("ملخص التزامك", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    StatLine("إجمالي الجلسات", "${sessions.size} جلسة")
                    StatLine("مقارنة الأسبوع", "هذا الأسبوع: ${thisWeek.size} • الأسبوع الماضي: ${lastWeek.size}")
                    StatLine("إجمالي وقت التمرين", "$totalMinutes دقيقة")
                    StatLine("إجمالي الحجم التدريبي", "${FitnessCalculator.formatDecimal(totalVolume)} كجم")
                }
            }

            item {
                AthleticCard {
                    Text("الجهد حسب العضلة (كجم)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalVolumeBars(items = muscleVolumes, unitLabel = "كجم")
                }
            }

            if (personalRecords.isNotEmpty()) {
                item {
                    AthleticCard {
                        Text("تطور الوزن لتمرين محدد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(personalRecords, key = { it.exerciseId }) { pr ->
                                FilterChip(
                                    selected = selectedExerciseId == pr.exerciseId,
                                    onClick = { selectedExerciseId = pr.exerciseId },
                                    label = { Text(pr.exerciseNameAr) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val points = sessions.reversed().mapNotNull { s ->
                            val maxW = s.sets.filter { it.exerciseId == selectedExerciseId && it.completed }
                                .maxOfOrNull { it.actualWeightKg }
                            maxW?.let { ChartPoint(s.dateKey.takeLast(5), it.toFloat()) }
                        }
                        TrendLineChart(points = points, unitSuffix = "كجم")
                    }
                }
            }

            item {
                AthleticCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("الأرقام الشخصية القياسية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (personalRecords.isEmpty()) {
                        Text("ستظهر أرقامك القياسية هنا بعد إكمال أول تمرين.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        personalRecords.take(8).forEach { pr ->
                            StatLine(
                                pr.exerciseNameAr,
                                "${FitnessCalculator.formatDecimal(pr.maxWeightKg)} كجم • ${pr.bestReps} تكرار",
                            )
                        }
                    }
                }
            }

            if (topExercises.isNotEmpty()) {
                item {
                    AthleticCard {
                        Text("أكثر التمارين ممارسة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        topExercises.forEach { (name, count) ->
                            StatLine(name, "$count مجموعات")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
