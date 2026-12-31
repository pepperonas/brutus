@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.screens

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.settings.SettingsScreen
import com.pepperonas.brutus.ui.theme.BrutusTheme
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.util.rememberBrutusHaptics
import com.pepperonas.brutus.viewmodel.AlarmViewModel
import com.pepperonas.brutus.viewmodel.StopwatchViewModel
import com.pepperonas.brutus.viewmodel.TimerState
import com.pepperonas.brutus.viewmodel.TimerViewModel

private enum class HomeTab(
    val route: String,
    @StringRes val labelRes: Int,
    val iconFilled: ImageVector,
    val iconOutlined: ImageVector,
) {
    ALARM("alarm", R.string.nav_alarm, Icons.Filled.Alarm, Icons.Outlined.Alarm),
    WORLD("world", R.string.nav_world_clock, Icons.Filled.Language, Icons.Outlined.Language),
    STOPWATCH("stopwatch", R.string.nav_stopwatch, Icons.Filled.Timer, Icons.Outlined.Timer),
    TIMER("timer", R.string.nav_timer, Icons.Filled.HourglassBottom, Icons.Outlined.HourglassBottom),
}

private const val SETTINGS_ROUTE = "settings"
private const val WIDE_SCREEN_DP = 600

@Composable
fun HomeScreen(
    viewModel: AlarmViewModel,
    request: HomeRequest? = null,
    onRequestHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val haptics = rememberBrutusHaptics()
    // One-shot flags the target screens consume, so a recomposition does not repeat them.
    var openNewAlarm by remember { mutableStateOf(false) }
    var openVacation by remember { mutableStateOf(false) }
    LaunchedEffect(request) {
        val r = request ?: return@LaunchedEffect
        val route = when (r) {
            HomeRequest.NEW_ALARM -> HomeTab.ALARM.route.also { openNewAlarm = true }
            HomeRequest.TIMER -> HomeTab.TIMER.route
            HomeRequest.VACATION -> SETTINGS_ROUTE.also { openVacation = true }
        }
        navController.navigate(route) {
            popUpTo(HomeTab.ALARM.route) { saveState = true }
            launchSingleTop = true
        }
        onRequestHandled()
    }
    // Activity-scoped (created here, outside the NavHost) so running timers /
    // stopwatch measurements survive tab switches.
    val timerViewModel: TimerViewModel = viewModel()
    val stopwatchViewModel: StopwatchViewModel = viewModel()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val selectedRoute = HomeTab.entries.firstOrNull { tab ->
        backStack?.destination?.hierarchy?.any { it.route == tab.route } == true ||
            currentRoute == tab.route
    }?.route

    // M3 navigation guideline: hide top-level navigation chrome on secondary pages (Settings)
    // that provide their own Up/Back arrow, freeing vertical space and clarifying hierarchy.
    val showTopLevelNav = currentRoute != SETTINGS_ROUTE
    val useRail = LocalConfiguration.current.screenWidthDp >= WIDE_SCREEN_DP
    val reducedMotion = rememberReducedMotion()

    val activeBadges = remember(timerViewModel.state, stopwatchViewModel.running) {
        buildSet {
            if (stopwatchViewModel.running) add(HomeTab.STOPWATCH)
            if (timerViewModel.state != TimerState.IDLE) add(HomeTab.TIMER)
        }
    }

    val onSelectTab: (HomeTab) -> Unit = { tab ->
        if (currentRoute != tab.route) {
            haptics.tick()
            navController.navigate(tab.route) {
                popUpTo(HomeTab.ALARM.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!useRail) {
                AnimatedVisibility(
                    visible = showTopLevelNav,
                    enter = if (reducedMotion) fadeIn(MaterialTheme.motionScheme.fastEffectsSpec())
                    else expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                    exit = if (reducedMotion) fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                    else shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    BrutusNavigationBar(
                        selectedRoute = selectedRoute,
                        activeBadges = activeBadges,
                        onSelect = onSelectTab,
                    )
                }
            }
        }
    ) { padding ->
        // Direction-aware shared-axis X between tabs: the incoming screen
        // slides a short distance from the side its tab sits on, springing
        // via the expressive spatial spec, while fades do the hand-over.
        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val fastEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        // Settings sits "after" every tab, so it slides in from the end and back out again.
        fun tabIndex(entry: NavBackStackEntry): Int =
            if (entry.destination.route == SETTINGS_ROUTE) HomeTab.entries.size
            else HomeTab.entries.indexOfFirst { it.route == entry.destination.route }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Screens that pad for the keyboard must not count the navigation bar twice.
                .consumeWindowInsets(padding),
        ) {
            if (useRail) {
                AnimatedVisibility(
                    visible = showTopLevelNav,
                    enter = if (reducedMotion) fadeIn(MaterialTheme.motionScheme.fastEffectsSpec())
                    else expandHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                    exit = if (reducedMotion) fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                    else shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    BrutusNavigationRail(
                        selectedRoute = selectedRoute,
                        activeBadges = activeBadges,
                        onSelect = onSelectTab,
                    )
                }
            }

            NavHost(
                navController = navController,
                startDestination = HomeTab.ALARM.route,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                enterTransition = {
                    val dir = if (tabIndex(targetState) >= tabIndex(initialState)) 1 else -1
                    if (reducedMotion) fadeIn(effectsSpec)
                    else slideInHorizontally(spatialSpec) { full -> dir * full / 8 } + fadeIn(effectsSpec)
                },
                exitTransition = {
                    val dir = if (tabIndex(targetState) >= tabIndex(initialState)) 1 else -1
                    if (reducedMotion) fadeOut(fastEffectsSpec)
                    else slideOutHorizontally(spatialSpec) { full -> -dir * full / 8 } + fadeOut(fastEffectsSpec)
                },
                popEnterTransition = {
                    val dir = if (tabIndex(targetState) >= tabIndex(initialState)) 1 else -1
                    if (reducedMotion) fadeIn(effectsSpec)
                    else slideInHorizontally(spatialSpec) { full -> dir * full / 8 } + fadeIn(effectsSpec)
                },
                popExitTransition = {
                    val dir = if (tabIndex(targetState) >= tabIndex(initialState)) 1 else -1
                    if (reducedMotion) fadeOut(fastEffectsSpec)
                    else slideOutHorizontally(spatialSpec) { full -> -dir * full / 8 } + fadeOut(fastEffectsSpec)
                },
            ) {
                composable(HomeTab.ALARM.route) {
                    AlarmListScreen(
                        viewModel = viewModel,
                        onOpenSettings = { navController.navigate(SETTINGS_ROUTE) },
                        openNewAlarm = openNewAlarm,
                        onNewAlarmOpened = { openNewAlarm = false },
                    )
                }
                composable(SETTINGS_ROUTE) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        openVacation = openVacation,
                        onVacationOpened = { openVacation = false },
                    )
                }
                composable(HomeTab.WORLD.route) { WorldClockScreen() }
                composable(HomeTab.STOPWATCH.route) { StopwatchScreen(viewModel = stopwatchViewModel) }
                composable(HomeTab.TIMER.route) { TimerScreen(viewModel = timerViewModel) }
            }
        }
    }
}

