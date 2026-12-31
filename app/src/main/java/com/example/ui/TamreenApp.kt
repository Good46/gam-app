package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.FitnessRepository
import com.example.data.NutritionAiRepository
import com.example.notifications.WorkoutFeedbackManager
import com.example.sensors.StepCounterManager
import com.example.ui.screens.AthleticStatsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExerciseDemoScreen
import com.example.ui.screens.ExerciseLibraryScreen
import com.example.ui.screens.LiveWorkoutScreen
import com.example.ui.screens.NutritionScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SessionSummaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StepsScreen
import com.example.ui.screens.WeightAndProgressScreen
import com.example.ui.screens.WorkoutHistoryScreen
import com.example.viewmodel.ActiveWorkoutViewModel
import com.example.viewmodel.DataState
import com.example.viewmodel.MainAppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val SCHEDULE = "schedule"
    const val LIBRARY = "library"
    const val NUTRITION = "nutrition"
    const val STEPS = "steps"
    const val SETTINGS = "settings"
    const val WEIGHT = "weight"
    const val HISTORY = "history"
    const val STATS = "stats"
    const val WORKOUT_LIVE = "workout_live"
    const val WORKOUT_SUMMARY = "workout_summary"
    const val EXERCISE_DEMO = "exercise_demo/{exerciseId}"

    fun exerciseDemo(id: String): String = "exercise_demo/$id"
}

private data class TopTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
)

private val topTabs = listOf(
    TopTabItem(AppRoutes.DASHBOARD, "الرئيسية", Icons.Default.Home, "tab_dashboard"),
    TopTabItem(AppRoutes.SCHEDULE, "الجدول", Icons.Default.CalendarMonth, "tab_schedule"),
    TopTabItem(AppRoutes.LIBRARY, "التمارين", Icons.Default.FitnessCenter, "tab_library"),
    TopTabItem(AppRoutes.NUTRITION, "السعرات", Icons.Default.Restaurant, "tab_nutrition"),
    TopTabItem(AppRoutes.STEPS, "الخطوات", Icons.AutoMirrored.Filled.DirectionsWalk, "tab_steps"),
)

