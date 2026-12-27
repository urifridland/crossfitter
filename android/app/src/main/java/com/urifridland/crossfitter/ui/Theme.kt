package com.urifridland.crossfitter.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.urifridland.crossfitter.core.WorkoutPart

private val light = lightColorScheme(
    primary = Color(0xFFA64B00), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3CC), onPrimaryContainer = Color(0xFF331400),
    secondary = Color(0xFF6B5A4D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3CC), onSecondaryContainer = Color(0xFF331400),
    background = Color(0xFFF4F4F6), onBackground = Color(0xFF1C1C1F),
    surface = Color(0xFFF4F4F6), onSurface = Color(0xFF1C1C1F),
    surfaceVariant = Color(0xFFE6E6EA), onSurfaceVariant = Color(0xFF5B5B63),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFECECEF),
    surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFE6E6EA),
    outline = Color(0xFF85858E), outlineVariant = Color(0xFFD6D6DB),
)

private val dark = darkColorScheme(
    primary = Color(0xFFFF9F2E), onPrimary = Color(0xFF331400),
    primaryContainer = Color(0xFF4A2A08), onPrimaryContainer = Color(0xFFFFDDBF),
    secondary = Color(0xFFD9C2B0), onSecondary = Color(0xFF3B2D22),
    secondaryContainer = Color(0xFF4A2A08), onSecondaryContainer = Color(0xFFFFDDBF),
    background = Color(0xFF111113), onBackground = Color(0xFFECECEF),
    surface = Color(0xFF111113), onSurface = Color(0xFFECECEF),
    surfaceVariant = Color(0xFF2C2C30), onSurfaceVariant = Color(0xFFA9A9B2),
    surfaceContainerLowest = Color(0xFF0B0B0C), surfaceContainerLow = Color(0xFF1C1C1F), surfaceContainer = Color(0xFF1C1C1F),
    surfaceContainerHigh = Color(0xFF26262A), surfaceContainerHighest = Color(0xFF2C2C30),
    outline = Color(0xFF7C7C86), outlineVariant = Color(0xFF38383D),
)

@Composable
fun CrossfitterTheme(content: @Composable () -> Unit) =
    MaterialTheme(if (isSystemInDarkTheme()) dark else light, content = content)

val WorkoutPart.Kind.color: Color
    @Composable get() {
        val isDark = isSystemInDarkTheme()
        return when (this) {
            WorkoutPart.Kind.STRENGTH -> if (isDark) Color(0xFF6BA8FF) else Color(0xFF0A5BC4)
            WorkoutPart.Kind.SKILL -> if (isDark) Color(0xFFCB97FF) else Color(0xFF7B2FBE)
            WorkoutPart.Kind.METCON -> if (isDark) Color(0xFFFF7A70) else Color(0xFFC4261B)
            WorkoutPart.Kind.WARMUP -> if (isDark) Color(0xFFFFD60A) else Color(0xFF7A5F00)
            WorkoutPart.Kind.ACCESSORY -> if (isDark) Color(0xFF5AD1DB) else Color(0xFF00707A)
            WorkoutPart.Kind.COOLDOWN -> success
            WorkoutPart.Kind.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

val success: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF5CD67A) else Color(0xFF1B7A35)
