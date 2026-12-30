package com.kelasnotif.app.api

import org.json.JSONObject

data class TaskItem(
    val id: Int,
    val judul: String,
    val deskripsi: String?,
    val deadline: String,
    val status: String,
    val courseId: Int,
    val categoryId: Int,
    val namaMatkul: String?,
    val namaKategori: String?,
    val isOverdue: Boolean
) {
    companion object {
        fun fromJson(o: JSONObject): TaskItem = TaskItem(
            id = o.optInt("id"),
            judul = o.optString("judul"),
            deskripsi = o.optString("deskripsi").takeIf { it.isNotBlank() },
            deadline = o.optString("deadline"),
            status = o.optString("status", "belum"),
            courseId = o.optInt("course_id"),
            categoryId = o.optInt("category_id"),
            namaMatkul = o.optString("nama_matkul").takeIf { it.isNotBlank() },
            namaKategori = o.optString("nama_kategori").takeIf { it.isNotBlank() },
            isOverdue = o.optBoolean("is_overdue", false)
        )
    }
}
