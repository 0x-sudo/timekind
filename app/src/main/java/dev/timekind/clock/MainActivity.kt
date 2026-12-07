package dev.timekind.clock

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.timekind.clock.alarm.AlarmScreen
import dev.timekind.clock.alarm.nextAlarmEpochMillis
import dev.timekind.clock.alarm.reconcileAlarms
import dev.timekind.clock.stopwatch.StopwatchScreen
import dev.timekind.clock.timer.TimerScreen
import dev.timekind.clock.world.ClockScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var tab by mutableStateOf(Tab.Clock)
    private var openedTimer by mutableStateOf<String?>(null)
    private var widgetTimerMinutes by mutableStateOf<Int?>(null)
    private var showSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            open(intent)
        } else {
            Tab.fromKey(savedInstanceState.getString("selected_tab"))?.let { tab = it }
            openedTimer = savedInstanceState.getString("opened_timer")
            widgetTimerMinutes = savedInstanceState.getInt("widget_timer_minutes").takeIf { it != 0 }
            showSettings = savedInstanceState.getBoolean("show_settings")
        }
        WindowCompat.enableEdgeToEdge(window)
        reconcileAlarms(this, rearm = true)
        setContent {
            val lightBars = !isSystemInDarkTheme()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
            TimekindFeedbackProvider {
                TimekindTheme {
                    val feedback = LocalTimekindFeedback.current
                    TimekindApp(
                        tab = tab,
                        openedTimer = openedTimer,
                        widgetTimerMinutes = widgetTimerMinutes,
                        onWidgetTimerConsumed = { widgetTimerMinutes = null },
                        showSettings = showSettings,
                        onShowSettings = { showSettings = it },
                    ) {
                        if (it != tab) feedback.tick()
                        openedTimer = null
                        widgetTimerMinutes = null
                        tab = it
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("selected_tab", tab.key)
        outState.putString("opened_timer", openedTimer)
        outState.putInt("widget_timer_minutes", widgetTimerMinutes ?: 0)
        outState.putBoolean("show_settings", showSettings)
    }

    private fun open(intent: Intent) {
        val requested = Tab.fromKey(intent.getStringExtra("tab")) ?: return
        showSettings = false
        openedTimer = if (requested == Tab.Timer) intent.getStringExtra("timer_id") else null
        widgetTimerMinutes = if (requested == Tab.Timer) {
            intent.getIntExtra("widget_timer_minutes", 0).takeIf { it == 1 || it == 5 }
        } else {
            null
        }
        tab = requested
    }
}

private enum class Tab(val key: String, val label: Int, val icon: Int) {
    Clock("clock", R.string.tab_clock, R.drawable.tab_clock),
    Alarm("alarm", R.string.tab_alarm, R.drawable.tab_alarm),
    Timer("timer", R.string.tab_timer, R.drawable.tab_timer),
    Stopwatch("stopwatch", R.string.tab_stopwatch, R.drawable.tab_stopwatch);

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimekindApp(
    tab: Tab,
    openedTimer: String?,
    widgetTimerMinutes: Int?,
    onWidgetTimerConsumed: () -> Unit,
    showSettings: Boolean,
    onShowSettings: (Boolean) -> Unit,
    onSelect: (Tab) -> Unit
) {
    val context = LocalContext.current
    var nextAlarm by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(tab) {
        if (tab == Tab.Clock) {
            while (true) {
                nextAlarm = nextAlarmEpochMillis(context)
                delay(15_000)
            }
        }
    }
    val stateHolder = rememberSaveableStateHolder()
    if (showSettings) {
        TimekindSettings { onShowSettings(false) }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val showRail = maxWidth >= 720.dp
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = { if (!showRail) TabBar(tab, onSelect) }
        ) { innerPadding ->
            Row(Modifier.fillMaxSize().padding(innerPadding)) {
                if (showRail) {
                    WideNavigationRail(
                        colors = WideNavigationRailDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        Tab.entries.forEach { item ->
                            val active = tab == item
                            WideNavigationRailItem(
                                selected = active,
                                onClick = { onSelect(item) },
                                icon = { TabIcon(item) },
                                label = { Text(stringResource(item.label)) },
                                railExpanded = false
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize()) {
                    stateHolder.SaveableStateProvider(tab.key) {
                        when (tab) {
                            Tab.Clock -> ClockScreen(
                                nextAlarmEpochMillis = nextAlarm,
                                onOpenAlarm = { onSelect(Tab.Alarm) },
                                onOpenSettings = { onShowSettings(true) }
                            )
                            Tab.Alarm -> AlarmScreen()
                            Tab.Timer -> TimerScreen(openedTimer, widgetTimerMinutes, onWidgetTimerConsumed)
                            Tab.Stopwatch -> StopwatchScreen()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val labels = Tab.entries.map { stringResource(it.label) }
        val colors = MaterialTheme.colorScheme
        if (maxWidth >= 206.dp && LocalDensity.current.fontScale < 1.5f) {
            val tooltipPosition = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above)
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.selectableGroup().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Tab.entries.forEach { tab ->
                        val label = labels[tab.ordinal]
                        val active = tab == selected
                        TooltipBox(
                            positionProvider = tooltipPosition,
                            tooltip = { PlainTooltip { Text(label) } },
                            state = rememberTooltipState()
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape)
                                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) }),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Box(Modifier.size(44.dp).background(colors.onPrimaryContainer, CircleShape))
                                }
                                TabIcon(
                                    tab,
                                    description = label,
                                    tint = if (active) colors.primaryContainer else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = colors.secondaryContainer
            ) {
                Column(Modifier.selectableGroup().padding(4.dp)) {
                    Tab.entries.chunked(2).forEach { tabs ->
                        Row {
                            tabs.forEach { tab ->
                                TabItem(tab, selected, labels[tab.ordinal], Modifier.weight(1f), onSelect)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TabItem(
    tab: Tab,
    selected: Tab,
    label: String,
    modifier: Modifier,
    onSelect: (Tab) -> Unit
) {
    val active = tab == selected
    val colors = MaterialTheme.colorScheme
    ShortNavigationBarItem(
        selected = active,
        onClick = { onSelect(tab) },
        icon = { TabIcon(tab) },
        label = { Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) },
        modifier = modifier.heightIn(min = 56.dp),
        colors = ShortNavigationBarItemDefaults.colors(
            selectedIconColor = colors.primaryContainer,
            selectedTextColorTopIconPosition = colors.onSecondaryContainer,
            selectedIndicatorColor = colors.onPrimaryContainer,
            unselectedIconColor = colors.onSecondaryContainer,
            unselectedTextColor = colors.onSecondaryContainer
        )
    )
}

@Composable
private fun TabIcon(
    tab: Tab,
    description: String? = null,
    tint: Color = LocalContentColor.current
) {
    Icon(
        painterResource(tab.icon),
        contentDescription = description,
        modifier = Modifier.size(24.dp),
        tint = tint
    )
}
