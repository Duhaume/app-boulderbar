package io.github.duhaume.kletterkarte.ui

import android.annotation.SuppressLint
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import io.github.duhaume.kletterkarte.core.GymOverride
import io.github.duhaume.kletterkarte.core.Settings
import io.github.duhaume.kletterkarte.core.Visit
import io.github.duhaume.kletterkarte.data.CapacityApi
import io.github.duhaume.kletterkarte.data.Repo
import io.github.duhaume.kletterkarte.geo.Geofences
import io.github.duhaume.kletterkarte.notify.Notifications
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDateTime
import java.time.LocalTime

data class CapacityState(
    val loading: Boolean = false,
    val values: Map<String, Int> = emptyMap(),
    val updated: LocalTime? = null,
    val error: Boolean = false,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repo.get(app)
    val settings: StateFlow<Settings> = repo.settings
    val visits: StateFlow<List<Visit>> = repo.visits

    private val _capacity = MutableStateFlow(CapacityState())
    val capacity: StateFlow<CapacityState> = _capacity

    /** Horloge pour rafraîchir le prix actuel (Happy Hour). */
    private val _now = MutableStateFlow(LocalDateTime.now())
    val now: StateFlow<LocalDateTime> = _now

    private val _permissionsOk = MutableStateFlow(true)
    val permissionsOk: StateFlow<Boolean> = _permissionsOk

    init {
        viewModelScope.launch {
            while (true) {
                _now.value = LocalDateTime.now()
                delay(30_000)
            }
        }
        refreshCapacity()
    }

    fun onResume() {
        val ctx = getApplication<Application>()
        _permissionsOk.value = Geofences.hasForeground(ctx) && Geofences.hasBackground(ctx)
        Geofences.sync(ctx)
        Notifications.scheduleExpiry(ctx)
        _now.value = LocalDateTime.now()
    }

    fun refreshCapacity() {
        val ids = settings.value.trackedGyms
        _capacity.value = _capacity.value.copy(loading = true)
        viewModelScope.launch {
            _capacity.value = runCatching { CapacityApi.fetch(ids) }.fold(
                onSuccess = { CapacityState(values = it, updated = LocalTime.now().withNano(0)) },
                onFailure = { _capacity.value.copy(loading = false, error = true) },
            )
        }
    }

    fun update(transform: (Settings) -> Settings) {
        val before = settings.value.trackedGyms
        repo.updateSettings(transform)
        val ctx = getApplication<Application>()
        Geofences.sync(ctx)
        Notifications.scheduleExpiry(ctx)
        if (settings.value.trackedGyms != before) refreshCapacity()
    }

    fun addVisit() {
        repo.addVisit(null, auto = false)
    }

    fun deleteVisit(v: Visit) = repo.deleteVisit(v)

    /** Remplace les coordonnées d'une salle par la position actuelle. */
    @SuppressLint("MissingPermission")
    fun setGymToCurrentLocation(gymId: String, onError: () -> Unit) {
        val ctx = getApplication<Application>()
        if (!Geofences.hasForeground(ctx)) return onError()
        viewModelScope.launch {
            val loc = runCatching {
                LocationServices.getFusedLocationProviderClient(ctx)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .await()
            }.getOrNull()
            if (loc == null) {
                onError()
            } else {
                update { s ->
                    s.copy(overrides = s.overrides + (gymId to GymOverride(loc.latitude, loc.longitude, s.overrides[gymId]?.radius)))
                }
            }
        }
    }

    fun resetGym(gymId: String) = update { it.copy(overrides = it.overrides - gymId) }
}
