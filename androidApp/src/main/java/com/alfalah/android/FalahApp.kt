package com.alfalah.android

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.PathEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab as SectionTab
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.alfalah.core.AppText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Tab(val title: String, val icon: Int) {
    Times("times", R.drawable.ic_mosque),
    Qibla("qibla", R.drawable.ic_kaaba),
    Settings("settings", R.drawable.dr_icon_settings),
}

private data class FalahDestination(val tab: Tab, val page: String?) {
    val depth: Int get() = when (page) {
        null -> 0
        "manualAdjustments" -> 2
        else -> 1
    }
}

private val screenEasing = PathEasing(
    Path().apply {
        cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
        cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
    },
)

@Composable
internal fun FalahApp(activity: MainActivity) {
    val preferences = activity.preferences
    val text = remember(preferences.language, activity.systemLanguage) {
        AppText(preferences.languageCode(activity.systemLanguage))
    }
    val direction = if (text.language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        FalahTheme(preferences) {
            when {
                !preferences.reliabilitySetupComplete -> FalahPermissionSetup(activity, text)
                !preferences.setupComplete -> FalahSetup(activity, text)
                else -> FalahHome(activity, text)
            }
            activity.permissionPrompt?.let { PermissionDialog(it, activity, text) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FalahHome(activity: MainActivity, text: AppText) {
    val preferences = activity.preferences
    val calendar = remember(preferences.location, preferences.calculationMethod, preferences.adjustments) {
        preferences.calendar()
    }
    var tab by rememberSaveable { mutableStateOf(Tab.Times) }
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val views = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    val monthly = views.currentPage == 1
    var selectedDay by rememberSaveable(preferences.location?.zoneId, preferences.location?.name) { mutableStateOf<String?>(null) }
    var selectedMonth by rememberSaveable(preferences.location?.zoneId, preferences.location?.name) { mutableStateOf<String?>(null) }
    val today = calendar?.today(now)
    LaunchedEffect(tab, page) {
        if (tab != Tab.Times || page != null) return@LaunchedEffect
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1_000L - now % 1_000L)
            }
        }
    }
    val closePage = {
        activity.locationMessage = null
        page = if (page == "manualAdjustments") "calculation" else null
    }
    BackHandler(tab != Tab.Times || page != null) {
        if (page == null) tab = Tab.Times else closePage()
    }
    val hybridBars = usesHybridLightBars(preferences, useDarkAppearance(preferences.theme, isSystemInDarkTheme()))
    val compactHeader = LocalConfiguration.current.screenHeightDp < 500
    FalahScreenTransitions(FalahDestination(tab, page)) { destination ->
        val isCurrent = { destination.tab == tab && destination.page == page }
        val openPage: (String) -> Unit = { if (isCurrent()) page = it }
        val closeDetail: () -> Unit = { if (isCurrent()) closePage() }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                FalahBarTheme(preferences) {
                    val chrome = MaterialTheme.colorScheme.surfaceContainer
                    val current = destination.page
                    if (current == null && destination.tab == Tab.Times) {
                        Column(
                            Modifier.fillMaxWidth().shadow(4.dp).background(chrome).windowInsetsPadding(WindowInsets.statusBars),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Image(
                                    painterResource(R.drawable.alfalah_brand), contentDescription = "Al-Falah",
                                    modifier = Modifier.size(if (compactHeader) 48.dp else 76.dp),
                                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                                )
                                Text(
                                    text.get("homeSubtitle"), textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                PrayerLocationButton(
                                    preferences.location?.let { locationLabel(it, text) } ?: text.get("chooseLocation"),
                                    onClick = { openPage("location") },
                                )
                            }
                            SecondaryTabRow(selectedTabIndex = views.currentPage, containerColor = chrome) {
                                listOf("day", "month").forEachIndexed { index, key ->
                                    SectionTab(
                                        selected = index == views.currentPage,
                                        onClick = { scope.launch { views.animateScrollToPage(index) } },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        selectedContentColor = MaterialTheme.colorScheme.primary,
                                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ) {
                                        Text(
                                            text.get(key), Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        TopAppBar(
                            title = {
                                Text(
                                    text.get(current ?: destination.tab.title),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            },
                            navigationIcon = {
                                if (current != null) {
                                    IconButton(onClick = closeDetail) {
                                        Icon(painterResource(R.drawable.dr_icon_arrow_left), text.get("setupBack"))
                                    }
                                }
                            },
                            modifier = Modifier.shadow(4.dp),
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = chrome, scrolledContainerColor = chrome),
                        )
                    }
                }
            },
            bottomBar = {
                FalahBarTheme(preferences) {
                    val chrome = MaterialTheme.colorScheme.surfaceContainer
                    if (destination.page == null) {
                        Column {
                            if (destination.tab == Tab.Times && today != null) {
                                Box(Modifier.fillMaxWidth().background(chrome), contentAlignment = Alignment.Center) {
                                    PrayerDateControls(
                                        date = (if (monthly) selectedMonth else selectedDay) ?: today,
                                        today = today,
                                        monthly = monthly,
                                        text = text,
                                        select = { date ->
                                            if (monthly) selectedMonth = date.takeUnless { it.take(7) == today.take(7) }
                                            else selectedDay = date.takeUnless { it == today }
                                        },
                                        modifier = Modifier.widthIn(max = 680.dp).padding(horizontal = 12.dp),
                                    )
                                }
                            }
                            FalahBottomBar(destination.tab, text) { if (isCurrent()) tab = it }
                        }
                    } else if (hybridBars) {
                        Spacer(Modifier.fillMaxWidth().background(chrome).windowInsetsBottomHeight(NavigationBarDefaults.windowInsets))
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                val screen = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                val current = destination.page
                if (current != null) {
                    Box(screen) {
                        SettingsDetail(
                            current, activity, text, closeDetail, openPage, Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    when (destination.tab) {
                        Tab.Times -> HorizontalPager(views, modifier = screen.fillMaxHeight(), verticalAlignment = Alignment.Top) { index ->
                            val monthPage = index == 1
                            PrayerScreen(
                                calendar, now, text, monthPage,
                                date = (if (monthPage) selectedMonth else selectedDay) ?: today,
                                openDay = {
                                    selectedDay = it.takeUnless { it == today }
                                    scope.launch { views.animateScrollToPage(0) }
                                },
                                openCalculation = { openPage("calculation") },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Tab.Qibla -> {
                            val heading = rememberCompass(activity, preferences.location)
                            QiblaScreen(calendar, heading, text, { openPage("location") }, screen)
                        }
                        Tab.Settings -> SettingsScreen(activity, text, openPage, screen)
                    }
                }
            }
        }
    }
}

@Composable
private fun FalahScreenTransitions(
    destination: FalahDestination,
    content: @Composable (FalahDestination) -> Unit,
) {
    val distance = with(LocalDensity.current) { 96.dp.roundToPx() }
    val offset = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -distance else distance
    val slide = remember { tween<IntOffset>(450, easing = screenEasing) }
    val enter = remember(offset) {
        slideInHorizontally(slide) { offset } + fadeIn(tween(83, delayMillis = 50, easing = LinearEasing))
    }
    val exit = remember(offset) { slideOutHorizontally(slide) { -offset } }
    val popEnter = remember(offset) { slideInHorizontally(slide) { -offset } }
    val popExit = remember(offset) {
        slideOutHorizontally(slide) { offset } + fadeOut(tween(83, delayMillis = 35, easing = LinearEasing))
    }

    AnimatedContent(
        targetState = destination,
        modifier = Modifier.fillMaxSize().clipToBounds().background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            val transition = when {
                initialState.depth == 0 && targetState.depth == 0 -> EnterTransition.None togetherWith ExitTransition.None
                targetState.depth < initialState.depth -> popEnter togetherWith popExit
                else -> enter togetherWith exit
            }
            transition.using(null).apply {
                targetContentZIndex = targetState.depth.toFloat()
            }
        },
        label = "Screen navigation",
    ) { content(it) }
}

@Composable
private fun FalahBottomBar(selected: Tab, text: AppText, select: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxWidth().background(colors.surfaceContainer)
                .windowInsetsPadding(NavigationBarDefaults.windowInsets).height(70.dp).selectableGroup(),
        ) {
            Tab.entries.forEach { tab ->
                val tint = if (tab == selected) colors.primary else colors.onSurface.copy(alpha = 0.75f)
                Column(
                    Modifier.weight(1f).fillMaxHeight().selectable(tab == selected, role = Role.Tab) { select(tab) }
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(painterResource(tab.icon), null, Modifier.size(24.dp), tint)
                    Text(
                        text.get(tab.title), style = MaterialTheme.typography.labelSmall, color = tint,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
