package dev.timekind.clock.world

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.icu.text.DateFormat as IcuDateFormat
import android.icu.util.TimeZone
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.timekind.clock.InstrumentTone
import dev.timekind.clock.LocalTimekindFeedback
import dev.timekind.clock.R
import dev.timekind.clock.instrumentDigits
import dev.timekind.clock.instrumentFace
import dev.timekind.clock.widget.refreshClockWidget
import java.text.Collator
import java.text.FieldPosition
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private const val PREFS = "world_clock"
private const val HOME = "home_zone"
private const val FAVORITES = "favorite_zones"

private fun worldPreferences(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

fun homeZoneId(context: Context): String? = worldPreferences(context).getString(HOME, null)
    ?.takeIf { it in ZoneId.getAvailableZoneIds() }

private enum class ZoneChoice(val title: String) {
    Home("Home zone"),
    Favorite("Add city"),
    Source("Source zone"),
    Target("Destination zone")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ClockScreen(nextAlarmEpochMillis: Long?, onOpenAlarm: () -> Unit, onOpenSettings: () -> Unit) {
    val cues = LocalTimekindFeedback.current
    val context = LocalContext.current
    val preferences = remember(context) { worldPreferences(context) }
    var home by remember(preferences) { mutableStateOf(homeZoneId(context)) }
    var favorites by remember(preferences) {
        mutableStateOf(preferences.getStringSet(FAVORITES, emptySet()).orEmpty().intersect(ZoneId.getAvailableZoneIds()))
    }
    var zoneChoice by rememberSaveable { mutableStateOf<ZoneChoice?>(null) }
    var compareAt by rememberSaveable { mutableStateOf<String?>(null) }
    var sourceId by rememberSaveable { mutableStateOf("UTC") }
    var targetId by rememberSaveable { mutableStateOf("UTC") }

    val (now, localZone, is24Hour) = rememberDeviceClock()
    val locale = LocalConfiguration.current.locales[0]
    val formats = remember(locale, is24Hour) { ClockFormats(locale, is24Hour) }
    val sortedFavorites = remember(favorites, locale) { favorites.sortedWith(zoneOrder(locale)) }
    val local = now.atZone(localZone)

    fun saveHome(id: String?) {
        if (id == home) return
        preferences.edit().putString(HOME, id).apply()
        home = id
        refreshClockWidget(context)
        if (id == null) cues.toggle(false) else cues.confirm()
    }

    fun saveFavorites(ids: Set<String>) {
        val added = ids.size > favorites.size
        preferences.edit().putStringSet(FAVORITES, ids).apply()
        favorites = ids
        if (added) cues.confirm() else cues.toggle(false)
    }

    val compare = compareAt
    BackHandler(enabled = compare != null && zoneChoice == null) { compareAt = null }
    if (compare != null) {
        CompareScreen(
            local = LocalDateTime.parse(compare),
            source = ZoneId.of(sourceId),
            target = ZoneId.of(targetId),
            formats = formats,
            onTimeChange = { compareAt = it.toString() },
            onChooseSource = { zoneChoice = ZoneChoice.Source },
            onChooseTarget = { zoneChoice = ZoneChoice.Target },
            onBack = { compareAt = null }
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp)
            ) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 14.dp).heightIn(min = 56.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Clock",
                            style = MaterialTheme.typography.displaySmallEmphasized,
                            modifier = Modifier.weight(1f).semantics { heading() }
                        )
                        FilledTonalIconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.solar_settings), contentDescription = "Settings")
                        }
                    }
                }
                item { LocalFace(local, formats) }
                item {
                    NextAlarm(
                        alarm = nextAlarmEpochMillis?.let {
                            Instant.ofEpochMilli(it).atZone(localZone).toLocalDateTime()
                        },
                        today = local.toLocalDate(),
                        formats = formats,
                        onOpenAlarm = onOpenAlarm
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "World clocks",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            modifier = Modifier.weight(1f).semantics { heading() }
                        )
                        TextButton(
                            onClick = {
                                sourceId = localZone.id
                                targetId = home?.takeUnless { it == sourceId }
                                    ?: sortedFavorites.firstOrNull { it != sourceId }
                                    ?: if (sourceId == "Asia/Tokyo") "UTC" else "Asia/Tokyo"
                                compareAt = LocalDateTime.now(localZone).withSecond(0).withNano(0).toString()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Compare") }
                    }
                }
                item {
                    HomeRow(
                        home = home,
                        now = now,
                        localDate = local.toLocalDate(),
                        formats = formats,
                        shape = groupShape(0, sortedFavorites.size + 1),
                        onClick = { zoneChoice = ZoneChoice.Home }
                    )
                }
                itemsIndexed(sortedFavorites, key = { _, id -> id }) { index, id ->
                    FavoriteRow(
                        id = id,
                        time = now.atZone(ZoneId.of(id)),
                        localDate = local.toLocalDate(),
                        formats = formats,
                        shape = groupShape(index + 1, sortedFavorites.size + 1),
                        onRemove = { saveFavorites(favorites - id) }
                    )
                }
                item {
                    FilledTonalButton(
                        onClick = { zoneChoice = ZoneChoice.Favorite },
                        shape = RoundedCornerShape(17.dp),
                        modifier = Modifier.padding(top = 14.dp).heightIn(min = 48.dp)
                    ) { Text("Add city") }
                }
            }
        }
    }

    zoneChoice?.let { choice ->
        ZonePicker(
            title = choice.title,
            excluded = if (choice == ZoneChoice.Favorite) favorites else emptySet(),
            selected = when (choice) {
                ZoneChoice.Home -> home
                ZoneChoice.Source -> sourceId
                ZoneChoice.Target -> targetId
                ZoneChoice.Favorite -> null
            },
            onPick = {
                when (choice) {
                    ZoneChoice.Home -> saveHome(it)
                    ZoneChoice.Favorite -> saveFavorites(favorites + it)
                    ZoneChoice.Source -> sourceId = it
                    ZoneChoice.Target -> targetId = it
                }
                zoneChoice = null
            },
            onClear = if (choice == ZoneChoice.Home && home != null) {
                {
                    saveHome(null)
                    zoneChoice = null
                }
            } else null,
            onDismiss = { zoneChoice = null }
        )
    }
}

