package com.kelasnotif.app.api

import org.json.JSONObject

data class ScheduleItem(
    val id: Int,
    val courseId: Int,
    val hari: Int,
    val jamMulai: String,
    val ruang: String?,
    val namaMatkul: String?,
    val dosen: String?
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("course_id", courseId)
        .put("hari", hari)
        .put("jam_mulai", jamMulai)
        .put("ruang", ruang ?: JSONObject.NULL)
        .put("nama_matkul", namaMatkul ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject): ScheduleItem = ScheduleItem(
            id = o.optInt("id"),
            courseId = o.optInt("course_id"),
            hari = o.optInt("hari"),
            jamMulai = o.optString("jam_mulai", "08:00:00"),
            ruang = o.optString("ruang").takeIf { it.isNotBlank() },
            namaMatkul = o.optString("nama_matkul").takeIf { it.isNotBlank() },
            dosen = o.optString("dosen").takeIf { it.isNotBlank() }
        )
    }
}
