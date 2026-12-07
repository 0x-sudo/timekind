package dev.timekind.clock.world

import android.content.Intent
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.isInputValid
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.timekind.clock.R
import dev.timekind.clock.instrumentDigits
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs

private enum class CompareEditor { Date, Time }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CompareScreen(
    local: LocalDateTime,
    source: ZoneId,
    target: ZoneId,
    formats: ClockFormats,
    onTimeChange: (LocalDateTime) -> Unit,
    onChooseSource: () -> Unit,
    onChooseTarget: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val comparison = remember(local, source, target) { compareZones(local, source, target) }
    var editor by rememberSaveable { mutableStateOf<CompareEditor?>(null) }
    val matches = comparison.matches
    val firstValidTime = comparison.firstValidTime
    var occurrenceIndex by rememberSaveable(local.toString(), source.id, target.id) { mutableStateOf(0) }
    val match = matches.getOrNull(occurrenceIndex) ?: matches.firstOrNull()

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.solar_back), contentDescription = "Back")
                }
                Text(
                    "Compare",
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
            }

            ZoneField("From", source, onChooseSource)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FieldCell(label = "Date", value = formats.date(local), onClick = { editor = CompareEditor.Date })
                FieldCell(label = "Time", value = formats.time(local, exact = true), onClick = { editor = CompareEditor.Time })
            }

            if (firstValidTime != null) {
                GapPanel(
                    source = source,
                    nextValid = firstValidTime,
                    formats = formats,
                    onUse = { onTimeChange(firstValidTime) }
                )
            } else if (matches.size > 1) {
                OccurrencePicker(matches, occurrenceIndex) { occurrenceIndex = it }
            }

            ZoneField("To", target, onChooseTarget)
            if (match != null) {
                DestinationPanel(match, formats)
            }
            FilledTonalButton(
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText(local, source, target, matches, formats))
                    }
                    context.startActivity(Intent.createChooser(share, null))
                },
                enabled = matches.isNotEmpty(),
                shape = RoundedCornerShape(17.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Share comparison") }
        }
    }
    val dismissEditor = { editor = null }
    when (editor) {
        CompareEditor.Date -> {
            // The picker represents dates as UTC midnight, independent of the source zone.
            val initial = local.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            val state = rememberDatePickerState(
                initialSelectedDateMillis = initial,
                yearRange = minOf(1900, local.year)..maxOf(2100, local.year)
            )
            DatePickerDialog(
                onDismissRequest = dismissEditor,
                confirmButton = {
                    TextButton(
                        onClick = {
                            state.selectedDateMillis?.let {
                                val date = Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()
                                onTimeChange(date.atTime(local.toLocalTime()))
                            }
                            dismissEditor()
                        },
                        enabled = state.selectedDateMillis != null,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Set date") }
                },
                dismissButton = { EditorCancel(dismissEditor) }
            ) {
                DatePicker(state = state, modifier = Modifier.verticalScroll(rememberScrollState()))
            }
        }
        CompareEditor.Time -> {
            val state = rememberTimePickerState(local.hour, local.minute, formats.is24Hour)
            TimePickerDialog(
                onDismissRequest = dismissEditor,
                title = { Text("Set source time") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onTimeChange(local.toLocalDate().atTime(LocalTime.of(state.hour, state.minute)))
                            dismissEditor()
                        },
                        enabled = state.isInputValid,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Set time") }
                },
                dismissButton = { EditorCancel(dismissEditor) }
            ) { TimeInput(state) }
        }
        null -> Unit
    }
}

@Composable
private fun ZoneField(label: String, zone: ZoneId, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(zoneName(zone.id), style = MaterialTheme.typography.titleMedium)
            }
            Text("Change", style = MaterialTheme.typography.labelLarge, color = colors.primary)
        }
    }
}

