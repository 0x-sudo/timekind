package dev.timekind.clock.alarm

import android.icu.text.DateFormat
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.timekind.clock.InstrumentTone
import dev.timekind.clock.R
import dev.timekind.clock.TimekindTheme
import dev.timekind.clock.instrumentFace
import java.util.Date

class AlarmRingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_ALARM
        setContent {
            val ring by AlarmRingService.sessions.collectAsState()
            val session = ring
            LaunchedEffect(session) {
                if (session == null) finish()
            }
            TimekindTheme {
                val colors = MaterialTheme.colorScheme
                val (face, ink) = instrumentFace(
                    InstrumentTone.Alarm,
                    colors.primaryContainer,
                    colors.onPrimaryContainer,
                )
                Surface(Modifier.fillMaxSize(), color = face, contentColor = ink) {
                    if (session != null) {
                        BoxWithConstraints(
                            Modifier.fillMaxSize().safeDrawingPadding(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            val signalHeight = (maxHeight * 0.36f).coerceIn(88.dp, 280.dp)
                            val largeControls = maxHeight >= 360.dp
                            val locale = LocalLocale.current.platformLocale
                            val date = remember(session.epoch, locale) {
                                DateFormat.getInstanceForSkeleton("EEEMMMd", locale).format(Date(session.epoch))
                            }
                            Column(
                                Modifier.widthIn(max = 560.dp).fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Column(
                                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        stringResource(R.string.app_name),
                                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    WakeSignal(face, ink, Modifier.height(signalHeight))
                                    Column(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            "Alarm ringing",
                                            style = MaterialTheme.typography.titleMedium,
                                            textAlign = TextAlign.Center,
                                        )
                                        AlarmTimeReadout(session.epoch, size = 106.sp, textAlign = TextAlign.Center)
                                        Text(
                                            date,
                                            style = MaterialTheme.typography.bodyLarge,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                                Box(
                                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                                        .padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 12.dp),
                                ) {
                                    MaterialTheme(
                                        colorScheme = colors.copy(primary = ink, onPrimary = face),
                                    ) {
                                        AlarmRingControls(session, large = largeControls)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
