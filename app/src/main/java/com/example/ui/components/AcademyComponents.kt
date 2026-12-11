package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

fun openWhatsApp(context: Context, message: String) {
    val encoded = Uri.encode(message)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${AcademyConstants.WHATSAPP_NUMBER}?text=$encoded"))
    runCatching { context.startActivity(intent) }
}

fun launchUpiPaymentIntent(context: Context, fee: FeeRecord) {
    val note = Uri.encode("Sunsshine Academy ${fee.monthLabel} ${fee.studentCode}")
    val uri = Uri.parse(
        "upi://pay?pa=${AcademyConstants.OFFICIAL_UPI_ID}" +
            "&pn=${Uri.encode(AcademyConstants.OFFICIAL_UPI_NAME)}" +
            "&am=${fee.amount}.00&cu=INR&tn=$note"
    )
    val intent = Intent(Intent.ACTION_VIEW, uri)
    runCatching { context.startActivity(Intent.createChooser(intent, "Pay with UPI App (Kotak811)")) }
}

fun sharePlainText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, subject)) }
}

@Composable
fun Floating3DOrbCanvas(
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "3d_orbit")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "phase",
    )
    val bob by infinite.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        // Soft 3D radial sun glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(GoldenYellow.copy(alpha = 0.32f), SunriseOrange.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.24f + bob),
                radius = w * 0.48f,
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.82f, h * 0.24f + bob),
        )

        // Tilted 3D orbital rings
        drawOval(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(cx - w * 0.42f, cy - h * 0.20f),
            size = Size(w * 0.84f, h * 0.40f),
            style = Stroke(width = 2.5f),
        )
        drawOval(
            color = GoldenYellow.copy(alpha = 0.28f),
            topLeft = Offset(cx - w * 0.30f, cy - h * 0.34f),
            size = Size(w * 0.60f, h * 0.68f),
            style = Stroke(width = 2f),
        )

        // Floating 3D-shaded spheres orbiting
        val orb1 = Offset(cx + cos(phase) * w * 0.38f, cy + sin(phase) * h * 0.18f + bob * 0.5f)
        val orb2 = Offset(cx + cos(phase + 2.1f) * w * 0.32f, cy + sin(phase + 2.1f) * h * 0.26f - bob * 0.5f)
        val orb3 = Offset(cx + cos(phase + 4.2f) * w * 0.24f, cy + sin(phase + 4.2f) * h * 0.30f)

        listOf(
            Triple(orb1, 18f, listOf(GoldenYellow, SunriseOrange)),
            Triple(orb2, 14f, listOf(Color(0xFF93C5FD), RoyalBlueBright)),
            Triple(orb3, 12f, listOf(Color.White, GoldenAmberSoft)),
        ).forEach { (pos, radius, colors) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = colors,
                    center = Offset(pos.x - radius * 0.3f, pos.y - radius * 0.3f),
                    radius = radius * 1.4f,
                ),
                radius = radius,
                center = pos,
            )
        }
    }
}

