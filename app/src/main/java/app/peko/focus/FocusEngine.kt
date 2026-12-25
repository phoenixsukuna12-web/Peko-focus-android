package app.peko.focus

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class FocusEngine(private val context: Context) {

    private val prefs = context.getSharedPreferences(
        "peko_focus_data",
        Context.MODE_PRIVATE
    )

    private val alarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        private const val KEY_PLAN = "plan"
        private const val KEY_INDEX = "index"
        private const val KEY_RUNNING = "running"
        private const val KEY_PAUSED = "paused"
        private const val KEY_END_AT = "end_at"
        private const val KEY_REMAINING = "remaining"
        private const val KEY_RESTORE_FILTER = "restore_filter"
        private const val KEY_OLD_FILTER = "old_filter"
    }

    fun hasDndPermission(): Boolean {
        return notificationManager.isNotificationPolicyAccessGranted
    }

    fun load(): Session {
        val planString = prefs.getString(KEY_PLAN, "") ?: ""

        val phases = planString.split(";")
            .filter { it.isNotBlank() }
            .mapNotNull {
                val parts = it.split(",")
                if (parts.size != 2) null
                else {
                    val duration = parts[0].toLongOrNull()
                    val isFocus = parts[1].toBooleanStrictOrNull()
                    if (duration != null && isFocus != null) {
                        Phase(duration, isFocus)
                    } else null
                }
            }

        return Session(
            phases = phases,
            index = prefs.getInt(KEY_INDEX, 0),
            running = prefs.getBoolean(KEY_RUNNING, false),
            paused = prefs.getBoolean(KEY_PAUSED, false),
            endAt = prefs.getLong(KEY_END_AT, 0L),
            remainingMs = prefs.getLong(KEY_REMAINING, 0L)
        )
    }

    private fun save(session: Session) {
        val planString = session.phases.joinToString(";") {
            "${it.durationMs},${it.isFocus}"
        }

        prefs.edit()
            .putString(KEY_PLAN, planString)
            .putInt(KEY_INDEX, session.index)
            .putBoolean(KEY_RUNNING, session.running)
            .putBoolean(KEY_PAUSED, session.paused)
            .putLong(KEY_END_AT, session.endAt)
            .putLong(KEY_REMAINING, session.remainingMs)
            .apply()
    }

    fun start(plan: List<Phase>) {
        if (plan.isEmpty()) return

        if (!hasDndPermission()) return

        if (!prefs.getBoolean(KEY_RESTORE_FILTER, false)) {
            prefs.edit()
                .putInt(KEY_OLD_FILTER, notificationManager.currentInterruptionFilter)
                .putBoolean(KEY_RESTORE_FILTER, true)
                .apply()
        }

        val session = Session(phases = plan)
        session.start(System.currentTimeMillis())

        save(session)
        sync()
    }

    fun pause() {
        val session = load()
        if (!session.running) return

        session.pause(System.currentTimeMillis())
        save(session)
        cancelAlarm()
        applyDnd(false)
    }

    fun resume() {
        val session = load()
        if (!session.paused) return

        session.resume(System.currentTimeMillis())
        save(session)
        sync()
    }

    fun skip() {
        val session = load()
        if (!session.running && !session.paused) return

        session.skip(System.currentTimeMillis())
        save(session)
        sync()
    }

    fun stop() {
        val session = load()
        session.finish()
        save(session)
        cancelAlarm()
        applyDnd(false)
    }

    fun sync() {
        val session = load()

        if (!session.running) {
            cancelAlarm()
            applyDnd(false)
            return
        }

        val now = System.currentTimeMillis()

        if (session.endAt <= now) {
            session.advance(now)
            save(session)
        }

        if (session.running) {
            val currentPhase = session.phases.getOrNull(session.index)
            applyDnd(currentPhase?.isFocus == true)
            scheduleAlarm(session.endAt)
        } else {
            cancelAlarm()
            applyDnd(false)
            save(session)
        }
    }

    fun displayStatus(): String {
        val session = load()

        if (session.paused) return "Paused"
        if (!session.running) return "Ready"

        val phase = session.phases.getOrNull(session.index)
            ?: return "Completed"

        return if (phase.isFocus) "Focus session" else "Break time"
    }

    private fun applyDnd(focusActive: Boolean) {
        if (!hasDndPermission()) return

        if (focusActive) {
            notificationManager.setInterruptionFilter(
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            )
        } else {
            if (prefs.getBoolean(KEY_RESTORE_FILTER, false)) {
                val oldFilter = prefs.getInt(
                    KEY_OLD_FILTER,
                    NotificationManager.INTERRUPTION_FILTER_ALL
                )

                notificationManager.setInterruptionFilter(oldFilter)

                prefs.edit()
                    .putBoolean(KEY_RESTORE_FILTER, false)
                    .apply()
            }
        }
    }

    private fun scheduleAlarm(time: Long) {
        if (time <= 0L) return

        val intent = Intent(context, PhaseAlarmReceiver::class.java)

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    time,
                    pendingIntent
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    time,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                time,
                pendingIntent
            )
        }
    }

    private fun cancelAlarm() {
        val intent = Intent(context, PhaseAlarmReceiver::class.java)

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
    }
}

class PhaseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        FocusEngine(context).sync()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            FocusEngine(context).sync()
        }
    }
}
