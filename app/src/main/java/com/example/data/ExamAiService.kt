package com.example.data

import android.util.Log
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

data class GeneratedExamPaper(
    val suggestedTitle: String,
    val questions: List<ExamQuestion>,
    val mcqAndTfTotal: Long,
    val saqTotal: Long,
    val laqTotal: Long,
)

/**
 * Firebase AI Logic service that generates structured 80-mark Sunsshine Academy
 * question papers (MCQ, True/False, SAQ, LAQ) using Gemini structured JSON output.
 */
class ExamAiService {
    private val paperSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string(description = "Professional examination title"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf("MCQ", "TRUE_FALSE", "SAQ", "LAQ"),
                            description = "Question format"
                        ),
                        "prompt" to Schema.string(description = "Full question text"),
                        "marks" to Schema.integer(description = "Marks allocated to this question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "4 answer options for MCQ, [True, False] for TRUE_FALSE, empty list for SAQ and LAQ"
                        ),
                        "correctAnswer" to Schema.string(description = "Exact matching option for MCQ/TRUE_FALSE or concise model answer key for SAQ/LAQ")
                    )
                ),
                description = "Complete list of exam questions totaling exactly 80 marks"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are the Senior Academic Examination Paper Setter for SUNSSHINE ACADEMY " +
                "(founded by Shibajit Garai, serving WBBSE, CBSE, ICSE, Computer Science & Robotics students). " +
                "Generate accurate, syllabus-aligned, unambiguous 80-mark exam papers with clean model answers. " +
                "For MCQ questions always provide 4 distinct options and set correctAnswer to one of those exact option strings. " +
                "For TRUE_FALSE questions provide options [\"True\", \"False\"] and set correctAnswer to \"True\" or \"False\". " +
                "For SAQ and LAQ questions set options to an empty array [] and provide a clear grading rubric in correctAnswer."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = paperSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "quota", "rate limit", "resource_exhausted", "deadline exceeded")
                    .any { it in msg }
        }
        return false
    }

    suspend fun generateQuestionPaper(
        subject: String,
        topic: String,
        classLevel: String,
        board: String,
        difficulty: String,
        mcqMarks: Long,
        trueFalseMarks: Long,
        saqMarks: Long,
        laqMarks: Long,
        extraInstructions: String,
    ): GeneratedExamPaper {
        val objectiveTotal = mcqMarks + trueFalseMarks
        val prompt = buildString {
            appendLine("Generate a complete 80-mark Sunsshine Academy examination paper as structured JSON.")
            appendLine("Subject: $subject")
            appendLine("Topic / Syllabus Chapters: $topic")
            appendLine("Class / Level: $classLevel")
            appendLine("Board / Track: $board")
            appendLine("Difficulty: $difficulty")
            if (extraInstructions.isNotBlank()) {
                appendLine("Special Teacher / CEO Instructions: $extraInstructions")
            }
            appendLine("Required Marks Distribution (MUST sum to exactly 80 marks):")
            appendLine("- MCQ questions: $mcqMarks marks total (e.g. 2 or 5 marks each, 4 options each)")
            appendLine("- TRUE_FALSE questions: $trueFalseMarks marks total (e.g. 2 or 5 marks each, options [\"True\", \"False\"])")
            appendLine("- SAQ (Short Answer) questions: $saqMarks marks total (e.g. 5 marks each)")
            appendLine("- LAQ (Long Answer) questions: $laqMarks marks total (e.g. 10 or 15 marks each)")
            appendLine("Keep the total number of questions between 10 and 24 so the paper is thorough yet concise.")
            appendLine("Verify that the sum of marks across all generated questions equals exactly 80.")
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty question paper response.")
        }

        val root = JSONObject(jsonText)
        val suggestedTitle = root.optString("suggestedTitle").ifBlank { "$subject — $topic (80 Marks)" }
        val arr = root.getJSONArray("questions")
        val parsed = mutableListOf<ExamQuestion>()

        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val rawType = item.optString("type", "MCQ").uppercase()
            val type = if (rawType in setOf("MCQ", "TRUE_FALSE", "SAQ", "LAQ")) rawType else "MCQ"
            val qPrompt = item.optString("prompt").trim()
            if (qPrompt.isBlank()) continue
            val marks = item.optLong("marks", 5L).coerceIn(1L, 30L)
            val optsArr = item.optJSONArray("options")
            val rawOptions = if (optsArr != null) {
                (0 until optsArr.length()).mapNotNull { idx -> optsArr.optString(idx).trim().takeIf { it.isNotEmpty() } }
            } else emptyList()

            val options = when (type) {
                "TRUE_FALSE" -> listOf("True", "False")
                "MCQ" -> if (rawOptions.size >= 2) rawOptions else listOf("Option A", "Option B", "Option C", "Option D")
                else -> emptyList()
            }
            val rawAnswer = item.optString("correctAnswer").trim()
            val correctAnswer = when (type) {
                "MCQ" -> options.firstOrNull { it.equals(rawAnswer, ignoreCase = true) } ?: rawAnswer.ifBlank { options.first() }
                "TRUE_FALSE" -> if (rawAnswer.equals("False", ignoreCase = true)) "False" else "True"
                else -> rawAnswer.ifBlank { "Evaluate key concepts and steps." }
            }

            parsed.add(
                ExamQuestion(
                    qid = "ai_q_${i + 1}",
                    type = type,
                    prompt = qPrompt,
                    marks = marks,
                    options = options,
                    correctAnswer = correctAnswer,
                )
            )
        }

        if (parsed.isEmpty()) {
            throw IllegalStateException("AI could not parse any valid questions. Please refine the topic and try again.")
        }

        return GeneratedExamPaper(
            suggestedTitle = suggestedTitle,
            questions = parsed.take(40),
            mcqAndTfTotal = objectiveTotal,
            saqTotal = saqMarks,
            laqTotal = laqMarks,
        )
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Exam AI timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary Exam AI transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private companion object {
        const val TAG = "ExamAiService"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
    }
}
