package com.kelasnotif.app.api

import org.json.JSONObject

data class Course(
    val id: Int,
    val namaMatkul: String,
    val dosen: String?,
    val semester: Int?
) {
    override fun toString(): String = namaMatkul

    companion object {
        fun fromJson(o: JSONObject): Course = Course(
            id = o.optInt("id"),
            namaMatkul = o.optString("nama_matkul"),
            dosen = o.optString("dosen").takeIf { it.isNotBlank() },
            semester = if (o.isNull("semester")) null else o.optInt("semester")
        )
    }
}
