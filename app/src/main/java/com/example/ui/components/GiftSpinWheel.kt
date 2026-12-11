package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AcademyConstants
import com.example.data.GiftCouponRecord
import com.example.data.StudentRecord
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val WheelSliceColors = listOf(
    Color(0xFF1D4ED8), // Royal Blue
    Color(0xFFFF6B00), // Sunrise Orange
    Color(0xFF0E9F6E), // Emerald
    Color(0xFF7C3AED), // Violet
    Color(0xFFE11D48), // Ruby Red
    Color(0xFF0284C7), // Sky Cyan
    Color(0xFFD97706), // Deep Amber
    Color(0xFF3730A3), // Indigo
    Color(0xFF059669), // Jade
    Color(0xFFEA580C), // Vivid Tangerine
)

/**
 * Interactive 3D-styled Mystery Gift Spin Wheel for Students.
 *
 * Security & mystery guarantee:
 * - Before spinning (`coupon.status == "UNSPUN"` and `!localRevealed`), `secretGiftName` is NEVER displayed
 *   in any text, header, or preview.
 * - All wheel slices display exciting academy rewards with identical visual styling so the student
 *   cannot guess which slice the CEO pre-assigned.
 * - Tapping SPIN smoothly decelerates the wheel to land accurately on `coupon.winningSliceIndex`,
 *   then triggers `onRevealed(coupon)` to persist the one-way reveal in Cloud Firestore.
 */
