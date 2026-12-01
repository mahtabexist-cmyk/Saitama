package com.example.domain

data class RoutineBlockSpec(
    val id: String,
    val num: Int,
    val part: String,      // "1st Paper", "2nd Paper", "Revision"
    val subject: String,   // "Physics 1st", etc.
    val group: String,     // "Physics", "Chemistry", "Math", "Biology", "Revision"
    val title: String,
    val days: Int,
    val syllabusSubjectName: String? = null,
    val syllabusPaperNumber: Int? = null,
    val syllabusAlternateTitles: List<String> = emptyList()
)

data class RoutineDaySpec(
    val dayIndex: Int,      // 0..153
    val dayNumber: Int,     // 1..154
    val chapterId: String,
    val chapterNum: Int,
    val part: String,
    val subject: String,
    val group: String,
    val chapterTitle: String,
    val chapterTotalDays: Int,
    val chapterDayNum: Int
)

data class RoutineFilterOption(
    val id: String,
    val label: String
)

object Master154Routine {
    val DEFAULT_START_EPOCH_DAY: Long = DateUtils.toEpochDay(2026, 11, 28)

    val DAILY_CHECKLIST_ITEMS: List<String> = listOf(
        "আজকের অধ্যায়ের থিওরি শেষ",
        "বইয়ের উদাহরণ বুঝেছি",
        "প্রয়োজনীয় অঙ্ক/CQ অনুশীলন করেছি",
        "MCQ অনুশীলন করেছি",
        "আজকের পড়া নিজে যাচাই করেছি"
    )

    val SUBJECT_FILTERS: List<RoutineFilterOption> = listOf(
        RoutineFilterOption("ALL", "সব (১৫৪ দিন)"),
        RoutineFilterOption("1st Paper", "1st Paper (১–২৩)"),
        RoutineFilterOption("2nd Paper", "2nd Paper (২৪–৪৬)"),
        RoutineFilterOption("Revision", "Revision (৮ দিন)"),
        RoutineFilterOption("Physics 1st", "Physics 1st"),
        RoutineFilterOption("Physics 2nd", "Physics 2nd"),
        RoutineFilterOption("Chemistry 1st", "Chemistry 1st"),
        RoutineFilterOption("Chemistry 2nd", "Chemistry 2nd"),
        RoutineFilterOption("Math 1st", "Math 1st"),
        RoutineFilterOption("Math 2nd", "Math 2nd"),
        RoutineFilterOption("Biology 1st", "Biology 1st"),
        RoutineFilterOption("Biology 2nd", "Biology 2nd")
    )

