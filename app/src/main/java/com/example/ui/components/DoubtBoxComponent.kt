package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademyConstants
import com.example.data.DoubtRecord
import com.example.ui.theme.*

/**
 * Interactive Doubt Clearing Box shared across Student Portal, Teacher Portal, and CEO/Admin Portal.
 * - Students and Teachers can post doubts and receive instant streaming answers from Gemini AI (Firebase AI Logic)
 *   as well as official personal replies from Founder & Director Shibajit Garai (CEO).
 * - In CEO mode, Shibajit Garai can view all doubts, trigger or refine AI answers, and publish official CEO replies.
 */
@Composable
fun DoubtClearingBoxSection(
    doubts: List<DoubtRecord>,
    askerName: String,
    askerRole: String, // "STUDENT", "TEACHER", or "CEO"
    isCeoMode: Boolean,
    aiStreamingDoubtId: String?,
    aiStreamingText: String,
    aiError: String?,
    onClearAiError: () -> Unit,
    onPostDoubt: (subject: String, question: String, requestInstantAi: Boolean) -> Unit,
    onAskAiForDoubt: (DoubtRecord) -> Unit,
    onSubmitCeoAnswer: (doubtId: String, reply: String) -> Unit,
    onDeleteDoubt: ((DoubtRecord) -> Unit)? = null,
) {
    var subject by remember { mutableStateOf("Physics & Mathematics") }
    var question by remember { mutableStateOf("") }
    var filterRole by remember { mutableStateOf("ALL") }

    val subjectPresets = listOf(
        "Physics & Mathematics",
        "Chemistry Lab",
        "Computer & Coding",
        "Robotics & AI",
        "Spoken English",
        "Foreign Languages",
        "80-Mark Exam Prep",
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = RoyalBlueDeep,
            border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.65f)),
        ) {
            Column(
                modifier = Modifier
                    .background(RoyalBlueCardGradient)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SunriseCtaGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI & CEO Doubt Box", tint = PureWhite)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCeoMode) "CEO & AI Doubt Resolution Desk" else "Smart Doubt Clearing Box",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                        )
                        Text(
                            text = "Answered by AI Tutor & CEO ${AcademyConstants.FOUNDER_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = GoldenYellow,
                        )
                    }
                }
            }
        }

        // Transparent AI Error Banner (surfaces real Firebase AI Logic / App Check / network errors)
        AnimatedVisibility(visible = !aiError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CrimsonSoft,
                border = BorderStroke(1.dp, CrimsonAlert),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonAlert)
                    Text(
                        text = aiError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearAiError) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss AI error", tint = CrimsonAlert)
                    }
                }
            }
        }

        // Composer Card (Visible in Student & Teacher Portals)
        if (!isCeoMode) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (askerRole == "TEACHER") "Ask Academic / Curriculum Doubt (AI + CEO)" else "Ask Your Study Doubt (AI + CEO)",
                    style = MaterialTheme.typography.titleMedium,
                    color = RoyalBlue,
                )
                Spacer(Modifier.height(8.dp))

                // Subject quick chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    subjectPresets.take(3).forEach { preset ->
                        FilterChip(
                            selected = subject == preset,
                            onClick = { subject = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject / Topic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("doubt_subject_input"),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Type your doubt in detail...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("doubt_question_input"),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SunriseGradientButton(
                        text = "Ask AI + CEO",
                        icon = Icons.Default.AutoAwesome,
                        enabled = question.trim().length >= 2 && aiStreamingDoubtId == null,
                        onClick = {
                            onPostDoubt(subject.ifBlank { "General Studies" }, question.trim(), true)
                            question = ""
                        },
                        modifier = Modifier.weight(1f),
                        testTagName = "doubt_ask_ai_ceo_button",
                    )
                    OutlinedButton(
                        onClick = {
                            onPostDoubt(subject.ifBlank { "General Studies" }, question.trim(), false)
                            question = ""
                        },
                        enabled = question.trim().length >= 2,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("doubt_post_ceo_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CEO Only")
                    }
                }
            }
        } else {
            // CEO Filter Bar
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All Doubts", "STUDENT" to "Students", "TEACHER" to "Teachers").forEach { (code, label) ->
                    FilterChip(
                        selected = filterRole == code,
                        onClick = { filterRole = code },
                        label = { Text(label) },
                    )
                }
            }
        }

        val visibleDoubts = remember(doubts, filterRole) {
            if (filterRole == "ALL") doubts else doubts.filter { it.askedByRole == filterRole }
        }

        if (visibleDoubts.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.QuestionAnswer, contentDescription = null, tint = RoyalBlueBright, modifier = Modifier.size(36.dp))
                    Text("No doubts posted yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Post any academic, coding, or exam doubt above to get an instant AI Tutor explanation and CEO guidance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        } else {
            visibleDoubts.forEach { doubt ->
                DoubtCardItem(
                    doubt = doubt,
                    isCeoMode = isCeoMode,
                    isStreamingThis = aiStreamingDoubtId == doubt.id,
                    streamingText = if (aiStreamingDoubtId == doubt.id) aiStreamingText else "",
                    anyAiBusy = aiStreamingDoubtId != null,
                    onAskAi = { onAskAiForDoubt(doubt) },
                    onSubmitCeoAnswer = { reply -> onSubmitCeoAnswer(doubt.id, reply) },
                    onDelete = onDeleteDoubt?.let { del -> { del(doubt) } },
                )
            }
        }
    }
}

