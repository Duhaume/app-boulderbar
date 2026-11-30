package io.github.duhaume.kletterkarte.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.duhaume.kletterkarte.R
import io.github.duhaume.kletterkarte.core.Calc
import io.github.duhaume.kletterkarte.core.Category
import io.github.duhaume.kletterkarte.core.Duration
import io.github.duhaume.kletterkarte.core.Gyms
import io.github.duhaume.kletterkarte.core.Prices
import io.github.duhaume.kletterkarte.core.Region
import io.github.duhaume.kletterkarte.geo.Geofences
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val permissionsOk by vm.permissionsOk.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var showBgDialog by remember { mutableStateOf(false) }

    // --- Permissions : notifications, puis localisation, puis localisation en arrière-plan
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.onResume()
    }
    val fgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            if (Geofences.hasBackground(ctx)) vm.onResume() else showBgDialog = true
        }
    }
    fun requestLocation() {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Geofences.hasForeground(ctx)) {
            if (!Geofences.hasBackground(ctx)) showBgDialog = true
        } else {
            fgLauncher.launch(perms.toTypedArray())
        }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(s.duration) {
        if (s.duration != Duration.NONE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // --- Salles affichées
        SectionCard(stringResource(R.string.s_gyms)) {
            Gyms.all.forEach { gym ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        vm.update { it.copy(trackedGyms = it.trackedGyms.toggle(gym.id)) }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = gym.id in s.trackedGyms, onCheckedChange = null)
                    Text(gym.name, Modifier.padding(start = 8.dp))
                }
            }
        }

        // --- Tarif de la séance
        SectionCard(stringResource(R.string.s_prices)) {
            Label(stringResource(R.string.s_region))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Region.entries.forEach { r ->
                    FilterChip(
                        selected = s.region == r,
                        onClick = { vm.update { it.copy(region = r) } },
                        label = { Text(stringResource(regionLabel(r))) },
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { c ->
                    FilterChip(
                        selected = s.category == c,
                        onClick = { vm.update { it.copy(category = c) } },
                        label = { Text(stringResource(categoryLabel(c))) },
                    )
                }
            }
            val (offNormal, offHappy) = Calc.officialSingle(s)
            key(s.region, s.category) {
                NumberField(
                    stringResource(R.string.price_normal), s.priceNormal,
                    { v -> vm.update { it.copy(priceNormal = v) } },
                    placeholder = stringResource(R.string.official_hint, formatEuro(offNormal)),
                )
                NumberField(
                    stringResource(R.string.price_happy), s.priceHappy,
                    { v -> vm.update { it.copy(priceHappy = v) } },
                    placeholder = stringResource(R.string.official_hint, formatEuro(offHappy)),
                )
            }
            ValueRow(stringResource(R.string.happy_until), formatTime(s.happyUntil)) {
                pickTime(ctx, s.happyUntil) { t -> vm.update { it.copy(happyUntil = t) } }
            }
        }

        // --- Abonnement
        SectionCard(stringResource(R.string.s_card)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Duration.entries.forEach { d ->
                    val official = Prices.abo.getValue(s.region).getValue(s.category)[d]
                    if (d in setOf(Duration.NONE, Duration.CUSTOM) || official != null) {
                        FilterChip(
                            selected = s.duration == d,
                            onClick = { vm.update { it.copy(duration = d) } },
                            label = {
                                Text(stringResource(durationLabel(d)) + (official?.let { " · ${it.toInt()} €" } ?: ""))
                            },
                        )
                    }
                }
            }
            if (s.duration != Duration.NONE) {
                ValueRow(stringResource(R.string.card_start), s.cardStart?.let(::formatDate) ?: stringResource(R.string.not_set)) {
                    pickDate(ctx, s.cardStart) { d -> vm.update { it.copy(cardStart = d) } }
                }
                ValueRow(
                    stringResource(R.string.card_end),
                    Calc.cardEnd(s)?.let(::formatDate) ?: stringResource(R.string.not_set),
                ) {
                    pickDate(ctx, Calc.cardEnd(s) ?: s.cardStart) { d -> vm.update { it.copy(cardEnd = d) } }
                }
                if (s.cardEnd != null && s.duration != Duration.CUSTOM) {
                    TextButton(onClick = { vm.update { it.copy(cardEnd = null) } }) {
                        Text(stringResource(R.string.end_auto))
                    }
                }
                key(s.region, s.category, s.duration) {
                    NumberField(
                        stringResource(R.string.card_price), s.cardPrice,
                        { v -> vm.update { it.copy(cardPrice = v) } },
                        placeholder = Calc.officialCardPrice(s)?.let { stringResource(R.string.official_hint, formatEuro(it)) },
                    )
                }
                ValueRow(stringResource(R.string.notify_time), formatTime(s.notifyTime)) {
                    pickTime(ctx, s.notifyTime) { t -> vm.update { it.copy(notifyTime = t) } }
                }
            }
        }

        // --- Comptage automatique
        SectionCard(stringResource(R.string.s_auto)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_desc), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = s.autoCount,
                    onCheckedChange = { on ->
                        vm.update { it.copy(autoCount = on) }
                        if (on) requestLocation()
                    },
                )
            }
            if (s.autoCount) {
                if (!permissionsOk) {
                    TextButton(onClick = { requestLocation() }) { Text(stringResource(R.string.perm_missing)) }
                }
                NumberField(
                    stringResource(R.string.radius), s.radius.toDouble(),
                    { v -> v?.let { r -> vm.update { it.copy(radius = r.toInt().coerceIn(50, 1000)) } } },
                    decimals = false,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.one_per_day), Modifier.weight(1f))
                    Switch(checked = s.onePerDay, onCheckedChange = { on -> vm.update { it.copy(onePerDay = on) } })
                }
            }
        }

        // --- Coordonnées des salles
        if (s.autoCount) {
            SectionCard(stringResource(R.string.s_coords)) {
                Text(stringResource(R.string.coords_hint), style = MaterialTheme.typography.bodySmall)
                Gyms.all.forEach { gym ->
                    val (lat, lon, r) = Calc.coords(s, gym)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(gym.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        String.format(Locale.ROOT, "%.5f, %.5f · %d m", lat, lon, r) +
                            if (gym.id in s.overrides) " ✎" else "",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            vm.setGymToCurrentLocation(gym.id) {
                                Toast.makeText(ctx, R.string.location_failed, Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(stringResource(R.string.use_my_location)) }
                        if (gym.id in s.overrides) {
                            TextButton(onClick = { vm.resetGym(gym.id) }) { Text(stringResource(R.string.reset)) }
                        }
                    }
                }
            }
        }

        // --- À propos
        SectionCard(stringResource(R.string.s_about)) {
            Text(stringResource(R.string.about_text, Prices.AS_OF), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showBgDialog) {
        AlertDialog(
            onDismissRequest = { showBgDialog = false },
            title = { Text(stringResource(R.string.perm_bg_title)) },
            text = { Text(stringResource(R.string.perm_bg_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showBgDialog = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showBgDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.primary)
    }
}

private fun regionLabel(r: Region) = when (r) {
    Region.WIEN -> R.string.region_wien
    Region.WEST -> R.string.region_west
}

private fun categoryLabel(c: Category) = when (c) {
    Category.ADULT -> R.string.cat_adult
    Category.STUDENT -> R.string.cat_student
    Category.YOUTH -> R.string.cat_youth
    Category.CHILD -> R.string.cat_child
}

private fun durationLabel(d: Duration) = when (d) {
    Duration.NONE -> R.string.dur_none
    Duration.M1 -> R.string.dur_m1
    Duration.M3 -> R.string.dur_m3
    Duration.M6 -> R.string.dur_m6
    Duration.M12 -> R.string.dur_m12
    Duration.TICKET -> R.string.dur_ticket
    Duration.CUSTOM -> R.string.dur_custom
}
