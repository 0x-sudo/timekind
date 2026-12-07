package dev.timekind.clock

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.timekind.clock.world.ClockFormats
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class SettingsPage(val title: String, val icon: Int) {
    Root("Settings", R.drawable.solar_settings),
    Appearance("Appearance", R.drawable.solar_palette),
    Feedback("Sound & haptics", R.drawable.solar_sound),
    Credits("Credits", R.drawable.solar_document)
}

private enum class AssetLicense(val title: String, val attribution: String, val file: String) {
    Font("Google Sans Flex", "SIL Open Font License", "Google-Sans-Flex-OFL.txt"),
    Icons("Solar Bold Duotone", "480 Design · CC BY 4.0", "Solar-Icons.txt")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimekindSettings(onClose: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.Root) }
    var license by rememberSaveable { mutableStateOf<AssetLicense?>(null) }
    val feedback = LocalTimekindFeedback.current
    val back = {
        when {
            license != null -> license = null
            page != SettingsPage.Root -> page = SettingsPage.Root
            else -> onClose()
        }
    }
    BackHandler(onBack = back)
    key(page, license) {
        val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        Scaffold(
            modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                LargeFlexibleTopAppBar(
                    title = {
                        Text(
                            license?.title ?: page.title,
                            modifier = Modifier.semantics { heading() },
                            style = LocalTextStyle.current.copy(
                                fontFamily = MaterialTheme.typography.displaySmallEmphasized.fontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    },
                    navigationIcon = {
                        FilledTonalIconButton(
                            onClick = back,
                            modifier = Modifier.padding(start = 8.dp).size(48.dp)
                        ) {
                            Icon(painterResource(R.drawable.solar_back), contentDescription = "Back")
                        }
                    },
                    scrollBehavior = scroll
                )
            }
        ) { insets ->
            Box(
                Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (page) {
                        SettingsPage.Root -> SettingsLinks { destination ->
                            feedback.tick()
                            page = destination
                        }
                        SettingsPage.Appearance -> AppearanceChoices()
                        SettingsPage.Feedback -> FeedbackChoices()
                        SettingsPage.Credits -> {
                            val selected = license
                            if (selected == null) {
                                AssetCredits { license = it }
                            } else {
                                LicenseText(selected)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsLinks(onOpen: (SettingsPage) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SettingsLink(
            SettingsPage.Appearance,
            RoundedCornerShape(28.dp, 28.dp, 8.dp, 8.dp)
        ) { onOpen(SettingsPage.Appearance) }
        SettingsLink(
            SettingsPage.Feedback,
            RoundedCornerShape(8.dp)
        ) { onOpen(SettingsPage.Feedback) }
        SettingsLink(
            SettingsPage.Credits,
            RoundedCornerShape(8.dp, 8.dp, 28.dp, 28.dp)
        ) { onOpen(SettingsPage.Credits) }
    }
}

@Composable
private fun SettingsLink(page: SettingsPage, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(page.icon), null, Modifier.size(22.dp))
                }
            }
            Text(
                page.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Icon(painterResource(R.drawable.solar_next), null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun AssetCredits(onOpen: (AssetLicense) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        AssetLicense.entries.forEach { license ->
            Surface(
                onClick = { onOpen(license) },
                modifier = Modifier.fillMaxWidth(),
                shape = if (license == AssetLicense.Font) {
                    RoundedCornerShape(28.dp, 28.dp, 8.dp, 8.dp)
                } else {
                    RoundedCornerShape(8.dp, 8.dp, 28.dp, 28.dp)
                },
                color = colors.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(license.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            license.attribution,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Text("License", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenseText(license: AssetLicense) {
    val assets = LocalContext.current.assets
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(assets, license) {
        text = withContext(Dispatchers.IO) {
            try {
                assets.open("licenses/${license.file}").bufferedReader().use { it.readText() }
            } catch (_: IOException) {
                "License unavailable"
            }
        }
    }
    text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) } ?: LoadingIndicator()
}

@Composable
internal fun AppearanceChoices() {
    val appearance = LocalTimekindAppearance.current
    val feedback = LocalTimekindFeedback.current
    val colors = MaterialTheme.colorScheme
    val useSystemPalette = appearance.palette == TimekindPalette.System
    val colorful = useSystemPalette && appearance.colorfulFaces

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppearanceSample()
        ChoiceGroup("Palette", TimekindPalette.entries, appearance.palette, { it.label }) { palette ->
            appearance.onChange(palette)
            feedback.tick()
        }
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .toggleable(value = colorful, enabled = useSystemPalette, role = Role.Switch) { enabled ->
                        appearance.onColorfulFacesChange(enabled)
                        feedback.toggle(enabled)
                    }
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Colorful instruments", style = MaterialTheme.typography.titleSmallEmphasized)
                    if (!useSystemPalette) {
                        Text(
                            "Available with System",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Switch(checked = colorful, onCheckedChange = null, enabled = useSystemPalette)
            }
        }
    }
}

@Composable
private fun AppearanceSample() {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(context)
    val localTime = remember { LocalDateTime.now() }
    val time = remember(locale, is24Hour) { ClockFormats(locale, is24Hour).heroTime(localTime) }
    val colors = MaterialTheme.colorScheme
    val (face, ink) = instrumentFace(InstrumentTone.Day, colors.primaryContainer, colors.onPrimaryContainer)
    Surface(
        color = face,
        contentColor = ink,
        shape = RoundedCornerShape(28.dp, 28.dp, 8.dp, 8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 16.dp, vertical = 22.dp)) {
            val size = ((maxWidth.value + 32) * 0.16f).coerceIn(42f, 68f).sp
            Text(
                time,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.displayLarge.instrumentDigits(size)
                    .copy(letterSpacing = (-0.045).em, textAlign = TextAlign.Center),
            )
        }
    }
}

@Composable
internal fun FeedbackChoices() {
    val feedback = LocalTimekindFeedback.current
    val loaded by FeedbackSettings.values.collectAsState()
    val values = loaded ?: return
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChoiceGroup("Haptics", HapticLevel.entries, values.haptics, { it.label }) { level ->
            FeedbackSettings.setHaptics(level)
            feedback.toggle(on = true)
        }
        ChoiceGroup("Sounds", SoundMode.entries, values.sounds, { it.label }) { mode ->
            FeedbackSettings.setSounds(mode)
            if (mode != SoundMode.Off) feedback.confirm()
        }
    }
}

@Composable
private fun <T> ChoiceGroup(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth.value / LocalDensity.current.fontScale >= 240f) {
                Row(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    options.forEachIndexed { index, option ->
                        val checked = option == selected
                        Surface(
                            selected = checked,
                            onClick = { if (!checked) onSelect(option) },
                            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                            shape = when (index) {
                                0 -> RoundedCornerShape(24.dp, 8.dp, 8.dp, 24.dp)
                                options.lastIndex -> RoundedCornerShape(8.dp, 24.dp, 24.dp, 8.dp)
                                else -> RoundedCornerShape(8.dp)
                            },
                            color = if (checked) colors.onPrimaryContainer else colors.secondaryContainer,
                            contentColor = if (checked) colors.primaryContainer else colors.onSecondaryContainer,
                        ) {
                            Box(
                                modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label(option),
                                    style = if (checked) MaterialTheme.typography.labelLargeEmphasized
                                    else MaterialTheme.typography.labelLarge,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.selectableGroup()) {
                    options.forEach { option ->
                        val checked = option == selected
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .selectable(checked, role = Role.RadioButton) { if (!checked) onSelect(option) }
                                .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = checked, onClick = null)
                            Text(label(option), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
