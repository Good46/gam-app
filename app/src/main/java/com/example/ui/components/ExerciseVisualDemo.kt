package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DemoAngle
import com.example.model.EquipmentTag
import com.example.model.Exercise
import com.example.model.ExerciseAnimationKey
import com.example.model.MuscleGroup
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive 60fps Canvas biomechanical demonstration player for every exercise (Section 20).
 * Supports Play/Pause, 0.5x / 1x / 1.5x speed, Front/Side/Start-End angles, Reduce Motion, and Fullscreen.
 */
@Composable
fun ExerciseVisualDemoPlayer(
    exercise: Exercise,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    onSpeakCue: ((String) -> Unit)? = null,
    onOpenFullscreen: (() -> Unit)? = null,
) {
    var isPlaying by remember(exercise.id) { mutableStateOf(!reduceMotion) }
    var speed by remember(exercise.id) { mutableFloatStateOf(1.0f) }
    var selectedAngle by remember(exercise.id) {
        mutableStateOf(exercise.demoAngles.firstOrNull() ?: DemoAngle.SIDE)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF101D30), Color(0xFF182A44))
                    )
                )
        ) {
            ExerciseMovementCanvas(
                animationKey = exercise.animationKey,
                equipmentTags = exercise.equipmentRequired,
                angle = selectedAngle,
                isPlaying = isPlaying && !reduceMotion,
                speedMultiplier = speed,
                reduceMotion = reduceMotion,
                altText = exercise.altTextAr,
                isThumbnail = false,
                modifier = Modifier.fillMaxSize(),
            )

            // Top overlay badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color(0xAA0B1320),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = if (reduceMotion) "وضع ثابت (تقليل الحركة)" else selectedAngle.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onSpeakCue != null) {
                        IconButton(
                            onClick = {
                                val text = "${exercise.nameAr}. ${exercise.steps.firstOrNull().orEmpty()}"
                                onSpeakCue(text)
                            },
                            modifier = Modifier.testTag("demo_tts_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "تعليق صوتي عربي للتمرين",
                                tint = Color.White,
                            )
                        }
                    }
                    if (onOpenFullscreen != null) {
                        IconButton(
                            onClick = onOpenFullscreen,
                            modifier = Modifier.testTag("demo_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "عرض ملء الشاشة",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            // Bottom play/pause & speed controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0x990B1320))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier.testTag("demo_play_pause_button"),
                    ) {
                        Icon(
                            imageVector = if (isPlaying && !reduceMotion) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل العرض",
                            tint = Color(0xFFFF7433),
                        )
                    }
                    Text(
                        text = if (isPlaying && !reduceMotion) "تشغيل مستمر" else "متوقف",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0.5f to "0.5x", 1.0f to "1x", 1.5f to "1.5x").forEach { (spd, label) ->
                        val active = speed == spd
                        Surface(
                            color = if (active) Color(0xFFFF7433) else Color(0x33FFFFFF),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { speed = spd }
                                .padding(horizontal = 2.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Angle selector chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            exercise.demoAngles.forEach { angle ->
                FilterChip(
                    selected = selectedAngle == angle,
                    onClick = { selectedAngle = angle },
                    label = { Text(angle.labelAr) },
                    modifier = Modifier.testTag("demo_angle_${angle.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
fun ExerciseFullscreenDemoDialog(
    exercise: Exercise,
    reduceMotion: Boolean,
    onSpeakCue: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0B1320),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exercise.nameAr,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${exercise.muscleGroup.labelAr} • ${exercise.breathing}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFAEC0D6),
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق ملء الشاشة",
                            tint = Color.White,
                        )
                    }
                }

                ExerciseVisualDemoPlayer(
                    exercise = exercise,
                    reduceMotion = reduceMotion,
                    onSpeakCue = onSpeakCue,
                    onOpenFullscreen = null,
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    color = Color(0xFF152238),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "نقاط الشكل السريع:",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFFF7433),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        exercise.steps.take(3).forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExerciseMovementCanvas(
    animationKey: ExerciseAnimationKey,
    equipmentTags: List<EquipmentTag>,
    angle: DemoAngle,
    isPlaying: Boolean,
    speedMultiplier: Float,
    reduceMotion: Boolean,
    altText: String,
    isThumbnail: Boolean,
    modifier: Modifier = Modifier,
) {
    var cycleProgress by remember(animationKey) { mutableFloatStateOf(0.25f) }

    LaunchedEffect(isPlaying, speedMultiplier, reduceMotion, angle, animationKey) {
        if (!isPlaying || reduceMotion || angle == DemoAngle.START_END) return@LaunchedEffect
        var lastFrameMs = 0L
        while (true) {
            withFrameMillis { frameMs ->
                if (lastFrameMs != 0L) {
                    val dtSec = (frameMs - lastFrameMs).coerceAtMost(64L) / 1000f
                    val cycleDurationSec = 2.6f / speedMultiplier.coerceIn(0.5f, 2f)
                    cycleProgress = (cycleProgress + dtSec / cycleDurationSec) % 1f
                }
                lastFrameMs = frameMs
            }
        }
    }

    val phase = if (reduceMotion) 0.5f else (0.5f - 0.5f * cos(cycleProgress * 2f * PI.toFloat()))
    val primaryOrange = Color(0xFFFF7433)
    val accentBlue = Color(0xFF4DA8DA)
    val bodyColor = Color(0xFFF1F5F9)
    val limbSecondary = Color(0xFF94A3B8)

    if (angle == DemoAngle.START_END && !isThumbnail) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 26.dp)
                .semantics { contentDescription = altText },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0f to "نقطة البداية", 1f to "نقطة النهاية").forEach { (staticPhase, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF142238)),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawExerciseFigure(
                            key = animationKey,
                            equipment = equipmentTags,
                            phase = staticPhase,
                            isFront = false,
                            primary = primaryOrange,
                            accent = accentBlue,
                            body = bodyColor,
                            limbBack = limbSecondary,
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp),
                    )
                }
            }
        }
    } else {
        Canvas(
            modifier = modifier.semantics { contentDescription = altText }
        ) {
            drawExerciseFigure(
                key = animationKey,
                equipment = equipmentTags,
                phase = phase,
                isFront = angle == DemoAngle.FRONT,
                primary = primaryOrange,
                accent = accentBlue,
                body = bodyColor,
                limbBack = limbSecondary,
            )
        }
    }
}

