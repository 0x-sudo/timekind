package dev.timekind.clock.stopwatch

import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.timekind.clock.InstrumentTone
import dev.timekind.clock.LocalTimekindFeedback
import dev.timekind.clock.R
import dev.timekind.clock.instrumentDigits
import dev.timekind.clock.instrumentFace

private val faceShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
private val deckShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
private val seamShape = RoundedCornerShape(8.dp)
private val seamPressShapes = ButtonShapes(seamShape, RoundedCornerShape(28.dp))

@Composable
fun StopwatchScreen() {
    val cues = LocalTimekindFeedback.current
    val context = LocalContext.current
    val store = remember(context) { StopwatchStore.from(context) }
    val run = store.run
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val contentWidth = maxWidth.coerceAtMost(560.dp)
        val contentArea = contentWidth - 32.dp
        val density = LocalDensity.current
        val stackControls = contentArea < with(density) { 220.sp.toDp() }
        val stackLaps = contentArea < with(density) { 300.sp.toDp() }
        val splits = remember(run.marks) { List(run.marks.size) { run.split(it) } }
        val fastest = remember(splits) { if (splits.size > 1) splits.minOrNull() else null }
        val longest = remember(splits) { splits.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
        LazyColumn(
            modifier = Modifier.widthIn(max = contentWidth).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
        ) {
            item(key = "stopwatch") {
                StopwatchInstrument(
                    run = run,
                    stack = stackControls,
                    onLap = {
                        val current = store.run
                        if (current.running) {
                            store.update(current.lap(SystemClock.elapsedRealtime()))
                            cues.tick()
                        }
                    },
                    onToggle = {
                        val current = store.run
                        val now = SystemClock.elapsedRealtime()
                        store.update(if (current.running) current.pause(now) else current.start(now))
                        cues.toggle(!current.running)
                    },
                    onReset = {
                        if (store.run.marks.isEmpty()) store.update(StopwatchRun())
                        else confirmReset = true
                    },
                    onShare = {
                        val paused = store.run
                        if (!paused.running && paused.hasResult) shareStopwatch(context, paused)
                    },
                )
            }
            if (run.marks.isNotEmpty()) {
                item(key = "laps") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.stopwatch_lap_count,
                                run.marks.size,
                                run.marks.size,
                            ),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (run.running) {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { store.update(store.run.undo(SystemClock.elapsedRealtime())) },
                            ) {
                                Text(stringResource(R.string.stopwatch_undo_lap))
                            }
                        }
                    }
                }
                if (!stackLaps) {
                    item(key = "lap columns") {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clearAndSetSemantics {}
                                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LapColumnLabel(R.string.stopwatch_lap, Modifier.weight(1f), TextAlign.Start)
                            LapColumnLabel(R.string.stopwatch_split, Modifier.weight(1.25f), TextAlign.End)
                            LapColumnLabel(R.string.stopwatch_total, Modifier.weight(1.25f), TextAlign.End)
                        }
                    }
                }
                items(
                    count = run.marks.size,
                    key = { position -> run.marks.lastIndex - position },
                ) { position ->
                    val index = run.marks.lastIndex - position
                    LapRow(
                        index = index,
                        count = run.marks.size,
                        position = position,
                        split = splits[index],
                        total = run.marks[index],
                        fastest = splits[index] == fastest,
                        longest = longest,
                        stack = stackLaps,
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>(),
                                fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            )
                            .padding(top = if (position == 0) 0.dp else 2.dp),
                    )
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.stopwatch_confirm_reset)) },
            text = { Text(stringResource(R.string.stopwatch_reset_detail)) },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        store.update(StopwatchRun())
                        confirmReset = false
                    },
                ) {
                    Text(stringResource(R.string.stopwatch_reset))
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = { confirmReset = false },
                ) {
                    Text(stringResource(R.string.stopwatch_cancel))
                }
            },
        )
    }
}

