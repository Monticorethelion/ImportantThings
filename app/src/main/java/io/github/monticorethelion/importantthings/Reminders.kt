package io.github.monticorethelion.importantthings

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object Notify {
    // High-importance channels, so the notification pops up on screen instead of
    // only buzzing and sitting quietly in the shade. (A channel's importance
    // can't be raised after it exists, hence the new ids.)
    const val PUT_AWAY_CHANNEL = "put_away_alerts"
    const val DIGEST_CHANNEL = "reminder_alerts"
    const val TIMED_CHANNEL = "timed_reminders"
    const val DIGEST_ID = 1
    private val OLD_CHANNELS = listOf("put_away", "reminders")

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNELS.forEach { nm.deleteNotificationChannel(it) }
        nm.createNotificationChannel(
            NotificationChannel(PUT_AWAY_CHANNEL, "Put-away items coming back", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "When something you put away is back on your list" }
        )
        nm.createNotificationChannel(
            NotificationChannel(DIGEST_CHANNEL, "Check-ins", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Your daily, weekly or monthly notification about one item in your check-in" }
        )
        nm.createNotificationChannel(
            NotificationChannel(TIMED_CHANNEL, "Reminders at a set time", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "When you picked a time with an item's bell" }
        )
    }

    fun openAppIntent(context: Context, tab: String? = null): PendingIntent = PendingIntent.getActivity(
        context, tab.hashCode(),
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (tab != null) putExtra(MainActivity.EXTRA_TAB, tab) },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** False if notifications are blocked for this app, or just this kind of them, so nothing would show up. */
    fun allowed(context: Context, channel: String): Boolean {
        val nm = NotificationManagerCompat.from(context)
        // No channel yet means nobody has blocked it: they're made with the first notification.
        return nm.areNotificationsEnabled() &&
            nm.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** What this phone blocks, in words, or empty if everything can get through. */
    fun blocked(context: Context): List<String> = listOf(
        DIGEST_CHANNEL to "check-ins", TIMED_CHANNEL to "reminders", PUT_AWAY_CHANNEL to "put-away items coming back",
    ).filter { (channel, _) -> !allowed(context, channel) }.map { it.second }

    fun openSettings(context: Context) = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    @SuppressLint("MissingPermission")
    fun post(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        createChannels(context)
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

/**
 * Exact alarms. WorkManager delays work by minutes to hours when the phone is
 * idle (Samsung especially), so reminders use AlarmManager instead.
 */
object Alarms {
    const val ACTION_DIGEST = "io.github.monticorethelion.importantthings.DIGEST"
    const val ACTION_PUT_AWAY = "io.github.monticorethelion.importantthings.PUT_AWAY"
    const val ACTION_TIMED = "io.github.monticorethelion.importantthings.TIMED"

    fun intent(context: Context, action: String, data: Uri? = null): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, AlarmReceiver::class.java).setAction(action).setData(data),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun set(context: Context, at: Long, pending: PendingIntent) {
        RefreshWorker.changes++
        val am = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun cancel(context: Context, pending: PendingIntent) {
        RefreshWorker.changes++
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
    }

    /** Once, after updating from a version that used WorkManager for reminders. */
    fun migrate(context: Context) {
        val flags = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        if (flags.getBoolean("migrated", false)) return
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork("digest")
        val old = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        old.all.keys.forEach { wm.cancelUniqueWork("putaway-$it") }
        old.edit { clear() }
        context.getSharedPreferences("digest", Context.MODE_PRIVATE).edit { clear() }
        flags.edit { putBoolean("migrated", true) }
    }

    /** After a reboot or an update: alarms are gone, so set them again. */
    fun restore(context: Context) {
        migrate(context)
        Digest.restore(context)
        PutAwayAlerts.restore(context)
        TimedReminders.restore(context)
    }

    /** On sign-out: nothing of that account may ring on this phone any more. */
    fun clearAll(context: Context) {
        Digest.clear(context)
        PutAwayAlerts.clear(context)
        TimedReminders.clear(context)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Alarms.ACTION_DIGEST -> Digest.fire(context)
            Alarms.ACTION_PUT_AWAY -> intent.data?.lastPathSegment?.let {
                RefreshWorker.runOnce(context) // so the widget shows it again too
                ring(context, PutAwayAlerts, it)
            }
            Alarms.ACTION_TIMED -> intent.data?.lastPathSegment?.let { ring(context, TimedReminders, it) }
        }
    }

    /** Keeps the phone awake while [alerts] looks up whether the item is still to do. */
    private fun ring(context: Context, alerts: ItemAlerts, id: String) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                alerts.fire(context, id)
            } finally {
                result.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Notify.createChannels(context)
                Alarms.restore(context)
                RefreshWorker.runOnce(context)
            }
            Intent.ACTION_TIMEZONE_CHANGED -> Digest.zoneChanged(context)
            Intent.ACTION_TIME_CHANGED -> {
                // Alarms follow the clock by themselves, but WorkManager would wait for the time it saved.
                WorkManager.getInstance(context).cancelUniqueWork("refresh")
                RefreshWorker.start(context)
            }
        }
    }
}

