package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.model.ExperienceLevel
import com.example.model.FitnessGoal
import com.example.model.Gender
import com.example.ui.components.AthleticCard
import com.example.ui.components.DrawableBannerImage
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AuthScreen(
    onSignedIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun handleGoogleCredential(isAutoSignIn: Boolean) {
        val activity = context.findActivity() ?: return
        val credentialManager = CredentialManager.create(context)
        val serverClientId = context.getString(R.string.default_web_client_id)

        val request = if (isAutoSignIn) {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()
            GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        } else {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        }

        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            Firebase.auth.signInWithCredential(firebaseCred).await()
            onSignedIn()
        } else {
            errorMessage = "نوع بيانات الاعتماد غير مدعوم، حاول مرة أخرى."
        }
    }

    LaunchedEffect(Unit) {
        try {
            handleGoogleCredential(isAutoSignIn = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            // Normal for first-time sign-in
        } catch (_: GetCredentialCancellationException) {
            // User dismissed
        } catch (_: Exception) {
            // Let user tap button manually
        }
    }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    ) {
                        DrawableBannerImage(
                            resId = R.drawable.img_hero_home,
                            contentDescription = "تجهيزات التمرين المنزلي",
                            overlayAlpha = 0.62f,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                text = "تمرين البيت",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "مدربك الرياضي المنزلي: جدول ذكي لأدواتك، عروض حركية واضحة، سعرات وخطوات يومية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    AthleticCard {
                        Text(
                            text = "لماذا نسجل الدخول بحساب جوجل؟",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val features = listOf(
                            Icons.Default.FitnessCenter to "حفظ جدولك وأوزانك وأرقامك القياسية سحابياً",
                            Icons.Default.AutoAwesome to "تحليل سعرات الأكل بالاسم أو صورة الكاميرا بالذكاء الاصطناعي",
                            Icons.AutoMirrored.Filled.DirectionsWalk to "مزامنة عدّاد الخطوات وتقدّم الوزن بالكيلوغرام",
                        )
                        features.forEach { (icon, label) ->
                            Row(
                                modifier = Modifier.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.padding(top = 20.dp)) {
                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isLoading) return@Button
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                try {
                                    handleGoogleCredential(isAutoSignIn = false)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: GetCredentialCancellationException) {
                                    // User cancelled cleanly
                                } catch (e: Exception) {
                                    errorMessage = "تعذر تسجيل الدخول: ${e.localizedMessage ?: "تأكد من الاتصال وحاول مجدداً"}"
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("جارٍ تسجيل الدخول...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "متابعة بحساب جوجل",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "بياناتك محمية ومزمنة سحابياً مع دعم العمل دون إنترنت للتمارين والعدّاد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    onComplete: (
        name: String,
        age: Int,
        gender: Gender,
        heightCm: Int,
        weightKg: Double,
        goal: FitnessGoal,
        experience: ExperienceLevel,
        workoutDaysPerWeek: Int,
        dailyStepGoal: Int,
    ) -> Unit,
) {
    var showForm by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var ageText by remember { mutableStateOf("28") }
    var gender by remember { mutableStateOf(Gender.MALE) }
    var heightText by remember { mutableStateOf("175") }
    var weightText by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf(FitnessGoal.GENERAL_FITNESS) }
    var experience by remember { mutableStateOf(ExperienceLevel.BEGINNER) }
    var daysPerWeek by remember { mutableIntStateOf(4) }
    var stepGoal by remember { mutableIntStateOf(8000) }
    var customStepText by remember { mutableStateOf("") }

    val parsedAge = ageText.toIntOrNull()
    val parsedHeight = heightText.toIntOrNull()
    val parsedWeight = weightText.replace(",", ".").toDoubleOrNull()
    val weightValid = parsedWeight != null && parsedWeight in 20.0..300.0
    val ageValid = parsedAge != null && parsedAge in 10..100
    val heightValid = parsedHeight != null && parsedHeight in 100..250
    val nameValid = name.trim().isNotEmpty()
    val formValid = nameValid && ageValid && heightValid && weightValid

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            if (!showForm) {
                val slides = listOf(
                    Triple(
                        "جدول بيت مخصص لأدواتك",
                        "رتّب أيامك (أرجل، صدر، باي، ظهر، راحة) بما يناسب السير والدمبل والأوزان الخفيفة من 1 إلى 5 كجم.",
                        Icons.Default.FitnessCenter,
                    ),
                    Triple(
                        "عروض مرئية واضحة وموقت ذكي",
                        "شاهد حركة كل تمرين خطوة بخطوة مع خريطة العضلات وموقت التمرين والراحة وتسجيل الأوزان بالكيلوغرام.",
                        Icons.Default.CheckCircle,
                    ),
                    Triple(
                        "سعرات الأكل وعدّاد الخطوات",
                        "احسب سعرات وجباتك بالاسم أو بالتصوير وتابع خطواتك اليومية ووزنك بالكيلوغرام في مكان واحد.",
                        Icons.Default.Restaurant,
                    ),
                )

                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { showForm = true },
                            modifier = Modifier.testTag("onboarding_skip_button"),
                        ) {
                            Text("تخطي للملف الشخصي")
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f),
                    ) { page ->
                        val (title, desc, icon) = slides[page]
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(24.dp)),
                            ) {
                                DrawableBannerImage(
                                    resId = R.drawable.img_onboarding_workout,
                                    contentDescription = title,
                                    overlayAlpha = 0.48f,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp)
                                        .size(52.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(3) { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(if (pagerState.currentPage == idx) 12.dp else 8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (pagerState.currentPage == idx) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            }
                                        )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (pagerState.currentPage < 2) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                } else {
                                    showForm = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("onboarding_next_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(if (pagerState.currentPage < 2) "التالي" else "إعداد بياناتي الآن")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "إعداد ملفك الرياضي",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "الوزن بالكيلوغرام إلزامي لبناء جدول التمرين وحساب السعرات والخطوات بدقة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("الاسم") },
                        singleLine = true,
                        isError = name.isNotEmpty() && !nameValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it.filter(Char::isDigit).take(3) },
                            label = { Text("العمر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = ageText.isNotEmpty() && !ageValid,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_age_input"),
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it.filter(Char::isDigit).take(3) },
                            label = { Text("الطول (سم)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = heightText.isNotEmpty() && !heightValid,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_height_input"),
                        )
                    }

                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("الوزن الحالي بالكيلوغرام (إلزامي) *") },
                        placeholder = { Text("مثال: 75") },
                        suffix = { Text("كجم") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = !weightValid,
                        supportingText = {
                            if (!weightValid) {
                                Text("أدخل الوزن بالكيلوغرام بين 20 و 300 للمتابعة")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_weight_input"),
                    )

                    Text("الجنس", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Gender.entries.forEach { g ->
                            FilterChip(
                                selected = gender == g,
                                onClick = { gender = g },
                                label = { Text(g.labelAr) },
                            )
                        }
                    }

                    Text("هدفك الأساسي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FitnessGoal.entries.forEach { g ->
                            FilterChip(
                                selected = goal == g,
                                onClick = { goal = g },
                                label = { Text(g.labelAr) },
                            )
                        }
                    }

                    Text("مستوى الخبرة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExperienceLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = experience == lvl,
                                onClick = { experience = lvl },
                                label = { Text(lvl.labelAr) },
                            )
                        }
                    }

                    Text("أيام التمرين في الأسبوع: $daysPerWeek أيام", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..7).forEach { d ->
                            FilterChip(
                                selected = daysPerWeek == d,
                                onClick = { daysPerWeek = d },
                                label = { Text("$d") },
                            )
                        }
                    }

                    Text("هدف الخطوات اليومي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5000, 8000, 10000).forEach { target ->
                            FilterChip(
                                selected = stepGoal == target && customStepText.isBlank(),
                                onClick = {
                                    stepGoal = target
                                    customStepText = ""
                                },
                                label = { Text("$target خطوة") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customStepText,
                        onValueChange = {
                            customStepText = it.filter(Char::isDigit).take(5)
                            customStepText.toIntOrNull()?.let { v ->
                                if (v in 1000..50000) stepGoal = v
                            }
                        },
                        label = { Text("أو أدخل هدف خطوات مخصص") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (formValid) {
                                onComplete(
                                    name.trim(),
                                    parsedAge!!,
                                    gender,
                                    parsedHeight!!,
                                    parsedWeight!!,
                                    goal,
                                    experience,
                                    daysPerWeek,
                                    stepGoal.coerceIn(1000, 50000),
                                )
                            }
                        },
                        enabled = formValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_submit_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = "حفظ وإنشاء جدولي المنزلي",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedButton(
                        onClick = { showForm = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("الرجوع للشرائح")
                    }
                }
            }
        }
    }
}