@Composable
private fun StopwatchInstrument(
    run: StopwatchRun,
    stack: Boolean,
    onLap: () -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onShare: () -> Unit,
) {
    var sampledTotal by remember(run) {
        mutableLongStateOf(run.elapsedAt(SystemClock.elapsedRealtime()))
    }
    LaunchedEffect(run) {
        while (run.running) {
            withFrameNanos { sampledTotal = run.elapsedAt(SystemClock.elapsedRealtime()) }
        }
    }

    val colors = MaterialTheme.colorScheme
    val (faceTarget, inkTarget) = if (run.interrupted) {
        colors.errorContainer to colors.onErrorContainer
    } else {
        instrumentFace(
            tone = InstrumentTone.Stopwatch,
            fallbackContainer = colors.primaryContainer,
            fallbackContent = colors.onPrimaryContainer,
        )
    }
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val face by animateColorAsState(faceTarget, effects, label = "stopwatchFace")
    val ink by animateColorAsState(inkTarget, effects, label = "stopwatchInk")
    val stateText = stringResource(
        when {
            run.running -> R.string.stopwatch_running
            run.interrupted -> R.string.stopwatch_interrupted
            run.hasResult -> R.string.stopwatch_paused
            else -> R.string.stopwatch_ready
        },
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = faceShape,
            color = face,
            contentColor = ink,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StateTag(
                    label = stateText,
                    filled = run.running || run.interrupted,
                    face = face,
                    ink = ink,
                )
                StopwatchReadout(millis = sampledTotal, running = run.running, ink = ink)
            }
        }
        PlayerDeck(
            run = run,
            stack = stack,
            face = face,
            ink = ink,
            onLap = onLap,
            onToggle = onToggle,
        )
        if (run.interrupted) {
            Text(
                text = stringResource(R.string.stopwatch_interrupted_detail),
                modifier = Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (run.marks.isNotEmpty()) {
            DurationLine(
                label = stringResource(R.string.stopwatch_unmarked_split),
                millis = run.unmarkedAt(sampledTotal),
                modifier = Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp),
                running = run.running,
            )
        }
        UtilityControls(run = run, onReset = onReset, onShare = onShare)
    }
}

@Composable
private fun StateTag(
    label: String,
    filled: Boolean,
    face: Color,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (filled) ink else ink.copy(alpha = 0.12f),
        contentColor = if (filled) face else ink,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(7.dp)) {
                drawCircle(if (filled) face else ink)
            }
            Crossfade(
                targetState = label,
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>(),
                label = "stopwatchState",
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StopwatchReadout(millis: Long, running: Boolean, ink: Color) {
    val spokenTime = spokenTimeModifier(millis, running, stringResource(R.string.stopwatch_elapsed_time))
    val displayed = remember(millis / 10) { formatStopwatchTime(millis) }
    val mainText = if (displayed.startsWith("00:")) {
        displayed.substringAfter(':').substringBefore('.')
    } else {
        displayed.substringBefore('.')
    }
    val mainStyle = MaterialTheme.typography.displayLarge.instrumentDigits(78.sp)
        .copy(color = ink, textDirection = TextDirection.Ltr, letterSpacing = (-1).sp)
    val fractionStyle = MaterialTheme.typography.displaySmall.instrumentDigits(30.sp)
        .copy(color = ink.copy(alpha = 0.74f), textDirection = TextDirection.Ltr)
    val mainAutoSize = remember { TextAutoSize.StepBased(14.sp, 78.sp, 1.sp) }
    val fractionAutoSize = remember { TextAutoSize.StepBased(10.sp, 30.sp, 1.sp) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier.fillMaxWidth().then(spokenTime),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = mainText,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                style = mainStyle,
                maxLines = 1,
                softWrap = false,
                autoSize = mainAutoSize,
            )
            Text(
                text = "." + displayed.substringAfter('.'),
                modifier = Modifier.alignByBaseline().padding(start = 2.dp),
                style = fractionStyle,
                maxLines = 1,
                softWrap = false,
                autoSize = fractionAutoSize,
            )
        }
    }
}