@Composable
fun SunriseGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTagName: String? = null,
) {
    val baseMod = modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(
            if (enabled) SunriseCtaGradient else Brush.horizontalGradient(listOf(Color.Gray, Color.LightGray))
        )
        .clickable(enabled = enabled, onClick = onClick)
        .let { if (testTagName != null) it.testTag(testTagName) else it }

    Box(
        modifier = baseMod.padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bg = if (darkSurface) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
    val border = if (darkSurface) Color.White.copy(alpha = 0.28f) else BorderSubtle
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        tonalElevation = if (darkSurface) 0.dp else 2.dp,
        shadowElevation = if (darkSurface) 0.dp else 4.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun DemoDataBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = GoldenAmberSoft,
        border = BorderStroke(1.dp, GoldenYellow),
    ) {
        Text(
            text = "DEMO DATA",
            style = MaterialTheme.typography.labelSmall,
            color = GoldenAmberDeep,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun StatusPill(text: String, containerColor: Color, contentColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        shadowElevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SectionHeading(
    eyebrow: String,
    title: String,
    accent: Color = SunriseOrange,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = eyebrow.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun StudentIdCardView(
    student: StudentRecord,
    modifier: Modifier = Modifier,
    liveDpBase64: String? = student.dpBase64,
    onChangeDpClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(RoyalBlueCardGradient)
            .border(1.5.dp, GoldenYellow.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
    ) {
        Floating3DOrbCanvas(modifier = Modifier.matchParentSize())
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.sunsshine_icon_clean),
                        contentDescription = "Sunsshine Academy Crest",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Column {
                        Text(AcademyConstants.ACADEMY_NAME, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        Text(AcademyConstants.ACADEMY_TAGLINE, style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                    }
                }
                if (student.demoData) DemoDataBadge()
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudentAvatarView(
                    dpBase64 = liveDpBase64 ?: student.dpBase64,
                    name = student.fullName,
                    size = 64.dp,
                    borderColor = GoldenYellow,
                    showEditBadge = onChangeDpClick != null,
                    onClick = onChangeDpClick,
                    testTagName = "student_id_card_dp_avatar",
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(student.fullName, style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                    Text(
                        "ID: ${student.studentCode}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldenYellow,
                        fontFamily = JetBrainsMonoFontFamily,
                    )
                    Text(
                        "${student.classLevel} • ${student.board} • ${student.batchName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    if (!student.studentEmail.isNullOrBlank()) {
                        Text(
                            "Gmail: ${student.studentEmail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldenYellow,
                        )
                    }
                    Text(
                        "Guardian: ${student.guardianName} (${student.guardianPhone})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
                DeterministicQrMatrix(
                    seed = "${student.studentCode}|${student.fullName}|SUNSSHINE",
                    size = 60.dp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Attendance: ${student.attendancePercent}%  •  Wallet: ${student.walletPoints} pts",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Text(
                    "Dir. ${AcademyConstants.FOUNDER_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldenYellow,
                    fontStyle = FontStyle.Italic,
                )
            }
        }
    }
}

@Composable
fun DeterministicQrMatrix(
    seed: String,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(10.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, BorderSubtle),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val grid = 11
            val cell = this.size.width / grid
            var hash = seed.hashCode()
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val isFinder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                    val isFinderInner = (r == 1 && c == 1) || (r == 1 && c == grid - 2) || (r == grid - 2 && c == 1)
                    hash = (hash * 31 + r * 17 + c * 13) xor (hash ushr 7)
                    val filled = isFinderInner || (isFinder && (r == 0 || r == 2 || r == grid - 1 || r == grid - 3 || c == 0 || c == 2 || c == grid - 1 || c == grid - 3)) ||
                        (!isFinder && ((hash and 1) == 0))
                    if (filled) {
                        drawRect(
                            color = RoyalBlueDeep,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell * 0.92f, cell * 0.92f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CertificateCardView(
    cert: CertificateRecord,
    showRevokeButton: Boolean = false,
    onRevoke: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val isRevoked = cert.status == "REVOKED"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = PureWhite,
        border = BorderStroke(2.dp, if (isRevoked) CrimsonAlert else GoldenYellow),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.sunsshine_icon_clean),
                        contentDescription = "Sunsshine Logo",
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                    )
                    Column {
                        Text(AcademyConstants.ACADEMY_NAME, style = MaterialTheme.typography.titleMedium, color = RoyalBlue)
                        Text("CERTIFICATE OF ACHIEVEMENT", style = MaterialTheme.typography.labelSmall, color = SunriseOrange)
                    }
                }
                StatusPill(
                    text = cert.status,
                    containerColor = if (isRevoked) CrimsonSoft else EmeraldSoft,
                    contentColor = if (isRevoked) CrimsonAlert else EmeraldSuccess,
                )
            }

            HorizontalDivider(color = GoldenYellow.copy(alpha = 0.45f))

            Text("This proudly certifies that", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            Text(cert.studentName, style = MaterialTheme.typography.headlineSmall, color = RoyalBlueDeep)
            Text(
                "Student ID: ${cert.studentCode}  •  Cert No: ${cert.certificateNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
            )
            Text(
                "has excelled in ${cert.courseName} scoring ${cert.marksObtained}/${cert.maxMarks} (${cert.percentage}%) — Grade ${cert.grade}.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        cert.directorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalBlue,
                        fontStyle = FontStyle.Italic,
                    )
                    Text("Founder & Director • Sunsshine Academy", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    Text("Issued: ${cert.issueDateLabel}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DeterministicQrMatrix(seed = cert.verificationHash, size = 66.dp)
                    Text("Scan Verify", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = InkSecondary)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        sharePlainText(
                            context,
                            "Sunsshine Academy Certificate ${cert.certificateNumber}",
                            "SUNSSHINE ACADEMY — ${AcademyConstants.ACADEMY_TAGLINE}\n" +
                                "Certificate No: ${cert.certificateNumber}\n" +
                                "Student: ${cert.studentName} (${cert.studentCode})\n" +
                                "Course: ${cert.courseName}\n" +
                                "Score: ${cert.marksObtained}/${cert.maxMarks} (${cert.percentage}%) • Grade: ${cert.grade}\n" +
                                "Director: ${cert.directorName}\n" +
                                "Verification Hash: ${cert.verificationHash}\nStatus: ${cert.status}"
                        )
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share / Export")
                }
                if (showRevokeButton && !isRevoked && onRevoke != null) {
                    OutlinedButton(
                        onClick = onRevoke,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                        border = BorderStroke(1.dp, CrimsonAlert),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Revoke")
                    }
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp).testTag("delete_cert_${cert.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete certificate ${cert.certificateNumber}",
                            tint = CrimsonAlert,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FeePaymentDialog(
    fee: FeeRecord,
    onDismiss: () -> Unit,
    onConfirmPayment: (paymentMethod: String, txRef: String) -> Unit,
) {
    val context = LocalContext.current
    var selectedMethod by remember { mutableStateOf("UPI") }
    var txRef by remember { mutableStateOf("UPI-KOTAK-${(100000..999999).random()}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Pay Academy Fee", style = MaterialTheme.typography.titleLarge)
                Text("${fee.studentName} • ${fee.monthLabel}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoyalBlueContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Amount Payable: ₹${fee.amount}", style = MaterialTheme.typography.titleLarge, color = RoyalBlueDeep)
                        Text("Official Kotak811 UPI: ${AcademyConstants.OFFICIAL_UPI_ID}", style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                        Text("Payee: ${AcademyConstants.OFFICIAL_UPI_NAME}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                }

                Text("Payment Mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("UPI" to "Kotak UPI", "CARD_RAZORPAY" to "Razorpay", "NET_BANKING" to "NetBank").forEach { (code, label) ->
                        FilterChip(
                            selected = selectedMethod == code,
                            onClick = {
                                selectedMethod = code
                                txRef = if (code == "CARD_RAZORPAY") "pay_Rzp${(100000..999999).random()}" else "UPI-KOTAK-${(100000..999999).random()}"
                            },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }

                if (selectedMethod == "UPI") {
                    Image(
                        painter = painterResource(id = R.drawable.kotak_upi_qr),
                        contentDescription = "Official Kotak811 UPI QR Code for Shibajit Garai",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    OutlinedButton(
                        onClick = { launchUpiPaymentIntent(context, fee) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Open UPI App (${AcademyConstants.OFFICIAL_UPI_ID})")
                    }
                }

                OutlinedTextField(
                    value = txRef,
                    onValueChange = { txRef = it },
                    label = { Text("UPI UTR / Razorpay Payment ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    "Security Notice: Sunsshine Academy never stores card numbers, CVV, or UPI PINs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
        },
        confirmButton = {
            SunriseGradientButton(
                text = "Confirm & Generate Receipt",
                onClick = { onConfirmPayment(selectedMethod, txRef.ifBlank { "TXN-${System.currentTimeMillis()}" }) },
                testTagName = "confirm_fee_payment_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun PerformanceBarChart(
    bars: List<Pair<String, Float>>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val maxVal = (bars.maxOfOrNull { it.second } ?: 100f).coerceAtLeast(1f)
            val gap = 22f
            val barWidth = ((size.width - gap * (bars.size + 1)) / bars.size).coerceAtLeast(18f)
            val colors = listOf(RoyalBlueBright, SunriseOrange, GoldenYellow, EmeraldSuccess, VioletAccent)

            bars.forEachIndexed { idx, (_, value) ->
                val heightRatio = (value / maxVal).coerceIn(0.08f, 1f)
                val barHeight = size.height * 0.85f * heightRatio
                val x = gap + idx * (barWidth + gap)
                val y = size.height - barHeight
                val col = colors[idx % colors.size]
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(col, col.copy(alpha = 0.55f))),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            bars.forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${value.toInt()}%", style = MaterialTheme.typography.labelSmall, color = RoyalBlue, fontWeight = FontWeight.Bold)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun FounderProfileCard(
    modifier: Modifier = Modifier,
    allowPhotoUpdate: Boolean = false,
) {
    val context = LocalContext.current
    var photoVersion by remember { mutableIntStateOf(0) }
    val customPhotoBitmap = remember(photoVersion) {
        val file = File(context.filesDir, "ceo_shibajit_photo.jpg")
        if (file.exists()) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        } else null
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val target = File(context.filesDir, "ceo_shibajit_photo.jpg")
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                photoVersion += 1
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = PureWhite,
        border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.75f)),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, SunriseOrange, RoundedCornerShape(20.dp))
                ) {
                    if (customPhotoBitmap != null) {
                        Image(
                            bitmap = customPhotoBitmap,
                            contentDescription = "Shibajit Garai — Founder & Director of Sunsshine Academy",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_ceo_founder_portrait_1796935693387),
                            contentDescription = "Shibajit Garai — Founder & Director of Sunsshine Academy",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill("CEO & FOUNDER • EST. 2023", GoldenAmberSoft, GoldenAmberDeep)
                    Text(
                        text = "${AcademyConstants.FOUNDER_NAME} – ${AcademyConstants.FOUNDER_TITLE}",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalBlueDeep,
                    )
                    Text(
                        text = AcademyConstants.FOUNDER_EDUCATION,
                        style = MaterialTheme.typography.labelSmall,
                        color = SunriseOrangeDark,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Text(
                text = AcademyConstants.FOUNDER_BIO,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
            )

            if (allowPhotoUpdate) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ceo_update_photo_button"),
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Change CEO Profile Photo (Gallery)")
                }
            }
        }
    }
}

