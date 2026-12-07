package dev.timekind.clock.alarm

import android.Manifest
import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.icu.text.DateFormat as IcuDateFormat
import android.icu.util.TimeZone as IcuTimeZone
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.timekind.clock.InstrumentTone
import dev.timekind.clock.LocalTimekindFeedback
import dev.timekind.clock.R
import dev.timekind.clock.instrumentDigits
import dev.timekind.clock.instrumentFace
import java.text.CharacterIterator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.delay

private val target = Modifier.heightIn(min = 48.dp)

fun nextAlarmEpochMillis(context: Context): Long? {
    if (!canScheduleAlarm(context)) return null
    val plan = readAlarmPlan(context)
    val scheduled = plan.ticket?.epoch ?: return null
    val upcoming = plan.nextWake(System.currentTimeMillis(), ZoneId.systemDefault())
    return scheduled.takeIf { it == upcoming }
}

internal fun alarmTime(context: Context, epoch: Long): String =
    DateFormat.getTimeFormat(context).format(Date(epoch))

private fun alarmDate(epoch: Long, zone: ZoneId, locale: Locale): String =
    IcuDateFormat.getInstanceForSkeleton("EEEMMMd", locale).apply {
        timeZone = IcuTimeZone.getTimeZone(zone.id)
    }.format(Date(epoch))

private fun alarmTimeOfDay(context: Context, time: LocalTime): String =
    DateFormat.getTimeFormat(context).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(
        Date(alarmEpoch(LocalDate.ofEpochDay(0), time, ZoneOffset.UTC)),
    )

private data class AlarmSetup(
    val exact: Boolean,
    val notifications: Boolean,
    val channelReady: Boolean,
    val fullScreen: Boolean,
    val sound: Boolean,
)

