package com.example.data

import com.example.model.Subject
import com.example.model.SubjectPriority

object DefaultSeedData {

    data class SeedSubject(
        val docId: String,
        val subject: Subject
    )

    fun defaultSubjects(userId: String): List<SeedSubject> = listOf(
        SeedSubject(
            docId = "default_bangla",
            subject = Subject(
                userId = userId,
                name = "বাংলা",
                iconName = "menu_book",
                colorHex = "#E11D48",
                description = "বাংলা সাহিত্য ও ব্যাকরণ",
                weeklyGoalHours = 4.0,
                priority = SubjectPriority.MEDIUM.name
            )
        ),
        SeedSubject(
            docId = "default_english",
            subject = Subject(
                userId = userId,
                name = "English",
                iconName = "translate",
                colorHex = "#2563EB",
                description = "Grammar, Reading & Writing",
                weeklyGoalHours = 5.0,
                priority = SubjectPriority.HIGH.name
            )
        ),
        SeedSubject(
            docId = "default_math",
            subject = Subject(
                userId = userId,
                name = "গণিত",
                iconName = "calculate",
                colorHex = "#4F46E5",
                description = "বীজগণিত, জ্যামিতি ও ক্যালকুলাস",
                weeklyGoalHours = 7.0,
                priority = SubjectPriority.HIGH.name
            )
        ),
        SeedSubject(
            docId = "default_physics",
            subject = Subject(
                userId = userId,
                name = "পদার্থবিজ্ঞান",
                iconName = "bolt",
                colorHex = "#7C3AED",
                description = "বলবিজ্ঞান, তাপ ও বিদ্যুৎ",
                weeklyGoalHours = 5.0,
                priority = SubjectPriority.HIGH.name
            )
        ),
        SeedSubject(
            docId = "default_chemistry",
            subject = Subject(
                userId = userId,
                name = "রসায়ন",
                iconName = "science",
                colorHex = "#0D9488",
                description = "জৈব ও অজৈব রসায়ন",
                weeklyGoalHours = 4.0,
                priority = SubjectPriority.MEDIUM.name
            )
        ),
        SeedSubject(
            docId = "default_biology",
            subject = Subject(
                userId = userId,
                name = "জীববিজ্ঞান",
                iconName = "biotech",
                colorHex = "#16A34A",
                description = "উদ্ভিদ ও প্রাণিবিজ্ঞান",
                weeklyGoalHours = 4.0,
                priority = SubjectPriority.MEDIUM.name
            )
        ),
        SeedSubject(
            docId = "default_ict",
            subject = Subject(
                userId = userId,
                name = "ICT",
                iconName = "computer",
                colorHex = "#0284C7",
                description = "তথ্য ও যোগাযোগ প্রযুক্তি",
                weeklyGoalHours = 3.0,
                priority = SubjectPriority.MEDIUM.name
            )
        ),
        SeedSubject(
            docId = "default_others",
            subject = Subject(
                userId = userId,
                name = "অন্যান্য",
                iconName = "category",
                colorHex = "#D97706",
                description = "সাধারণ জ্ঞান ও অতিরিক্ত অনুশীলন",
                weeklyGoalHours = 2.0,
                priority = SubjectPriority.LOW.name
            )
        )
    )
}