/**
 * Expressive bottom navigation: tonal container, role-based selection colors,
 * active-task badges for background timer/stopwatch, and a filled/outlined icon
 * swap with a reduced-motion-safe spatial spring on selection.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrutusNavigationBar(
    selectedRoute: String?,
    activeBadges: Set<HomeTab> = emptySet(),
    onSelect: (HomeTab) -> Unit,
) {
    val reduced = rememberReducedMotion()
    ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        HomeTab.entries.forEach { tab ->
            val selected = selectedRoute == tab.route
            val showBadge = tab in activeBadges && !selected
            val iconScale = animateFloatAsState(
                targetValue = if (selected) 1f else 0.9f,
                animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "navIconScale",
            )
            ShortNavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    NavTabIcon(
                        tab = tab,
                        selected = selected,
                        showBadge = showBadge,
                        scale = { iconScale.value },
                    )
                },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
    }
}

/** Adaptive rail for landscape phones, foldables, and tablets (>= 600 dp). */
@Composable
private fun BrutusNavigationRail(
    selectedRoute: String?,
    activeBadges: Set<HomeTab> = emptySet(),
    onSelect: (HomeTab) -> Unit,
) {
    val reduced = rememberReducedMotion()
    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Spacer(Modifier.weight(1f))
        HomeTab.entries.forEach { tab ->
            val selected = selectedRoute == tab.route
            val showBadge = tab in activeBadges && !selected
            val iconScale = animateFloatAsState(
                targetValue = if (selected) 1f else 0.9f,
                animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "railIconScale",
            )
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    NavTabIcon(
                        tab = tab,
                        selected = selected,
                        showBadge = showBadge,
                        scale = { iconScale.value },
                    )
                },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun NavTabIcon(
    tab: HomeTab,
    selected: Boolean,
    showBadge: Boolean,
    scale: () -> Float,
) {
    BadgedBox(
        badge = {
            if (showBadge) {
                Badge(containerColor = MaterialTheme.colorScheme.primary)
            }
        }
    ) {
        Icon(
            imageVector = if (selected) tab.iconFilled else tab.iconOutlined,
            // Label below is always visible — a contentDescription here would make
            // TalkBack announce the tab twice.
            contentDescription = null,
            modifier = Modifier.graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        )
    }
}

@Preview(name = "Nav dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun NavBarPreviewDark() {
    BrutusTheme(darkTheme = true) {
        BrutusNavigationBar(selectedRoute = "alarm", onSelect = {})
    }
}

@Preview(name = "Nav light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun NavBarPreviewLight() {
    BrutusTheme(darkTheme = false) {
        BrutusNavigationBar(selectedRoute = "stopwatch", onSelect = {})
    }
}

@Preview(
    name = "Nav dynamic",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
    wallpaper = androidx.compose.ui.tooling.preview.Wallpapers.RED_DOMINATED_EXAMPLE,
)
@Composable
private fun NavBarPreviewDynamic() {
    BrutusTheme(darkTheme = true) {
        BrutusNavigationBar(selectedRoute = "timer", onSelect = {})
    }
}