    val MASTER_CHAPTERS: List<RoutineBlockSpec> = listOf(
        // 1st Paper (1–23 | 68 Days)
        RoutineBlockSpec("ch_1", 1, "1st Paper", "Physics 1st", "Physics", "ভেক্টর", 2, "Physics", 1),
        RoutineBlockSpec("ch_2", 2, "1st Paper", "Chemistry 1st", "Chemistry", "গুণগত রসায়ন", 5, "Chemistry", 1),
        RoutineBlockSpec("ch_3", 3, "1st Paper", "Math 1st", "Math", "ম্যাট্রিক্স ও নির্ণায়ক", 2, "Mathematics", 1),
        RoutineBlockSpec("ch_4", 4, "1st Paper", "Biology 1st", "Biology", "কোষ ও এর গঠন", 3, "Biology", 1),
        RoutineBlockSpec("ch_5", 5, "1st Paper", "Physics 1st", "Physics", "গতিবিদ্যা", 3, "Physics", 1),
        RoutineBlockSpec("ch_6", 6, "1st Paper", "Chemistry 1st", "Chemistry", "পর্যায়বৃত্ত ধর্ম ও রাসায়নিক বন্ধন", 7, "Chemistry", 1),
        RoutineBlockSpec("ch_7", 7, "1st Paper", "Math 1st", "Math", "সরলরেখা", 3, "Mathematics", 1),
        RoutineBlockSpec("ch_8", 8, "1st Paper", "Biology 1st", "Biology", "কোষ বিভাজন", 2, "Biology", 1),
        RoutineBlockSpec("ch_9", 9, "1st Paper", "Physics 1st", "Physics", "নিউটনের বলবিদ্যা", 4, "Physics", 1),
        RoutineBlockSpec("ch_10", 10, "1st Paper", "Chemistry 1st", "Chemistry", "রাসায়নিক পরিবর্তন", 5, "Chemistry", 1),
        RoutineBlockSpec("ch_11", 11, "1st Paper", "Math 1st", "Math", "সংযুক্ত কোণের ত্রিকোণমিতিক অনুপাত", 3, "Mathematics", 1),
        RoutineBlockSpec("ch_12", 12, "1st Paper", "Biology 1st", "Biology", "টিস্যু ও টিস্যুতন্ত্র", 2, "Biology", 1),
        RoutineBlockSpec("ch_13", 13, "1st Paper", "Physics 1st", "Physics", "কাজ, শক্তি ও ক্ষমতা", 3, "Physics", 1),
        RoutineBlockSpec("ch_14", 14, "1st Paper", "Math 1st", "Math", "অন্তরীকরণ", 4, "Mathematics", 1),
        RoutineBlockSpec("ch_15", 15, "1st Paper", "Biology 1st", "Biology", "জীবপ্রযুক্তি", 2, "Biology", 1),
        RoutineBlockSpec("ch_16", 16, "1st Paper", "Physics 1st", "Physics", "মহাকর্ষ ও অভিকর্ষ", 2, "Physics", 1),
        RoutineBlockSpec("ch_17", 17, "1st Paper", "Math 1st", "Math", "ত্রিকোণমিতি অনুপাত", 2, "Mathematics", 1),
        RoutineBlockSpec("ch_18", 18, "1st Paper", "Biology 1st", "Biology", "ব্রায়ফাইটা", 2, "Biology", 1),
        RoutineBlockSpec("ch_19", 19, "1st Paper", "Physics 1st", "Physics", "পর্যায়বৃত্ত গতি", 3, "Physics", 1),
        RoutineBlockSpec("ch_20", 20, "1st Paper", "Math 1st", "Math", "বৃত্ত", 3, "Mathematics", 1),
        RoutineBlockSpec("ch_21", 21, "1st Paper", "Biology 1st", "Biology", "নগ্নবীজী", 2, "Biology", 1, listOf("নগ্ন বিজি")),
        RoutineBlockSpec("ch_22", 22, "1st Paper", "Physics 1st", "Physics", "আদর্শ গ্যাস", 2, "Physics", 1),
        RoutineBlockSpec("ch_23", 23, "1st Paper", "Math 1st", "Math", "ভেক্টর", 2, "Mathematics", 1),

        // 2nd Paper (24–46 | 78 Days)
        RoutineBlockSpec("ch_24", 24, "2nd Paper", "Physics 2nd", "Physics", "তাপগতিবিদ্যা", 3, "Physics", 2),
        RoutineBlockSpec("ch_25", 25, "2nd Paper", "Chemistry 2nd", "Chemistry", "পরিবেশ রসায়ন", 5, "Chemistry", 2),
        RoutineBlockSpec("ch_26", 26, "2nd Paper", "Math 2nd", "Math", "জটিল সংখ্যা", 3, "Mathematics", 2),
        RoutineBlockSpec("ch_27", 27, "2nd Paper", "Biology 2nd", "Biology", "প্রাণীর বিভিন্নতা ও শ্রেণিবিন্যাস", 3, "Biology", 2),
        RoutineBlockSpec("ch_28", 28, "2nd Paper", "Physics 2nd", "Physics", "স্থির তড়িৎ", 3, "Physics", 2),
        RoutineBlockSpec("ch_29", 29, "2nd Paper", "Chemistry 2nd", "Chemistry", "জৈব রসায়ন", 15, "Chemistry", 2),
        RoutineBlockSpec("ch_30", 30, "2nd Paper", "Math 2nd", "Math", "বহুপদী ও বহুপদী সমীকরণ", 3, "Mathematics", 2),
        RoutineBlockSpec("ch_31", 31, "2nd Paper", "Biology 2nd", "Biology", "প্রাণীর পরিচিতি (হাইড্রা)", 2, "Biology", 2),
        RoutineBlockSpec("ch_32", 32, "2nd Paper", "Physics 2nd", "Physics", "চলতড়িৎ", 4, "Physics", 2),
        RoutineBlockSpec("ch_33", 33, "2nd Paper", "Chemistry 2nd", "Chemistry", "পরিমাণগত রসায়ন", 7, "Chemistry", 2),
        RoutineBlockSpec("ch_34", 34, "2nd Paper", "Math 2nd", "Math", "কণিক", 4, "Mathematics", 2),
        RoutineBlockSpec("ch_35", 35, "2nd Paper", "Biology 2nd", "Biology", "পরিপাক ও শোষণ", 2, "Biology", 2),
        RoutineBlockSpec("ch_36", 36, "2nd Paper", "Physics 2nd", "Physics", "ভৌত আলোকবিজ্ঞান", 2, "Physics", 2),
        RoutineBlockSpec("ch_37", 37, "2nd Paper", "Math 2nd", "Math", "বিপরীত ত্রিকোণমিতিক ফাংশন ও ত্রিকোণমিতিক সমীকরণ", 3, "Mathematics", 2),
        RoutineBlockSpec("ch_38", 38, "2nd Paper", "Biology 2nd", "Biology", "রক্ত ও সংবহন", 3, "Biology", 2),
        RoutineBlockSpec("ch_39", 39, "2nd Paper", "Physics 2nd", "Physics", "আধুনিক পদার্থবিজ্ঞানের সূচনা", 2, "Physics", 2),
        RoutineBlockSpec("ch_40", 40, "2nd Paper", "Math 2nd", "Math", "যোগাশ্রয়ী প্রোগ্রাম", 1, "Mathematics", 2),
        RoutineBlockSpec("ch_41", 41, "2nd Paper", "Biology 2nd", "Biology", "শ্বসন ও শ্বাসক্রিয়া", 2, "Biology", 2),
        RoutineBlockSpec("ch_42", 42, "2nd Paper", "Physics 2nd", "Physics", "পরমাণু মডেল", 2, "Physics", 2),
        RoutineBlockSpec("ch_43", 43, "2nd Paper", "Math 2nd", "Math", "বাস্তব সংখ্যা", 2, "Mathematics", 2),
        RoutineBlockSpec("ch_44", 44, "2nd Paper", "Biology 2nd", "Biology", "রেচন (বর্জ্য নিষ্কাশন)", 2, "Biology", 2),
        RoutineBlockSpec("ch_45", 45, "2nd Paper", "Physics 2nd", "Physics", "নিউক্লীয় পদার্থবিজ্ঞান", 2, "Physics", 2),
        RoutineBlockSpec("ch_46", 46, "2nd Paper", "Math 2nd", "Math", "সম্ভাবনা", 3, "Mathematics", 2),

        // Final Revision (8 Days)
        RoutineBlockSpec("rev_1", 47, "Revision", "Revision", "Revision", "Final Revision — Physics 1st", 1),
        RoutineBlockSpec("rev_2", 48, "Revision", "Revision", "Revision", "Final Revision — Physics 2nd", 1),
        RoutineBlockSpec("rev_3", 49, "Revision", "Revision", "Revision", "Final Revision — Chemistry 1st", 1),
        RoutineBlockSpec("rev_4", 50, "Revision", "Revision", "Revision", "Final Revision — Chemistry 2nd", 1),
        RoutineBlockSpec("rev_5", 51, "Revision", "Revision", "Revision", "Final Revision — Math 1st", 1),
        RoutineBlockSpec("rev_6", 52, "Revision", "Revision", "Revision", "Final Revision — Math 2nd", 1),
        RoutineBlockSpec("rev_7", 53, "Revision", "Revision", "Revision", "Final Revision — Biology 1st", 1),
        RoutineBlockSpec("rev_8", 54, "Revision", "Revision", "Revision", "Final Revision — Biology 2nd", 1)
    )

