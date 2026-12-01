package com.example.ai

import com.example.data.local.MemoryCategory
import com.example.data.local.MentorMemoryEntity
import com.example.data.local.MentorMessageEntity

data class ExtractedMemoryCandidate(
    val category: MemoryCategory,
    val memoryKey: String,
    val content: String,
    val importance: Int
)

object MentorMemoryManager {

    private val SUBJECT_ALIASES = linkedMapOf(
        "physics" to listOf("physics", "পদার্থ", "ভেক্টর", "vector", "mechanics", "optics", "thermo", "electricity", "magnet", "তড়িৎ", "বলবিদ্যা", "আলোক"),
        "chemistry" to listOf("chemistry", "রসায়ন", "organic", "জৈব", "mole", "মোল", "equilibrium", "electrochem", "পরিমাণগত"),
        "math" to listOf("math", "গণিত", "calculus", "ক্যালকুলাস", "matrix", "ম্যাট্রিক্স", "trigon", "ত্রিকোণমিতি", "conics", "কণিক", "integration", "differentiation", "probability"),
        "biology" to listOf("biology", "জীববিজ্ঞান", "botany", "উদ্ভিদ", "zoology", "প্রাণি", "genetics", "জিনতত্ত্ব", "cell", "কোষ", "heart", "রক্ত"),
        "ict" to listOf("ict", "আইসিটি", "binary", "বাইনারি", "logic gate", "লজিক গেট", "html", "sql", "c programming"),
        "bangla" to listOf("bangla", "বাংলা", "ব্যাকরণ"),
        "english" to listOf("english", "ইংরেজি", "grammar", "writing")
    )

    private val WEAKNESS_TRIGGERS = listOf(
        "weak", "hard", "difficult", "struggl", "problem", "confused", "forget", "can't understand",
        "cant understand", "don't get", "dont get", "দুর্বল", "কঠিন", "ভয়", "ভয়", "পারি না", "বুঝি না", "ভুলে যাই", "সমস্যা", "আটকে"
    )

    private val GOAL_TRIGGERS = listOf(
        "goal", "target", "aim", "dream", "buet", "medical", "dmc", "ckruet", "sust", "du ",
        "dhaka university", "varsity", "engineering", "gpa 5", "a+", "hsc 202", "টার্গেট", "লক্ষ্য", "স্বপ্ন", "মেডিকেল", "বুয়েট", "ঢাবি", "ইঞ্জিনিয়ারিং"
    )

    private val PREFERENCE_TRIGGERS = listOf(
        "in bangla", "in english", "banglish", "step by step", "short answer", "briefly", "explain simply",
        "বাংলায়", "ইংরেজিতে", "ছোট করে", "সহজ করে", "ধাপে ধাপে", "বিস্তারিত"
    )

    private val PLAN_TRIGGERS = listOf(
        "today i will", "from today", "my plan", "schedule", "routine", "i'll study", "i will finish",
        "আজকে পড়ব", "আজ শেষ করব", "রুটিন", "প্ল্যান", "সিদ্ধান্ত", "শুরু করব", "কমপ্লিট করব"
    )

    fun extractCandidateMemories(
        userPrompt: String,
        assistantReply: String = ""
    ): List<ExtractedMemoryCandidate> {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.length < 4) return emptyList()
        val lower = cleanPrompt.lowercase()
        val out = linkedMapOf<String, ExtractedMemoryCandidate>()

        val detectedSubjects = SUBJECT_ALIASES.entries
            .filter { (_, keywords) -> keywords.any { lower.contains(it) } }
            .map { it.key }

        if (GOAL_TRIGGERS.any { lower.contains(it) }) {
            val targetSnippet = cleanPrompt.replace("\n", " ").take(160)
            out["goal_academic_target"] = ExtractedMemoryCandidate(
                category = MemoryCategory.GOAL,
                memoryKey = "goal_academic_target",
                content = "Student stated target/goal: $targetSnippet",
                importance = 5
            )
        }

        if (WEAKNESS_TRIGGERS.any { lower.contains(it) }) {
            val subjectPart = detectedSubjects.firstOrNull() ?: "general"
            val key = "weakness_$subjectPart"
            val snippet = cleanPrompt.replace("\n", " ").take(160)
            out[key] = ExtractedMemoryCandidate(
                category = MemoryCategory.WEAKNESS,
                memoryKey = key,
                content = "Struggling with ${subjectPart.replaceFirstChar { it.uppercase() }}: $snippet",
                importance = 4
            )
        }

        if (PREFERENCE_TRIGGERS.any { lower.contains(it) }) {
            val prefSummary = when {
                lower.contains("english") || lower.contains("ইংরেজি") -> "Prefers clear English explanations"
                lower.contains("bangla") || lower.contains("বাংলা") -> "Prefers natural Bangla explanations"
                lower.contains("banglish") -> "Prefers Banglish style"
                lower.contains("step") || lower.contains("ধাপে") -> "Prefers step-by-step explanations"
                else -> cleanPrompt.replace("\n", " ").take(120)
            }
            out["pref_explanation_style"] = ExtractedMemoryCandidate(
                category = MemoryCategory.PREFERENCE,
                memoryKey = "pref_explanation_style",
                content = prefSummary,
                importance = 4
            )
        }