private fun alarmSetup(context: Context): AlarmSetup {
    val notifications = ensureAlarmChannel(context)
    return AlarmSetup(
        canScheduleAlarm(context),
        notifications.areNotificationsEnabled(),
        (notifications.getNotificationChannel(ALARM_CHANNEL_ID)?.importance ?: 0) >= NotificationManager.IMPORTANCE_HIGH,
        Build.VERSION.SDK_INT < 34 || notifications.canUseFullScreenIntent(),
        context.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) > 0,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmScreen() {
    val cues = LocalTimekindFeedback.current
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var plan by remember(context) { mutableStateOf(readAlarmPlan(context)) }
    var setup by remember(context) { mutableStateOf(alarmSetup(context)) }
    var editing by remember { mutableStateOf<WakeAlarm?>(null) }
    var zone by remember { mutableStateOf(ZoneId.systemDefault()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState == Lifecycle.State.RESUMED) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val ringing by AlarmRingService.sessions.collectAsState()
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        setup = alarmSetup(context)
    }
    DisposableEffect(context, lifecycle) {
        val prefs = alarmPrefs(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reconcileAlarms(context)
                setup = alarmSetup(context)
                plan = readAlarmPlan(context)
                zone = ZoneId.systemDefault()
                now = System.currentTimeMillis()
                feedback = null
                resumed = true
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                resumed = false
            }
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            plan = readAlarmPlan(context)
            zone = ZoneId.systemDefault()
            now = System.currentTimeMillis()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            lifecycle.removeObserver(observer)
        }
    }

    fun update(transform: (AlarmPlan) -> AlarmPlan): Boolean {
        val scheduled = editAlarmPlan(context, transform)
        plan = readAlarmPlan(context)
        setup = alarmSetup(context)
        zone = ZoneId.systemDefault()
        now = System.currentTimeMillis()
        feedback = when {
            scheduled -> null
            !setup.exact -> "Alarm changes saved. Allow exact alarms to schedule them."
            else -> "Could not schedule the alarm. Try again."
        }
        return scheduled
    }

    val upcoming = plan.alarms.map { it to it.next(now, zone) }
        .sortedWith(compareBy({ it.second?.epoch ?: Long.MAX_VALUE }, { it.first.time }))
    val next = plan.nextWake(now, zone)
    val nextChange = plan.alarms.asSequence().filterNot { it.repeats }
        .map { alarmEpoch(it.date, it.time, zone) }.filter { it > now }
        .fold(next ?: Long.MAX_VALUE, ::minOf)
    LaunchedEffect(nextChange, resumed, now) {
        if (resumed && nextChange != Long.MAX_VALUE) {
            delay((nextChange - System.currentTimeMillis()).coerceAtLeast(0L))
            now = System.currentTimeMillis()
        }
    }
    val registered = plan.ticket?.takeIf {
        setup.exact && (it.epoch == next ||
            it.accepts(it.token, now) && it.epoch == plan.nextWake(it.epoch - 1, zone))
    }?.epoch
    // The system holds a ticket for only the first delivery.
    fun scheduleState(epoch: Long): String = when {
        epoch == registered -> "Scheduled"
        registered != null && epoch > registered -> "After earlier alarm"
        else -> "Not scheduled"
    }
    val colors = MaterialTheme.colorScheme
    val face = instrumentFace(InstrumentTone.Alarm, colors.primaryContainer, colors.onPrimaryContainer)
    val editedAlarm = editing
    val listScroll = rememberScrollState()
    val scroll = if (editedAlarm == null) listScroll else key(editedAlarm.id) { rememberScrollState() }
    BackHandler(enabled = editedAlarm != null) { editing = null }

    Column(
        Modifier.fillMaxWidth().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ringing?.let { session ->
            val (ringFace, ringInk) = face
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = ringFace,
                contentColor = ringInk,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WakeSignal(ringFace, ringInk)
                    Text(
                        "Alarm ringing",
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    AlarmTimeReadout(session.epoch, size = 56.sp, textAlign = TextAlign.Center)
                    Text(
                        alarmDate(session.epoch, zone, locale),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    MaterialTheme(colorScheme = colors.copy(primary = ringInk, onPrimary = ringFace)) {
                        AlarmRingControls(session)
                    }
                }
            }
        }
        if (editedAlarm != null) {
            AlarmEditor(
                alarm = editedAlarm,
                existing = plan.alarms.any { it.id == editedAlarm.id },
                now = now,
                zone = zone,
                onDismiss = { editing = null },
                onSave = { saved ->
                    val scheduled = update { it.copy(alarms = it.alarms.filterNot { old -> old.id == saved.id } + saved) }
                    if (scheduled) cues.confirm() else cues.reject()
                    editing = null
                },
                onDelete = {
                    update { it.copy(alarms = it.alarms.filterNot { old -> old.id == editedAlarm.id }) }
                    editing = null
                },
            )
            return@Column
        }

        Text(
            "Alarm",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLargeEmphasized,
        )
        AlarmTicketFace(
            epoch = next,
            title = when {
                next == null -> if (upcoming.isEmpty()) "No alarms" else "No upcoming alarm"
                registered == null -> "Not scheduled"
                next == plan.snoozeAt -> "Snoozed"
                else -> "Next alarm"
            },
            date = next?.let { alarmDate(it, zone, locale) },
            face = face.first,
            ink = face.second,
        )
        Button(
            onClick = {
                val suggestion = java.time.LocalDateTime.now().plusMinutes(2).withSecond(0).withNano(0)
                editing = WakeAlarm(UUID.randomUUID().toString(), suggestion.toLocalTime(), suggestion.toLocalDate(), 0)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shapes = ButtonDefaults.shapes(shape = RoundedCornerShape(17.dp)),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.onPrimaryContainer,
                contentColor = colors.primaryContainer,
            ),
        ) {
            Text("Add alarm", style = MaterialTheme.typography.titleMedium)
        }

        if (plan.snoozeAt > now) {
            Surface(shape = RoundedCornerShape(22.dp), color = colors.surfaceContainerHigh) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 13.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Snoozed · ${alarmTime(context, plan.snoozeAt)}",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = { update { it.copy(snoozeAt = 0) } }, modifier = target) {
                        Text("Cancel snooze")
                    }
                }
            }
        }

        if (upcoming.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Saved alarms",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    upcoming.forEachIndexed { index, (alarm, occurrence) ->
                        key(alarm.id) {
                            val expired = !alarm.repeats && alarmEpoch(alarm.date, alarm.time, zone) <= now
                            val state = when {
                                occurrence != null -> scheduleState(occurrence.epoch)
                                expired -> "Past"
                                !alarm.enabled -> "Off"
                                else -> "No upcoming alarm"
                            }
                            val date = when {
                                occurrence != null -> alarmDate(occurrence.epoch, zone, locale)
                                alarm.repeats -> repeatDescription(alarm.weekdays, locale)
                                else -> alarm.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                            }
                            AlarmSavedRow(
                                time = occurrence?.let { alarmTime(context, it.epoch) } ?: alarmTimeOfDay(context, alarm.time),
                                date = date,
                                state = state,
                                checked = alarm.enabled && !expired,
                                toggleEnabled = !expired,
                                shape = connectedShape(index, upcoming.size),
                                onEdit = { editing = alarm },
                                onToggle = { enabled ->
                                    val scheduled = update {
                                        it.copy(alarms = it.alarms.map { old ->
                                            if (old.id == alarm.id) old.copy(enabled = enabled) else old
                                        })
                                    }
                                    if (scheduled) cues.toggle(enabled) else cues.reject()
                                },
                            )
                        }
                    }
                }
            }
        }
        val fixes = buildList {
            if (Build.VERSION.SDK_INT >= 31 && !setup.exact) add(
                AlarmFix("Exact alarms", "Saved alarms cannot ring on time.", "Allow", "Allow exact alarms") {
                    context.openAlarmSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                },
            )
            if (!setup.notifications) add(
                AlarmFix("Notifications", "Alarm controls stay inside the app.", "Allow", "Allow notifications") {
                    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else context.openAlarmSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                },
            ) else if (!setup.channelReady) add(
                AlarmFix("Alarm notifications", "Lock screen controls need high priority.", "Fix", "Fix alarm notification priority") {
                    context.openAlarmSettings(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                },
            ) else if (Build.VERSION.SDK_INT >= 34 && !setup.fullScreen) add(
                AlarmFix("Full-screen alerts", "The alarm notification still opens controls.", "Allow", "Allow full-screen alerts") {
                    context.openAlarmSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                },
            )
            if (!setup.sound) add(
                AlarmFix("Alarm sound", "Alarm volume is muted.", "Sound", "Change alarm sound") {
                    context.openAlarmSettings(Settings.ACTION_SOUND_SETTINGS)
                },
            )
        }
        if (fixes.isNotEmpty() && (next != null || ringing != null)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Alarm setup",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    fixes.forEachIndexed { index, fix ->
                        SetupRow(
                            title = fix.title,
                            detail = fix.detail,
                            action = fix.action,
                            actionDescription = fix.actionDescription,
                            onClick = fix.onClick,
                            shape = connectedShape(index, fixes.size),
                        )
                    }
                }
            }
        }
        feedback?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun AlarmTicketFace(epoch: Long?, title: String, date: String?, face: Color, ink: Color) {
    Surface(shape = RoundedCornerShape(28.dp), color = face, contentColor = ink) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.solar_bell),
                contentDescription = null,
                modifier = Modifier.size(35.dp),
            )
            Spacer(Modifier.width(12.dp))
            Canvas(Modifier.width(2.dp).height(70.dp)) {
                val radius = size.width / 2
                repeat(12) { dot ->
                    drawCircle(ink, radius, Offset(radius, radius + dot * (size.height - 2 * radius) / 11))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = if (epoch == null) MaterialTheme.typography.titleLarge
                    else MaterialTheme.typography.labelLarge,
                )
                if (epoch != null) AlarmTimeReadout(epoch, size = 60.sp)
                date?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}