/**
 * Notifications about single items, each at its own time.
 * Stored as id -> "time|text", so they can be set again after a reboot
 * without going online.
 */
open class ItemAlerts(
    private val prefsName: String,
    private val action: String,
    private val scheme: String,
    private val channel: String,
    private val title: String,
    /** The tab a tap on the notification opens. */
    private val tab: String,
) {
    private fun prefs(context: Context) = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private fun pending(context: Context, id: String) =
        Alarms.intent(context, action, Uri.parse("$scheme://item/" + Uri.encode(id)))

    private fun parse(value: Any?): Pair<Long, String>? {
        val parts = (value as? String)?.split("|", limit = 2) ?: return null
        return (parts[0].toLongOrNull() ?: return null) to parts.getOrElse(1) { "" }
    }

    /**
     * Makes the alarms match [wanted] (item -> time). [stillMatters] decides whether an
     * alert whose time came without the alarm going off should be shown now.
     */
    @Synchronized
    protected fun sync(context: Context, items: List<Item>, wanted: Map<Item, Long>, stillMatters: (Item) -> Boolean) {
        Alarms.migrate(context)
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        val wantedIds = wanted.keys.map { it.id }.toSet()

        // Already rang, but finished or deleted since: take the notification away too.
        val nm = context.getSystemService(NotificationManager::class.java)
        val showing = nm.activeNotifications.map { it.id }.toSet()
        items.filter { it.endedBy != null }.map { notificationId(it.id) }.filter { it in showing }.forEach { nm.cancel(it) }

        for ((id, value) in prefs.all) {
            if (id in wantedIds) continue
            val (at, text) = parse(value) ?: (0L to "")
            Alarms.cancel(context, pending(context, id))
            prefs.edit { remove(id) }
            // Its time came but the alarm never went off: tell them now.
            val item = items.firstOrNull { it.id == id }
            if (at in 1..now && item != null && stillMatters(item)) show(context, id, at, text)
        }
        for ((item, at) in wanted) {
            // Set even if it's unchanged: Android drops alarms when an app is force-stopped.
            Alarms.set(context, at, pending(context, item.id))
            prefs.edit { putString(item.id, "$at|${item.label}") }
        }
    }

    /** An alarm whose time has passed goes off right away. */
    @Synchronized
    fun restore(context: Context) {
        for ((id, value) in prefs(context).all) {
            val (at, _) = parse(value) ?: continue
            Alarms.set(context, at, pending(context, id))
        }
    }

    /**
     * The alarm went off. The other phone may have finished or deleted the item since the last
     * sync, so look first. If that can't be found out in time (e.g. offline), it rings.
     */
    suspend fun fire(context: Context, id: String, repo: Repo = Repo()) {
        val due = prefs(context).all[id] ?: return
        val ended = withTimeoutOrNull(LOOKUP_MS) { runCatching { hasEnded(repo, id) }.getOrDefault(false) } ?: false
        finish(context, id, due, ended)
    }

    /** Forgets the alert only now, so it isn't lost if the phone stops the app during the lookup. */
    @Synchronized
    private fun finish(context: Context, id: String, due: Any, ended: Boolean) {
        val prefs = prefs(context)
        // A sync during the lookup already dealt with it, or set it for another time.
        if (prefs.all[id] != due) return
        prefs.edit { remove(id) }
        val (at, text) = parse(due) ?: return
        if (!ended) show(context, id, at, text)
    }

    private suspend fun hasEnded(repo: Repo, id: String): Boolean = coroutineScope {
        repo.getAllowed().map { async { repo.getItems(it) } }.awaitAll().flatten().any { it.id == id && it.endedBy != null }
    }

    private fun notificationId(id: String) = "$scheme/$id".hashCode()

    /** On sign-out: this phone no longer belongs to that account. */
    @Synchronized
    open fun clear(context: Context) {
        val prefs = prefs(context)
        prefs.all.keys.forEach { Alarms.cancel(context, pending(context, it)) }
        prefs.edit { clear() }
    }

    protected open fun onShown(context: Context, id: String, at: Long) {}

    private fun show(context: Context, id: String, at: Long, text: String) {
        onShown(context, id, at)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(Notify.openAppIntent(context, tab))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        Notify.post(context, notificationId(id), notification)
    }

    private companion object {
        /** Android gives an alarm about 10 seconds, also with the network when the phone is idle. */
        const val LOOKUP_MS = 8_000L
    }
}