@Composable
fun StudentMysterySpinWheelCard(
    coupon: GiftCouponRecord,
    onRevealed: (GiftCouponRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val segments = remember(coupon.id, coupon.wheelSegments) {
        coupon.wheelSegments.ifEmpty { AcademyConstants.DEFAULT_WHEEL_MYSTERY_ITEMS.take(8) }
    }
    val winningIndex = coupon.winningSliceIndex.toInt().coerceIn(0, (segments.size - 1).coerceAtLeast(0))

    val rotationAnim = remember(coupon.id) { Animatable(0f) }
    var isSpinning by remember(coupon.id) { mutableStateOf(false) }
    var localRevealed by remember(coupon.id) { mutableStateOf(coupon.status != "UNSPUN") }

    // Synchronize if Firestore updates to REVEALED/DELIVERED
    LaunchedEffect(coupon.status) {
        if (coupon.status != "UNSPUN") {
            localRevealed = true
        }
    }

    val bulbPulse by rememberInfiniteTransition(label = "wheel_bulbs").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bulb_alpha",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = RoyalBlueDeep,
        border = BorderStroke(2.dp, GoldenYellow),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0F2557), Color(0xFF1A3A7A), Color(0xFF10204A))
                    )
                )
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Coupon Header (NEVER reveals secretGiftName before spin completes!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CEO MYSTERY GIFT WHEEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldenYellow,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Gift #${coupon.giftNumber}",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Assigned to ID: ${coupon.studentCode} • By ${coupon.issuedBy}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.8f),
                    )
                }
                StatusPill(
                    text = when {
                        localRevealed -> "UNLOCKED"
                        isSpinning -> "SPINNING..."
                        else -> "MYSTERY"
                    },
                    containerColor = if (localRevealed) EmeraldSoft else GoldenAmberSoft,
                    contentColor = if (localRevealed) EmeraldSuccess else GoldenAmberDeep,
                )
            }

            if (!localRevealed) {
                Text(
                    text = "Spin the wheel to reveal the secret gift pre-assigned by CEO ${AcademyConstants.FOUNDER_NAME}! Many exciting prizes are on the wheel — you'll discover yours only when it stops.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                )
            }

            // Interactive Canvas Spin Wheel with 12-o'clock golden pointer
            Box(
                modifier = Modifier
                    .size(292.dp)
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(274.dp)
                        .shadow(10.dp, CircleShape),
                ) {
                    val diameter = size.minDimension
                    val radius = diameter / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val rimThickness = 14.dp.toPx()
                    val wheelRadius = radius - rimThickness
                    val sweepAngle = 360f / segments.size

                    // Outer metallic golden rim
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFE066), Color(0xFFF59E0B), Color(0xFFB45309)),
                            center = center,
                            radius = radius,
                        ),
                        radius = radius,
                        center = center,
                    )

                    // Glowing carnival rim lights (16 bulbs)
                    val bulbCount = 16
                    for (b in 0 until bulbCount) {
                        val angleRad = (b * (360f / bulbCount)) * (PI / 180.0)
                        val bx = center.x + (radius - rimThickness / 2f) * cos(angleRad).toFloat()
                        val by = center.y + (radius - rimThickness / 2f) * sin(angleRad).toFloat()
                        val lit = if (b % 2 == 0) bulbPulse else (1f - bulbPulse)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.45f + 0.55f * lit),
                            radius = 3.6.dp.toPx(),
                            center = Offset(bx, by),
                        )
                    }

                    // Rotating slices
                    rotate(degrees = rotationAnim.value, pivot = center) {
                        val topLeft = Offset(center.x - wheelRadius, center.y - wheelRadius)
                        val arcSize = Size(wheelRadius * 2f, wheelRadius * 2f)

                        segments.forEachIndexed { index, rawLabel ->
                            val startAngle = index * sweepAngle
                            val sliceColor = WheelSliceColors[index % WheelSliceColors.size]
                            drawArc(
                                color = sliceColor,
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize,
                            )
                            // Crisp white slice separator
                            drawArc(
                                color = Color.White.copy(alpha = 0.72f),
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 1.6.dp.toPx()),
                            )

                            // Radial prize label written inside each slice
                            val midAngleDeg = startAngle + sweepAngle / 2f
                            val shortLabel = if (rawLabel.length > 16) rawLabel.take(15).trimEnd() + "…" else rawLabel
                            drawContext.canvas.nativeCanvas.apply {
                                save()
                                translate(center.x, center.y)
                                rotate(midAngleDeg)
                                val paint = Paint().apply {
                                    color = android.graphics.Color.WHITE
                                    textSize = 10.5.dp.toPx()
                                    isAntiAlias = true
                                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                    textAlign = Paint.Align.RIGHT
                                    setShadowLayer(2.5f, 0f, 1f, android.graphics.Color.argb(170, 0, 0, 0))
                                }
                                drawText(shortLabel, wheelRadius - 10.dp.toPx(), 4.dp.toPx(), paint)
                                restore()
                            }
                        }
                    }

                    // Center 3D hub medallion
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFF7D6), Color(0xFFFFB703), Color(0xFFD97706)),
                            center = center,
                            radius = 28.dp.toPx(),
                        ),
                        radius = 28.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = Color(0xFF0F2557),
                        radius = 21.dp.toPx(),
                        center = center,
                    )
                    drawContext.canvas.nativeCanvas.apply {
                        val hubPaint = Paint().apply {
                            color = android.graphics.Color.rgb(255, 224, 102)
                            textSize = 11.dp.toPx()
                            isAntiAlias = true
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            textAlign = Paint.Align.CENTER
                        }
                        drawText("GIFT", center.x, center.y + 4.dp.toPx(), hubPaint)
                    }
                }

                // Top 12-o'clock Pointer Indicator
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 34.dp, height = 30.dp),
                ) {
                    val pointerPath = Path().apply {
                        moveTo(size.width / 2f, size.height)
                        lineTo(0f, 4.dp.toPx())
                        lineTo(size.width, 4.dp.toPx())
                        close()
                    }
                    drawPath(path = pointerPath, color = Color(0xFFE11D48))
                    drawPath(
                        path = pointerPath,
                        color = Color(0xFFFFE066),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }

            // Spin CTA (shown only while UNSPUN)
            if (!localRevealed) {
                SunriseGradientButton(
                    text = if (isSpinning) "Spinning Your Mystery Coupon..." else "SPIN & REVEAL MY GIFT",
                    icon = Icons.Default.AutoAwesome,
                    enabled = !isSpinning,
                    onClick = {
                        if (isSpinning || localRevealed) return@SunriseGradientButton
                        isSpinning = true
                        scope.launch {
                            val sweepAngle = 360f / segments.size
                            val sliceCenter = winningIndex * sweepAngle + (sweepAngle / 2f)
                            // Pointer is at 12 o'clock (270 degrees in Canvas arc coordinates)
                            val desiredRemainder = ((270f - sliceCenter) % 360f + 360f) % 360f
                            val subtleOffset = ((-8..8).random() / 100f) * sweepAngle
                            val currentMod = ((rotationAnim.value % 360f) + 360f) % 360f
                            val deltaToTarget = ((desiredRemainder - currentMod) % 360f + 360f) % 360f
                            val totalTarget = rotationAnim.value + (6f * 360f) + deltaToTarget + subtleOffset

                            rotationAnim.animateTo(
                                targetValue = totalTarget,
                                animationSpec = tween(
                                    durationMillis = 4400,
                                    easing = CubicBezierEasing(0.10f, 0.86f, 0.16f, 1.0f),
                                ),
                            )
                            isSpinning = false
                            localRevealed = true
                            onRevealed(coupon)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTagName = "spin_gift_wheel_${coupon.giftNumber}",
                )
            }

            // Celebratory Reveal Card (ONLY shown after the wheel stops!)
            AnimatedVisibility(
                visible = localRevealed,
                enter = fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.92f),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(2.dp, EmeraldSuccess),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPill("CONGRATULATIONS! GIFT UNLOCKED", EmeraldSoft, EmeraldSuccess)
                        Text(
                            text = coupon.secretGiftName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = RoyalBlueDeep,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Gift Number: ${coupon.giftNumber} • Student ID: ${coupon.studentCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SunriseOrangeDark,
                            fontWeight = FontWeight.Bold,
                        )
                        if (coupon.bonusPoints > 0L) {
                            StatusPill("+${coupon.bonusPoints} Bonus Wallet Points", GoldenAmberSoft, GoldenAmberDeep)
                        }
                        if (!coupon.ceoNote.isNullOrBlank()) {
                            Text(
                                text = "\"${coupon.ceoNote}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Text(
                            text = "Show this verified Gift Number at the Sunsshine Academy desk to collect your reward.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = {
                                sharePlainText(
                                    context,
                                    "Sunsshine Academy Gift Coupon — ${coupon.giftNumber}",
                                    "SUNSSHINE ACADEMY VERIFIED GIFT COUPON\n" +
                                        "Gift Number: ${coupon.giftNumber}\n" +
                                        "Student: ${coupon.studentName} (${coupon.studentCode})\n" +
                                        "Unlocked Gift: ${coupon.secretGiftName}\n" +
                                        (if (coupon.bonusPoints > 0L) "Bonus Points: +${coupon.bonusPoints} pts\n" else "") +
                                        "Issued By: ${coupon.issuedBy}\n" +
                                        "Status: ${coupon.status}"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share / Save Gift Slip")
                        }
                    }
                }
            }
        }
    }
}

