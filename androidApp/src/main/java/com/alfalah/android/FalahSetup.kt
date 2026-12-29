package com.alfalah.android

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alfalah.core.AppText
import kotlinx.coroutines.launch

private enum class SetupStep(val label: String, val description: String, val icon: Int) {
    Language("language", "setupLanguage", R.drawable.dr_icon_language),
    Theme("theme", "setupTheme", R.drawable.dr_icon_theme),
    Location("location", "setupLocation", R.drawable.ic_kaaba),
}

@Composable
internal fun FalahSetup(activity: MainActivity, text: AppText) {
    val pager = rememberPagerState { SetupStep.entries.size }
    val scope = rememberCoroutineScope()
    val position = pager.currentPage
    val colors = MaterialTheme.colorScheme
    val onBack: () -> Unit = {
        if (!pager.isScrollInProgress && position > 0) {
            scope.launch { pager.animateScrollToPage(position - 1) }
        }
    }
    val onNext: () -> Unit = {
        if (!pager.isScrollInProgress) {
            if (position == SetupStep.entries.lastIndex) {
                activity.updatePreferences(activity.preferences.copy(setupComplete = true))
            } else {
                scope.launch { pager.animateScrollToPage(position + 1) }
            }
        }
    }
    BackHandler(enabled = position > 0, onBack = onBack)

    val pages: @Composable (Modifier) -> Unit = { modifier ->
        HorizontalPager(
            state = pager,
            modifier = modifier,
            userScrollEnabled = false,
            verticalAlignment = Alignment.Top,
        ) { index ->
            when (SetupStep.entries[index]) {
                SetupStep.Language -> FalahLanguageSettings(activity, text)
                SetupStep.Theme -> FalahAppearanceSettings(activity, text)
                SetupStep.Location -> LocationPanel(
                    activity, text,
                    Modifier.fillMaxSize(),
                )
            }
        }
    }
    val footer: @Composable (Modifier) -> Unit = { modifier ->
        SetupFooter(
            modifier, position, text, !pager.isScrollInProgress,
            activity.preferences.location != null, onBack, onNext,
        )
    }

    Surface(Modifier.fillMaxSize(), color = colors.background) {
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
        ) {
            if (maxWidth > maxHeight && maxWidth >= 600.dp) {
                val compact = maxHeight < 450.dp
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.weight(0.38f).fillMaxHeight().background(colors.surfaceContainer)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            SetupHeader(position, text, wide = true, compact = compact)
                        }
                        footer(Modifier.fillMaxWidth())
                    }
                    Surface(
                        Modifier.weight(0.62f).fillMaxHeight().padding(16.dp),
                        shape = RoundedCornerShape(20.dp), color = colors.surfaceContainerLow, shadowElevation = 2.dp,
                    ) {
                        pages(Modifier.fillMaxSize())
                    }
                }
            } else {
                val compact = maxHeight < 700.dp
                val headerHeight = maxHeight * 0.45f
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = headerHeight).background(colors.surfaceContainer)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = if (compact) 20.dp else 28.dp),
                    ) {
                        SetupHeader(position, text, wide = false, compact = compact)
                    }
                    pages(Modifier.weight(1f).fillMaxWidth())
                    Surface(color = colors.surfaceContainer, shadowElevation = 8.dp) {
                        footer(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupHeader(position: Int, text: AppText, wide: Boolean, compact: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Text(
                "${position + 1} / ${SetupStep.entries.size}",
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
        AnimatedContent(
            targetState = SetupStep.entries[position],
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "setupStep",
        ) { step ->
            val textAlign = if (wide) TextAlign.Start else TextAlign.Center
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(if (compact) 60.dp else 80.dp)
                        .clip(RoundedCornerShape(if (compact) 18.dp else 24.dp))
                        .background(colors.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(step.icon), null, Modifier.size(if (compact) 30.dp else 40.dp))
                }
                Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
                Text(
                    text.get(step.label),
                    Modifier.semantics { heading() },
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = textAlign,
                )
                Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
                Text(
                    text.get(step.description),
                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = textAlign,
                )
            }
        }
    }
}

@Composable
private fun SetupFooter(
    modifier: Modifier,
    position: Int,
    text: AppText,
    enabled: Boolean,
    locationSet: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        if (position > 0) {
            FilledTonalIconButton(onClick = onBack, enabled = enabled) {
                Icon(painterResource(R.drawable.ic_chevron_left), text.get("setupBack"), Modifier.size(20.dp))
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SetupStep.entries.indices.forEach { index ->
                val active = position == index
                val width by animateDpAsState(if (active) 24.dp else 6.dp, tween(220), label = "setupProgress")
                Box(
                    Modifier.width(width).height(6.dp)
                        .background(if (active) colors.primary else colors.outlineVariant, CircleShape),
                )
            }
        }
        Button(
            onClick = onNext, enabled = enabled, shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(text.get(when {
                position < SetupStep.entries.lastIndex -> "setupNext"
                locationSet -> "setupStart"
                else -> "setupLater"
            }))
        }
    }
}