/**
 * "It's back" notifications for put-away items on *your own* list.
 * Each phone sets them for its owner's items whenever the list syncs.
 */
object PutAwayAlerts :
    ItemAlerts("putaway", Alarms.ACTION_PUT_AWAY, "putaway", Notify.PUT_AWAY_CHANNEL, "Back on your list", TAB_ME) {
    fun sync(context: Context, myItems: List<Item>) {
        val now = System.currentTimeMillis()
        val wanted = myItems.filter { it.isPutAway(now) && it.closedBy == null }.associateWith { it.putAwayUntil!!.toDate().time }
        sync(context, myItems, wanted) { it.isActive(now) && it.closedBy == null }
    }
}

/**
 * One-time reminders *you* set with the bell, on either list. They ring only
 * your phone. Pass the items of both lists: anything missing is cancelled.
 */
object TimedReminders :
    ItemAlerts("timed", Alarms.ACTION_TIMED, "remind", Notify.TIMED_CHANNEL, "Reminder", MainActivity.TAB_REMINDERS) {
    fun sync(context: Context, allItems: List<Item>, me: String) {
        val now = System.currentTimeMillis()
        val wanted = allItems.mapNotNull { item -> item.reminderFor(me, now)?.let { item to it } }.toMap()
        sync(context, allItems, wanted) { it.endedBy == null && me in it.remindAt }
    }

    /**
     * What rang on this phone in the last week: item id -> the time it was set for.
     * The time is negative if the phone blocked the notification.
     */
    private fun rung(context: Context) = context.getSharedPreferences("timed_rung", Context.MODE_PRIVATE)

    /** Goes up at each ring, so an open Reminders tab shows it right away. */
    private val rings = mutableIntStateOf(0)

    override fun onShown(context: Context, id: String, at: Long) {
        val rung = rung(context)
        val old = rung.all.filterValues { Math.abs(it as Long) < System.currentTimeMillis() - 7 * 86_400_000L }.keys
        rung.edit {
            old.forEach { remove(it) }
            putLong(id, if (canShow(context)) at else -at)
        }
        rings.intValue++
    }

    /** When [me]'s reminder about [item] rang on this phone, if that still shows under Reminders. */
    fun rangFor(context: Context, item: Item, me: String, now: Long): Long? {
        rings.intValue // read here, so the screen looks again after a ring
        return item.rangFor(me, now)?.takeIf { it == Math.abs(rung(context).getLong(item.id, 0L)) }
    }

    /** True if the phone blocked the notification, so [item]'s reminder came due without a sound. */
    fun wasBlocked(context: Context, item: Item): Boolean = rung(context).getLong(item.id, 0L) < 0

    private fun canShow(context: Context): Boolean {
        val nm = NotificationManagerCompat.from(context)
        return nm.areNotificationsEnabled() &&
            nm.getNotificationChannel(Notify.TIMED_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun clear(context: Context) {
        super.clear(context)
        rung(context).edit { clear() }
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
 * Your reminder: one check-in notification on your schedule about one of the
 * items you belled (on either list), taking turns between them.
 *
 * Prefs: "at" = when the alarm is set for, "schedule" = the schedule, so the
 * next one can be set the moment one goes off, even offline or after a reboot,
 * "rang" = the day the last one was for, "rangAt" = the moment it went off.
 */
object Digest {
    private const val PREFS = "digest"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun pending(context: Context) = Alarms.intent(context, Alarms.ACTION_DIGEST)

    private fun Schedule.encode() = "${repeat.name},$hour,$minute,$dayOfWeek,$dayOfMonth"
    private fun decode(s: String?): Schedule? {
        val p = s?.split(",")?.takeIf { it.size == 5 } ?: return null
        return Schedule(
            runCatching { Repeat.valueOf(p[0]) }.getOrDefault(Repeat.OFF),
            p[1].toIntOrNull() ?: 9, p[2].toIntOrNull() ?: 0, p[3].toIntOrNull() ?: 1, p[4].toIntOrNull() ?: 1,
        )
    }

    /**
     * The next time to ring after [now], but never a second one for the same day:
     * flying west or setting the clock back brings that time round again.
     */
    private fun next(context: Context, schedule: Schedule, now: ZonedDateTime): Long? {
        val next = schedule.nextAfter(now) ?: return null
        val again = next.toLocalDate().toEpochDay() == prefs(context).getLong("rang", -1L)
        return (if (again) schedule.nextAfter(next) else next)?.toInstant()?.toEpochMilli()
    }

    /** Makes the alarm match [schedule]. Never drops a reminder that is due. */
    @Synchronized
    fun sync(context: Context, schedule: Schedule) {
        Alarms.migrate(context)
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        var at = prefs.getLong("at", 0L)
        val changed = prefs.getString("schedule", null) != schedule.encode()
        // If the last one went off well after now, the clock was ahead, and that day gets its check-in after all.
        // Less than 3 hours is a small correction: the day did ring.
        val clockWasAhead = prefs.getLong("rangAt", 0L) > now + 3 * 3_600_000L
        prefs.edit {
            putString("schedule", schedule.encode())
            if (changed || clockWasAhead) remove("rang")
        }
        if (at > now && !changed && (schedule.repeat == Repeat.WEEKLY || schedule.repeat == Repeat.MONTHLY)) {
            // Flying east can jump over its hour. A day later is soon enough for a daily one, but here it's due now.
            // Zones are at most 26 hours apart, so the first time after that is the one the alarm was for.
            val here = schedule.nextAfter(Instant.ofEpochMilli(at).atZone(ZonedDateTime.now().zone).minusHours(26))
            if (here != null && here.toInstant().toEpochMilli() <= now) {
                at = here.toInstant().toEpochMilli()
                prefs.edit { putLong("at", at) }
            }
        }
        if (at in 1..now && !changed) {
            // It was due but hasn't gone off (or went off while we weren't looking).
            fire(context)
            return
        }
        val next = next(context, schedule, ZonedDateTime.now())
        if (next == null) {
            Alarms.cancel(context, pending(context))
            prefs.edit { remove("at") }
            return
        }
        // Set even if it's unchanged: Android drops alarms when an app is force-stopped.
        Alarms.set(context, next, pending(context))
        prefs.edit { putLong("at", next) }
    }

    /** The alarm is a moment, so in another time zone it has to move to the same hour there. */
    fun zoneChanged(context: Context) {
        val prefs = prefs(context)
        val schedule = decode(prefs.getString("schedule", null)) ?: return
        // If it's already due, it is on its way, and syncing would send it twice.
        if (prefs.getLong("at", 0L) > System.currentTimeMillis()) sync(context, schedule)
    }

    /** The alarm went off: send the reminder and set the next alarm. */
    @Synchronized
    fun fire(context: Context) {
        val prefs = prefs(context)
        val schedule = decode(prefs.getString("schedule", null))
        val now = ZonedDateTime.now()
        val due = minOf(Instant.ofEpochMilli(prefs.getLong("at", 0L)), now.toInstant())
        prefs.edit {
            putLong("rang", due.atZone(now.zone).toLocalDate().toEpochDay())
            putLong("rangAt", now.toInstant().toEpochMilli())
        }
        val next = schedule?.let { next(context, it, now.plusMinutes(1)) }
        if (next != null) {
            Alarms.set(context, next, pending(context))
            prefs.edit { putLong("at", next) }
        } else {
            prefs.edit { remove("at") }
        }
        if (schedule != null && schedule.repeat != Repeat.OFF) DigestWorker.runNow(context, preview = false)
    }

    @Synchronized
    fun clear(context: Context) {
        Alarms.cancel(context, pending(context))
        prefs(context).edit { clear() }
    }

    @Synchronized
    fun restore(context: Context) {
        val at = prefs(context).getLong("at", 0L)
        when {
            at == 0L -> Unit
            at <= System.currentTimeMillis() -> fire(context)
            else -> Alarms.set(context, at, pending(context))
        }
    }
}

class DigestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        const val PREVIEW = "preview"

        fun runNow(context: Context, preview: Boolean) {
            val request = OneTimeWorkRequestBuilder<DigestWorker>()
                .setInputData(workDataOf(PREVIEW to preview))
                .apply { if (Build.VERSION.SDK_INT >= 31) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST) }
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }

    override suspend fun doWork(): Result {
        val preview = inputData.getBoolean(PREVIEW, false)
        val ctx = applicationContext
        val me = Firebase.auth.currentUser?.email?.lowercase() ?: return Result.success()
        // Blocked: it wouldn't show, so don't use up an item's turn either.
        if (!Notify.allowed(ctx, Notify.DIGEST_CHANNEL)) return Result.success()
        val repo = Repo()
        return try {
            val allowed = repo.getAllowed()
            if (me !in allowed) return Result.success()
            val lists = allowed.associateWith { repo.getItems(it) }
            val names = allowed.associateWith { repo.getProfile(it).name ?: it.substringBefore("@") }
            val now = System.currentTimeMillis()
            val nameOf = { e: String -> names[e] ?: e.substringBefore("@") }
            val mine = lists.values.flatten().filter { me in it.watchers }
            val item = CheckIn.pick(ctx, mine)
            val (title, body) = if (item != null) {
                val pos = positionOf(item, lists[item.owner].orEmpty(), now)
                val msg = CheckIn.message(item, now, me, nameOf, statusLine(item, now, me, nameOf, pos))
                if (!preview) CheckIn.markShown(ctx, item, now) // trying it out doesn't use up a turn
                msg.title to msg.body
            } else if (preview) {
                "Nothing in your check-in yet" to "Tap the bell on an item and choose your regular check-in."
            } else {
                return Result.success()
            }
            val notification = NotificationCompat.Builder(ctx, Notify.DIGEST_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Check-in")
                .setContentText(title)
                .setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$body"))
                .setContentIntent(Notify.openAppIntent(ctx, MainActivity.TAB_REMINDERS))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .build()
            Notify.post(ctx, Notify.DIGEST_ID, notification)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

/**
 * Every half hour (when online): refreshes the home-screen widget and
 * re-checks put-away alerts, timed reminders and the check-in schedule, so changes made on the
 * other phone are picked up without opening the app.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    // Runs on [alarmWork], like the app's own alarm syncs, so none can slip in between checking [changes] and syncing.
    override suspend fun doWork(): Result = withContext(alarmWork) { refresh() }

    private suspend fun refresh(): Result {
        val ctx = applicationContext
        val seen = changes
        val seenWidget = ListsWidget.changes
        val me = Firebase.auth.currentUser?.email?.lowercase() ?: return Result.success()
        val repo = Repo()
        return try {
            val allowed = repo.getAllowed()
            if (me !in allowed) return Result.success()
            val partner = allowed.firstOrNull { it != me }
            val mine = repo.getItems(me)
            val theirs = partner?.let { repo.getItems(it) }.orEmpty()
            val myProfile = repo.getProfile(me)
            if (changes != seen) return Result.retry()
            PutAwayAlerts.sync(ctx, mine)
            TimedReminders.sync(ctx, mine + theirs, me)
            Digest.sync(ctx, myProfile.schedule)
            val sections = buildList {
                add(WidgetSection(LIST_ME, myProfile.name ?: me.substringBefore("@"), myProfile.color, mine))
                if (partner != null) {
                    val p = repo.getProfile(partner)
                    add(WidgetSection(LIST_PARTNER, p.name ?: partner.substringBefore("@"), p.color, theirs))
                }
            }
            withContext(Dispatchers.Main) {
                if (ListsWidget.changes != seenWidget) return@withContext Result.retry()
                ListsWidget.update(ctx, sections)
                Result.success()
            }
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        /**
         * Goes up whenever an alarm is set or cancelled. If it moved while a refresh
         * was reading, what was read may be older than what's set, so the refresh starts over.
         */
        @Volatile
        var changes = 0

        fun start(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun runOnce(context: Context) {
            val request = OneTimeWorkRequestBuilder<RefreshWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("refresh-once", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

/** "Send me one now" on the Reminders tab: the same notification, right away. */
object DigestPreview {
    fun sendNow(context: Context) = DigestWorker.runNow(context, preview = true)
}
