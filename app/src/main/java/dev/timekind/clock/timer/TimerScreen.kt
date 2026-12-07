package dev.timekind.clock.timer

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.timekind.clock.InstrumentTone
import dev.timekind.clock.LocalTimekindFeedback
import dev.timekind.clock.instrumentDigits
import dev.timekind.clock.instrumentFace
import kotlinx.coroutines.delay

private val faceShape =
    RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
private val seamShape = RoundedCornerShape(8.dp)
private val lastShape =
    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
private val shelfStartShape =
    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 8.dp)
private val shelfEndShape =
    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 28.dp)
private val wellShape = RoundedCornerShape(14.dp)
private val noticeShape = RoundedCornerShape(20.dp)

private const val ENTRY_INDEX = 1
private const val FIRST_RUN_INDEX = 3

@Composable
fun TimerScreen(
    openTimerId: String?,
    widgetMinutes: Int?,
    onWidgetPresetConsumed: () -> Unit,
) {
    val cues = LocalTimekindFeedback.current
    val context = LocalContext.current
    val repository = remember(context) { TimerRepository.get(context) }
    val state by repository.state.collectAsState()
    val status by repository.status.collectAsState()
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var newlyStarted by remember { mutableStateOf<String?>(null) }

    val slots = listOf(
        rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) },
        rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) },
        rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) },
    )
    var name by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycle, repository) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                repository.refresh()
                now = SystemClock.elapsedRealtime()
                resumed = true
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                resumed = false
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumed, state.timers) {
        if (!resumed) return@LaunchedEffect
        val ticking = state.timers.filter { it.phase == TimerPhase.Running || it.phase == TimerPhase.Expired }
        do {
            now = SystemClock.elapsedRealtime()
            repository.expireDue(now)
            if (ticking.isEmpty()) break
            val wait = ticking.minOf { timer ->
                if (timer.phase == TimerPhase.Running) (timer.remaining(now) - 1).mod(1_000L) + 1
                else 1_000 - timer.overtime(now).mod(1_000L)
            }
            delay(wait)
        } while (true)
    }

    val showStatus = !status.exact || !status.notifications ||
        status.alertImportance == NotificationManager.IMPORTANCE_NONE || status.alertsSilent
    val runs = state.timers.asReversed()
    LaunchedEffect(openTimerId) {
        val index = runs.indexOfFirst { it.id == openTimerId }
        if (index >= 0) list.scrollToItem(FIRST_RUN_INDEX + index)
    }
    LaunchedEffect(widgetMinutes) {
        if (widgetMinutes != null) {
            focus.clearFocus()
            val minutes = widgetMinutes.toString().padStart(2, '0')
            slots[0].value = TextFieldValue()
            slots[1].value = TextFieldValue(minutes, TextRange(minutes.length))
            slots[2].value = TextFieldValue()
            name = ""
            details = false
            list.scrollToItem(ENTRY_INDEX)
            onWidgetPresetConsumed()
        }
    }
    val newIndex = runs.indexOfFirst { it.id == newlyStarted }
    LaunchedEffect(newlyStarted, newIndex) {
        if (newIndex >= 0) {
            list.scrollToItem(FIRST_RUN_INDEX + newIndex)
            newlyStarted = null
        }
    }

    val start: (TimerPreset) -> Unit = { preset ->
        focus.clearFocus()
        newlyStarted = repository.start(preset)
        if (newlyStarted != null) cues.tick() else cues.reject()
    }
    val pin: (TimerPreset) -> Unit = { preset ->
        val adding = preset !in repository.state.value.pins
        if (!repository.togglePin(preset)) cues.reject()
        else if (adding) cues.confirm()
        else cues.toggle(false)
    }

    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "timer_title") {
                Text(
                    "Timer",
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.semantics { heading() },
                )
            }
            item(key = "timer_entry") {
                TimerEntry(
                    values = slots.map { it.value },
                    onEdit = { index, input ->
                        val pasted = pastedDuration(slots[index].value, input)
                        if (pasted != null) {
                            slots.zip(pasted).forEach { (slot, text) ->
                                slot.value = TextFieldValue(text, TextRange(text.length))
                            }
                        } else {
                            // Long invalid input stays invalid without filling the saved draft.
                            slots[index].value = if (input.text.length <= 16) input else {
                                TextFieldValue(input.text.take(16), TextRange(16))
                            }
                        }
                    },
                    name = name,
                    onName = { name = it.take(60) },
                    details = details,
                    onDetails = { details = !details },
                    pins = state.pins,
                    start = start,
                    togglePin = pin,
                )
            }
            if (runs.isNotEmpty()) {
                item(key = "timer_shelf") {
                    Text(
                        "Timers · ${runs.size}",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            items(runs, key = { it.id }) { run ->
                val motion = MaterialTheme.motionScheme
                TimerCard(
                    timer = run,
                    now = now,
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.defaultEffectsSpec(),
                        placementSpec = motion.defaultSpatialSpec(),
                        fadeOutSpec = motion.fastEffectsSpec(),
                    ),
                ) { action ->
                    if (repository.apply(run.id, run.token, action)) {
                        when (action) {
                            TimerAction.Pause -> cues.toggle(false)
                            TimerAction.Resume -> cues.toggle(true)
                            else -> cues.tick()
                        }
                    }
                }
            }
            if (showStatus) {
                item(key = "timer_status") { TimerSetup(status, repository::refresh) }
            }
            if (state.pins.isNotEmpty()) {
                item(key = "timer_pins") {
                    TimerPresetGroup("Pinned", state.pins, { true }, start, pin)
                }
            }
            if (state.recents.isNotEmpty()) {
                item(key = "timer_recents") {
                    TimerPresetGroup("Recent", state.recents, { it in state.pins }, start, pin)
                }
            }
        }
    }
}

