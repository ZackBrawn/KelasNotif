package com.kelasnotif.app.api

import org.json.JSONObject

data class Summary(
    val countBelum: Int,
    val countProses: Int,
    val countSelesai: Int,
    val overdue: Int,
    val upcoming3Days: List<TaskItem>,
    val todaySchedules: List<ScheduleItem>
) {
    companion object {
        fun fromJson(o: JSONObject): Summary {
            val counts = o.optJSONObject("counts") ?: JSONObject()
            val upcoming = mutableListOf<TaskItem>()
            o.optJSONArray("upcoming_3_days")?.let { arr ->
                for (i in 0 until arr.length()) {
                    upcoming.add(TaskItem.fromJson(arr.getJSONObject(i)))
                }
            }
            val today = mutableListOf<ScheduleItem>()
            o.optJSONArray("today_schedules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    today.add(ScheduleItem.fromJson(arr.getJSONObject(i)))
                }
            }
            return Summary(
                countBelum = counts.optInt("belum"),
                countProses = counts.optInt("proses"),
                countSelesai = counts.optInt("selesai"),
                overdue = o.optInt("overdue"),
                upcoming3Days = upcoming,
                todaySchedules = today
            )
        }
    }
}
