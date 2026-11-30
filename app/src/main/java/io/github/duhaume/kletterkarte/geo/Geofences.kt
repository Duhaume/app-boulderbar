package io.github.duhaume.kletterkarte.geo

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import io.github.duhaume.kletterkarte.core.Calc
import io.github.duhaume.kletterkarte.core.Gyms
import io.github.duhaume.kletterkarte.data.Repo
import io.github.duhaume.kletterkarte.notify.Notifications

object Geofences {
    private const val TAG = "Geofences"

    fun hasForeground(ctx: Context) = granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasBackground(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            granted(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    private fun granted(ctx: Context, perm: String) =
        ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        0,
        Intent(ctx, GeofenceReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    /** (Ré)enregistre les zones des salles selon les réglages courants. */
    @SuppressLint("MissingPermission")
    fun sync(ctx: Context) {
        val client = LocationServices.getGeofencingClient(ctx)
        val pi = pendingIntent(ctx)
        client.removeGeofences(pi)
        val s = Repo.get(ctx).settings.value
        if (!s.autoCount || !hasForeground(ctx) || !hasBackground(ctx)) return

        val fences = Gyms.all.map { gym ->
            val (lat, lon, radius) = Calc.coords(s, gym)
            Geofence.Builder()
                .setRequestId(gym.id)
                .setCircularRegion(lat, lon, radius.toFloat())
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                .build()
        }
        val request = GeofencingRequest.Builder()
            .setInitialTrigger(0) // pas de séance comptée si on est déjà dans la salle à l'activation
            .addGeofences(fences)
            .build()
        client.addGeofences(request, pi)
            .addOnFailureListener { Log.w(TAG, "addGeofences failed", it) }
    }
}

/** Réveillé par Android à l'entrée dans une salle. */
class GeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError() || event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_ENTER) return
        val gymId = event.triggeringGeofences?.firstOrNull()?.requestId
        val visit = Repo.get(context).addVisit(gymId, auto = true) ?: return
        Notifications.visitCounted(context, visit)
    }
}

/** Les zones et le rappel d'expiration ne survivent pas à un redémarrage : on les remet. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Geofences.sync(context)
                Notifications.scheduleExpiry(context)
            }
        }
    }
}
