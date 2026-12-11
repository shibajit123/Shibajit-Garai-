package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.AcademyViewModel

@Composable
fun ParentPortalScreen(
    data: AcademyWorkspaceData,
    selectedStudentId: String?,
    viewModel: AcademyViewModel,
    isCeoMode: Boolean = false,
) {
    val context = LocalContext.current
    val studentPublicProfiles by viewModel.studentPublicProfiles.collectAsStateWithLifecycle()
    val linkedChild = remember(data.students, selectedStudentId) {
        data.students.firstOrNull { it.id == selectedStudentId } ?: data.students.firstOrNull()
    }
    val childLiveDp = remember(linkedChild, studentPublicProfiles) {
        if (linkedChild == null) null
        else {
            val peerId = AcademyRepository.peerIdForStudentCode(linkedChild.studentCode)
            studentPublicProfiles.firstOrNull { it.peerId == peerId }?.dpBase64 ?: linkedChild.dpBase64
        }
    }
    var payingFee by remember { mutableStateOf<FeeRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isCeoMode && data.students.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                data.students.forEach { child ->
                    FilterChip(
                        selected = child.id == linkedChild?.id,
                        onClick = { viewModel.selectStudent(child.id) },
                        label = { Text("${child.fullName} (${child.classLevel})") },
                    )
                }
            }
        }

        if (linkedChild == null) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No Linked Child Profile", style = MaterialTheme.typography.titleLarge, color = RoyalBlue)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Enroll a student in the CEO Portal to track attendance, 80-mark exam progress, and fee receipts here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                }
            }
            return@Column
        }

        val childAttendance = remember(data.attendance, linkedChild.id) {
            data.attendance.filter { it.studentId == linkedChild.id }
        }
        val childResults = remember(data.submissions, linkedChild.id) {
            data.submissions.filter { it.studentId == linkedChild.id && it.status == "PUBLISHED" }
        }
        val childFees = remember(data.fees, linkedChild.id) {
            data.fees.filter { it.studentId == linkedChild.id }
        }
        val pendingAmount = childFees.filter { it.status == "PENDING" }.sumOf { it.amount }
        val avgScorePct = if (childResults.isNotEmpty()) {
            childResults.map { (it.totalScore.toDouble() / it.maxMarks.coerceAtLeast(1L)) * 100.0 }.average().toInt()
        } else 0

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StudentAvatarView(
                            dpBase64 = childLiveDp,
                            name = linkedChild.fullName,
                            size = 54.dp,
                            borderColor = SunriseOrange,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PARENT GUARDIAN VIEW", style = MaterialTheme.typography.labelSmall, color = SunriseOrange)
                            Text(linkedChild.fullName, style = MaterialTheme.typography.headlineSmall, color = RoyalBlueDeep)
                            Text(
                                "${linkedChild.studentCode} • ${linkedChild.classLevel} (${linkedChild.board}) • ${linkedChild.batchName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                            Text(
                                "Guardian: ${linkedChild.guardianName} (${linkedChild.guardianPhone})",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalBlue,
                            )
                        }
                        if (linkedChild.demoData) DemoDataBadge()
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        title = "Attendance",
                        value = "${linkedChild.attendancePercent}%",
                        subtitle = "${childAttendance.size} logs recorded",
                        icon = Icons.Default.FactCheck,
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        title = "Pending Fees",
                        value = "₹$pendingAmount",
                        subtitle = if (pendingAmount == 0L) "All dues cleared" else "Pay via Kotak811 UPI",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = if (pendingAmount == 0L) RoyalBlue else SunriseOrange,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Performance Analytics Chart
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeading("Academic Progress", "80-Mark Exam Analytics", RoyalBlue)
                    Spacer(Modifier.height(8.dp))
                    val chartBars = if (childResults.isNotEmpty()) {
                        childResults.take(5).map { sub ->
                            val pct = ((sub.totalScore.toFloat() / sub.maxMarks.coerceAtLeast(1L)) * 100f)
                            sub.examTitle.take(10) to pct
                        }
                    } else {
                        listOf("Attend." to linkedChild.attendancePercent.toFloat(), "Target" to 90f)
                    }
                    PerformanceBarChart(bars = chartBars)
                    if (childResults.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Published Exam Average: $avgScorePct%", style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
                    }
                }
            }

            // Published Exam Results
            item { SectionHeading("Report Cards", "Published Results (${childResults.size})", EmeraldSuccess) }
            if (childResults.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No published exam results yet for ${linkedChild.fullName}.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                }
            } else {
                items(childResults.size) { idx ->
                    val res = childResults[idx]
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(res.examTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill("${res.totalScore}/${res.maxMarks}", EmeraldSoft, EmeraldSuccess)
                        }
                        Text("MCQ ${res.mcqScore} • SAQ ${res.saqScore} • LAQ ${res.laqScore}", style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                        if (!res.teacherFeedback.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Teacher Note: ${res.teacherFeedback}", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        }
                    }
                }
            }

            // Fee Invoices & Receipts
            item { SectionHeading("Fees & Receipts", "Online Fee Payment (Kotak811 UPI / Razorpay)", SunriseOrange) }
            items(childFees.size) { idx ->
                val fee = childFees[idx]
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${fee.monthLabel} • ₹${fee.amount}", style = MaterialTheme.typography.titleMedium)
                            Text("${fee.feeType.replace("_", " ")} • ${fee.receiptNumber}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                        StatusPill(
                            text = fee.status,
                            containerColor = if (fee.status == "PAID") EmeraldSoft else SunriseOrangeLight,
                            contentColor = if (fee.status == "PAID") EmeraldSuccess else SunriseOrangeDark,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (fee.status == "PENDING") {
                        SunriseGradientButton(
                            text = "Pay ₹${fee.amount} Now",
                            icon = Icons.Default.Payment,
                            onClick = { payingFee = fee },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "parent_pay_fee_${fee.id}",
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                sharePlainText(
                                    context,
                                    "Sunsshine Fee Receipt ${fee.receiptNumber}",
                                    "SUNSSHINE ACADEMY — OFFICIAL FEE RECEIPT\n" +
                                        "Receipt: ${fee.receiptNumber}\nStudent: ${fee.studentName} (${fee.studentCode})\n" +
                                        "Month: ${fee.monthLabel}\nAmount: ₹${fee.amount} (${fee.status})\n" +
                                        "Method: ${fee.paymentMethod} • Ref: ${fee.transactionRef.orEmpty()}"
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Receipt")
                        }
                    }
                }
            }

            // Attendance History
            item { SectionHeading("Daily Tracking", "Recent Attendance (${childAttendance.size})", RoyalBlue) }
            if (childAttendance.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No daily attendance entries logged yet.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                }
            } else {
                items(childAttendance.take(8).size) { idx ->
                    val att = childAttendance[idx]
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(att.dateLabel, style = MaterialTheme.typography.titleSmall)
                                Text("Batch: ${att.batchName} • By ${att.markedBy}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = att.status,
                                    containerColor = when (att.status) {
                                        "PRESENT" -> EmeraldSoft
                                        "LATE" -> GoldenAmberSoft
                                        else -> CrimsonSoft
                                    },
                                    contentColor = when (att.status) {
                                        "PRESENT" -> EmeraldSuccess
                                        "LATE" -> GoldenAmberDeep
                                        else -> CrimsonAlert
                                    },
                                )
                                IconButton(
                                    onClick = { viewModel.deleteAttendance(att.id, att.studentName) },
                                    modifier = Modifier.size(48.dp).testTag("parent_delete_att_${att.id}"),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete attendance record", tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }

            // Academy Announcements for Parents (with delete control)
            if (data.announcements.isNotEmpty()) {
                item { SectionHeading("Notice Board", "Academy Announcements (${data.announcements.size})", SunriseOrange) }
                items(data.announcements.size) { idx ->
                    val ann = data.announcements[idx]
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ann.title, style = MaterialTheme.typography.titleSmall)
                                Text(ann.category.replace("_", " "), style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark)
                            }
                            IconButton(
                                onClick = { viewModel.deleteAnnouncement(ann.id, ann.title) },
                                modifier = Modifier.size(48.dp).testTag("parent_delete_ann_${ann.id}"),
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete announcement", tint = CrimsonAlert)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(ann.body, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                    }
                }
            }

            // Parent Contact CTA
            item {
                OutlinedButton(
                    onClick = {
                        openWhatsApp(
                            context,
                            "Hello Sunsshine Academy Director ${AcademyConstants.FOUNDER_NAME}, I am the parent of ${linkedChild.fullName} (${linkedChild.studentCode})."
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("parent_whatsapp_director"),
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Message Academy Desk on WhatsApp")
                }
            }
        }
    }

    val feeToPay = payingFee
    if (feeToPay != null) {
        FeePaymentDialog(
            fee = feeToPay,
            onDismiss = { payingFee = null },
            onConfirmPayment = { method, ref ->
                viewModel.settleFeePayment(feeToPay, method, ref)
                payingFee = null
            },
        )
    }
}
