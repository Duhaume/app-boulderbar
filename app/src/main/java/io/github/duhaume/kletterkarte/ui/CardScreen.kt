package io.github.duhaume.kletterkarte.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.duhaume.kletterkarte.R
import io.github.duhaume.kletterkarte.core.Calc
import io.github.duhaume.kletterkarte.core.Duration
import io.github.duhaume.kletterkarte.core.Gyms
import io.github.duhaume.kletterkarte.core.Visit
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun CardScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val visits by vm.visits.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val sum = Calc.summary(settings, visits, now)
    var toDelete by remember { mutableStateOf<Visit?>(null) }

    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard(stringResource(R.string.now_price)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        formatEuro(sum.currentPrice),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (sum.happyHour) stringResource(R.string.happy_hour_until, formatTime(settings.happyUntil))
                        else stringResource(R.string.regular_price),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = vm::addVisit, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_visit))
                }
            }
        }

        item {
            SectionCard(stringResource(R.string.card_title)) {
                if (settings.duration == Duration.NONE) {
                    Text(stringResource(R.string.no_card), Modifier.padding(top = 8.dp))
                    Stat(stringResource(R.string.stat_visits), sum.visits.size.toString())
                    Stat(stringResource(R.string.stat_value), formatEuro(sum.accumulated))
                } else {
                    val start = sum.cardStart?.let(::formatDate) ?: "?"
                    val end = sum.cardEnd?.let(::formatDate) ?: "?"
                    Text(
                        stringResource(R.string.card_period, start, end) + " · " + formatEuro(sum.cardPrice),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    sum.daysLeft?.let {
                        Text(
                            if (it > 0) stringResource(R.string.days_left, it) else stringResource(R.string.expired),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.stat_return), Modifier.weight(1f))
                        Text("${sum.rendement} %", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { (sum.rendement / 100).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Stat(stringResource(R.string.stat_visits), sum.visits.size.toString())
                    Stat(stringResource(R.string.stat_value), formatEuro(sum.accumulated))
                    if (sum.remaining > 0) {
                        Stat(stringResource(R.string.stat_remaining), formatEuro(sum.remaining))
                    } else {
                        Stat(stringResource(R.string.stat_profit), formatEuro(-sum.remaining))
                    }
                    sum.costPerVisit?.let { Stat(stringResource(R.string.stat_cost_per_visit), formatEuro(it)) }
                }
            }
        }

        item {
            Text(
                stringResource(R.string.history),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (sum.visits.isEmpty()) Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodySmall)
        }
        items(sum.visits) { v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (v.auto) Icon(Icons.Filled.LocationOn, contentDescription = stringResource(R.string.auto_label))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(v.time.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)))
                    Gyms[v.gymId]?.let { Text(it.name, style = MaterialTheme.typography.bodySmall) }
                }
                Text(formatEuro(v.price))
                IconButton(onClick = { toDelete = v }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                }
            }
            HorizontalDivider()
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    toDelete?.let { v ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_visit_q)) },
            text = { Text(formatEuro(v.price)) },
            confirmButton = {
                TextButton(onClick = { vm.deleteVisit(v); toDelete = null }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