@Composable
private fun PlayerDeck(
    run: StopwatchRun,
    stack: Boolean,
    face: Color,
    ink: Color,
    onLap: () -> Unit,
    onToggle: () -> Unit,
) {
    val contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    val lapLabel = stringResource(R.string.stopwatch_lap)
    val toggleLabel = stringResource(
        when {
            run.running -> R.string.stopwatch_pause
            run.hasResult -> R.string.stopwatch_resume
            else -> R.string.stopwatch_start
        },
    )
    val lapColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = ink.copy(alpha = 0.10f),
        contentColor = ink,
        disabledContainerColor = ink.copy(alpha = 0.06f),
        disabledContentColor = ink.copy(alpha = 0.50f),
    )
    val toggleColors = ButtonDefaults.buttonColors(
        containerColor = ink,
        contentColor = face,
    )
    val lap: @Composable (Modifier) -> Unit = { modifier ->
        FilledTonalButton(
            onClick = onLap,
            shapes = seamPressShapes,
            modifier = modifier.heightIn(min = 56.dp),
            enabled = run.running,
            colors = lapColors,
            contentPadding = contentPadding,
        ) {
            Text(lapLabel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
    val toggle: @Composable (Modifier) -> Unit = { modifier ->
        Button(
            onClick = onToggle,
            shapes = seamPressShapes,
            modifier = modifier.heightIn(min = 56.dp),
            colors = toggleColors,
            contentPadding = contentPadding,
        ) {
            Text(toggleLabel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = deckShape,
        color = face,
        contentColor = ink,
    ) {
        if (stack) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                lap(Modifier.fillMaxWidth())
                toggle(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                lap(Modifier.weight(0.42f))
                toggle(Modifier.weight(0.58f))
            }
        }
    }
}

@Composable
private fun UtilityControls(run: StopwatchRun, onReset: () -> Unit, onShare: () -> Unit) {
    if (run.running || !run.hasResult) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(onClick = onReset, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.stopwatch_reset))
        }
        TextButton(onClick = onShare, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.stopwatch_share))
        }
    }
}

@Composable
private fun LapColumnLabel(label: Int, modifier: Modifier, align: TextAlign) {
    Text(
        text = stringResource(label),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
    )
}

@Composable
private fun LapRow(
    index: Int,
    count: Int,
    position: Int,
    split: Long,
    total: Long,
    fastest: Boolean,
    longest: Long,
    stack: Boolean,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val description = remember(resources, index, split, total, fastest) {
        val base = resources.getString(
            R.string.stopwatch_lap_a11y,
            index + 1,
            spokenDuration(resources, split),
            spokenDuration(resources, total),
        )
        if (fastest) base + ". " + resources.getString(R.string.stopwatch_fastest_lap) else base
    }
    val name: @Composable (Modifier) -> Unit = { nameModifier ->
        Column(modifier = nameModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.stopwatch_lap_number, index + 1),
                style = MaterialTheme.typography.titleSmall,
            )
            if (fastest) {
                Text(
                    text = stringResource(R.string.stopwatch_fastest),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSecondaryContainer,
                )
            }
        }
    }
    val splitFraction = (split.toDouble() / longest).toFloat().coerceIn(0f, 1f)
    val splitMark: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxWidth(splitFraction)
                .height(2.dp)
                .background(
                    color = if (fastest) colors.onSecondaryContainer else colors.outline,
                    shape = CircleShape,
                ),
        )
    }
    val padding = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    Surface(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        shape = lapShape(position, count),
        color = if (fastest) colors.secondaryContainer else colors.surfaceContainer,
        contentColor = if (fastest) colors.onSecondaryContainer else colors.onSurface,
    ) {
        if (stack) {
            Column(modifier = padding, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                name(Modifier)
                DurationLine(label = stringResource(R.string.stopwatch_split), millis = split)
                splitMark()
                DurationLine(label = stringResource(R.string.stopwatch_total), millis = total)
            }
        } else {
            Row(
                modifier = Modifier.heightIn(min = 52.dp).then(padding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                name(Modifier.weight(1f))
                Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StopwatchNumber(
                        millis = split,
                        style = MaterialTheme.typography.titleMedium.instrumentDigits(17.sp),
                        align = TextAlign.End,
                    )
                    splitMark()
                }
                StopwatchNumber(
                    millis = total,
                    style = MaterialTheme.typography.labelLarge.instrumentDigits(14.sp),
                    align = TextAlign.End,
                    modifier = Modifier.weight(1.25f),
                )
            }
        }
    }
}

@Composable
private fun DurationLine(
    label: String,
    millis: Long,
    modifier: Modifier = Modifier,
    running: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
        )
        StopwatchNumber(
            millis = millis,
            style = MaterialTheme.typography.titleMedium.instrumentDigits(17.sp),
            running = running,
            align = TextAlign.End,
            modifier = Modifier.weight(1.4f),
        )
    }
}