@Composable
private fun LocalFace(local: ZonedDateTime, formats: ClockFormats) {
    val colors = MaterialTheme.colorScheme
    val (face, ink) = instrumentFace(InstrumentTone.Day, colors.primaryContainer, colors.onPrimaryContainer)
    val wallTime = local.toLocalDateTime()
    Surface(
        color = face,
        contentColor = ink,
        shape = RoundedCornerShape(topStart = 64.dp, topEnd = 20.dp, bottomEnd = 64.dp, bottomStart = 20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(Modifier.padding(start = 16.dp, top = 42.dp, end = 16.dp, bottom = 36.dp)) {
            val size = ((maxWidth.value + 32) * 0.22f).coerceIn(62f, 98f).sp
            val digits = MaterialTheme.typography.displayLarge.instrumentDigits(size)
                .copy(letterSpacing = (-0.045).em, textAlign = TextAlign.Center)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    remember(formats, wallTime) { formats.heroTime(wallTime) },
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(24.sp, size, 1.sp),
                    style = digits,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    formats.shortDate(wallTime),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun NextAlarm(
    alarm: LocalDateTime?,
    today: LocalDate,
    formats: ClockFormats,
    onOpenAlarm: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val value = when {
        alarm == null -> "Set alarm"
        alarm.toLocalDate() < today.plusDays(7) -> formats.alarmTime(alarm)
        else -> "${formats.shortDate(alarm)} · ${formats.time(alarm)}"
    }
    Surface(
        onClick = onOpenAlarm,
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
            Icon(painterResource(R.drawable.solar_bell), contentDescription = null, modifier = Modifier.size(22.dp))
            Text("Next alarm", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.numeric(),
                color = colors.primary,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

@Composable
private fun HomeRow(
    home: String?,
    now: Instant,
    localDate: LocalDate,
    formats: ClockFormats,
    shape: Shape,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        shape = shape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp)
    ) {
        if (home == null) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Set home zone", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(painterResource(R.drawable.solar_next), contentDescription = null, modifier = Modifier.size(22.dp))
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CityReadout(now.atZone(ZoneId.of(home)), localDate, formats, isHome = true)
            }
        }
    }
}

@Composable
private fun FavoriteRow(
    id: String,
    time: ZonedDateTime,
    localDate: LocalDate,
    formats: ClockFormats,
    shape: Shape,
    onRemove: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        shape = shape,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(Modifier.padding(start = 13.dp, end = 4.dp)) {
            val stacked = maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
            val remove: @Composable () -> Unit = {
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier.heightIn(min = 48.dp).semantics {
                        contentDescription = "Remove ${zoneName(id)}"
                    }
                ) { Text("Remove") }
            }
            if (stacked) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 10.dp, end = 9.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CityReadout(time, localDate, formats)
                    }
                    remove()
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f).padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CityReadout(time, localDate, formats)
                    }
                    remove()
                }
            }
        }
    }
}