private class AlarmFix(
    val title: String,
    val detail: String,
    val action: String,
    val actionDescription: String,
    val onClick: () -> Unit,
)

private fun connectedShape(index: Int, count: Int): Shape = RoundedCornerShape(
    topStart = if (index == 0) 28.dp else 8.dp,
    topEnd = if (index == 0) 28.dp else 8.dp,
    bottomStart = if (index == count - 1) 28.dp else 8.dp,
    bottomEnd = if (index == count - 1) 28.dp else 8.dp,
)

@Composable
private fun AlarmSavedRow(
    time: String,
    date: String,
    state: String,
    checked: Boolean,
    toggleEnabled: Boolean,
    shape: Shape,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = shape, color = colors.surfaceContainerHigh, contentColor = colors.onSurface) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClickLabel = "Edit alarm", onClick = onEdit)
                    .heightIn(min = 58.dp).padding(horizontal = 5.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                Text(time, style = MaterialTheme.typography.titleLarge.instrumentDigits(22.sp))
                Text("$date · $state", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                enabled = toggleEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.size(56.dp, 48.dp).semantics { contentDescription = "$time, $date" },
            )
        }
    }
}
@Composable
private fun SetupRow(
    title: String,
    detail: String,
    action: String,
    actionDescription: String,
    onClick: () -> Unit,
    shape: Shape,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = shape, color = colors.surfaceContainerHigh, contentColor = colors.onSurface) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            FilledTonalButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics { contentDescription = actionDescription },
            ) { Text(action, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
internal fun AlarmTimeReadout(
    epoch: Long,
    size: TextUnit = 64.sp,
    textAlign: TextAlign = TextAlign.Start,
) {
    val context = LocalContext.current
    val field = java.text.DateFormat.Field.AM_PM
    val time = DateFormat.getTimeFormat(context).formatToCharacterIterator(Date(epoch))
    val text = buildAnnotatedString {
        while (time.current() != CharacterIterator.DONE) {
            val start = length
            val isPeriod = time.getAttribute(field) != null
            val end = time.getRunLimit(field)
            while (time.index < end) {
                append(time.current())
                time.next()
            }
            if (isPeriod) addStyle(SpanStyle(fontSize = 0.36.em), start, length)
        }
    }
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.displayLarge.instrumentDigits(size).copy(lineHeight = 1.05.em),
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = size, stepSize = 1.sp),
        maxLines = 1,
        textAlign = textAlign,
    )
}

