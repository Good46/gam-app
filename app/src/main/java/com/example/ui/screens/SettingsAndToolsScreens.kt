package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.FitnessCalculator
import com.example.model.EquipmentCategory
import com.example.model.EquipmentItem
import com.example.model.ExperienceLevel
import com.example.model.FitnessGoal
import com.example.model.Gender
import com.example.model.UserProfile
import com.example.ui.components.AthleticCard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    equipment: List<EquipmentItem>,
    onBack: () -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onSaveEquipment: (EquipmentItem) -> Unit,
    onDeleteEquipment: (String) -> Unit,
    onExportBackupJson: () -> String,
    onShowMessage: (String) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showProfileDialog by remember { mutableStateOf(false) }
    var showEquipmentDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var isSigningOut by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateProfile(profile.copy(remindersEnabled = true))
        } else {
            onShowMessage("لم يتم منح إذن الإشعارات")
        }
    }

    val exportDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = onExportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onShowMessage("تم تصدير النسخة الاحتياطية بنجاح")
            } catch (_: Exception) {
                onShowMessage("تعذر حفظ ملف النسخة الاحتياطية")
            }
        }
    }

    val importDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    val obj = JSONObject(text)
                    val pObj = obj.optJSONObject("profile")
                    if (pObj != null) {
                        val imported = profile.copy(
                            name = pObj.optString("name", profile.name).ifBlank { profile.name },
                            age = pObj.optInt("age", profile.age).coerceIn(10, 100),
                            heightCm = pObj.optInt("heightCm", profile.heightCm).coerceIn(100, 250),
                            weightKg = pObj.optDouble("weightKg", profile.weightKg).coerceIn(20.0, 300.0),
                            dailyStepGoal = pObj.optInt("dailyStepGoal", profile.dailyStepGoal).coerceIn(1000, 50000),
                        )
                        onUpdateProfile(imported)
                        onShowMessage("تمت استعادة بيانات الملف الشخصي من النسخة الاحتياطية")
                    } else {
                        onShowMessage("ملف النسخة الاحتياطية لا يحتوي على ملف شخصي صالح")
                    }
                }
            } catch (_: Exception) {
                onShowMessage("تعذر قراءة ملف النسخة الاحتياطية")
            }
        }
    }

    if (showProfileDialog) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showProfileDialog = false },
            onSave = { updated ->
                onUpdateProfile(updated)
                showProfileDialog = false
            },
        )
    }

    if (showEquipmentDialog) {
        ManageEquipmentDialog(
            equipment = equipment,
            onSave = onSaveEquipment,
            onDelete = onDeleteEquipment,
            onDismiss = { showEquipmentDialog = false },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("عن تطبيق تمرين البيت") },
            text = {
                Text(
                    "تطبيق تمرين البيت مصمم لممارسة التمارين الرياضية في المنزل بأدوات بسيطة مثل السير والدمبل وأوزان الحديد الخفيفة (1-5 كجم).\n\n" +
                        "الخصوصية: تُخزّن بياناتك بشكل خاص تحت حساب جوجل الخاص بك فقط ولا تتم مشاركتها مع أي طرف ثالث. تقديرات السعرات استرشادية وليست بديلاً عن الرعاية الطبية.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("حسناً") }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("تسجيل الخروج") },
            text = { Text("سيتم تسجيل الخروج من حساب جوجل على هذا الجهاز مع بقاء بياناتك محفوظة في السحابة.") },
            confirmButton = {
                Button(
                    enabled = !isSigningOut,
                    onClick = {
                        isSigningOut = true
                        scope.launch {
                            try {
                                withContext(NonCancellable) {
                                    try {
                                        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                                    } catch (_: Exception) {
                                    }
                                    Firebase.auth.signOut()
                                }
                                showSignOutConfirm = false
                                onSignedOut()
                            } catch (e: CancellationException) {
                                throw e
                            } finally {
                                isSigningOut = false
                            }
                        }
                    },
                ) { Text("تأكيد الخروج") }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("إلغاء") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات والأدوات") },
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
                AthleticCard(onClick = { showProfileDialog = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${FitnessCalculator.formatDecimal(profile.weightKg)} كجم • ${profile.heightCm} سم • ${profile.goalEnum.labelAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("تعديل", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                AthleticCard(
                    onClick = { showEquipmentDialog = true },
                    modifier = Modifier.testTag("settings_equipment_card"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("أدوات التمرين المتوفرة في البيت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val activeCount = equipment.count { it.available }
                            Text("$activeCount أداة مفعّلة (سير، دمبل، أوزان 1-5 كجم)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("إدارة", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                AthleticCard {
                    Text("التذكيرات والخطوات والسعرات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingSwitchRow(
                        title = "تذكير التمرين اليومي (${String.format("%02d:%02d", profile.reminderHour, profile.reminderMinute)})",
                        checked = profile.remindersEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val has = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                if (!has) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@SettingSwitchRow
                                }
                            }
                            onUpdateProfile(profile.copy(remindersEnabled = enable))
                        },
                    )
                    if (profile.remindersEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            listOf(7, 17, 18, 20).forEach { hr ->
                                FilterChip(
                                    selected = profile.reminderHour == hr,
                                    onClick = { onUpdateProfile(profile.copy(reminderHour = hr, reminderMinute = 0)) },
                                    label = { Text("$hr:00") },
                                )
                            }
                        }
                    }

                    SettingSwitchRow(
                        title = "تشغيل عدّاد الخطوات التلقائي",
                        checked = profile.stepsEnabled,
                        onCheckedChange = { onUpdateProfile(profile.copy(stepsEnabled = it)) },
                    )
                    SettingSwitchRow(
                        title = "إشعار عند الوصول لهدف الخطوات",
                        checked = profile.stepGoalNotifyEnabled,
                        onCheckedChange = { onUpdateProfile(profile.copy(stepGoalNotifyEnabled = it)) },
                    )
                    SettingSwitchRow(
                        title = "إضافة سعرات التمرين للهدف اليومي",
                        checked = profile.addWorkoutCaloriesToDaily,
                        onCheckedChange = { onUpdateProfile(profile.copy(addWorkoutCaloriesToDaily = it)) },
                    )
                    SettingSwitchRow(
                        title = "إضافة سعرات المشي للهدف اليومي",
                        checked = profile.addStepCaloriesToDaily,
                        onCheckedChange = { onUpdateProfile(profile.copy(addStepCaloriesToDaily = it)) },
                    )
                    SettingSwitchRow(
                        title = "تقليل الحركة في العروض المرئية (إتاحة الوصول)",
                        checked = profile.reduceMotion,
                        onCheckedChange = { onUpdateProfile(profile.copy(reduceMotion = it)) },
                    )
                }
            }

            item {
                AthleticCard {
                    Text("النسخ الاحتياطي المحلي (JSON)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { exportDocLauncher.launch("tamreen_albayt_backup_${FitnessCalculator.todayDateKey()}.json") },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصدير JSON")
                        }
                        OutlinedButton(
                            onClick = { importDocLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("استيراد")
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showAboutDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("عن التطبيق وسياسة الخصوصية")
                }
            }

            item {
                Button(
                    onClick = { showSignOutConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_sign_out_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تسجيل الخروج", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit,
) {
    var name by remember { mutableStateOf(profile.name) }
    var age by remember { mutableStateOf(profile.age.toString()) }
    var height by remember { mutableStateOf(profile.heightCm.toString()) }
    var weight by remember { mutableStateOf(FitnessCalculator.formatDecimal(profile.weightKg)) }
    var stepGoal by remember { mutableStateOf(profile.dailyStepGoal.toString()) }
    var gender by remember { mutableStateOf(profile.genderEnum) }
    var goal by remember { mutableStateOf(profile.goalEnum) }
    var exp by remember { mutableStateOf(profile.experienceEnum) }
    var days by remember { mutableIntStateOf(profile.workoutDaysPerWeek) }

    val w = weight.replace(",", ".").toDoubleOrNull()
    val valid = name.isNotBlank() && (age.toIntOrNull() in 10..100) && (height.toIntOrNull() in 100..250) && (w != null && w in 20.0..300.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الملف الشخصي") },
        text = {
            Column(
                modifier = Modifier.height(400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = age, onValueChange = { age = it.filter(Char::isDigit) }, label = { Text("العمر") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = height, onValueChange = { height = it.filter(Char::isDigit) }, label = { Text("الطول (سم)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("الوزن (كجم)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = stepGoal, onValueChange = { stepGoal = it.filter(Char::isDigit) }, label = { Text("هدف الخطوات اليومي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gender.entries.forEach { g -> FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g.labelAr) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FitnessGoal.entries.forEach { g -> FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g.labelAr) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExperienceLevel.entries.forEach { e -> FilterChip(selected = exp == e, onClick = { exp = e }, label = { Text(e.labelAr) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d -> FilterChip(selected = days == d, onClick = { days = d }, label = { Text("$d أيام") }) }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = {
                    onSave(
                        profile.copy(
                            name = name.trim(),
                            age = age.toInt(),
                            heightCm = height.toInt(),
                            weightKg = w!!,
                            dailyStepGoal = (stepGoal.toIntOrNull() ?: 8000).coerceIn(1000, 50000),
                            gender = gender.name,
                            goal = goal.name,
                            experience = exp.name,
                            workoutDaysPerWeek = days,
                        )
                    )
                },
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageEquipmentDialog(
    equipment: List<EquipmentItem>,
    onSave: (EquipmentItem) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    var newWeight by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf(EquipmentCategory.WEIGHTS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("أدوات البيت المتوفرة") },
        text = {
            Column(
                modifier = Modifier.height(420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                equipment.forEach { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.nameAr, fontWeight = FontWeight.Medium)
                                val wLabel = item.weightKg?.let { "${FitnessCalculator.formatDecimal(it)} كجم • " }.orEmpty()
                                Text("$wLabel${item.categoryEnum.labelAr}", style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(
                                checked = item.available,
                                onCheckedChange = { onSave(item.copy(available = it)) },
                            )
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف الأداة", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("إضافة أداة جديدة", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("اسم الأداة (مثال: مطاط مقاومة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newWeight,
                    onValueChange = { newWeight = it },
                    label = { Text("الوزن بالكيلوغرام (اختياري)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EquipmentCategory.entries.forEach { cat ->
                        FilterChip(selected = newCategory == cat, onClick = { newCategory = cat }, label = { Text(cat.labelAr) })
                    }
                }
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onSave(
                                EquipmentItem(
                                    nameAr = newName.trim(),
                                    category = newCategory.name,
                                    weightKg = newWeight.replace(",", ".").toDoubleOrNull(),
                                    available = true,
                                )
                            )
                            newName = ""
                            newWeight = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة الأداة")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("تم") }
        },
    )
}
