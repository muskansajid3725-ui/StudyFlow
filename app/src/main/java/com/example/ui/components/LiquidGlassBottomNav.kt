package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.Subject
import com.example.model.TimerUiState
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.SubjectVisuals

data class LiquidNavItem(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val label: String
)

/**
 * Floating Liquid Glass bottom navigation dock featuring layered frosted translucency,
 * soft violet/cyan refractive backdrop glow, thin reflective border, and spring-animated selection.
 */
@Composable
fun LiquidGlassBottomNav(
    items: List<LiquidNavItem>,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val dockShape = RoundedCornerShape(28.dp)

    val glassBaseColor = if (studyColors.isDark) {
        Color(0xFF0F1629).copy(alpha = 0.80f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.86f)
    }

    val specularBorderBrush = Brush.linearGradient(
        colors = if (studyColors.isDark) {
            listOf(
                Color.White.copy(alpha = 0.22f),
                studyColors.primaryAccent.copy(alpha = 0.28f),
                studyColors.secondaryAccent.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.90f),
                studyColors.primaryAccent.copy(alpha = 0.26f),
                studyColors.secondaryAccent.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.70f)
            )
        }
    )

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 20.dp,
                    shape = dockShape,
                    ambientColor = studyColors.primaryAccent.copy(alpha = 0.35f),
                    spotColor = studyColors.secondaryAccent.copy(alpha = 0.30f)
                )
                .clip(dockShape)
                .background(glassBaseColor)
                .border(width = 1.dp, brush = specularBorderBrush, shape = dockShape)
        ) {
            // Subtle refractive violet-cyan backdrop blur layer behind icons (never blurs text/icons)
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(18.dp)
            } else {
                Modifier
            }
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .then(blurModifier)
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            studyColors.primaryAccent.copy(alpha = if (studyColors.isDark) 0.16f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.35f),
                        radius = size.width * 0.36f
                    ),
                    center = Offset(size.width * 0.24f, size.height * 0.35f),
                    radius = size.width * 0.36f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            studyColors.secondaryAccent.copy(alpha = if (studyColors.isDark) 0.14f else 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.78f, size.height * 0.65f),
                        radius = size.width * 0.34f
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.65f),
                    radius = size.width * 0.34f
                )
            }

            // Frosted vertical glass sheen
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (studyColors.isDark) {
                                listOf(
                                    Color.White.copy(alpha = 0.10f),
                                    Color.White.copy(alpha = 0.02f),
                                    Color.Black.copy(alpha = 0.14f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.45f),
                                    Color.White.copy(alpha = 0.12f),
                                    studyColors.primaryAccent.copy(alpha = 0.04f)
                                )
                            }
                        )
                    )
            )

            // Interactive 5-item row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                items.forEach { item ->
                    val selected = currentRoute == item.route
                    LiquidGlassNavItemCell(
                        item = item,
                        selected = selected,
                        onClick = { onSelectRoute(item.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassNavItemCell(
    item: LiquidNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val interactionSource = remember { MutableInteractionSource() }

    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav_icon_scale"
    )

    val pillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "nav_pill_alpha"
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            selected && studyColors.isDark -> Color(0xFFF4F6FC)
            selected -> studyColors.primaryAccent
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 200),
        label = "nav_content_color"
    )

    val iconTint by animateColorAsState(
        targetValue = if (selected) studyColors.primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 200),
        label = "nav_icon_tint"
    )

    val itemShape = RoundedCornerShape(22.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(itemShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = studyColors.primaryAccent),
                onClick = onClick
            )
            .testTag("nav_tab_${item.route}")
    ) {
        if (pillAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 2.dp, vertical = 1.dp)
                    .clip(itemShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                studyColors.primaryAccent.copy(alpha = 0.24f * pillAlpha),
                                studyColors.secondaryAccent.copy(alpha = 0.16f * pillAlpha)
                            )
                        )
                    )
                    .border(
                        width = 0.8.dp,
                        color = studyColors.primaryAccent.copy(alpha = 0.34f * pillAlpha),
                        shape = itemShape
                    )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        studyColors.primaryAccent.copy(alpha = 0.28f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
                Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                    tint = iconTint,
                    modifier = Modifier
                        .size(22.dp)
                        .scale(iconScale)
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = item.label,
                color = contentColor,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tablet / medium+ screen Liquid Glass navigation rail counterpart.
 */
@Composable
fun LiquidGlassNavigationRail(
    items: List<LiquidNavItem>,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val railShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 12.dp, top = 8.dp, bottom = 16.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .width(86.dp)
                .fillMaxHeight()
                .clip(railShape)
                .background(studyColors.glassSurface)
                .border(1.dp, studyColors.glassBorder, railShape)
                .padding(vertical = 14.dp, horizontal = 6.dp)
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                LiquidGlassNavItemCell(
                    item = item,
                    selected = selected,
                    onClick = { onSelectRoute(item.route) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rail_tab_${item.route}")
                )
            }
        }
    }
}

/**
 * In-app Dynamic Island-inspired live floating timer pill shown when the study timer
 * is running or paused while browsing other tabs.
 */
@Composable
fun LiveBackgroundTimerPill(
    timerState: TimerUiState,
    subjects: List<Subject>,
    language: AppLanguage,
    runningHint: String,
    pausedHint: String,
    onOpenTimer: () -> Unit,
    onTogglePauseResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = timerState.isRunning || timerState.isPaused
    val studyColors = LocalStudyColors.current
    val subject = subjects.firstOrNull { it.id == timerState.selectedSubjectId } ?: subjects.firstOrNull()
    val accent = SubjectVisuals.parseColor(
        subject?.colorHex ?: "#8175FF",
        fallback = studyColors.primaryAccent
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        Surface(
            color = if (studyColors.isDark) Color(0xFF141B2D) else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(50),
            tonalElevation = 4.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            studyColors.primaryAccent.copy(alpha = 0.50f),
                            studyColors.secondaryAccent.copy(alpha = 0.45f)
                        )
                    ),
                    shape = RoundedCornerShape(50)
                )
                .clickable(onClick = onOpenTimer)
                .testTag("live_timer_island_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (timerState.isRunning) accent else studyColors.warning)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject?.name ?: "StudyFlow",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (timerState.isRunning) runningHint else pausedHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = studyColors.primaryAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = DateTimeUtils.formatCountdown(timerState.remainingSeconds, language),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (studyColors.isDark) Color(0xFFF4F6FC) else studyColors.primaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onTogglePauseResume,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = studyColors.secondaryAccent
                    )
                }
            }
        }
    }
}
