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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FitnessCalculator
import com.example.model.UserProfile
import com.example.model.WeightEntry
import com.example.ui.components.AthleticCard
import com.example.ui.components.ChartPoint
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.components.TrendLineChart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightAndProgressScreen(
    profile: UserProfile,
    weights: List<WeightEntry>,
    onBack: () -> Unit,
    onLogWeight: (Double, String?) -> Unit,
    onDeleteWeight: (String) -> Unit,
) {
    var weightInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    val parsedWeight = weightInput.replace(",", ".").toDoubleOrNull()
    val valid = parsedWeight != null && parsedWeight in 20.0..300.0

    val targets = remember(profile) { FitnessCalculator.calculateNutritionTargets(profile) }
    val latest = weights.firstOrNull()?.weightKg ?: profile.weightKg
    val startWeight = weights.lastOrNull()?.weightKg ?: latest
    val totalDelta = latest - startWeight

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("متابعة الوزن بالكيلوغرام") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AthleticCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                    Text(
                        text = "الوزن الحالي: ${FitnessCalculator.formatDecimal(latest)} كجم",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    val deltaSign = if (totalDelta > 0) "+" else ""
                    Text(
                        text = "التغير عن البداية: $deltaSign${FitnessCalculator.formatDecimal(totalDelta)} كجم",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("تسجيل وزن جديد (كجم) *") },
                        placeholder = { Text("مثال: 74.5") },
                        suffix = { Text("كجم") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("weight_log_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("ملاحظة (اختياري، مثل: صباحاً قبل الأكل)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (valid) {
                                onLogWeight(parsedWeight!!, noteInput.takeIf { it.isNotBlank() })
                                weightInput = ""
                                noteInput = ""
                            }
                        },
                        enabled = valid,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("weight_save_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("حفظ الوزن الجديد", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                AthleticCard {
                    Text("منحنى تغير الوزن", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    val points = weights.take(20).reversed().map {
                        ChartPoint(label = it.dateKey.takeLast(5), value = it.weightKg.toFloat())
                    }
                    TrendLineChart(points = points, unitSuffix = "كجم")
                }
            }

            item {
                AthleticCard {
                    Text("تقدير السعرات والبروتين (معادلة Mifflin-St Jeor)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    WeightRow("الحرق الأساسي (BMR)", "${targets.bmr} سعرة")
                    WeightRow("الحرق اليومي المتوقع (TDEE)", "${targets.tdee} سعرة")
                    WeightRow("السعرات المستهدفة لهدفك", "${targets.targetCalories} سعرة")
                    WeightRow("البروتين المقترح", "${targets.suggestedProteinGrams} جم / يوم")
                }
            }

            item {
                MedicalDisclaimerCard(
                    text = "تنبيه طبي: هذه الأرقام تقديرية تعتمد على معادلات رياضية عامة لمتابعة اللياقة وليست نصيحة طبية."
                )
            }

            item {
                Text("سجل القياسات (${weights.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(weights, key = { it.id }) { entry ->
                AthleticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${FitnessCalculator.formatDecimal(entry.weightKg)} كجم",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = FitnessCalculator.formatDateArabic(entry.dateKey),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!entry.note.isNullOrBlank()) {
                                Text(entry.note, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(onClick = { onDeleteWeight(entry.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف القراءة", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