private fun DrawScope.drawExerciseFigure(
    key: ExerciseAnimationKey,
    equipment: List<EquipmentTag>,
    phase: Float,
    isFront: Boolean,
    primary: Color,
    accent: Color,
    body: Color,
    limbBack: Color,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val floorY = h * 0.84f
    val u = minOf(w, h) * 0.0085f
    val strokeMain = (5.2f * u).coerceAtLeast(3f)
    val strokeLimb = (4.2f * u).coerceAtLeast(2.5f)
    val headR = (6.8f * u).coerceAtLeast(4f)

    // Subtle floor line
    drawLine(
        color = Color.White.copy(alpha = 0.16f),
        start = Offset(w * 0.12f, floorY),
        end = Offset(w * 0.88f, floorY),
        strokeWidth = (2f * u).coerceAtLeast(1.5f),
        cap = StrokeCap.Round,
    )

    val hasDumbbell = EquipmentTag.DUMBBELL in equipment || EquipmentTag.LIGHT_PLATES in equipment || EquipmentTag.BARBELL in equipment
    val hasBand = EquipmentTag.RESISTANCE_BAND in equipment
    val hasMat = EquipmentTag.MAT in equipment
    val hasChair = EquipmentTag.CHAIR in equipment

    if (hasMat) {
        drawRoundRect(
            color = accent.copy(alpha = 0.3f),
            topLeft = Offset(w * 0.18f, floorY - 3f * u),
            size = Size(w * 0.64f, 3.5f * u),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }

    fun joint(p: Offset, highlight: Boolean = false) {
        drawCircle(
            color = if (highlight) primary else accent,
            radius = (if (highlight) 4.2f else 3f) * u,
            center = p,
        )
    }

    fun seg(a: Offset, b: Offset, color: Color = body, width: Float = strokeLimb) {
        drawLine(color = color, start = a, end = b, strokeWidth = width, cap = StrokeCap.Round)
    }

    fun drawWeightAt(p: Offset) {
        if (!hasDumbbell && !hasBand) return
        if (hasDumbbell) {
            drawRoundRect(
                color = primary,
                topLeft = Offset(p.x - 5.5f * u, p.y - 3f * u),
                size = Size(11f * u, 6f * u),
                cornerRadius = CornerRadius(3f, 3f),
            )
        } else if (hasBand) {
            drawCircle(color = accent, radius = 4f * u, center = p, style = Stroke(2.2f * u))
        }
    }

    when (key) {
        ExerciseAnimationKey.SQUAT, ExerciseAnimationKey.CALF_RAISE -> {
            val isCalf = key == ExerciseAnimationKey.CALF_RAISE
            val drop = if (isCalf) -phase * 6f * u else phase * 18f * u
            val footL = Offset(cx - (if (isFront) 10f * u else 4f * u), floorY)
            val footR = Offset(cx + (if (isFront) 10f * u else 4f * u), floorY)
            val ankleL = Offset(footL.x, floorY + if (isCalf) -phase * 6f * u else 0f)
            val ankleR = Offset(footR.x, floorY + if (isCalf) -phase * 6f * u else 0f)
            val kneeL = Offset(cx - (if (isFront) 12f * u else -10f * u * phase), floorY - 22f * u + drop * 0.4f)
            val kneeR = Offset(cx + (if (isFront) 12f * u else 10f * u * phase), floorY - 22f * u + drop * 0.4f)
            val hip = Offset(cx - (if (isFront) 0f else 11f * u * phase), floorY - 42f * u + drop)
            val shoulder = Offset(cx + (if (isFront) 0f else 5f * u * phase), hip.y - 25f * u)
            val head = Offset(shoulder.x, shoulder.y - 10f * u)
            val handL = Offset(shoulder.x - (if (isFront) 14f * u else -14f * u * phase), shoulder.y + 12f * u - 8f * u * phase)
            val handR = Offset(shoulder.x + (if (isFront) 14f * u else 14f * u * phase), shoulder.y + 12f * u - 8f * u * phase)

            seg(ankleL, kneeL, limbBack); seg(ankleR, kneeR, body)
            seg(kneeL, hip, limbBack); seg(kneeR, hip, body)
            seg(hip, shoulder, body, strokeMain)
            seg(shoulder, handL, limbBack); seg(shoulder, handR, body)
            drawCircle(body, headR, head)
            joint(kneeR, !isCalf); joint(ankleR, isCalf); joint(hip, !isCalf)
            drawWeightAt(handR)
        }

        ExerciseAnimationKey.LUNGE -> {
            val drop = phase * 15f * u
            val frontFoot = Offset(cx + 18f * u, floorY)
            val backFoot = Offset(cx - 20f * u, floorY - 3f * u * phase)
            val frontKnee = Offset(cx + 19f * u, floorY - 20f * u + drop * 0.35f)
            val backKnee = Offset(cx - 12f * u, floorY - 19f * u + drop * 0.85f)
            val hip = Offset(cx, floorY - 41f * u + drop)
            val shoulder = Offset(cx + 2f * u, hip.y - 25f * u)
            val hand = Offset(shoulder.x + 4f * u, hip.y + 4f * u)

            seg(backFoot, backKnee, limbBack); seg(backKnee, hip, limbBack)
            seg(frontFoot, frontKnee, body); seg(frontKnee, hip, body)
            seg(hip, shoulder, body, strokeMain)
            seg(shoulder, hand, primary)
            drawCircle(body, headR, Offset(shoulder.x, shoulder.y - 10f * u))
            joint(frontKnee, true); joint(hip, true)
            drawWeightAt(hand)
        }

        ExerciseAnimationKey.HIP_HINGE -> {
            val lean = phase * 22f * u
            val foot = Offset(cx - 4f * u, floorY)
            val knee = Offset(cx - 1f * u, floorY - 22f * u)
            val hip = Offset(cx - 7f * u * phase, floorY - 42f * u + phase * 4f * u)
            val shoulder = Offset(hip.x + lean, hip.y - 24f * u + phase * 18f * u)
            val hand = Offset(shoulder.x + 2f * u, shoulder.y + 22f * u)
            seg(foot, knee, body); seg(knee, hip, body)
            seg(hip, shoulder, body, strokeMain)
            seg(shoulder, hand, accent)
            drawCircle(body, headR, Offset(shoulder.x + 4f * u * phase, shoulder.y - 9f * u))
            joint(hip, true)
            drawWeightAt(hand)
        }

        ExerciseAnimationKey.GLUTE_BRIDGE -> {
            val lift = phase * 16f * u
            val foot = Offset(cx + 24f * u, floorY)
            val knee = Offset(cx + 15f * u, floorY - 21f * u)
            val hip = Offset(cx - 2f * u, floorY - 4f * u - lift)
            val shoulder = Offset(cx - 24f * u, floorY - 4f * u)
            seg(foot, knee, body); seg(knee, hip, body)
            seg(hip, shoulder, body, strokeMain)
            drawCircle(body, headR * 0.9f, Offset(shoulder.x - 10f * u, floorY - 6f * u))
            joint(hip, true)
        }

        ExerciseAnimationKey.PUSH_UP, ExerciseAnimationKey.PLANK, ExerciseAnimationKey.MOUNTAIN_CLIMBER -> {
            val dip = when (key) {
                ExerciseAnimationKey.PUSH_UP -> phase * 12f * u
                ExerciseAnimationKey.PLANK -> sin(phase * 2f * PI.toFloat()) * 1.5f * u
                else -> 0f
            }
            val hand = Offset(cx + 24f * u, floorY - 2f * u)
            val shoulder = Offset(cx + 21f * u, floorY - 23f * u + dip)
            val elbow = Offset(cx + 27f * u, (hand.y + shoulder.y) * 0.5f)
            val hip = Offset(cx - 3f * u, floorY - 20f * u + dip * 0.65f)
            val foot = Offset(cx - 28f * u, floorY - 2f * u)
            seg(hand, elbow, body); seg(elbow, shoulder, body)
            seg(shoulder, hip, body, strokeMain)
            if (key == ExerciseAnimationKey.MOUNTAIN_CLIMBER) {
                val driveX = cx - 22f * u + phase * 26f * u
                val driveY = floorY - 6f * u - phase * 10f * u
                seg(hip, Offset(driveX, driveY), primary)
                seg(Offset(driveX, driveY), Offset(driveX - 4f * u, floorY - 2f * u), primary)
                seg(hip, foot, limbBack)
            } else {
                seg(hip, foot, body)
            }
            drawCircle(body, headR * 0.9f, Offset(shoulder.x + 9f * u, shoulder.y - 4f * u))
            joint(shoulder, key == ExerciseAnimationKey.PUSH_UP)
            joint(hip, key == ExerciseAnimationKey.PLANK)
        }

        ExerciseAnimationKey.FLOOR_PRESS, ExerciseAnimationKey.CHEST_FLY, ExerciseAnimationKey.CRUNCH -> {
            val headX = cx - 24f * u
            val hip = Offset(cx + 4f * u, floorY - 5f * u)
            val shoulder = Offset(cx - 16f * u, floorY - 6f * u - if (key == ExerciseAnimationKey.CRUNCH) phase * 15f * u else 0f)
            val knee = Offset(cx + 18f * u, floorY - 20f * u)
            val foot = Offset(cx + 28f * u, floorY)
            seg(hip, knee, body); seg(knee, foot, body)
            seg(hip, shoulder, body, strokeMain)
            drawCircle(body, headR * 0.9f, Offset(headX, shoulder.y - 4f * u))
            if (key == ExerciseAnimationKey.CRUNCH) {
                seg(shoulder, Offset(shoulder.x + 8f * u, shoulder.y - 10f * u), primary)
                joint(hip, true)
            } else {
                val armReach = 10f * u + phase * 18f * u
                val hand = Offset(shoulder.x + if (key == ExerciseAnimationKey.CHEST_FLY) 6f * u * phase else 0f, shoulder.y - armReach)
                seg(shoulder, hand, primary)
                joint(shoulder, true)
                drawWeightAt(hand)
            }
        }

        ExerciseAnimationKey.ROW -> {
            val foot = Offset(cx - 4f * u, floorY)
            val hip = Offset(cx - 10f * u, floorY - 36f * u)
            val shoulder = Offset(cx + 14f * u, floorY - 46f * u)
            val handY = floorY - 18f * u - phase * 18f * u
            val hand = Offset(cx + 12f * u - phase * 6f * u, handY)
            val elbow = Offset(shoulder.x - 10f * u * phase, (shoulder.y + hand.y) * 0.5f)
            seg(foot, hip, body)
            seg(hip, shoulder, body, strokeMain)
            seg(shoulder, elbow, primary); seg(elbow, hand, primary)
            drawCircle(body, headR, Offset(shoulder.x + 9f * u, shoulder.y - 7f * u))
            joint(elbow, true); joint(shoulder, true)
            drawWeightAt(hand)
        }

        ExerciseAnimationKey.SUPERMAN -> {
            val arch = phase * 12f * u
            val belly = Offset(cx, floorY - 4f * u)
            val chest = Offset(cx - 18f * u, floorY - 6f * u - arch)
            val hand = Offset(cx - 34f * u, chest.y - 6f * u - arch * 0.4f)
            val foot = Offset(cx + 30f * u, floorY - 5f * u - arch)
            seg(belly, chest, body, strokeMain); seg(chest, hand, primary)
            seg(belly, foot, primary)
            drawCircle(body, headR * 0.85f, Offset(chest.x - 7f * u, chest.y - 6f * u))
            joint(belly, true)
        }

        ExerciseAnimationKey.BICEP_CURL, ExerciseAnimationKey.OVERHEAD_PRESS,
        ExerciseAnimationKey.LATERAL_RAISE, ExerciseAnimationKey.TRICEP_OVERHEAD,
        ExerciseAnimationKey.ARM_CIRCLES, ExerciseAnimationKey.DEEP_BREATHING -> {
            val footL = Offset(cx - 7f * u, floorY)
            val footR = Offset(cx + 7f * u, floorY)
            val hip = Offset(cx, floorY - 36f * u)
            val shoulder = Offset(cx, floorY - 62f * u)
            val shL = Offset(cx - 11f * u, shoulder.y)
            val shR = Offset(cx + 11f * u, shoulder.y)

            seg(footL, hip, limbBack); seg(footR, hip, body)
            seg(Offset(cx - 8f * u, hip.y), Offset(cx + 8f * u, hip.y), body)
            seg(hip, shoulder, body, strokeMain)
            seg(shL, shR, body, strokeMain)
            drawCircle(body, headR, Offset(cx, shoulder.y - 11f * u))

            when (key) {
                ExerciseAnimationKey.BICEP_CURL -> {
                    val elbowR = Offset(shR.x + 2f * u, shR.y + 15f * u)
                    val angleRad = (-0.4f + phase * 2.1f)
                    val handR = Offset(elbowR.x + cos(angleRad) * 14f * u * 0.4f, elbowR.y - sin(angleRad) * 15f * u)
                    val elbowL = Offset(shL.x - 2f * u, shL.y + 15f * u)
                    val handL = Offset(elbowL.x - cos(angleRad) * 14f * u * 0.4f, elbowL.y - sin(angleRad) * 15f * u)
                    seg(shR, elbowR, body); seg(elbowR, handR, primary)
                    seg(shL, elbowL, limbBack); seg(elbowL, handL, primary)
                    joint(elbowR, true)
                    drawWeightAt(handR); drawWeightAt(handL)
                }
                ExerciseAnimationKey.OVERHEAD_PRESS -> {
                    val lift = phase * 24f * u
                    val handR = Offset(shR.x + 3f * u, shR.y + 2f * u - lift)
                    val handL = Offset(shL.x - 3f * u, shL.y + 2f * u - lift)
                    val elbR = Offset(shR.x + 9f * u - phase * 4f * u, (shR.y + handR.y) * 0.5f + 4f * u)
                    val elbL = Offset(shL.x - 9f * u + phase * 4f * u, (shL.y + handL.y) * 0.5f + 4f * u)
                    seg(shR, elbR, body); seg(elbR, handR, primary)
                    seg(shL, elbL, limbBack); seg(elbL, handL, primary)
                    joint(shR, true); joint(shL, true)
                    drawWeightAt(handR); drawWeightAt(handL)
                }
                ExerciseAnimationKey.LATERAL_RAISE -> {
                    val spread = phase * 22f * u
                    val raiseY = shR.y + 24f * u - phase * 25f * u
                    val handR = Offset(shR.x + 5f * u + spread, raiseY)
                    val handL = Offset(shL.x - 5f * u - spread, raiseY)
                    seg(shR, handR, primary); seg(shL, handL, primary)
                    joint(shR, true); joint(shL, true)
                    drawWeightAt(handR); drawWeightAt(handL)
                }
                ExerciseAnimationKey.TRICEP_OVERHEAD -> {
                    val elb = Offset(cx + 5f * u, shoulder.y - 16f * u)
                    val hand = Offset(cx + 3f * u, elb.y + 10f * u - phase * 20f * u)
                    seg(shR, elb, body); seg(elb, hand, primary)
                    joint(elb, true)
                    drawWeightAt(hand)
                }
                ExerciseAnimationKey.ARM_CIRCLES -> {
                    val theta = phase * 2f * PI.toFloat()
                    val handR = Offset(shR.x + 18f * u + cos(theta) * 6f * u, shR.y + sin(theta) * 6f * u)
                    val handL = Offset(shL.x - 18f * u - cos(theta) * 6f * u, shL.y + sin(theta) * 6f * u)
                    seg(shR, handR, primary); seg(shL, handL, primary)
                    drawCircle(accent.copy(alpha = 0.35f), 6f * u, Offset(shR.x + 18f * u, shR.y), style = Stroke(1.8f * u))
                }
                else -> {
                    // DEEP_BREATHING
                    val handR = Offset(shR.x + 8f * u + phase * 10f * u, shR.y + 20f * u - phase * 28f * u)
                    val handL = Offset(shL.x - 8f * u - phase * 10f * u, shL.y + 20f * u - phase * 28f * u)
                    seg(shR, handR, accent); seg(shL, handL, accent)
                    drawCircle(accent.copy(alpha = 0.2f + phase * 0.25f), (8f + phase * 6f) * u, Offset(cx, shoulder.y + 10f * u))
                }
            }
        }

        ExerciseAnimationKey.TRICEP_DIP -> {
            // Chair prop
            val chairX = cx - 22f * u
            val chairTop = floorY - 24f * u
            if (hasChair || true) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.4f),
                    topLeft = Offset(chairX - 10f * u, chairTop),
                    size = Size(20f * u, 24f * u),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }
            val dip = phase * 14f * u
            val hand = Offset(chairX + 8f * u, chairTop)
            val shoulder = Offset(cx - 8f * u, chairTop - 16f * u + dip)
            val elbow = Offset(chairX + 4f * u, (hand.y + shoulder.y) * 0.5f)
            val hip = Offset(cx - 2f * u, chairTop + 2f * u + dip)
            val foot = Offset(cx + 26f * u, floorY)
            seg(hand, elbow, primary); seg(elbow, shoulder, primary)
            seg(shoulder, hip, body, strokeMain); seg(hip, foot, body)
            drawCircle(body, headR * 0.9f, Offset(shoulder.x + 2f * u, shoulder.y - 10f * u))
            joint(elbow, true)
        }

        ExerciseAnimationKey.TREADMILL -> {
            // Treadmill base + upright console
            drawRoundRect(
                color = accent.copy(alpha = 0.45f),
                topLeft = Offset(cx - 32f * u, floorY - 5f * u),
                size = Size(64f * u, 5f * u),
                cornerRadius = CornerRadius(3f, 3f),
            )
            seg(Offset(cx + 24f * u, floorY - 5f * u), Offset(cx + 20f * u, floorY - 48f * u), accent, strokeLimb)
            seg(Offset(cx + 20f * u, floorY - 48f * u), Offset(cx + 12f * u, floorY - 45f * u), primary, strokeMain)

            val swing = sin(phase * 2f * PI.toFloat()) * 14f * u
            val hip = Offset(cx - 4f * u, floorY - 38f * u - kotlin.math.abs(swing) * 0.15f)
            val shoulder = Offset(cx, hip.y - 24f * u)
            seg(hip, shoulder, body, strokeMain)
            seg(hip, Offset(hip.x + swing, floorY - 7f * u), primary)
            seg(hip, Offset(hip.x - swing, floorY - 7f * u), limbBack)
            seg(shoulder, Offset(shoulder.x - swing * 0.7f, shoulder.y + 16f * u), primary)
            drawCircle(body, headR, Offset(shoulder.x + 2f * u, shoulder.y - 10f * u))
        }

        ExerciseAnimationKey.JUMPING_JACK -> {
            val spread = phase * 16f * u
            val jumpY = -phase * 6f * u
            val hip = Offset(cx, floorY - 36f * u + jumpY)
            val shoulder = Offset(cx, floorY - 62f * u + jumpY)
            val footL = Offset(cx - 4f * u - spread, floorY + jumpY)
            val footR = Offset(cx + 4f * u + spread, floorY + jumpY)
            val handL = Offset(cx - 10f * u - spread * 0.8f, shoulder.y + 20f * u - phase * 40f * u)
            val handR = Offset(cx + 10f * u + spread * 0.8f, shoulder.y + 20f * u - phase * 40f * u)
            seg(hip, footL, limbBack); seg(hip, footR, body)
            seg(hip, shoulder, body, strokeMain)
            seg(shoulder, handL, primary); seg(shoulder, handR, primary)
            drawCircle(body, headR, Offset(cx, shoulder.y - 11f * u))
        }

        ExerciseAnimationKey.STRETCH -> {
            val reach = phase * 16f * u
            val footL = Offset(cx - 14f * u, floorY)
            val footR = Offset(cx + 14f * u, floorY)
            val hip = Offset(cx, floorY - 30f * u)
            val shoulder = Offset(cx + reach * 0.6f, floorY - 54f * u + phase * 10f * u)
            val hand = Offset(shoulder.x + reach * 0.5f, shoulder.y + 18f * u)
            seg(hip, footL, limbBack); seg(hip, footR, body)
            seg(hip, shoulder, body, strokeMain)
            seg(shoulder, hand, accent)
            drawCircle(body, headR, Offset(shoulder.x + 3f * u, shoulder.y - 10f * u))
            joint(hip, true)
        }
    }
}

