package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.FitnessCalculator
import com.example.model.MealFoodItem
import com.example.model.MealLog
import com.example.model.MealSource
import com.example.model.MealType
import com.example.model.StepLog
import com.example.model.UserProfile
import com.example.model.WorkoutSession
import com.example.ui.components.AthleticCard
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.components.TagPill
import com.example.viewmodel.AiNutritionUiState
import java.io.File
import kotlin.math.roundToInt

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
            decoder.isMutableRequired = true
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
} catch (_: Exception) {
    null
}

private fun createTempMealPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "meal_photos").apply { mkdirs() }
    val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NutritionScreen(
    profile: UserProfile,
    meals: List<MealLog>,
    sessions: List<WorkoutSession>,
    stepLogs: List<StepLog>,
    liveTodaySteps: Int,
    aiState: AiNutritionUiState,
    onAnalyzeByText: (String) -> Unit,
    onAnalyzeByImage: (Bitmap, String) -> Unit,
    onResetAiState: () -> Unit,
    onSaveMeal: (MealType, MealSource, List<MealFoodItem>, String) -> Unit,
    onDeleteMeal: (String) -> Unit,
) {
    val context = LocalContext.current
    val todayKey = remember { FitnessCalculator.todayDateKey() }
    val targets = remember(profile) { FitnessCalculator.calculateNutritionTargets(profile) }
    val todayMeals = remember(meals, todayKey) { meals.filter { it.dateKey == todayKey } }

    val todaySteps = maxOf(liveTodaySteps, stepLogs.firstOrNull { it.dateKey == todayKey }?.steps ?: 0)
    val stepBonus = if (profile.addStepCaloriesToDaily) {
        FitnessCalculator.calculateStepCalories(todaySteps, profile.weightKg).roundToInt()
    } else 0
    val workoutBonus = if (profile.addWorkoutCaloriesToDaily) {
        sessions.filter { it.dateKey == todayKey }.sumOf { it.estimatedCaloriesBurned }.roundToInt()
    } else 0
    val finalTarget = targets.targetCalories + stepBonus + workoutBonus

    val eatenCalories = todayMeals.sumOf { it.totalCalories }.roundToInt()
    val eatenProtein = todayMeals.sumOf { it.totalProtein }.roundToInt()
    val eatenCarbs = todayMeals.sumOf { it.totalCarbs }.roundToInt()
    val eatenFat = todayMeals.sumOf { it.totalFat }.roundToInt()

    var showTextAiDialog by remember { mutableStateOf(false) }
    var showPhotoAiDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var editingMeal by remember { mutableStateOf<MealLog?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var photoHint by remember { mutableStateOf("") }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                showPhotoAiDialog = true
                onAnalyzeByImage(bmp, photoHint)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                showPhotoAiDialog = true
                onAnalyzeByImage(bmp, photoHint)
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempMealPhotoUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            permissionMessage = "لم يتم منح إذن الكاميرا. يمكنك اختيار صورة من المعرض بدون إذن إضافي."
        }
    }

    if (showTextAiDialog) {
        AiMealAnalyzerDialog(
            isPhotoMode = false,
            aiState = aiState,
            hint = photoHint,
            onHintChange = { photoHint = it },
            onRunTextAnalysis = onAnalyzeByText,
            onPickGallery = {},
            onTakeCamera = {},
            onSave = { mealType, items ->
                onSaveMeal(mealType, MealSource.AI_TEXT, items, "")
                onResetAiState()
                showTextAiDialog = false
            },
            onDismiss = {
                onResetAiState()
                showTextAiDialog = false
            },
        )
    }

    if (showPhotoAiDialog) {
        AiMealAnalyzerDialog(
            isPhotoMode = true,
            aiState = aiState,
            hint = photoHint,
            onHintChange = { photoHint = it },
            onRunTextAnalysis = {},
            onPickGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onTakeCamera = {
                val hasPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    val uri = createTempMealPhotoUri(context)
                    pendingCameraUri = uri
                    takePictureLauncher.launch(uri)
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onSave = { mealType, items ->
                onSaveMeal(mealType, MealSource.AI_PHOTO, items, "")
                onResetAiState()
                showPhotoAiDialog = false
            },
            onDismiss = {
                onResetAiState()
                showPhotoAiDialog = false
            },
        )
    }

    if (showManualDialog || editingMeal != null) {
        ManualMealDialog(
            existingMeal = editingMeal,
            onDismiss = {
                showManualDialog = false
                editingMeal = null
            },
            onSave = { mealType, items, existingId ->
                val src = editingMeal?.sourceEnum ?: MealSource.MANUAL
                onSaveMeal(mealType, src, items, existingId)
                showManualDialog = false
                editingMeal = null
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(22.dp)),
            ) {
                DrawableBannerImage(
                    resId = R.drawable.img_nutrition_banner,
                    contentDescription = "تخطيط الوجبات الصحية",
                    overlayAlpha = 0.65f,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "السعرات والتغذية اليومية",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("المستهلك", style = MaterialTheme.typography.labelSmall, color = Color(0xFFDCE6F2))
                            Text("$eatenCalories سعرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column {
                            Text("الهدف اليومي", style = MaterialTheme.typography.labelSmall, color = Color(0xFFDCE6F2))
                            Text("$finalTarget سعرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFFF7433))
                        }
                        Column {
                            Text("المتبقي", style = MaterialTheme.typography.labelSmall, color = Color(0xFFDCE6F2))
                            Text("${(finalTarget - eatenCalories)} سعرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                        }
                    }
                }
            }
        }

        item {
            AthleticCard {
                Text("الماكروز اليوم", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                MacroProgressRow("البروتين", eatenProtein, targets.suggestedProteinGrams, MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                MacroProgressRow("الكاربوهيدرات", eatenCarbs, targets.suggestedCarbsGrams, MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.height(8.dp))
                MacroProgressRow("الدهون", eatenFat, targets.suggestedFatGrams, MaterialTheme.colorScheme.tertiary)
            }
        }

        if (permissionMessage != null) {
            item {
                MedicalDisclaimerCard(text = permissionMessage.orEmpty())
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showTextAiDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("nutrition_ai_text_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("حساب وجبة بالاسم (ذكاء اصطناعي)", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showPhotoAiDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("nutrition_ai_photo_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصوير الأكل")
                    }
                    OutlinedButton(
                        onClick = { showManualDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("nutrition_manual_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إدخال يدوي")
                    }
                }
            }
        }

        item {
            MedicalDisclaimerCard(
                text = "تنبيه: حساب السعرات الحرارية والماكروز بالذكاء الاصطناعي أو المعادلات تقديري وقد يختلف حسب طريقة الطهي، ولا يُغني عن استشارة مختص التغذية أو الطبيب."
            )
        }

        item {
            Text(
                text = "وجبات اليوم (${todayMeals.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        if (todayMeals.isEmpty()) {
            item {
                AthleticCard {
                    Text(
                        text = "لم تسجّل أي وجبة اليوم بعد. أضف وجبتك بالاسم أو بالصورة أو يدوياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(todayMeals, key = { it.id }) { meal ->
                AthleticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TagPill(text = meal.mealTypeEnum.labelAr)
                            TagPill(
                                text = meal.sourceEnum.labelAr,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(meal.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row {
                            IconButton(onClick = { editingMeal = meal }) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل الوجبة", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteMeal(meal.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف الوجبة", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    meal.items.forEach { item ->
                        Text(
                            text = "• ${item.name} (${FitnessCalculator.formatDecimal(item.quantity)} ${item.unit}) — ${item.calories.roundToInt()} سعرة",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "الإجمالي: ${meal.totalCalories.roundToInt()} سعرة • بروتين ${meal.totalProtein.roundToInt()}جم • كارب ${meal.totalCarbs.roundToInt()}جم • دهون ${meal.totalFat.roundToInt()}جم",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroProgressRow(label: String, current: Int, target: Int, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$current / $target جم", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(7.dp),
            color = color,
            strokeCap = StrokeCap.Round,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMealAnalyzerDialog(
    isPhotoMode: Boolean,
    aiState: AiNutritionUiState,
    hint: String,
    onHintChange: (String) -> Unit,
    onRunTextAnalysis: (String) -> Unit,
    onPickGallery: () -> Unit,
    onTakeCamera: () -> Unit,
    onSave: (MealType, List<MealFoodItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    var description by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf(MealType.LUNCH) }
    var editableItems by remember(aiState) {
        mutableStateOf(
            if (aiState is AiNutritionUiState.Success) aiState.result.items else emptyList()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPhotoMode) "تحليل صورة الأكل" else "حساب السعرات بالاسم") },
        text = {
            Column(
                modifier = Modifier
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("نوع الوجبة", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealType.entries.forEach { t ->
                        FilterChip(selected = mealType == t, onClick = { mealType = t }, label = { Text(t.labelAr) })
                    }
                }

                if (!isPhotoMode) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("اكتب اسم الأكل والكمية") },
                        placeholder = { Text("مثال: 2 بيضة مسلوقة + خبز بر + كوب شاي") },
                        modifier = Modifier.fillMaxWidth().testTag("ai_meal_text_input"),
                    )
                    Button(
                        onClick = { onRunTextAnalysis(description) },
                        enabled = aiState !is AiNutritionUiState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("ai_meal_analyze_button"),
                    ) {
                        Text("تحليل السعرات الآن")
                    }
                } else {
                    OutlinedTextField(
                        value = hint,
                        onValueChange = onHintChange,
                        label = { Text("وصف إضافي اختياري (مثال: الحجم متوسط)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onTakeCamera,
                            modifier = Modifier.weight(1f).testTag("ai_camera_button"),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("الكاميرا")
                        }
                        OutlinedButton(
                            onClick = onPickGallery,
                            modifier = Modifier.weight(1f).testTag("ai_gallery_button"),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("المعرض")
                        }
                    }
                }

                when (aiState) {
                    AiNutritionUiState.Idle -> Unit
                    AiNutritionUiState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("جارٍ تحليل الوجبة...")
                        }
                    }
                    is AiNutritionUiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = aiState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    is AiNutritionUiState.Success -> {
                        if (aiState.result.needsClarification) {
                            Text(
                                text = "تنبيه: يرجى مراجعة الكميات المقدرة وتعديلها إذا لزم.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(aiState.result.summaryNoteAr, style = MaterialTheme.typography.bodySmall)
                        editableItems.forEachIndexed { idx, item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(item.name, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = item.calories.roundToInt().toString(),
                                            onValueChange = { v ->
                                                val cal = v.filter(Char::isDigit).toDoubleOrNull() ?: 0.0
                                                val m = editableItems.toMutableList()
                                                m[idx] = item.copy(calories = cal)
                                                editableItems = m
                                            },
                                            label = { Text("سعرات") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = item.protein.roundToInt().toString(),
                                            onValueChange = { v ->
                                                val p = v.filter(Char::isDigit).toDoubleOrNull() ?: 0.0
                                                val m = editableItems.toMutableList()
                                                m[idx] = item.copy(protein = p)
                                                editableItems = m
                                            },
                                            label = { Text("بروتين") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (editableItems.isNotEmpty()) {
                Button(
                    onClick = { onSave(mealType, editableItems) },
                    modifier = Modifier.testTag("ai_meal_save_button"),
                ) {
                    Text("حفظ الوجبة")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualMealDialog(
    existingMeal: MealLog?,
    onDismiss: () -> Unit,
    onSave: (MealType, List<MealFoodItem>, String) -> Unit,
) {
    var mealType by remember { mutableStateOf(existingMeal?.mealTypeEnum ?: MealType.LUNCH) }
    val first = existingMeal?.items?.firstOrNull()
    var foodName by remember { mutableStateOf(first?.name ?: "") }
    var quantity by remember { mutableStateOf(first?.quantity?.roundToInt()?.toString() ?: "100") }
    var unit by remember { mutableStateOf(first?.unit ?: "جم") }
    var calories by remember { mutableStateOf(first?.calories?.roundToInt()?.toString() ?: "") }
    var protein by remember { mutableStateOf(first?.protein?.roundToInt()?.toString() ?: "0") }
    var carbs by remember { mutableStateOf(first?.carbs?.roundToInt()?.toString() ?: "0") }
    var fat by remember { mutableStateOf(first?.fat?.roundToInt()?.toString() ?: "0") }

    val valid = foodName.isNotBlank() && (calories.toDoubleOrNull() != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingMeal != null) "تعديل الوجبة" else "إضافة وجبة يدوياً") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealType.entries.forEach { t ->
                        FilterChip(selected = mealType == t, onClick = { mealType = t }, label = { Text(t.labelAr) })
                    }
                }
                OutlinedTextField(
                    value = foodName,
                    onValueChange = { foodName = it },
                    label = { Text("اسم الطعام *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it.filter(Char::isDigit) },
                        label = { Text("الكمية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("الوحدة") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = calories,
                    onValueChange = { calories = it.filter(Char::isDigit) },
                    label = { Text("السعرات الحرارية *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it.filter(Char::isDigit) },
                        label = { Text("بروتين") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it.filter(Char::isDigit) },
                        label = { Text("كارب") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it.filter(Char::isDigit) },
                        label = { Text("دهون") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val item = MealFoodItem(
                        name = foodName.trim(),
                        quantity = quantity.toDoubleOrNull() ?: 100.0,
                        unit = unit.ifBlank { "جم" },
                        calories = calories.toDoubleOrNull() ?: 0.0,
                        protein = protein.toDoubleOrNull() ?: 0.0,
                        carbs = carbs.toDoubleOrNull() ?: 0.0,
                        fat = fat.toDoubleOrNull() ?: 0.0,
                        confidence = 1.0,
                    )
                    onSave(mealType, listOf(item), existingMeal?.id.orEmpty())
                },
                enabled = valid,
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