    val ALL_DAYS: List<RoutineDaySpec> = buildList {
        var globalDay = 0
        MASTER_CHAPTERS.forEach { chap ->
            for (d in 1..chap.days) {
                add(
                    RoutineDaySpec(
                        dayIndex = globalDay,
                        dayNumber = globalDay + 1,
                        chapterId = chap.id,
                        chapterNum = chap.num,
                        part = chap.part,
                        subject = chap.subject,
                        group = chap.group,
                        chapterTitle = chap.title,
                        chapterTotalDays = chap.days,
                        chapterDayNum = d
                    )
                )
                globalDay++
            }
        }
    }

    val DAYS_BY_CHAPTER_ID: Map<String, List<RoutineDaySpec>> = ALL_DAYS.groupBy { it.chapterId }
    val DAYS_BY_GROUP: Map<String, List<RoutineDaySpec>> = ALL_DAYS.groupBy { it.group }

    fun getStudyRuleHint(totalDays: Int, part: String): String {
        if (part == "Revision") return "পড়ার নিয়ম: পুরো পেপারের ফর্মুলা, গুরুত্বপূর্ণ CQ ও MCQ রিভিশন"
        if (totalDays <= 2) return "পড়ার নিয়ম: বেসিক + প্রশ্ন অনুশীলন"
        if (totalDays == 3) return "পড়ার নিয়ম: থিওরি + উদাহরণ + অনুশীলন"
        if (totalDays <= 5) return "পড়ার নিয়ম: বিস্তারিত পড়া + CQ/MCQ + অনুশীলন"
        if (totalDays == 7) return "পড়ার নিয়ম: বেসিক + বিস্তারিত পড়া + প্রশ্ন + পরীক্ষা"
        return "পড়ার নিয়ম: Organic-এর বেসিক, বিক্রিয়া, রূপান্তর ও অনুশীলন"
    }

    fun matchesSyllabusChapter(
        block: RoutineBlockSpec,
        subjectName: String,
        paperNumber: Int,
        chapterTitle: String
    ): Boolean {
        val expectedSub = block.syllabusSubjectName ?: return false
        val expectedPaper = block.syllabusPaperNumber ?: return false
        if (!subjectName.equals(expectedSub, ignoreCase = true) || paperNumber != expectedPaper) {
            return false
        }
        val normalized = chapterTitle.trim()
        return normalized.equals(block.title, ignoreCase = true) ||
            block.syllabusAlternateTitles.any { it.equals(normalized, ignoreCase = true) }
    }
}