@Composable
private fun FieldCell(label: String, value: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Surface(
            onClick = onClick,
            color = colors.surfaceContainer,
            contentColor = colors.onSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics { contentDescription = "$label, $value" }
        ) {
            Box(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(value, style = MaterialTheme.typography.bodyLarge.numeric())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OccurrencePicker(matches: List<ZoneMatch>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Two possible times",
            style = MaterialTheme.typography.titleLargeEmphasized,
            modifier = Modifier.semantics { heading() }
        )
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            matches.forEachIndexed { index, match ->
                val selected = index == selectedIndex
                val first = index == 0
                val shape = if (first) RoundedCornerShape(25.dp, 8.dp, 8.dp, 25.dp)
                    else RoundedCornerShape(8.dp, 25.dp, 25.dp, 8.dp)
                Surface(
                    selected = selected,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f).heightIn(min = 55.dp).semantics {
                        role = Role.RadioButton
                        contentDescription = "${occurrence(index + 1)}, ${offsetLabel(match.sourceOffset)}"
                    },
                    shape = shape,
                    color = if (selected) colors.onPrimaryContainer else colors.secondaryContainer,
                    contentColor = if (selected) colors.primaryContainer else colors.onSecondaryContainer
                ) {
                    Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(if (first) "First" else "Second", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DestinationPanel(match: ZoneMatch, formats: ClockFormats) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onPrimaryContainer
    val destination = match.destination.toLocalDateTime()
    val locale = LocalConfiguration.current.locales[0]
    val measures = remember(locale) { MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT) }
    val digits = MaterialTheme.typography.displayMedium.instrumentDigits(64.sp).copy(letterSpacing = (-0.045).em)
    Surface(
        color = colors.primaryContainer,
        contentColor = ink,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(22.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(shape = CircleShape, border = BorderStroke(1.dp, ink), color = colors.primaryContainer) {
                Text(
                    offsetDifference(match.sourceOffset, match.destination.offset, measures),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink
                )
            }
            Text(
                formats.heroTime(destination, exact = true),
                style = digits,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(24.sp, digits.fontSize, 1.sp)
            )
            Text(
                listOfNotNull(
                    formats.shortDate(destination),
                    offsetLabel(match.destination.offset),
                    match.destinationOccurrence?.let { occurrence(it) },
                    dayShiftLabel(match.dayShift)
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium.numeric()
            )
        }
    }
}

@Composable
private fun GapPanel(
    source: ZoneId,
    nextValid: LocalDateTime,
    formats: ClockFormats,
    onUse: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Clock change gap", style = MaterialTheme.typography.titleMedium)
            Text(
                "This time does not occur in ${zoneName(source.id)}.",
                style = MaterialTheme.typography.bodyMedium
            )
            FilledTonalButton(
                onClick = onUse,
                shape = RoundedCornerShape(17.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "Use next valid time",
                    modifier = Modifier.semantics {
                        contentDescription = "Use next valid time, " +
                            formats.date(nextValid) + " " + formats.time(nextValid, exact = true)
                    }
                )
            }
        }
    }
}

private fun offsetDifference(source: ZoneOffset, target: ZoneOffset, format: MeasureFormat): String {
    val seconds = target.totalSeconds - source.totalSeconds
    if (seconds == 0) return "Same time"
    val sign = if (seconds > 0) "+" else "−"
    val total = abs(seconds)
    val parts = listOf(
        Measure(total / 3600, MeasureUnit.HOUR),
        Measure(total / 60 % 60, MeasureUnit.MINUTE),
        Measure(total % 60, MeasureUnit.SECOND)
    ).filter { it.number.toInt() != 0 }
    return sign + format.formatMeasures(*parts.toTypedArray())
}
@Composable
private fun EditorCancel(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
}

private fun occurrence(index: Int): String = if (index == 1) "First occurrence" else "Second occurrence"

private fun dayShiftLabel(days: Long): String? = when {
    days == 0L -> null
    days == -1L -> "Previous day"
    days == 1L -> "Next day"
    days < 0L -> (-days).toString() + " days earlier"
    else -> days.toString() + " days later"
}

private fun shareText(
    local: LocalDateTime,
    source: ZoneId,
    target: ZoneId,
    matches: List<ZoneMatch>,
    formats: ClockFormats
): String = buildString {
    appendLine("Time zone comparison")
    matches.forEachIndexed { index, match ->
        appendLine()
        if (matches.size > 1) appendLine(occurrence(index + 1))
        val targetTime = match.destination.toLocalDateTime()
        appendLine(source.toString() + ": " + formats.date(local) + " · " + formats.time(local, exact = true) + " · " + offsetLabel(match.sourceOffset))
        append(target.toString() + ": " + formats.date(targetTime) + " · " + formats.time(targetTime, exact = true) + " · " + offsetLabel(match.destination.offset))
        dayShiftLabel(match.dayShift)?.let { append(" · " + it) }
        match.destinationOccurrence?.let { append(" · " + occurrence(it) + " in destination") }
        if (index != matches.lastIndex) appendLine()
    }
}
