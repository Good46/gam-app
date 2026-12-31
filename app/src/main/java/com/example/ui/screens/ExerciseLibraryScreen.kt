package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseCatalog
import com.example.data.FitnessCalculator
import com.example.model.DemoAngle
import com.example.model.DifficultyLevel
import com.example.model.EquipmentItem
import com.example.model.Exercise
import com.example.model.ExerciseType
import com.example.model.MuscleGroup
import com.example.ui.components.AthleticCard
import com.example.ui.components.ExerciseMovementCanvas
import com.example.ui.components.MuscleMapDiagram
import com.example.ui.components.TagPill

enum class ExerciseSortMode(val labelAr: String) {
    MUSCLE("حسب العضلة"),
    NAME("أبجدياً"),
    DIFFICULTY("حسب الصعوبة"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseLibraryScreen(
    equipment: List<EquipmentItem>,
    reduceMotion: Boolean,
    onOpenExercise: (String) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedMuscle by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    var selectedDifficulty by rememberSaveable { mutableStateOf<DifficultyLevel?>(null) }
    var selectedType by rememberSaveable { mutableStateOf<ExerciseType?>(null) }
    var onlyCompatible by rememberSaveable { mutableStateOf(false) }
    var showMuscleMap by rememberSaveable { mutableStateOf(false) }
    var mapBackView by rememberSaveable { mutableStateOf(false) }
    var sortMode by rememberSaveable { mutableStateOf(ExerciseSortMode.MUSCLE) }

    val availableTags = remember(equipment) {
        FitnessCalculator.deriveEquipmentTags(equipment)
    }

    val filteredExercises by remember(
        searchQuery, selectedMuscle, selectedDifficulty, selectedType, onlyCompatible, sortMode, availableTags
    ) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val list = ExerciseCatalog.allExercises.filter { ex ->
                val matchesQuery = q.isEmpty() ||
                    ex.nameAr.lowercase().contains(q) ||
                    ex.nameEn.lowercase().contains(q) ||
                    ex.muscleGroup.labelAr.contains(q)
                val matchesMuscle = selectedMuscle == null || ex.muscleGroup == selectedMuscle
                val matchesDiff = selectedDifficulty == null || ex.difficulty == selectedDifficulty
                val matchesType = selectedType == null || ex.exerciseType == selectedType
                val matchesEquip = !onlyCompatible || FitnessCalculator.isExerciseSupported(ex, availableTags)
                matchesQuery && matchesMuscle && matchesDiff && matchesType && matchesEquip
            }
            when (sortMode) {
                ExerciseSortMode.MUSCLE -> list.sortedBy { it.muscleGroup.ordinal }
                ExerciseSortMode.NAME -> list.sortedBy { it.nameAr }
                ExerciseSortMode.DIFFICULTY -> list.sortedBy { it.difficulty.rank }
            }
        }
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
                Column {
                    Text(
                        text = "مكتبة التمارين (${ExerciseCatalog.allExercises.size} تمريناً)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "عرض حركي مرئي لكل تمرين مع خريطة العضلات",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilterChip(
                    selected = showMuscleMap,
                    onClick = { showMuscleMap = !showMuscleMap },
                    label = { Text("خريطة الجسم") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = "عرض خريطة العضلات",
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("library_muscle_map_toggle"),
                )
            }
        }

        if (showMuscleMap) {
            item {
                AthleticCard {
                    MuscleMapDiagram(
                        primaryMuscle = selectedMuscle,
                        showBackView = mapBackView,
                        onToggleView = { mapBackView = it },
                        interactiveOnSelectMuscle = { clicked ->
                            selectedMuscle = if (selectedMuscle == clicked) null else clicked
                        },
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث بالاسم العربي أو الإنجليزي (مثال: سكوات، Bicep)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input"),
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedMuscle == null,
                        onClick = { selectedMuscle = null },
                        label = { Text("الكل") },
                    )
                }
                items(MuscleGroup.entries) { muscle ->
                    FilterChip(
                        selected = selectedMuscle == muscle,
                        onClick = { selectedMuscle = if (selectedMuscle == muscle) null else muscle },
                        label = { Text(muscle.labelAr) },
                    )
                }
            }
        }

        item {
            AthleticCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "مناسب لأدواتي المتوفرة فقط",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = onlyCompatible,
                        onCheckedChange = { onlyCompatible = it },
                        modifier = Modifier.testTag("library_compatible_switch"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DifficultyLevel.entries.forEach { diff ->
                        FilterChip(
                            selected = selectedDifficulty == diff,
                            onClick = { selectedDifficulty = if (selectedDifficulty == diff) null else diff },
                            label = { Text(diff.labelAr) },
                        )
                    }
                    ExerciseType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = if (selectedType == type) null else type },
                            label = { Text(type.labelAr) },
                        )
                    }
                    ExerciseSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sortMode == mode,
                            onClick = { sortMode = mode },
                            label = { Text(mode.labelAr) },
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "النتائج: ${filteredExercises.size} تمرين",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(filteredExercises, key = { it.id }) { ex ->
            val supported = FitnessCalculator.isExerciseSupported(ex, availableTags)
            ExerciseLibraryCard(
                exercise = ex,
                supported = supported,
                reduceMotion = reduceMotion,
                onClick = { onOpenExercise(ex.id) },
            )
        }
    }
}

@Composable
private fun ExerciseLibraryCard(
    exercise: Exercise,
    supported: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    AthleticCard(
        onClick = onClick,
        modifier = Modifier.testTag("exercise_card_${exercise.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF101D30)),
            ) {
                ExerciseMovementCanvas(
                    animationKey = exercise.animationKey,
                    equipmentTags = exercise.equipmentRequired,
                    angle = exercise.demoAngles.firstOrNull() ?: DemoAngle.SIDE,
                    isPlaying = !reduceMotion,
                    speedMultiplier = 1f,
                    reduceMotion = reduceMotion,
                    altText = exercise.altTextAr,
                    isThumbnail = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exercise.nameAr,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = exercise.nameEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TagPill(text = exercise.muscleGroup.labelAr)
                    TagPill(
                        text = exercise.difficulty.labelAr,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (!supported) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "أداة غير متوفرة",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "يتطلب: ${exercise.equipmentRequired.joinToString("، ") { it.labelAr }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFBBF24),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
