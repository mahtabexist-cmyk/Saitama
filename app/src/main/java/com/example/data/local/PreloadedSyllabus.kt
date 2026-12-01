package com.example.data.local

data class PreloadedSubjectSpec(
    val name: String,
    val colorKey: String,
    val sortOrder: Int,
    val paper1Chapters: List<String>,
    val paper2Chapters: List<String>
)

object PreloadedSyllabus {
    val subjects: List<PreloadedSubjectSpec> = listOf(
        PreloadedSubjectSpec(
            name = "Physics",
            colorKey = "blue",
            sortOrder = 1,
            paper1Chapters = listOf(
                "ভেক্টর",
                "গতিবিদ্যা",
                "নিউটনের বলবিদ্যা",
                "কাজ, শক্তি ও ক্ষমতা",
                "মহাকর্ষ ও অভিকর্ষ",
                "পর্যায়বৃত্ত গতি",
                "আদর্শ গ্যাস"
            ),
            paper2Chapters = listOf(
                "তাপগতিবিদ্যা",
                "স্থির তড়িৎ",
                "চলতড়িৎ",
                "ভৌত আলোকবিজ্ঞান",
                "আধুনিক পদার্থবিজ্ঞানের সূচনা",
                "পরমাণু মডেল",
                "নিউক্লীয় পদার্থবিজ্ঞান"
            )
        ),
        PreloadedSubjectSpec(
            name = "Chemistry",
            colorKey = "emerald",
            sortOrder = 2,
            paper1Chapters = listOf(
                "গুণগত রসায়ন",
                "পর্যায়বৃত্ত ধর্ম ও রাসায়নিক বন্ধন",
                "রাসায়নিক পরিবর্তন"
            ),
            paper2Chapters = listOf(
                "পরিবেশ রসায়ন",
                "জৈব রসায়ন",
                "পরিমাণগত রসায়ন"
            )
        ),
        PreloadedSubjectSpec(
            name = "Mathematics",
            colorKey = "indigo",
            sortOrder = 3,
            paper1Chapters = listOf(
                "ম্যাট্রিক্স ও নির্ণায়ক",
                "সরলরেখা",
                "সংযুক্ত কোণের ত্রিকোণমিতিক অনুপাত",
                "অন্তরীকরণ",
                "ত্রিকোণমিতি অনুপাত",
                "বৃত্ত",
                "ভেক্টর"
            ),
            paper2Chapters = listOf(
                "জটিল সংখ্যা",
                "বহুপদী ও বহুপদী সমীকরণ",
                "কণিক",
                "বিপরীত ত্রিকোণমিতিক ফাংশন ও ত্রিকোণমিতিক সমীকরণ",
                "যোগাশ্রয়ী প্রোগ্রাম",
                "বাস্তব সংখ্যা",
                "সম্ভাবনা"
            )
        ),
        PreloadedSubjectSpec(
            name = "Biology",
            colorKey = "amber",
            sortOrder = 4,
            paper1Chapters = listOf(
                "কোষ ও এর গঠন",
                "কোষ বিভাজন",
                "টিস্যু ও টিস্যুতন্ত্র",
                "জীবপ্রযুক্তি",
                "ব্রায়ফাইটা",
                "নগ্ন বিজি"
            ),
            paper2Chapters = listOf(
                "প্রাণীর বিভিন্নতা ও শ্রেণিবিন্যাস",
                "প্রাণীর পরিচিতি (হাইড্রা)",
                "পরিপাক ও শোষণ",
                "রক্ত ও সংবহন",
                "শ্বসন ও শ্বাসক্রিয়া",
                "রেচন (বর্জ্য নিষ্কাশন)"
            )
        )
    )
}