private val timeLabels = listOf("Hours", "Minutes", "Seconds")
private val shortTimeLabels = listOf("hr", "min", "sec")
private val quickMinutes = listOf(1, 5, 10, 30)

private fun slotError(index: Int, text: String): String? {
    val max = if (index == 0) 99 else 59
    if (text.isEmpty()) return null
    return if (text.length <= 2 && text.all { it in '0'..'9' } && text.toInt() <= max) null
    else "${timeLabels[index]}: use 0 to $max."
}

private fun pastedDuration(previous: TextFieldValue, input: TextFieldValue): List<String>? {
    if (input.text == previous.text || ':' !in input.text) return null
    // The field reports the whole segment, including the text outside the pasted selection.
    val before = previous.text.take(previous.selection.min)
    val after = previous.text.drop(previous.selection.max)
    val parts = input.text.removeSurrounding(before, after).trim().split(':')
    if (parts.size !in 2..3 || parts.any { it.length !in 1..2 || it.any { digit -> digit !in '0'..'9' } }) {
        return null
    }
    return if (parts.size == 2) listOf("") + parts else parts
}

@Composable
private fun TimerEntry(
    values: List<TextFieldValue>,
    onEdit: (Int, TextFieldValue) -> Unit,
    name: String,
    onName: (String) -> Unit,
    details: Boolean,
    onDetails: () -> Unit,
    pins: List<TimerPreset>,
    start: (TimerPreset) -> Unit,
    togglePin: (TimerPreset) -> Unit,
) {
    var attemptedStart by rememberSaveable { mutableStateOf(false) }
    val (h, m, s) = values.map { it.text }
    val errors = values.mapIndexed { index, value -> slotError(index, value.text) }
    val duration = if (errors.any { it != null }) null else timerDuration(h, m, s)
    val preset = duration?.let { TimerPreset(it, name.trim()) }
    val message = errors.firstOrNull { it != null }
        ?: "Enter a duration above zero.".takeIf { duration == null && attemptedStart }
    val colors = MaterialTheme.colorScheme
    val (face, ink) = instrumentFace(InstrumentTone.Timer, colors.primaryContainer, colors.onPrimaryContainer)

    Column(Modifier.fillMaxWidth()) {
        Surface(shape = faceShape, color = face, contentColor = ink) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp)) {
                    val readableWidth = maxWidth.value / LocalDensity.current.fontScale
                    val digits = MaterialTheme.typography.displaySmall
                        .instrumentDigits((readableWidth * 0.15f).coerceIn(16f, 54f).sp)
                        .copy(textAlign = TextAlign.Center, textDirection = TextDirection.Ltr)
                    Row(Modifier.fillMaxWidth()) {
                        values.forEachIndexed { index, value ->
                            if (index > 0) {
                                Text(":", Modifier.clearAndSetSemantics {}, style = digits, color = ink)
                            }
                            TimeSlot(
                                index = index,
                                label = if (readableWidth >= 180f) timeLabels[index] else shortTimeLabels[index],
                                value = value,
                                update = { onEdit(index, it) },
                                problem = errors[index],
                                ink = ink,
                                digits = digits,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        IdleActions(
            details = details,
            onStart = {
                if (preset != null) start(preset)
                else attemptedStart = true
            },
            onDetails = onDetails,
        )
        if (message != null) {
            Text(
                message,
                Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
        }
        if (details) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NameField(name, onName, colors.onSurface)
                TextButton(
                    onClick = { preset?.let(togglePin) },
                    enabled = preset != null,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (preset in pins) "Unpin duration" else "Pin duration") }
            }
        }
        QuickPresets(start, Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun TimeSlot(
    index: Int,
    label: String,
    value: TextFieldValue,
    update: (TextFieldValue) -> Unit,
    problem: String?,
    ink: Color,
    digits: TextStyle,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val accent = if (problem == null) ink else colors.onErrorContainer
    val shape = RoundedCornerShape(10.dp)

    // shortcut: keep value-based editing for synchronous multi-slot paste until the state-based input flow can be device-tested.
    BasicTextField(
        value = value,
        onValueChange = update,
        modifier = modifier
            .then(if (problem != null) Modifier.background(colors.errorContainer, shape) else Modifier)
            .then(if (focused || problem != null) Modifier.border(2.dp, accent, shape) else Modifier)
            .semantics {
                contentDescription = timeLabels[index]
                if (problem != null) error(problem)
                if (value.text.isEmpty()) stateDescription = "0"
            },
        interactionSource = interactions,
        textStyle = digits.copy(color = accent),
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = if (index == 2) ImeAction.Done else ImeAction.Next,
        ),
        singleLine = true,
        decorationBox = { input ->
            Column(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (value.text.isEmpty()) {
                        Text("00", Modifier.clearAndSetSemantics {}, style = digits, color = ink.copy(alpha = 0.8f))
                    }
                    Box(Modifier.fillMaxWidth()) { input() }
                }
                Text(
                    label,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = accent,
                )
            }
        },
    )
}

@Composable
private fun NameField(
    name: String,
    update: (String) -> Unit,
    ink: Color,
) {
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val outline = if (focused) Modifier.border(2.dp, ink, wellShape) else Modifier
    Surface(
        modifier = outline,
        color = ink.copy(alpha = if (focused) 0.11f else 0.07f),
        contentColor = ink,
        shape = wellShape,
    ) {
        BasicTextField(
            value = name,
            onValueChange = update,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Timer name, optional" },
            interactionSource = interactions,
            textStyle = textStyle,
            cursorBrush = SolidColor(ink),
            singleLine = true,
            decorationBox = { input ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        "Name (optional)",
                        Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.labelMedium,
                        color = ink.copy(alpha = 0.72f),
                    )
                    Box(Modifier.fillMaxWidth().heightIn(min = 24.dp)) {
                        input()
                    }
                }
            },
        )
    }
}

