package io.github.monticorethelion.importantthings

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object Notify {
    const val PUT_AWAY_CHANNEL = "put_away"
    const val DIGEST_CHANNEL = "reminders"
    const val DIGEST_ID = 1

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(PUT_AWAY_CHANNEL, "Put-away items coming back", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "When something you put away is back on your list" }
        )
        nm.createNotificationChannel(
            NotificationChannel(DIGEST_CHANNEL, "Reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Your daily, weekly or monthly reminder about the items you belled" }
        )
    }

    fun openAppIntent(context: Context, tab: String? = null): PendingIntent = PendingIntent.getActivity(
        context, tab.hashCode(),
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (tab != null) putExtra(MainActivity.EXTRA_TAB, tab) },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    fun post(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

/**
 * "It's back" notifications for put-away items on *your own* list.
 * Each phone schedules them for its owner's items whenever the list syncs.
 */
object PutAwayAlerts {
    private const val PREFS = "reminders"

    fun sync(context: Context, items: List<Item>) {
        val wm = WorkManager.getInstance(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val wanted = items.filter { it.isPutAway(now) }.associateBy { it.id }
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
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val text = inputData.getString("text") ?: return Result.success()
        val id = inputData.getString("id") ?: ""
        val notification = NotificationCompat.Builder(ctx, Notify.PUT_AWAY_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Back on your list")
            .setContentText(text)
            .setContentIntent(Notify.openAppIntent(ctx))
            .setAutoCancel(true)
            .build()
        Notify.post(ctx, id.hashCode(), notification)
        return Result.success()
    }
}

/** The next time a reminder with this schedule goes off, after [now]. */
fun Schedule.nextAfter(now: ZonedDateTime): ZonedDateTime? {
    val zone = now.zone
    val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    val today = now.toLocalDate()
    return when (repeat) {
        Repeat.OFF -> null
        Repeat.DAILY -> (0L..1L).map { today.plusDays(it).atTime(time).atZone(zone) }.first { it.isAfter(now) }
        Repeat.WEEKLY -> (0L..7L).map { today.plusDays(it) }
            .filter { it.dayOfWeek.value == dayOfWeek }
            .map { it.atTime(time).atZone(zone) }
            .first { it.isAfter(now) }
        Repeat.MONTHLY -> (0L..2L).map { YearMonth.from(today).plusMonths(it) }
            .map { it.atDay(dayOfMonth.coerceIn(1, it.lengthOfMonth())).atTime(time).atZone(zone) }
            .first { it.isAfter(now) }
    }
}

/**
 * Your reminder: one notification on your schedule listing every item you
 * belled (on either list) and what has happened to it.
 */
object Digest {
    private const val PREFS = "digest"
    private const val WORK = "digest"

    /** Makes the scheduled reminder match [schedule]. */
    fun sync(context: Context, schedule: Schedule) =
        schedule(context, schedule, ZonedDateTime.now(), ExistingWorkPolicy.REPLACE, force = false)

    fun schedule(
        context: Context, schedule: Schedule, after: ZonedDateTime,
        policy: ExistingWorkPolicy, force: Boolean,
    ) {
        val wm = WorkManager.getInstance(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = schedule.nextAfter(after)?.toInstant()?.toEpochMilli()
        if (next == null) {
            wm.cancelUniqueWork(WORK)
            prefs.edit { remove("at") }
            return
        }
        if (!force && prefs.getLong("at", 0L) == next) return
        val request = OneTimeWorkRequestBuilder<DigestWorker>()
            .setInitialDelay(next - System.currentTimeMillis(), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(WORK, policy, request)
        prefs.edit { putLong("at", next) }
    }
}

class DigestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        const val PREVIEW = "preview"
    }

    override suspend fun doWork(): Result {
        val preview = inputData.getBoolean(PREVIEW, false)
        val ctx = applicationContext
        val me = Firebase.auth.currentUser?.email?.lowercase() ?: return Result.success()
        val repo = Repo()
        val profile = try {
            val allowed = repo.getAllowed()
            if (me !in allowed) return Result.success()
            val lists = allowed.associateWith { repo.getItems(it) }
            val names = allowed.associateWith { repo.getProfile(it).name ?: it.substringBefore("@") }
            val now = System.currentTimeMillis()
            val lines = lists.values.flatten().filter { me in it.watchers }.map { item ->
                val pos = positionOf(item, lists[item.owner].orEmpty(), now)
                "${item.text}: ${statusLine(item, now, me, { names[it] ?: it.substringBefore("@") }, pos)}"
            }.toMutableList()
            if (lines.isEmpty() && preview) {
                lines += "Nothing belled yet: tap the bell on an item to include it."
            }
            if (lines.isNotEmpty()) {
                val style = NotificationCompat.InboxStyle()
                lines.take(7).forEach { style.addLine(it) }
                if (lines.size > 7) style.setSummaryText("+${lines.size - 7} more")
                val notification = NotificationCompat.Builder(ctx, Notify.DIGEST_CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(if (lines.size == 1) "Reminder" else "Reminders (${lines.size})")
                    .setContentText(lines.first())
                    .setStyle(style)
                    .setContentIntent(Notify.openAppIntent(ctx, MainActivity.TAB_REMINDERS))
                    .setAutoCancel(true)
                    .build()
                Notify.post(ctx, Notify.DIGEST_ID, notification)
            }
            if (preview) return Result.success()
            repo.getProfile(me)
        } catch (e: Exception) {
            if (runAttemptCount < 3) return Result.retry()
            null
        }
        // Line up the next one. APPEND_OR_REPLACE because this work is still running.
        val schedule = profile?.schedule ?: return Result.success()
        Digest.schedule(
            ctx, schedule, ZonedDateTime.now(ZoneId.systemDefault()).plusMinutes(1),
            ExistingWorkPolicy.APPEND_OR_REPLACE, force = true,
        )
        return Result.success()
    }
}

/**
 * Every half hour (when online): refreshes the home-screen widget and
 * re-checks put-away alerts and the reminder schedule, so changes made on the
 * other phone are picked up without opening the app.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val me = Firebase.auth.currentUser?.email?.lowercase() ?: return Result.success()
        val repo = Repo()
        return try {
            val allowed = repo.getAllowed()
            if (me !in allowed) return Result.success()
            val partner = allowed.firstOrNull { it != me }
            val mine = repo.getItems(me)
            val myProfile = repo.getProfile(me)
            PutAwayAlerts.sync(ctx, mine)
            Digest.sync(ctx, myProfile.schedule)
            val sections = buildList {
                add(WidgetSection(LIST_ME, myProfile.name ?: me.substringBefore("@"), myProfile.color, mine))
                if (partner != null) {
                    val p = repo.getProfile(partner)
                    add(WidgetSection(LIST_PARTNER, p.name ?: partner.substringBefore("@"), p.color, repo.getItems(partner)))
                }
            }
            ListsWidget.update(ctx, sections)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun start(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

/** "Send me one now" on the Reminders tab: the same notification, right away. */
object DigestPreview {
    fun sendNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<DigestWorker>()
            .setInputData(workDataOf(DigestWorker.PREVIEW to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
