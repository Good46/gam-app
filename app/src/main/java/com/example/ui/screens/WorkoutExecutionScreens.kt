package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FitnessCalculator
import com.example.model.DemoAngle
import com.example.model.PersonalRecord
import com.example.ui.components.AthleticCard
import com.example.ui.components.ExerciseFullscreenDemoDialog
import com.example.ui.components.ExerciseMovementCanvas
import com.example.ui.components.ExerciseVisualDemoPlayer
import com.example.ui.components.HiddenDemoPlaceholder
import com.example.ui.components.TagPill
import com.example.viewmodel.ActiveWorkoutUiState
import com.example.viewmodel.ActiveWorkoutViewModel
import com.example.viewmodel.SessionSummaryData
import java.util.Locale

private fun formatSeconds(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiveWorkoutScreen(
    uiState: ActiveWorkoutUiState,
    userWeightKg: Double,
    existingRecords: List<PersonalRecord>,
    reduceMotion: Boolean,
    workoutViewModel: ActiveWorkoutViewModel,
    onSpeakCue: (String) -> Unit,
    onExitWithoutSaving: () -> Unit,
    onWorkoutFinished: () -> Unit,
) {
    var showExitConfirm by remember { mutableStateOf(false) }
    var showSkipDialog by remember { mutableStateOf(false) }
    var skipReason by remember { mutableStateOf("ألم بسيط أو تغيير اليوم") }
    var showFullscreenDemo by remember { mutableStateOf(false) }

    BackHandler { showExitConfirm = true }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("إنهاء الجلسة؟") },
            text = { Text("هل تريد حفظ التمرين الحالي في السجل أم الخروج بدون حفظ؟") },
            confirmButton = {
                Button(onClick = {
                    showExitConfirm = false
                    workoutViewModel.finishWorkout(userWeightKg, existingRecords, onWorkoutFinished)
                }) { Text("حفظ وإنهاء") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    onExitWithoutSaving()
                }) { Text("خروج بدون حفظ") }
            },
        )
    }

    val currentBlock = uiState.currentBlock
    if (showFullscreenDemo && currentBlock != null) {
        ExerciseFullscreenDemoDialog(
            exercise = currentBlock.exercise,
            reduceMotion = reduceMotion,
            onSpeakCue = onSpeakCue,
            onDismiss = { showFullscreenDemo = false },
        )
    }

    if (showSkipDialog && currentBlock != null) {
        AlertDialog(
            onDismissRequest = { showSkipDialog = false },
            title = { Text("تخطي ${currentBlock.exercise.nameAr}") },
            text = {
                OutlinedTextField(
                    value = skipReason,
                    onValueChange = { skipReason = it },
                    label = { Text("سبب التخطي (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    workoutViewModel.skipBlock(uiState.currentBlockIndex, skipReason)
                    showSkipDialog = false
                }) { Text("تخطي التمرين") }
            },
            dismissButton = {
                TextButton(onClick = { showSkipDialog = false }) { Text("إلغاء") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(uiState.dayTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "المدة ${formatSeconds(uiState.elapsedSessionSeconds)} • الحجم ${FitnessCalculator.formatDecimal(uiState.totalVolumeKg)} كجم • ${uiState.completedSetsCount} مجموعات",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showExitConfirm = true }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "خروج")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            workoutViewModel.finishWorkout(userWeightKg, existingRecords, onWorkoutFinished)
                        },
                        enabled = !uiState.isSaving,
                        modifier = Modifier.testTag("workout_finish_button"),
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("إنهاء", fontWeight = FontWeight.Bold)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (currentBlock == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("لا توجد تمارين في هذه الجلسة.")
            }
            return@Scaffold
        }

        val currentPr = existingRecords.firstOrNull { it.exerciseId == currentBlock.exercise.id }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!uiState.safetyBannerDismissed) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تنبيه أمان: توقف فوراً عند الشعور بأي ألم مفصلي حاد وركز على استقامة الظهر.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { workoutViewModel.dismissSafetyBanner() }) {
                                Icon(Icons.Default.Close, contentDescription = "إخفاء التنبيه", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (uiState.weightWarningMessage != null || uiState.restSkipWarningMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = uiState.weightWarningMessage ?: uiState.restSkipWarningMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { workoutViewModel.dismissWarnings() }) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق التنبيه")
                            }
                        }
                    }
                }
            }

            // Horizontal thumbnail strip of session exercises
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(uiState.blocks) { idx, block ->
                        val selected = idx == uiState.currentBlockIndex
                        val allDone = block.sets.all { it.completed }
                        Surface(
                            onClick = { workoutViewModel.selectBlock(idx) },
                            color = when {
                                selected -> MaterialTheme.colorScheme.primaryContainer
                                allDone -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(132.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF101D30)),
                                ) {
                                    ExerciseMovementCanvas(
                                        animationKey = block.exercise.animationKey,
                                        equipmentTags = block.exercise.equipmentRequired,
                                        angle = DemoAngle.SIDE,
                                        isPlaying = selected && !reduceMotion,
                                        speedMultiplier = 1f,
                                        reduceMotion = reduceMotion,
                                        altText = block.exercise.nameAr,
                                        isThumbnail = true,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = block.exercise.nameAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (block.skippedReason != null) "تم تخطيه" else "${block.sets.count { it.completed }}/${block.sets.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Phase header + Hide Demo button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val phaseText = when {
                            currentBlock.planned.warmup -> "مرحلة الإحماء"
                            currentBlock.planned.cooldown -> "مرحلة التهدئة"
                            else -> "التمرين ${uiState.currentBlockIndex + 1} من ${uiState.blocks.size}"
                        }
                        TagPill(text = phaseText)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentBlock.exercise.nameAr,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${currentBlock.exercise.muscleGroup.labelAr} • الإيقاع ${currentBlock.planned.tempo} • ${currentBlock.exercise.breathing}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = { workoutViewModel.toggleHideVisualDemo() },
                        modifier = Modifier.testTag("workout_toggle_demo_button"),
                    ) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (uiState.hideVisualDemo) "إظهار" else "إخفاء العرض")
                    }
                }
            }

            // Live Visual Demo or Collapsed Placeholder
            item {
                if (uiState.hideVisualDemo) {
                    HiddenDemoPlaceholder(onShowDemo = { workoutViewModel.toggleHideVisualDemo() })
                } else {
                    ExerciseVisualDemoPlayer(
                        exercise = currentBlock.exercise,
                        reduceMotion = reduceMotion,
                        onSpeakCue = onSpeakCue,
                        onOpenFullscreen = { showFullscreenDemo = true },
                    )
                }
            }

            // Rest Timer & Exercise Timer Cards
            if (uiState.restTimerSeconds > 0 || uiState.restTimerRunning) {
                item {
                    AthleticCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        borderColor = MaterialTheme.colorScheme.primary,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("موقت الراحة بين المجموعات", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = formatSeconds(uiState.restTimerSeconds),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { workoutViewModel.adjustRestTimer(-15) }) { Text("-15 ث") }
                                OutlinedButton(onClick = { workoutViewModel.adjustRestTimer(15) }) { Text("+15 ث") }
                                Button(
                                    onClick = { workoutViewModel.skipRestTimer() },
                                    modifier = Modifier.testTag("workout_skip_rest_button"),
                                ) { Text("تخطي") }
                            }
                        }
                    }
                }
            }

            item {
                AthleticCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (uiState.exerciseTimerCountUp) "ساعة إيقاف التمرين" else "موقت التمرين",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Text(
                                    text = formatSeconds(uiState.exerciseTimerSeconds),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = uiState.exerciseTimerCountUp,
                                onClick = { workoutViewModel.toggleExerciseTimerMode() },
                                label = { Text(if (uiState.exerciseTimerCountUp) "تصاعدي" else "تنازلي") },
                            )
                            IconButton(
                                onClick = { workoutViewModel.toggleExerciseTimer() },
                                modifier = Modifier.testTag("workout_exercise_timer_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (uiState.exerciseTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "تشغيل أو إيقاف موقت التمرين",
                                )
                            }
                            IconButton(onClick = { workoutViewModel.resetExerciseTimer() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "إعادة ضبط الموقت")
                            }
                        }
                    }
                }
            }

            if (currentBlock.planned.warmup || currentBlock.planned.cooldown) {
                item {
                    OutlinedButton(
                        onClick = { workoutViewModel.skipCurrentWarmupOrCooldown() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (currentBlock.planned.warmup) "تخطي الإحماء والبدء بالتمارين" else "تخطي التهدئة")
                    }
                }
            }

            // Set rows
            itemsIndexed(currentBlock.sets) { setIdx, row ->
                AthleticCard(
                    containerColor = if (row.completed) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                    borderColor = if (row.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "المجموعة ${row.setNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Button(
                            onClick = { workoutViewModel.completeSet(uiState.currentBlockIndex, setIdx) },
                            modifier = Modifier.testTag("complete_set_${uiState.currentBlockIndex}_$setIdx"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (row.completed) "مكتملة" else "تم")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Weight kg stepper + quick 1..5 kg chips
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الوزن (كجم)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    workoutViewModel.updateSetValues(
                                        uiState.currentBlockIndex,
                                        setIdx,
                                        weightKg = (row.actualWeightKg - 0.5).coerceAtLeast(0.0),
                                        existingPr = currentPr,
                                    )
                                }) { Text("-", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                                Text(
                                    text = FitnessCalculator.formatDecimal(row.actualWeightKg),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(onClick = {
                                    workoutViewModel.updateSetValues(
                                        uiState.currentBlockIndex,
                                        setIdx,
                                        weightKg = row.actualWeightKg + 0.5,
                                        existingPr = currentPr,
                                    )
                                }) { Text("+", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                            }
                        }

                        // Reps stepper
                        Column(modifier = Modifier.weight(1f)) {
                            Text("التكرارات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    workoutViewModel.updateSetValues(
                                        uiState.currentBlockIndex,
                                        setIdx,
                                        reps = (row.actualReps - 1).coerceAtLeast(1),
                                    )
                                }) { Text("-", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                                Text(
                                    text = "${row.actualReps}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(onClick = {
                                    workoutViewModel.updateSetValues(
                                        uiState.currentBlockIndex,
                                        setIdx,
                                        reps = row.actualReps + 1,
                                    )
                                }) { Text("+", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    // Quick home iron weight chips (0, 1, 2, 3, 4, 5 kg)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        listOf(0.0, 1.0, 2.0, 3.0, 4.0, 5.0).forEach { w ->
                            Surface(
                                color = if (row.actualWeightKg == w) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        workoutViewModel.updateSetValues(
                                            uiState.currentBlockIndex,
                                            setIdx,
                                            weightKg = w,
                                            existingPr = currentPr,
                                        )
                                    },
                            ) {
                                Text(
                                    text = "${w.toInt()} كجم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.actualWeightKg == w) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("الصعوبة (RPE):", style = MaterialTheme.typography.labelSmall)
                        listOf(6, 7, 8, 9, 10).forEach { rpeVal ->
                            FilterChip(
                                selected = row.rpe == rpeVal,
                                onClick = {
                                    workoutViewModel.updateSetValues(
                                        uiState.currentBlockIndex,
                                        setIdx,
                                        rpe = rpeVal,
                                        rir = 10 - rpeVal,
                                    )
                                },
                                label = { Text("$rpeVal") },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { workoutViewModel.addExtraSet(uiState.currentBlockIndex) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة مجموعة")
                    }
                    OutlinedButton(
                        onClick = { showSkipDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تخطي التمرين")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = currentBlock.notes,
                    onValueChange = { workoutViewModel.updateBlockNotes(uiState.currentBlockIndex, it) },
                    label = { Text("ملاحظاتك على هذا التمرين") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Button(
                    onClick = {
                        workoutViewModel.finishWorkout(userWeightKg, existingRecords, onWorkoutFinished)
                    },
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("workout_complete_session_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("إنهاء وحفظ التمرين", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SessionSummaryScreen(
    summary: SessionSummaryData,
    onDone: () -> Unit,
) {
    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                AthleticCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "إنجاز",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("أحسنت! تم حفظ جلستك", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("استمرارك يصنع الفرق يومياً.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                AthleticCard {
                    Text("ملخص الأداء", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    SummaryRow("المدة الإجمالية", "${summary.durationMinutes} دقيقة")
                    SummaryRow("عدد التمارين المنجزة", "${summary.exerciseCount}")
                    SummaryRow("إجمالي المجموعات", "${summary.totalSets}")
                    SummaryRow("الحجم التدريبي الكلي", "${FitnessCalculator.formatDecimal(summary.totalVolumeKg)} كجم")
                    SummaryRow("السعرات المحروقة التقريبية", "${summary.estimatedCaloriesBurned.toInt()} سعرة")
                }
            }

            if (summary.newPersonalRecords.isNotEmpty()) {
                item {
                    AthleticCard(containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)) {
                        Text("أرقام شخصية جديدة!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        summary.newPersonalRecords.forEach { name ->
                            Text("• رقم قياسي جديد في: $name", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (summary.overloadSuggestions.isNotEmpty()) {
                item {
                    AthleticCard {
                        Text("اقتراحات الزيادة التدريجية للجلسة القادمة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        summary.overloadSuggestions.forEach { sug ->
                            Text("• ${sug.messageAr}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("summary_done_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("العودة للرئيسية", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
