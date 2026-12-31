package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.MealFoodItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NutritionAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class MealAnalysisResult(
    val items: List<MealFoodItem>,
    val summaryNoteAr: String,
    val needsClarification: Boolean,
)

class NutritionAiRepository {

    private val mealSchema = Schema.obj(
        properties = mapOf(
            "needsClarification" to Schema.boolean(
                description = "True if the food description or photo is too blurry/ambiguous and user should verify portions"
            ),
            "summaryNoteAr" to Schema.string(
                description = "Brief Arabic note about the meal estimate or any ambiguity"
            ),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Food item name in Arabic"),
                        "quantity" to Schema.double(description = "Estimated numeric quantity"),
                        "unit" to Schema.string(description = "Arabic unit like جم، مل، حبة، كوب"),
                        "calories" to Schema.double(description = "Estimated kilocalories"),
                        "protein" to Schema.double(description = "Protein in grams"),
                        "carbs" to Schema.double(description = "Carbohydrates in grams"),
                        "fat" to Schema.double(description = "Fat in grams"),
                        "confidence" to Schema.double(description = "Confidence score from 0.0 to 1.0"),
                    )
                ),
                description = "List of detected food items with nutritional estimates"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mealSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            أنت خبير تغذية عربي دقيق. قدّر السعرات الحرارية والماكروز (بروتين، كاربوهيدرات، دهون) بالغرام للأطعمة العربية والعالمية.
            - أجب باللغة العربية فقط في أسماء الأطعمة والوحدات والملاحظة.
            - التزم بالوحدات الشائعة (جم، حبة، كوب، ملعقة، صحن).
            - إذا كانت الصورة غير واضحة أو لم يُحدد الوزن في النص، قدّر الحصة المعتادة وضع needsClarification = true مع درجة ثقة أقل في confidence.
            - تذكر أن هذه تقديرات تغذوية عامة وليست نصيحة طبية.
            """.trimIndent()
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary AI model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeByText(description: String): MealAnalysisResult {
        val promptText = "حلل الوجبة التالية وقدّر السعرات والماكروز لكل عنصر: $description"
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseMealJson(rawJson)
    }

    suspend fun analyzeByImage(bitmap: Bitmap, optionalHint: String = ""): MealAnalysisResult {
        val scaled = scaleBitmapSafely(bitmap, maxDimension = 1024)
        val prompt = content {
            image(scaled)
            text(
                buildString {
                    append("حلل الطعام الظاهر في الصورة وقدّر مكوناته وسعراته والماكروز.")
                    if (optionalHint.isNotBlank()) {
                        append(" ملاحظة المستخدم: ")
                        append(optionalHint)
                    }
                }
            )
        }
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseMealJson(rawJson)
    }

    private fun parseMealJson(jsonString: String): MealAnalysisResult {
        if (jsonString.isBlank()) {
            throw IllegalStateException("لم يُرجع نموذج الذكاء الاصطناعي بيانات، يرجى المحاولة مرة أخرى.")
        }
        val root = JSONObject(jsonString)
        val needsClarification = root.optBoolean("needsClarification", false)
        val summary = root.optString("summaryNoteAr", "تقدير غذائي بالذكاء الاصطناعي")
        val arr = root.optJSONArray("items")
        val items = mutableListOf<MealFoodItem>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                items.add(
                    MealFoodItem(
                        name = obj.optString("name", "وجبة"),
                        quantity = obj.optDouble("quantity", 100.0).coerceAtLeast(1.0),
                        unit = obj.optString("unit", "جم"),
                        calories = obj.optDouble("calories", 0.0).coerceAtLeast(0.0),
                        protein = obj.optDouble("protein", 0.0).coerceAtLeast(0.0),
                        carbs = obj.optDouble("carbs", 0.0).coerceAtLeast(0.0),
                        fat = obj.optDouble("fat", 0.0).coerceAtLeast(0.0),
                        confidence = obj.optDouble("confidence", 0.8).coerceIn(0.0, 1.0),
                    )
                )
            }
        }
        if (items.isEmpty()) {
            throw IllegalStateException("تعذر تمييز مكونات واضحة. يرجى توضيح الصورة أو كتابة اسم الأكل.")
        }
        return MealAnalysisResult(
            items = items,
            summaryNoteAr = summary,
            needsClarification = needsClarification,
        )
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
