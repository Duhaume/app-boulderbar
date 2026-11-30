package io.github.duhaume.kletterkarte.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import io.github.duhaume.kletterkarte.R
import io.github.duhaume.kletterkarte.core.Calc
import io.github.duhaume.kletterkarte.core.Gyms
import io.github.duhaume.kletterkarte.core.Visit
import io.github.duhaume.kletterkarte.data.Repo
import io.github.duhaume.kletterkarte.ui.MainActivity
import io.github.duhaume.kletterkarte.ui.formatEuro
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object Notifications {
    private const val CH_VISITS = "visits"
    private const val CH_CARD = "card"
    private const val WORK_EXPIRY = "expiry"

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_VISITS, ctx.getString(R.string.channel_visits), NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CARD, ctx.getString(R.string.channel_card), NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun canPost(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun post(ctx: Context, channel: String, id: Int, title: String, text: String) {
        createChannels(ctx)
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    fun visitCounted(ctx: Context, visit: Visit) {
        val gym = Gyms[visit.gymId]?.name ?: ""
        post(
            ctx, CH_VISITS, 1,
            ctx.getString(R.string.notif_visit_title, gym),
            ctx.getString(R.string.notif_visit_text, formatEuro(visit.price)),
        )
    }

    fun cardExpired(ctx: Context) =
        post(ctx, CH_CARD, 2, ctx.getString(R.string.notif_expired_title), ctx.getString(R.string.notif_expired_text))

    /** Planifie la notification le jour de fin de l'abonnement, à l'heure choisie. */
    fun scheduleExpiry(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        val s = Repo.get(ctx).settings.value
        val end: LocalDate? = Calc.cardEnd(s)
        val at = end?.atTime(s.notifyTime)
        if (at == null || at.isBefore(LocalDateTime.now())) {
            wm.cancelUniqueWork(WORK_EXPIRY)
            return
        }
        val delay = Duration.between(LocalDateTime.now(), at).toMillis()
        wm.enqueueUniqueWork(
            WORK_EXPIRY,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ExpiryWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build(),
        )
    }
}

class ExpiryWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Notifications.cardExpired(applicationContext)
        return Result.success()
    }
}