@Composable
private fun IdleActions(
    details: Boolean,
    onStart: () -> Unit,
    onDetails: () -> Unit,
) {
    val padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    val start: @Composable (Modifier, Shape) -> Unit = { modifier, shape ->
        Button(
            onClick = onStart,
            modifier = modifier.heightIn(min = 56.dp),
            shapes = ButtonShapes(shape, RoundedCornerShape(28.dp)),
            contentPadding = padding,
        ) {
            Text("Start", style = MaterialTheme.typography.titleMediumEmphasized)
        }
    }
    val disclosure: @Composable (Modifier, Shape) -> Unit = { modifier, shape ->
        FilledTonalButton(
            onClick = onDetails,
            modifier = modifier.heightIn(min = 56.dp).semantics {
                stateDescription = if (details) "Expanded" else "Collapsed"
            },
            shape = shape,
            contentPadding = padding,
        ) {
            Text(if (details) "Hide details" else "Name / pin", textAlign = TextAlign.Center)
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        if (maxWidth.value / LocalDensity.current.fontScale < 250f) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                start(Modifier.fillMaxWidth(), seamShape)
                disclosure(Modifier.fillMaxWidth(), lastShape)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                start(Modifier.weight(1.5f), shelfStartShape)
                disclosure(Modifier.weight(1f), shelfEndShape)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickPresets(
    start: (TimerPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Quick start",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (maxWidth.value / LocalDensity.current.fontScale >= 272f) 4 else 2
            FlowRow(
                maxItemsInEachRow = perRow,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                quickMinutes.forEach { minutes ->
                    Surface(
                        onClick = { start(TimerPreset(minutes * TIMER_MINUTE_MS, "")) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                            contentDescription = "Start $minutes minute timer"
                        },
                        shape = seamShape,
                        color = colors.surfaceContainer,
                        contentColor = colors.onSurface,
                    ) {
                        Box(Modifier.padding(horizontal = 4.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "$minutes min",
                                Modifier.clearAndSetSemantics {},
                                style = MaterialTheme.typography.titleMedium.instrumentDigits(18.sp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerCard(
    timer: TimerRun,
    now: Long,
    modifier: Modifier = Modifier,
    apply: (TimerAction) -> Unit,
) {
    val overtime = timer.phase == TimerPhase.Expired
    val remaining = timer.remaining(now)
    val primary = when (timer.phase) {
        TimerPhase.Running -> TimerAction.Pause to "Pause"
        TimerPhase.Paused -> TimerAction.Resume to "Resume"
        TimerPhase.Ready -> TimerAction.Resume to "Start"
        TimerPhase.Expired -> TimerAction.Repeat to "Repeat"
        TimerPhase.Interrupted -> TimerAction.Resume to "Restart"
    }
    val description = when (timer.phase) {
        TimerPhase.Running -> "Running"
        TimerPhase.Paused -> "Paused"
        TimerPhase.Ready -> "Ready"
        TimerPhase.Expired -> "Overtime"
        TimerPhase.Interrupted -> "Interrupted"
    }
    val colors = MaterialTheme.colorScheme
    val (face, ink) = when (timer.phase) {
        TimerPhase.Running -> instrumentFace(InstrumentTone.Timer, colors.primaryContainer, colors.onPrimaryContainer)
        TimerPhase.Paused -> colors.secondaryContainer to colors.onSecondaryContainer
        TimerPhase.Expired -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.surfaceContainer to colors.onSurface
    }
    val shown = if (overtime) "+${timerDisplay(timer.overtime(now), roundUp = false)}" else timerDisplay(remaining)
    val left = if (timer.total > 0) (remaining.toFloat() / timer.total).coerceIn(0f, 1f) else 0f
    val reset = if (timer.phase == TimerPhase.Ready || timer.phase == TimerPhase.Interrupted) {
        ShelfAction("Remove") { apply(TimerAction.Remove) }
    } else {
        ShelfAction("Reset") { apply(TimerAction.Reset) }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(shape = faceShape, color = face, contentColor = ink) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        timer.preset.title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(description, style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    shown,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.displaySmall.instrumentDigits(40.sp)
                        .copy(textDirection = TextDirection.Ltr),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(16.sp, 40.sp, 1.sp),
                )
                Box(
                    Modifier.fillMaxWidth().height(6.dp).background(ink.copy(alpha = 0.16f), wellShape)
                        .clearAndSetSemantics {},
                ) {
                    Box(Modifier.fillMaxWidth(left).fillMaxHeight().background(ink, wellShape))
                }
                Text("${timerDisplay(timer.total)} total", style = MaterialTheme.typography.labelMedium)
            }
        }
        TimerShelf(
            primary = ShelfAction(primary.second) { apply(primary.first) },
            extend = if (timer.canAddMinute) ShelfAction("+1 min") { apply(TimerAction.AddMinute) } else null,
            reset = reset,
        )
    }
}
private data class ShelfAction(val label: String, val onClick: () -> Unit)

@Composable
private fun TimerShelf(
    primary: ShelfAction,
    extend: ShelfAction?,
    reset: ShelfAction,
) {
    val colors = MaterialTheme.colorScheme
    val padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth.value / LocalDensity.current.fontScale < 276f
        val button: @Composable (ShelfAction, Modifier, Shape) -> Unit = { action, modifier, shape ->
            val first = action === primary
            Button(
                onClick = action.onClick,
                modifier = modifier.heightIn(min = 48.dp),
                shapes = ButtonShapes(shape, RoundedCornerShape(24.dp)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (first) colors.primary else colors.surfaceContainerHigh,
                    contentColor = if (first) colors.onPrimary else colors.onSurface,
                ),
                contentPadding = padding,
            ) {
                Text(
                    action.label,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (stack) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                button(primary, Modifier.fillMaxWidth(), seamShape)
                if (extend != null) button(extend, Modifier.fillMaxWidth(), seamShape)
                button(reset, Modifier.fillMaxWidth(), lastShape)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                button(primary, Modifier.weight(1f), shelfStartShape)
                if (extend != null) button(extend, Modifier.weight(1f), seamShape)
                else Spacer(Modifier.weight(1f))
                button(reset, Modifier.weight(1f), shelfEndShape)
            }
        }
    }
}

@Composable
private fun TimerPresetGroup(
    title: String,
    presets: List<TimerPreset>,
    isPinned: (TimerPreset) -> Boolean,
    start: (TimerPreset) -> Unit,
    togglePin: (TimerPreset) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        presets.forEachIndexed { index, preset ->
            val shape = when {
                presets.size == 1 -> noticeShape
                index == 0 -> faceShape
                index == presets.lastIndex -> lastShape
                else -> seamShape
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = shape,
                modifier = Modifier.fillMaxWidth().then(
                    if (index == presets.lastIndex) Modifier else Modifier.padding(bottom = 2.dp),
                ),
            ) {
                PresetRow(preset, isPinned(preset), { start(preset) }, { togglePin(preset) })
            }
        }
    }
}

@Composable
private fun PresetRow(
    preset: TimerPreset,
    pinned: Boolean,
    start: () -> Unit,
    togglePin: () -> Unit,
) {
    val stack = LocalDensity.current.fontScale >= 1.5f
    val duration = MaterialTheme.typography.titleLarge.instrumentDigits(26.sp)
    val actions: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = start,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("Start") }
            TextButton(onClick = togglePin, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (pinned) "Unpin" else "Pin")
            }
        }
    }

    if (stack) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(preset.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(timerDisplay(preset.duration), style = duration)
            actions(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(preset.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(timerDisplay(preset.duration), style = duration)
            }
            actions(Modifier)
        }
    }
}

@Composable
private fun TimerSetup(status: TimerDelivery, refresh: (Boolean) -> Unit) {
    val context = LocalContext.current
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh(false)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = noticeShape) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!status.exact && Build.VERSION.SDK_INT >= 31) {
                SetupIssue("Timer alerts may be late.") {
                    TextButton(
                        onClick = {
                            openTimerSettings(
                                context,
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Allow exact alarms") }
                }
            }
            if (!status.notifications || status.alertImportance == NotificationManager.IMPORTANCE_NONE || status.alertsSilent) {
                SetupIssue(
                    when {
                        !status.notifications || status.alertImportance == NotificationManager.IMPORTANCE_NONE ->
                            "Timer notifications are off."
                        else -> "Timer alerts are silent."
                    },
                ) {
                    if (Build.VERSION.SDK_INT >= 33 && !status.notifications &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        TextButton(
                            onClick = { requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Allow notifications") }
                    }
                    TextButton(
                        onClick = {
                            val intent = if (!status.notifications) {
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            } else {
                                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_CHANNEL_ID, TimerAlerts.EXPIRED_CHANNEL)
                            }
                            openTimerSettings(context, intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Notification settings") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupIssue(message: String, actions: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions()
        }
    }
}

private fun openTimerSettings(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(context, "Timer settings are unavailable", Toast.LENGTH_SHORT).show()
    }
}
