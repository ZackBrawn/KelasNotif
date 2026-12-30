package com.kelasnotif.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.ScheduleItem
import com.kelasnotif.app.util.DateUtil
import java.time.ZoneId

object AlarmScheduler {
    fun scheduleAll(context: Context, schedules: List<ScheduleItem>) {
        schedules.forEach { scheduleOne(context, it) }
    }

    fun rescheduleAllFromCache(context: Context) {
        scheduleAll(context, ApiClient.cachedSchedules(context))
    }

    fun scheduleOne(context: Context, schedule: ScheduleItem) {
        val jamMulai = DateUtil.parseJam(schedule.jamMulai) ?: return
        val trigger = DateUtil.nextAlarmDateTime(schedule.hari, jamMulai)
        val triggerMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("schedule_id", schedule.id)
            putExtra("nama_matkul", schedule.namaMatkul ?: "Kelas")
            putExtra("jam_mulai", DateUtil.formatJam(schedule.jamMulai))
            putExtra("ruang", schedule.ruang ?: "-")
            putExtra("hari", schedule.hari)
        }
        val pendingIntent = PendingIntent.getBroadcast(context, schedule.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (Build.VERSION.SDK_INT >= 31 && alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } catch (_: SecurityException) {
            }
        }
    }

    fun cancel(context: Context, scheduleId: Int) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(context, scheduleId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}
