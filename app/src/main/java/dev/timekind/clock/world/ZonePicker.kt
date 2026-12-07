package dev.timekind.clock.world

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.timekind.clock.R
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ZonePicker(
    title: String,
    excluded: Set<String>,
    selected: String?,
    onPick: (String) -> Unit,
    onClear: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val zones = remember(locale) { ZoneId.getAvailableZoneIds().sortedWith(zoneOrder(locale)) }
    val matches = remember(query, zones, excluded) {
        val terms = query.trim().split(Regex("[\\s/_]+")).filter(String::isNotBlank)
        zones.filter { id ->
            id !in excluded && terms.all { term -> id.contains(term, ignoreCase = true) }
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(query) {
        if (matches.isNotEmpty()) listState.scrollToItem(0)
    }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun finish(action: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            try {
                sheetState.hide()
                action()
            } finally {
                closing = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        val colors = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxHeight(0.96f).padding(horizontal = 16.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(onClick = { finish(onDismiss) }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.solar_back), contentDescription = "Back")
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Place or time zone") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (onClear != null) {
                TextButton(onClick = { finish(onClear) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Clear Home")
                }
            }
            if (matches.isEmpty()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isBlank()) "All zones added" else "No matching zones",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().selectableGroup(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    itemsIndexed(matches, key = { _, id -> id }) { index, id ->
                        val isSelected = id == selected
                        Surface(
                            color = if (isSelected) colors.secondaryContainer else colors.surfaceContainer,
                            contentColor = if (isSelected) colors.onSecondaryContainer else colors.onSurface,
                            shape = groupShape(index, matches.size),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.RadioButton,
                                        onClick = { finish { onPick(id) } }
                                    )
                                    .heightIn(min = 58.dp)
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(zoneName(id), style = MaterialTheme.typography.titleMedium)
                                    if (id != zoneName(id)) {
                                        Text(
                                            id,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isSelected) RadioButton(selected = true, onClick = null)
                            }
                        }
                    }
                }
            }
        }
    }
}