private fun lapShape(position: Int, count: Int): RoundedCornerShape = RoundedCornerShape(
    topStart = if (position == 0) 28.dp else 8.dp,
    topEnd = if (position == 0) 28.dp else 8.dp,
    bottomStart = if (position == count - 1) 28.dp else 8.dp,
    bottomEnd = if (position == count - 1) 28.dp else 8.dp,
)

@Composable
private fun StopwatchNumber(
    millis: Long,
    style: TextStyle,
    color: Color = Color.Unspecified,
    running: Boolean = false,
    align: TextAlign = TextAlign.Start,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val spokenTime = spokenTimeModifier(millis, running)
    val displayedTime = remember(millis / 10) { compactStopwatchTime(millis) }
    val autoSize = remember(style.fontSize) {
        TextAutoSize.StepBased(
            minFontSize = minOf(12f, style.fontSize.value).sp,
            maxFontSize = style.fontSize,
            stepSize = 1.sp,
        )
    }
    Text(
        text = displayedTime,
        modifier = modifier.then(spokenTime),
        color = color,
        maxLines = 1,
        softWrap = false,
        autoSize = autoSize,
        style = style.copy(
            fontFeatureSettings = "tnum",
            textDirection = TextDirection.Ltr,
            textAlign = align,
        ),
    )
}

@Composable
private fun spokenTimeModifier(millis: Long, running: Boolean, label: String? = null): Modifier {
    val resources = LocalResources.current
    // During a run, expose whole seconds without announcing each update.
    val spokenMillis = if (running) millis / 1000 * 1000 else millis
    val description = remember(resources, spokenMillis, label) {
        val duration = spokenDuration(resources, spokenMillis)
        if (label == null) duration
        else resources.getString(R.string.stopwatch_snapshot_line, label, duration)
    }
    return remember(description) {
        Modifier.clearAndSetSemantics { contentDescription = description }
    }
}

private fun compactStopwatchTime(millis: Long): String =
    formatStopwatchTime(millis).removePrefix("00:")

private fun spokenDuration(resources: Resources, millis: Long): String {
    val hours = (millis / 3_600_000).toInt()
    val minutes = ((millis / 60_000) % 60).toInt()
    val seconds = ((millis / 1_000) % 60).toInt()
    val hundredths = ((millis / 10) % 100).toInt()
    return buildList {
        if (hours > 0) add(resources.getQuantityString(R.plurals.stopwatch_spoken_hours, hours, hours))
        if (minutes > 0) add(resources.getQuantityString(R.plurals.stopwatch_spoken_minutes, minutes, minutes))
        if (seconds > 0 || isEmpty() && hundredths == 0) {
            add(resources.getQuantityString(R.plurals.stopwatch_spoken_seconds, seconds, seconds))
        }
        if (hundredths > 0) {
            add(resources.getQuantityString(R.plurals.stopwatch_spoken_hundredths, hundredths, hundredths))
        }
    }.joinToString(", ")
}

private fun shareStopwatch(context: Context, paused: StopwatchRun) {
    val snapshot = buildString {
        appendLine(context.getString(R.string.stopwatch_snapshot_title))
        appendLine(
            context.getString(
                R.string.stopwatch_snapshot_line,
                context.getString(R.string.stopwatch_total_time),
                formatStopwatchTime(paused.checkpoint),
            ),
        )
        if (paused.interrupted) appendLine(context.getString(R.string.stopwatch_interrupted))
        paused.marks.forEachIndexed { index, total ->
            appendLine(
                context.getString(
                    R.string.stopwatch_snapshot_lap,
                    context.getString(R.string.stopwatch_lap_number, index + 1),
                    formatStopwatchTime(paused.split(index)),
                    formatStopwatchTime(total),
                ),
            )
        }
        val unmarked = paused.unmarkedAt(paused.checkpoint)
        if (unmarked > 0) {
            appendLine(
                context.getString(
                    R.string.stopwatch_snapshot_line,
                    context.getString(R.string.stopwatch_unmarked_split),
                    formatStopwatchTime(unmarked),
                ),
            )
        }
    }.trimEnd()
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, snapshot)
    }
    context.startActivity(Intent.createChooser(send, null))
}