@Composable
internal fun AlarmRingControls(
    session: RingSession,
    large: Boolean = false,
    container: Color? = null,
    content: Color? = null,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var failed by remember(session.token) { mutableStateOf(false) }
    val height = if (large) 72.dp else 56.dp
    val label = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium
    val custom = container != null && content != null
    val stopColors = if (custom) {
        ButtonDefaults.buttonColors(containerColor = container!!, contentColor = content!!)
    } else {
        ButtonDefaults.buttonColors()
    }
    val snoozeColors = if (custom) {
        ButtonDefaults.buttonColors(
            containerColor = container!!.copy(alpha = 0.16f),
            contentColor = content!!,
        )
    } else {
        ButtonDefaults.buttonColors(
            containerColor = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth.value / LocalDensity.current.fontScale < 340f
        val stopShape = if (stacked) {
            RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        } else {
            ButtonGroupDefaults.connectedLeadingButtonShape
        }
        val stopPress = if (stacked) stopShape else ButtonGroupDefaults.connectedLeadingButtonPressShape
        val snoozeShape = if (stacked) {
            RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
        } else {
            ButtonGroupDefaults.connectedTrailingButtonShape
        }
        val snoozePress = if (stacked) snoozeShape else ButtonGroupDefaults.connectedTrailingButtonPressShape
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (stacked) {
                Button(
                    onClick = { AlarmRingService.control(context, session.token, snooze = false) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = height),
                    shapes = ButtonDefaults.shapes(shape = stopShape, pressedShape = stopPress),
                    colors = stopColors,
                ) { Text("Stop", style = label, textAlign = TextAlign.Center) }
                Button(
                    onClick = { failed = !AlarmRingService.control(context, session.token, snooze = true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = height),
                    shapes = ButtonDefaults.shapes(shape = snoozeShape, pressedShape = snoozePress),
                    colors = snoozeColors,
                ) { Text("Snooze 5 min", style = label, textAlign = TextAlign.Center) }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Button(
                        onClick = { AlarmRingService.control(context, session.token, snooze = false) },
                        modifier = Modifier.weight(1f).heightIn(min = height),
                        shapes = ButtonDefaults.shapes(shape = stopShape, pressedShape = stopPress),
                        colors = stopColors,
                    ) { Text("Stop", style = label, textAlign = TextAlign.Center) }
                    Button(
                        onClick = { failed = !AlarmRingService.control(context, session.token, snooze = true) },
                        modifier = Modifier.weight(1f).heightIn(min = height),
                        shapes = ButtonDefaults.shapes(shape = snoozeShape, pressedShape = snoozePress),
                        colors = snoozeColors,
                    ) { Text("Snooze 5 min", style = label, textAlign = TextAlign.Center) }
                }
            }
            if (failed) {
                Text("Could not snooze. Check exact alarm access.", color = colors.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmEditor(
    alarm: WakeAlarm,
    existing: Boolean,
    now: Long,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onSave: (WakeAlarm) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    var time by remember(alarm.id) { mutableStateOf(alarm.time) }
    var date by remember(alarm.id) { mutableStateOf(alarm.date) }
    var repeat by remember(alarm.id) { mutableStateOf(alarm.repeats) }
    var weekdays by remember(alarm.id) { mutableIntStateOf(alarm.weekdays) }
    var enabled by remember(alarm.id) {
        val expired = !alarm.repeats && alarmEpoch(alarm.date, alarm.time, zone) <= now
        mutableStateOf(alarm.enabled || expired || !existing)
    }
    var skipped by remember(alarm.id) { mutableStateOf(alarm.skipped) }
    var error by remember(alarm.id) { mutableStateOf<String?>(null) }
    var confirmDelete by remember(alarm.id) { mutableStateOf(false) }
    val mask = if (repeat) weekdays else 0
    val ruleSame = time == alarm.time && mask == alarm.weekdays && (repeat || date == alarm.date)
    val draft = alarm.copy(
        time = time,
        date = date,
        weekdays = mask,
        enabled = enabled,
        skipped = skipped.takeIf { repeat },
        lastFired = alarm.lastFired.takeIf { ruleSame },
    )
    val skipTarget = if (existing && mask != 0) draft.next(now, zone, ignoreSkip = true) else null

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalIconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.solar_back), contentDescription = "Back")
        }
        Text(
            if (existing) "Edit alarm" else "Add alarm",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLargeEmphasized,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Time", style = MaterialTheme.typography.labelLarge)
        FilledTonalButton(
            onClick = {
                TimePickerDialog(context, { _, hour, minute ->
                    val selected = LocalTime.of(hour, minute)
                    if (selected != time) skipped = null
                    time = selected
                    error = null
                }, time.hour, time.minute, DateFormat.is24HourFormat(context)).show()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(
                alarmTimeOfDay(context, time),
                style = MaterialTheme.typography.headlineMedium.instrumentDigits(28.sp),
            )
        }
    }
    ConnectedChoice(listOf("One time", "Repeat"), if (repeat) 1 else 0) {
        repeat = it == 1
        skipped = null
        error = null
    }
    if (repeat) {
        ConnectedDays(weekdays, {
            weekdays = it
            skipped = null
            error = null
        }, locale)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Date", style = MaterialTheme.typography.labelLarge)
            FilledTonalButton(
                onClick = {
                    val today = LocalDate.now()
                    val initial = maxOf(date, today)
                    DatePickerDialog(context, { _, year, month, day ->
                        date = LocalDate.of(year, month + 1, day)
                        skipped = null
                        error = null
                    }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                        datePicker.minDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
                    }.show()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
    if (existing) {
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 13.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Alarm on", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    modifier = target.semantics { contentDescription = "Alarm on" },
                )
            }
        }
    }
    skipTarget?.let { occurrence ->
        FilledTonalButton(
            onClick = { skipped = if (skipped == occurrence.date) null else occurrence.date },
            modifier = Modifier.fillMaxWidth().then(target),
        ) {
            Text(if (skipped == occurrence.date) "Restore next alarm" else "Skip next alarm")
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        FilledTonalButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shapes = ButtonDefaults.shapes(
                shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
            ),
        ) { Text("Cancel") }
        Button(
            onClick = {
                error = when {
                    repeat && mask == 0 -> "Choose at least one day."
                    !repeat && alarmEpoch(date, time, ZoneId.systemDefault()) <= System.currentTimeMillis() ->
                        "Choose a future date and time."
                    else -> null
                }
                if (error == null) onSave(draft)
            },
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shapes = ButtonDefaults.shapes(
                shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
            ),
        ) { Text("Save") }
    }
    if (existing) {
        TextButton(onClick = { confirmDelete = true }, modifier = target) {
            Text("Delete alarm", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete alarm?") },
            text = { Text(alarmTimeOfDay(context, alarm.time)) },
            confirmButton = { TextButton(onClick = onDelete, modifier = target) { Text("Delete alarm") } },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }, modifier = target) { Text("Cancel") }
            },
        )
    }
}
@Composable
private fun ConnectedChoice(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, text ->
            ToggleButton(
                checked = index == selectedIndex,
                onCheckedChange = { if (it) onSelect(index) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics { role = Role.RadioButton },
                contentPadding = ToggleButtonDefaults.contentPaddingFor(56.dp),
            ) {
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ConnectedDays(mask: Int, onMask: (Int) -> Unit, locale: Locale) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = if (maxWidth.value / LocalDensity.current.fontScale >= 348f) 7 else 4
        Column(verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            DayOfWeek.entries.chunked(perRow).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    row.forEachIndexed { index, day ->
                        val bit = 1 shl (day.value - 1)
                        ToggleButton(
                            checked = mask and bit != 0,
                            onCheckedChange = { onMask(mask xor bit) },
                            shapes = when {
                                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                index == row.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics {
                                contentDescription = day.getDisplayName(TextStyle.FULL, locale)
                            },
                            contentPadding = ToggleButtonDefaults.contentPaddingFor(56.dp),
                        ) {
                            Text(
                                day.getDisplayName(TextStyle.NARROW, locale),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun repeatDescription(mask: Int, locale: Locale): String = when (mask) {
    127 -> "Every day"
    31 -> "Weekdays"
    96 -> "Weekends"
    else -> DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }
        .joinToString { it.getDisplayName(TextStyle.SHORT, locale) }
}

private fun Context.openAlarmSettings(action: String) {
    val packageUri = Uri.fromParts("package", packageName, null)
    val intent = Intent(action)
    when (action) {
        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT ->
            intent.data = packageUri
        Settings.ACTION_APP_NOTIFICATION_SETTINGS, Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS ->
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName).putExtra(Settings.EXTRA_CHANNEL_ID, ALARM_CHANNEL_ID)
    }
    try {
        startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
    }
}