@Composable
private fun RowScope.CityReadout(
    time: ZonedDateTime,
    localDate: LocalDate,
    formats: ClockFormats,
    isHome: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val wall = time.toLocalDateTime()
    Column(Modifier.weight(1f)) {
        Text(zoneName(time.zone.id), style = MaterialTheme.typography.titleMedium)
        if (isHome) Text("Home", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
        Text(formats.time(wall), style = MaterialTheme.typography.bodyLarge.numeric(), textAlign = TextAlign.End)
        if (time.toLocalDate() != localDate) {
            Text(
                formats.shortDate(wall),
                style = MaterialTheme.typography.bodySmall.numeric(),
                textAlign = TextAlign.End,
                color = colors.onSurfaceVariant
            )
        }
    }
}

internal fun groupShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(22.dp)
    index == 0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    else -> RoundedCornerShape(8.dp)
}
private data class DeviceClock(val now: Instant, val zone: ZoneId, val is24Hour: Boolean)

@Composable
private fun rememberDeviceClock(): DeviceClock {
    val context = LocalContext.current
    var clock by remember(context) {
        mutableStateOf(DeviceClock(Instant.now(), ZoneId.systemDefault(), DateFormat.is24HourFormat(context)))
    }
    LaunchedEffect(clock.now) {
        delay(60_000L - Math.floorMod(System.currentTimeMillis(), 60_000L))
        clock = clock.copy(now = Instant.now())
    }
    DisposableEffect(context) {
        fun sync() {
            clock = DeviceClock(Instant.now(), ZoneId.systemDefault(), DateFormat.is24HourFormat(context))
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = sync()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = sync()
        }
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.TIME_12_24), false, observer
        )
        onDispose {
            context.contentResolver.unregisterContentObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    return clock
}

internal class ClockFormats(locale: Locale, val is24Hour: Boolean) {
    private val dateFormat = formatter("EEEyMMMd", locale)
    private val shortDateFormat = formatter("EEEMMMd", locale)
    private val timeFormat = formatter(if (is24Hour) "Hm" else "hm", locale)
    private val alarmFormat = formatter(if (is24Hour) "EEEHm" else "EEEhm", locale)
    private val secondsFormat = formatter(if (is24Hour) "Hms" else "hms", locale)

    fun date(value: LocalDateTime): String = dateFormat.format(value.asUtcDate())

    fun shortDate(value: LocalDateTime): String = shortDateFormat.format(value.asUtcDate())

    fun time(value: LocalDateTime, exact: Boolean = false): String =
        (if (exact && value.second != 0) secondsFormat else timeFormat).format(value.asUtcDate())

    fun alarmTime(value: LocalDateTime): String = alarmFormat.format(value.asUtcDate())

    fun heroTime(value: LocalDateTime, exact: Boolean = false): AnnotatedString {
        // Keep ICU's locale-specific field order and spacing, including prefixes.
        val period = FieldPosition(IcuDateFormat.Field.AM_PM)
        val formatter = if (exact && value.second != 0) secondsFormat else timeFormat
        val rendered = formatter.format(value.asUtcDate(), StringBuffer(), period).toString()
        return buildAnnotatedString {
            append(rendered)
            if (period.endIndex > period.beginIndex) {
                addStyle(SpanStyle(fontSize = 0.25.em), period.beginIndex, period.endIndex)
            }
        }
    }

    private fun LocalDateTime.asUtcDate(): Date = Date.from(toInstant(ZoneOffset.UTC))

    private fun formatter(skeleton: String, locale: Locale) =
        IcuDateFormat.getInstanceForSkeleton(skeleton, locale).apply {
            // The caller already resolved the wall time using platform zone rules.
            timeZone = TimeZone.getTimeZone("UTC")
        }
}

internal fun zoneName(id: String): String = id.substringAfterLast('/').replace('_', ' ')

internal fun zoneOrder(locale: Locale): Comparator<String> {
    val collator = Collator.getInstance(locale)
    return compareBy<String, String>(collator, ::zoneName).thenBy { it }
}

internal fun offsetLabel(offset: ZoneOffset): String = if (offset == ZoneOffset.UTC) "UTC" else "UTC${offset.id}"

internal fun TextStyle.numeric(): TextStyle = copy(fontFeatureSettings = "tnum")
