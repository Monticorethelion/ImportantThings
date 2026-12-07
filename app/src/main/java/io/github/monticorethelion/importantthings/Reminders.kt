package io.github.monticorethelion.importantthings

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Local "it's back" notifications for put-away items on *your own* list.
 * Each phone schedules reminders for its owner's items whenever the list syncs.
 */
object Reminders {
    const val CHANNEL = "put_away"
    private const val PREFS = "reminders"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL, "Put-away items coming back", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Tells you when something you put away is back on your list" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Makes the scheduled reminders match the list: one per item that is put away. */
    fun sync(context: Context, items: List<Item>) {
        val wm = WorkManager.getInstance(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val wanted = items.filter { it.isPutAway(now) }
            .associate { it.id to it }
        val scheduled = prefs.all.mapValues { it.value as? Long ?: 0L }

        prefs.edit {
            for (id in scheduled.keys - wanted.keys) {
                wm.cancelUniqueWork(workName(id))
                remove(id)
            }
            for ((id, item) in wanted) {
                val at = item.putAwayUntil!!.toDate().time
                if (scheduled[id] == at) continue
                val request = OneTimeWorkRequestBuilder<PutAwayWorker>()
                    .setInitialDelay(at - now, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("id" to id, "text" to item.text))
                    .build()
                wm.enqueueUniqueWork(workName(id), ExistingWorkPolicy.REPLACE, request)
                putLong(id, at)
            }
        }
    }

    private fun workName(id: String) = "putaway-$id"
}

class PutAwayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val text = inputData.getString("text") ?: return Result.success()
        val id = inputData.getString("id") ?: ""
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(ctx, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Back on your list")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(id.hashCode(), notification)
        return Result.success()
    }
}