@Composable
private fun DoubtCardItem(
    doubt: DoubtRecord,
    isCeoMode: Boolean,
    isStreamingThis: Boolean,
    streamingText: String,
    anyAiBusy: Boolean,
    onAskAi: () -> Unit,
    onSubmitCeoAnswer: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var ceoReplyDraft by remember(doubt.id, doubt.ceoAnswer) { mutableStateOf(doubt.ceoAnswer.orEmpty()) }
    var showCeoReplyBox by remember(doubt.id) { mutableStateOf(isCeoMode && doubt.ceoAnswer.isNullOrBlank()) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                StatusPill(
                    text = doubt.askedByRole,
                    containerColor = if (doubt.askedByRole == "TEACHER") VioletSoft else RoyalBlueContainer,
                    contentColor = if (doubt.askedByRole == "TEACHER") VioletAccent else RoyalBlue,
                )
                StatusPill(
                    text = doubt.subject,
                    containerColor = SunriseOrangeLight,
                    contentColor = SunriseOrangeDark,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (doubt.demoData) DemoDataBadge()
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp).testTag("delete_doubt_${doubt.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete doubt",
                            tint = CrimsonAlert,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(doubt.askedByName, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
        Spacer(Modifier.height(4.dp))
        Text(doubt.question, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)

        Spacer(Modifier.height(12.dp))

        // 1. AI Tutor Answer Block (Streaming or Saved)
        if (isStreamingThis) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VioletSoft.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VioletAccent)
                        Text("AI Tutor is answering...", style = MaterialTheme.typography.labelLarge, color = VioletAccent)
                    }
                    if (streamingText.isNotBlank()) {
                        Text(streamingText, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                    }
                }
            }
        } else if (!doubt.aiAnswer.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VioletSoft.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(16.dp))
                            Text("AI Tutor Answer", style = MaterialTheme.typography.labelLarge, color = VioletAccent)
                        }
                        TextButton(
                            onClick = onAskAi,
                            enabled = !anyAiBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text("Refresh AI", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(doubt.aiAnswer, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                }
            }
        } else {
            OutlinedButton(
                onClick = onAskAi,
                enabled = !anyAiBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ask_ai_existing_doubt_${doubt.id}"),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Get Instant AI Tutor Answer")
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2. CEO Shibajit Garai Official Answer Block
        if (!doubt.ceoAnswer.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GoldenAmberSoft,
                border = BorderStroke(1.2.dp, GoldenYellow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ceo_founder_portrait_1796935693387),
                                contentDescription = "CEO Shibajit Garai",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(26.dp).clip(CircleShape),
                            )
                            Icon(Icons.Default.Verified, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(16.dp))
                            Text(
                                text = doubt.ceoAnsweredBy ?: "CEO ${AcademyConstants.FOUNDER_NAME}",
                                style = MaterialTheme.typography.labelLarge,
                                color = RoyalBlueDeep,
                            )
                        }
                        if (isCeoMode) {
                            TextButton(
                                onClick = { showCeoReplyBox = !showCeoReplyBox },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text(if (showCeoReplyBox) "Close" else "Edit", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(doubt.ceoAnswer, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                }
            }
        } else if (!isCeoMode) {
            Text(
                "Awaiting optional personal reply from CEO ${AcademyConstants.FOUNDER_NAME}.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
            )
        }

        // 3. CEO Inline Reply Editor (visible only in CEO/Admin Portal)
        if (isCeoMode) {
            Spacer(Modifier.height(8.dp))
            if (!showCeoReplyBox) {
                OutlinedButton(
                    onClick = { showCeoReplyBox = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Answer as CEO (${AcademyConstants.FOUNDER_NAME})")
                }
            } else {
                OutlinedTextField(
                    value = ceoReplyDraft,
                    onValueChange = { ceoReplyDraft = it },
                    label = { Text("CEO ${AcademyConstants.FOUNDER_NAME}'s Official Reply") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_doubt_reply_input_${doubt.id}"),
                )
                Spacer(Modifier.height(8.dp))
                SunriseGradientButton(
                    text = "Publish CEO Answer",
                    icon = Icons.Default.Verified,
                    enabled = ceoReplyDraft.trim().length >= 2,
                    onClick = {
                        onSubmitCeoAnswer(ceoReplyDraft.trim())
                        showCeoReplyBox = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTagName = "publish_ceo_doubt_reply_${doubt.id}",
                )
            }
        }
    }
}