/**
 * Anatomical Front/Back Muscle Map highlighting primary (orange) and secondary (blue) muscles.
 * Can also act as an interactive muscle filter in the Exercise Library.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleMapDiagram(
    primaryMuscle: MuscleGroup?,
    secondaryMuscles: List<MuscleGroup> = emptyList(),
    showBackView: Boolean = false,
    onToggleView: ((Boolean) -> Unit)? = null,
    interactiveOnSelectMuscle: ((MuscleGroup) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val baseFill = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    fun colorFor(group: MuscleGroup): Color = when {
        primaryMuscle == group -> primaryColor
        group in secondaryMuscles -> secondaryColor.copy(alpha = 0.78f)
        else -> baseFill
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (showBackView) "خريطة العضلات (خلفي)" else "خريطة العضلات (أمامي)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            if (onToggleView != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleView(!showBackView) },
                ) {
                    Text(
                        text = if (showBackView) "عرض الأمامي" else "عرض الخلفي",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .width(135.dp)
                    .height(170.dp)
                    .semantics {
                        contentDescription = "خريطة العضلات المستهدفة: ${primaryMuscle?.labelAr ?: "الكل"}"
                    }
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f

                // Head & Neck
                drawCircle(color = baseFill, radius = w * 0.095f, center = Offset(cx, h * 0.10f))
                drawCircle(color = outlineColor, radius = w * 0.095f, center = Offset(cx, h * 0.10f), style = Stroke(2f))
                drawRect(color = baseFill, topLeft = Offset(cx - w * 0.045f, h * 0.16f), size = Size(w * 0.09f, h * 0.06f))

                // Shoulders (deltoids)
                val shColor = colorFor(MuscleGroup.SHOULDERS)
                drawOval(color = shColor, topLeft = Offset(cx - w * 0.28f, h * 0.21f), size = Size(w * 0.14f, h * 0.09f))
                drawOval(color = shColor, topLeft = Offset(cx + w * 0.14f, h * 0.21f), size = Size(w * 0.14f, h * 0.09f))

                if (!showBackView) {
                    // Chest
                    drawRoundRect(
                        color = colorFor(MuscleGroup.CHEST),
                        topLeft = Offset(cx - w * 0.17f, h * 0.22f),
                        size = Size(w * 0.34f, h * 0.13f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                    // Abs
                    drawRoundRect(
                        color = colorFor(MuscleGroup.ABS),
                        topLeft = Offset(cx - w * 0.12f, h * 0.36f),
                        size = Size(w * 0.24f, h * 0.17f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    // Biceps
                    val biColor = colorFor(MuscleGroup.BICEPS)
                    drawRoundRect(color = biColor, topLeft = Offset(cx - w * 0.31f, h * 0.29f), size = Size(w * 0.09f, h * 0.15f), cornerRadius = CornerRadius(8f, 8f))
                    drawRoundRect(color = biColor, topLeft = Offset(cx + w * 0.22f, h * 0.29f), size = Size(w * 0.09f, h * 0.15f), cornerRadius = CornerRadius(8f, 8f))
                } else {
                    // Back (Lats + Traps)
                    val backPath = Path().apply {
                        moveTo(cx - w * 0.18f, h * 0.22f)
                        lineTo(cx + w * 0.18f, h * 0.22f)
                        lineTo(cx + w * 0.11f, h * 0.50f)
                        lineTo(cx - w * 0.11f, h * 0.50f)
                        close()
                    }
                    drawPath(path = backPath, color = colorFor(MuscleGroup.BACK))
                    // Triceps
                    val triColor = colorFor(MuscleGroup.TRICEPS)
                    drawRoundRect(color = triColor, topLeft = Offset(cx - w * 0.31f, h * 0.29f), size = Size(w * 0.09f, h * 0.15f), cornerRadius = CornerRadius(8f, 8f))
                    drawRoundRect(color = triColor, topLeft = Offset(cx + w * 0.22f, h * 0.29f), size = Size(w * 0.09f, h * 0.15f), cornerRadius = CornerRadius(8f, 8f))
                }

                // Forearms
                drawRoundRect(color = baseFill, topLeft = Offset(cx - w * 0.32f, h * 0.45f), size = Size(w * 0.08f, h * 0.14f), cornerRadius = CornerRadius(6f, 6f))
                drawRoundRect(color = baseFill, topLeft = Offset(cx + w * 0.24f, h * 0.45f), size = Size(w * 0.08f, h * 0.14f), cornerRadius = CornerRadius(6f, 6f))

                // Legs (Quads / Hamstrings & Glutes)
                val legColor = if (primaryMuscle == MuscleGroup.CARDIO) primaryColor.copy(alpha = 0.7f) else colorFor(MuscleGroup.LEGS)
                drawRoundRect(color = legColor, topLeft = Offset(cx - w * 0.16f, h * 0.55f), size = Size(w * 0.13f, h * 0.23f), cornerRadius = CornerRadius(12f, 12f))
                drawRoundRect(color = legColor, topLeft = Offset(cx + w * 0.03f, h * 0.55f), size = Size(w * 0.13f, h * 0.23f), cornerRadius = CornerRadius(12f, 12f))
                drawRoundRect(color = legColor, topLeft = Offset(cx - w * 0.15f, h * 0.79f), size = Size(w * 0.10f, h * 0.17f), cornerRadius = CornerRadius(10f, 10f))
                drawRoundRect(color = legColor, topLeft = Offset(cx + w * 0.05f, h * 0.79f), size = Size(w * 0.10f, h * 0.17f), cornerRadius = CornerRadius(10f, 10f))
            }
        }

        if (interactiveOnSelectMuscle != null) {
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MuscleGroup.entries.forEach { muscle ->
                    val selected = primaryMuscle == muscle
                    Surface(
                        color = if (selected) primaryColor else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        border = if (selected) null else BorderStroke(1.dp, outlineColor.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { interactiveOnSelectMuscle(muscle) },
                    ) {
                        Text(
                            text = muscle.labelAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = primaryColor, text = "رئيسية: ${primaryMuscle?.labelAr ?: "-"}")
                if (secondaryMuscles.isNotEmpty()) {
                    LegendDot(
                        color = secondaryColor,
                        text = "مساعدة: ${secondaryMuscles.joinToString("، ") { it.labelAr }}",
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(color = color, shape = RoundedCornerShape(999.dp), modifier = Modifier.size(10.dp)) {}
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun HiddenDemoPlaceholder(
    onShowDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onShowDemo,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = "العرض مخفي",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تم إخفاء العرض المرئي لتوسيع مساحة التسجيل",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "إظهار العرض",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
