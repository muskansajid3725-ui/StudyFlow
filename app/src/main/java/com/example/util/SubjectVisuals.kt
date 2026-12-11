package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object SubjectVisuals {

    data class IconOption(val key: String, val icon: ImageVector)

    val iconOptions: List<IconOption> = listOf(
        IconOption("menu_book", Icons.AutoMirrored.Rounded.MenuBook),
        IconOption("translate", Icons.Rounded.Translate),
        IconOption("calculate", Icons.Rounded.Calculate),
        IconOption("bolt", Icons.Rounded.Bolt),
        IconOption("science", Icons.Rounded.Science),
        IconOption("biotech", Icons.Rounded.Biotech),
        IconOption("computer", Icons.Rounded.Computer),
        IconOption("history_edu", Icons.Rounded.HistoryEdu),
        IconOption("public", Icons.Rounded.Public),
        IconOption("psychology", Icons.Rounded.Psychology),
        IconOption("palette", Icons.Rounded.Palette),
        IconOption("lightbulb", Icons.Rounded.Lightbulb),
        IconOption("category", Icons.Rounded.Category)
    )

    val colorPresets: List<String> = listOf(
        "#4F46E5", // Indigo
        "#7C3AED", // Violet
        "#2563EB", // Royal Blue
        "#0284C7", // Sky Blue
        "#0D9488", // Teal
        "#16A34A", // Emerald
        "#D97706", // Amber
        "#E11D48", // Rose
        "#DB2777", // Pink
        "#EA580C"  // Orange
    )

    fun iconForKey(key: String): ImageVector =
        iconOptions.firstOrNull { it.key == key }?.icon ?: Icons.AutoMirrored.Rounded.MenuBook

    fun parseColor(hex: String, fallback: Color = Color(0xFF4F46E5)): Color {
        return try {
            val cleaned = hex.trim()
            val colorInt = android.graphics.Color.parseColor(
                if (cleaned.startsWith("#")) cleaned else "#$cleaned"
            )
            Color(colorInt)
        } catch (_: Exception) {
            fallback
        }
    }
}