/**
 * CEO-Only Dialog to create a Mystery Gift Number assigned to a specific Student ID.
 */
@Composable
fun CreateCeoGiftCouponDialog(
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onCreate: (
        studentCode: String,
        studentName: String,
        giftNumber: String,
        secretGiftName: String,
        bonusPoints: Long,
        ceoNote: String?,
    ) -> Unit,
) {
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    var studentCode by remember { mutableStateOf(selectedStudent?.studentCode ?: "SSA-2026-101") }
    var studentName by remember { mutableStateOf(selectedStudent?.fullName ?: "") }
    var giftNumber by remember { mutableStateOf("SSA-GIFT-${(1000..9999).random()}") }
    var secretGiftName by remember { mutableStateOf("Robotics Starter Kit") }
    var bonusPointsText by remember { mutableStateOf("100") }
    var ceoNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = SunriseOrange)
                Text("Create Mystery Gift Number")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoyalBlueContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "The secret prize is hidden on the Student's Mystery Spin Wheel alongside 7 other exciting items. The student only sees their Gift Number & wheel — never the assigned gift until they spin!",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlueDeep,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                if (students.isNotEmpty()) {
                    Text("Quick-Pick Student ID", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        students.forEach { s ->
                            FilterChip(
                                selected = studentCode.equals(s.studentCode, ignoreCase = true),
                                onClick = {
                                    selectedStudent = s
                                    studentCode = s.studentCode
                                    studentName = s.fullName
                                },
                                label = { Text("${s.studentCode} • ${s.fullName.substringBefore(" ")}") },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = studentCode,
                        onValueChange = { studentCode = it.uppercase() },
                        label = { Text("Student ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ceo_gift_student_id_input"),
                    )
                    OutlinedTextField(
                        value = studentName,
                        onValueChange = { studentName = it },
                        label = { Text("Student Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = giftNumber,
                    onValueChange = { giftNumber = it.uppercase() },
                    label = { Text("Unique Gift Number / Coupon Code") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { giftNumber = "SSA-GIFT-${(1000..9999).random()}" }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Generate new Gift Number", tint = SunriseOrange)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("ceo_gift_number_input"),
                )

                Text("Secret Gift (Hidden Until Student Spins)", style = MaterialTheme.typography.labelMedium, color = SunriseOrangeDark)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AcademyConstants.DEFAULT_WHEEL_MYSTERY_ITEMS.take(8).forEach { preset ->
                        FilterChip(
                            selected = secretGiftName.equals(preset, ignoreCase = true),
                            onClick = { secretGiftName = preset },
                            label = { Text(preset) },
                        )
                    }
                }
                OutlinedTextField(
                    value = secretGiftName,
                    onValueChange = { secretGiftName = it },
                    label = { Text("Secret Gift / Prize Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_secret_gift_input"),
                )

                OutlinedTextField(
                    value = bonusPointsText,
                    onValueChange = { bonusPointsText = it.filter(Char::isDigit) },
                    label = { Text("Optional Bonus Wallet Points (0–10000)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = ceoNote,
                    onValueChange = { ceoNote = it },
                    label = { Text("CEO Congratulation Note (Shown After Spin)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            SunriseGradientButton(
                text = "Create Gift Number",
                icon = Icons.Default.CardGiftcard,
                enabled = studentCode.trim().length >= 3 && giftNumber.trim().length >= 4 && secretGiftName.trim().length >= 2,
                onClick = {
                    onCreate(
                        studentCode.trim(),
                        studentName.trim().ifBlank { "Student ${studentCode.trim()}" },
                        giftNumber.trim(),
                        secretGiftName.trim(),
                        (bonusPointsText.toLongOrNull() ?: 0L).coerceIn(0L, 100000L),
                        ceoNote.trim().takeIf { it.isNotEmpty() },
                    )
                },
                testTagName = "ceo_confirm_create_gift_btn",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