@Composable
fun TamreenApp() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onSignedIn = { currentUser = auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedTamreenShell(
                user = user,
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTamreenShell(
    user: FirebaseUser,
    onSignedOut: () -> Unit,
) {
    val appContext = LocalContext.current.applicationContext
    val repository = remember(user.uid) { FitnessRepository(appContext) }
    val nutritionAi = remember(user.uid) { NutritionAiRepository() }
    val stepManager = remember(user.uid) { StepCounterManager(appContext) }
    val feedbackManager = remember(user.uid) { WorkoutFeedbackManager(appContext) }

    DisposableEffect(user.uid) {
        onDispose {
            stepManager.stopListening()
            feedbackManager.release()
        }
    }

    val mainViewModel: MainAppViewModel = viewModel(
        key = "main_${user.uid}",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainAppViewModel(
                    appContext = appContext,
                    userId = user.uid,
                    repository = repository,
                    nutritionAi = nutritionAi,
                    stepCounterManager = stepManager,
                ) as T
            }
        }
    )

    val activeWorkoutViewModel: ActiveWorkoutViewModel = viewModel(
        key = "workout_${user.uid}",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ActiveWorkoutViewModel(
                    userId = user.uid,
                    repository = repository,
                    feedbackManager = feedbackManager,
                ) as T
            }
        }
    )

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val weights by mainViewModel.weightsState.collectAsStateWithLifecycle()
    val equipment by mainViewModel.equipmentState.collectAsStateWithLifecycle()
    val workoutDays by mainViewModel.workoutDaysState.collectAsStateWithLifecycle()
    val sessions by mainViewModel.sessionsState.collectAsStateWithLifecycle()
    val personalRecords by mainViewModel.personalRecordsState.collectAsStateWithLifecycle()
    val mealLogs by mainViewModel.mealLogsState.collectAsStateWithLifecycle()
    val stepLogs by mainViewModel.stepLogsState.collectAsStateWithLifecycle()
    val liveStepState by mainViewModel.liveStepState.collectAsStateWithLifecycle()
    val aiNutritionState by mainViewModel.aiNutritionState.collectAsStateWithLifecycle()
    val statusMessage by mainViewModel.statusMessage.collectAsStateWithLifecycle()
    val activeWorkoutState by activeWorkoutViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearStatusMessage()
        }
    }

    when (val state = profileState) {
        is DataState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("جارٍ تحميل بياناتك...")
                }
            }
        }

        is DataState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = {
                        Firebase.auth.signOut()
                        onSignedOut()
                    }) {
                        Text("إعادة تسجيل الدخول")
                    }
                }
            }
        }

        is DataState.Ready -> {
            val profile = state.data
            if (profile == null || !profile.onboardingCompleted) {
                OnboardingScreen(
                    initialName = user.displayName.orEmpty(),
                    onComplete = { name, age, gender, heightCm, weightKg, goal, exp, days, stepGoal ->
                        mainViewModel.completeOnboarding(
                            name = name,
                            age = age,
                            gender = gender,
                            heightCm = heightCm,
                            weightKg = weightKg,
                            goal = goal,
                            experience = exp,
                            workoutDaysPerWeek = days,
                            dailyStepGoal = stepGoal,
                        )
                    },
                )
                return
            }

            // Start live step sensor automatically if enabled and permitted
            LaunchedEffect(profile.stepsEnabled) {
                val permGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(
                        appContext,
                        Manifest.permission.ACTIVITY_RECOGNITION
                    ) == PackageManager.PERMISSION_GRANTED
                if (profile.stepsEnabled && permGranted) {
                    mainViewModel.startStepTrackingIfEnabled()
                }
            }

            val navController = rememberNavController()
            val backEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backEntry?.destination?.route ?: AppRoutes.DASHBOARD
            val showMainChrome = currentRoute in topTabs.map { it.route }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (showMainChrome) {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = "تمرين البيت",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                actions = {
                                    IconButton(
                                        onClick = { navController.navigate(AppRoutes.SETTINGS) },
                                        modifier = Modifier.testTag("topbar_settings_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "الإعدادات والأدوات",
                                        )
                                    }
                                },
                            )
                        }
                    },
                    bottomBar = {
                        if (showMainChrome && !useNavigationRail) {
                            NavigationBar {
                                topTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(AppRoutes.DASHBOARD) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (showMainChrome && useNavigationRail) {
                            NavigationRail {
                                topTabs.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentRoute == tab.route,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(AppRoutes.DASHBOARD) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = AppRoutes.DASHBOARD,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(AppRoutes.DASHBOARD) {
                                DashboardScreen(
                                    profile = profile,
                                    workoutDays = workoutDays,
                                    sessions = sessions,
                                    weights = weights,
                                    meals = mealLogs,
                                    stepLogs = stepLogs,
                                    liveTodaySteps = liveStepState.todaySteps,
                                    onStartWorkoutDay = { day ->
                                        activeWorkoutViewModel.startFromDay(day)
                                        navController.navigate(AppRoutes.WORKOUT_LIVE)
                                    },
                                    onOpenSchedule = { navController.navigate(AppRoutes.SCHEDULE) },
                                    onOpenLibrary = { navController.navigate(AppRoutes.LIBRARY) },
                                    onOpenNutrition = { navController.navigate(AppRoutes.NUTRITION) },
                                    onOpenSteps = { navController.navigate(AppRoutes.STEPS) },
                                    onOpenWeightProgress = { navController.navigate(AppRoutes.WEIGHT) },
                                    onOpenHistory = { navController.navigate(AppRoutes.HISTORY) },
                                    onOpenStats = { navController.navigate(AppRoutes.STATS) },
                                )
                            }

                            composable(AppRoutes.SCHEDULE) {
                                ScheduleScreen(
                                    profile = profile,
                                    workoutDays = workoutDays,
                                    onGenerateAutoPlan = mainViewModel::generateAutoWeeklyPlan,
                                    onSaveWorkoutDay = mainViewModel::saveWorkoutDay,
                                    onStartWorkoutDay = { day ->
                                        activeWorkoutViewModel.startFromDay(day)
                                        navController.navigate(AppRoutes.WORKOUT_LIVE)
                                    },
                                    onOpenExercise = { exId ->
                                        navController.navigate(AppRoutes.exerciseDemo(exId))
                                    },
                                )
                            }

                            composable(AppRoutes.LIBRARY) {
                                ExerciseLibraryScreen(
                                    equipment = equipment,
                                    reduceMotion = profile.reduceMotion,
                                    onOpenExercise = { exId ->
                                        navController.navigate(AppRoutes.exerciseDemo(exId))
                                    },
                                )
                            }

                            composable(AppRoutes.NUTRITION) {
                                NutritionScreen(
                                    profile = profile,
                                    meals = mealLogs,
                                    sessions = sessions,
                                    stepLogs = stepLogs,
                                    liveTodaySteps = liveStepState.todaySteps,
                                    aiState = aiNutritionState,
                                    onAnalyzeByText = mainViewModel::analyzeMealByText,
                                    onAnalyzeByImage = mainViewModel::analyzeMealByImage,
                                    onResetAiState = mainViewModel::resetAiNutritionState,
                                    onSaveMeal = mainViewModel::saveMeal,
                                    onDeleteMeal = mainViewModel::deleteMeal,
                                )
                            }

                            composable(AppRoutes.STEPS) {
                                StepsScreen(
                                    profile = profile,
                                    stepLogs = stepLogs,
                                    liveStepState = liveStepState,
                                    onPermissionGranted = mainViewModel::startStepTrackingIfEnabled,
                                    onSetManualTodaySteps = { steps ->
                                        stepManager.setManualSteps(steps)
                                        mainViewModel.syncTodaySteps(steps, manualOverride = true)
                                    },
                                    onSavePastDaySteps = mainViewModel::savePastDaySteps,
                                )
                            }

                            composable(
                                route = AppRoutes.EXERCISE_DEMO,
                                arguments = listOf(navArgument("exerciseId") { type = NavType.StringType }),
                            ) { entry ->
                                val exId = entry.arguments?.getString("exerciseId").orEmpty()
                                ExerciseDemoScreen(
                                    exerciseId = exId,
                                    reduceMotion = profile.reduceMotion,
                                    onSpeakCue = feedbackManager::speakArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenExercise = { nextId ->
                                        navController.navigate(AppRoutes.exerciseDemo(nextId))
                                    },
                                    onAddToDay = mainViewModel::addExerciseToDay,
                                    onStartSingleExercise = { ex ->
                                        activeWorkoutViewModel.startSingleExercise(ex)
                                        navController.navigate(AppRoutes.WORKOUT_LIVE)
                                    },
                                )
                            }

                            composable(AppRoutes.WORKOUT_LIVE) {
                                LiveWorkoutScreen(
                                    uiState = activeWorkoutState,
                                    userWeightKg = profile.weightKg,
                                    existingRecords = personalRecords,
                                    reduceMotion = profile.reduceMotion,
                                    workoutViewModel = activeWorkoutViewModel,
                                    onSpeakCue = feedbackManager::speakArabic,
                                    onExitWithoutSaving = {
                                        activeWorkoutViewModel.clearSession()
                                        navController.popBackStack()
                                    },
                                    onWorkoutFinished = {
                                        navController.navigate(AppRoutes.WORKOUT_SUMMARY) {
                                            popUpTo(AppRoutes.WORKOUT_LIVE) { inclusive = true }
                                        }
                                    },
                                )
                            }

                            composable(AppRoutes.WORKOUT_SUMMARY) {
                                val sum = activeWorkoutState.summary
                                if (sum != null) {
                                    SessionSummaryScreen(
                                        summary = sum,
                                        onDone = {
                                            activeWorkoutViewModel.clearSession()
                                            navController.popBackStack(AppRoutes.DASHBOARD, false)
                                        },
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Button(onClick = { navController.popBackStack(AppRoutes.DASHBOARD, false) }) {
                                            Text("العودة للرئيسية")
                                        }
                                    }
                                }
                            }

                            composable(AppRoutes.WEIGHT) {
                                WeightAndProgressScreen(
                                    profile = profile,
                                    weights = weights,
                                    onBack = { navController.popBackStack() },
                                    onLogWeight = mainViewModel::logBodyWeight,
                                    onDeleteWeight = mainViewModel::deleteWeightEntry,
                                )
                            }

                            composable(AppRoutes.HISTORY) {
                                WorkoutHistoryScreen(
                                    sessions = sessions,
                                    onBack = { navController.popBackStack() },
                                    onRepeatToday = mainViewModel::repeatSessionToToday,
                                    onDeleteSession = mainViewModel::deleteWorkoutSession,
                                )
                            }

                            composable(AppRoutes.STATS) {
                                AthleticStatsScreen(
                                    sessions = sessions,
                                    personalRecords = personalRecords,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(AppRoutes.SETTINGS) {
                                SettingsScreen(
                                    profile = profile,
                                    equipment = equipment,
                                    onBack = { navController.popBackStack() },
                                    onUpdateProfile = mainViewModel::updateProfile,
                                    onSaveEquipment = mainViewModel::saveEquipmentItem,
                                    onDeleteEquipment = mainViewModel::deleteEquipmentItem,
                                    onExportBackupJson = mainViewModel::exportBackupJson,
                                    onShowMessage = mainViewModel::showStatusMessage,
                                    onSignedOut = onSignedOut,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