        if (PLAN_TRIGGERS.any { lower.contains(it) }) {
            val subjectPart = detectedSubjects.firstOrNull() ?: "study"
            val key = "plan_$subjectPart"
            out[key] = ExtractedMemoryCandidate(
                category = MemoryCategory.STUDY_PLAN,
                memoryKey = key,
                content = "Committed plan: ${cleanPrompt.replace("\n", " ").take(160)}",
                importance = 4
            )
        }

        // Capture explicit "remember that ..." / "মনে রাখো ..." instructions
        if (lower.contains("remember that") || lower.contains("remember:") || lower.contains("মনে রাখ")) {
            val key = "note_${cleanPrompt.lowercase().hashCode().toUInt()}"
            out[key] = ExtractedMemoryCandidate(
                category = MemoryCategory.DECISION,
                memoryKey = key,
                content = cleanPrompt.replace("\n", " ").take(180),
                importance = 5
            )
        }

        // If assistant gave a specific study order and user had an academic question on a detected subject,
        // avoid cluttering memories with trivial chit-chat. Keep only genuine academic weakness/plan signals.
        if (out.isEmpty() && detectedSubjects.isNotEmpty() && cleanPrompt.contains("?") && assistantReply.isNotBlank()) {
            val sub = detectedSubjects.first()
            if (cleanPrompt.length >= 25) {
                val key = "academic_focus_$sub"
                out[key] = ExtractedMemoryCandidate(
                    category = MemoryCategory.ACADEMIC_NOTE,
                    memoryKey = key,
                    content = "Asked about ${sub.replaceFirstChar { it.uppercase() }}: ${cleanPrompt.replace("\n", " ").take(140)}",
                    importance = 2
                )
            }
        }

        return out.values.toList()
    }

    /**
     * Compacts older turns beyond the recent 12-message active window into a rolling summary
     * so long multi-turn conversations stay coherent without overflowing prompt budgets.
     */
    fun buildRollingSummaryIfNeeded(
        existingSummary: String,
        allMessages: List<MentorMessageEntity>,
        lastSummarizedCount: Int,
        recentWindowSize: Int = 12
    ): Pair<String, Int>? {
        val valid = allMessages.filter { it.text.isNotBlank() && !it.isError }
        if (valid.size <= recentWindowSize + 4) return null
        if (valid.size - lastSummarizedCount < 6) return null

        val olderSliceEnd = (valid.size - recentWindowSize).coerceAtLeast(0)
        val newlyArchivedStart = lastSummarizedCount.coerceIn(0, olderSliceEnd)
        val sliceToFold = valid.subList(newlyArchivedStart, olderSliceEnd)
        if (sliceToFold.isEmpty()) return null

        val newBullets = sliceToFold
            .takeLast(8)
            .map { msg ->
                val speaker = if (msg.isFromUser) "Student" else "Mentor"
                val snippet = msg.text.replace("\n", " ").trim().take(90)
                "- $speaker: $snippet"
            }

        val combined = buildString {
            if (existingSummary.isNotBlank()) {
                appendLine(existingSummary.trim())
            }
            newBullets.forEach { appendLine(it) }
        }.trim()

        // Keep summary bounded to ~750 chars by keeping the newest lines
        val lines = combined.lines().filter { it.isNotBlank() }
        val bounded = buildString {
            for (line in lines.asReversed()) {
                val candidate = if (isEmpty()) line else "$line\n$this"
                if (candidate.length <= 750) {
                    clear()
                    append(candidate)
                } else {
                    break
                }
            }
        }.trim().ifBlank { combined.takeLast(750) }

        return bounded to olderSliceEnd
    }

    fun formatMemoryAndSummaryContext(
        memories: List<MentorMemoryEntity>,
        conversationSummary: String
    ): String {
        val topMemories = memories
            .sortedWith(compareByDescending<MentorMemoryEntity> { it.importance }.thenByDescending { it.updatedAtTimestamp })
            .take(10)

        if (topMemories.isEmpty() && conversationSummary.isBlank()) return ""

        return buildString {
            if (topMemories.isNotEmpty()) {
                appendLine("### LONG-TERM STUDENT MEMORY:")
                topMemories.forEach { mem ->
                    appendLine("- [${mem.categoryEnum().label}] ${mem.content}")
                }
            }
            if (conversationSummary.isNotBlank()) {
                if (isNotEmpty()) appendLine()
                appendLine("### EARLIER CONVERSATION SUMMARY:")
                appendLine(conversationSummary.trim())
            }
        }.trimEnd()
    }
}
