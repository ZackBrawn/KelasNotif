package com.kelasnotif.app.api

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.kelasnotif.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

object ApiClient {
    private const val PREF_CACHE = "kelasnotif_cache"
    private const val KEY_SCHEDULES = "schedules_json"
    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val NETWORK_ERROR =
        "Tidak bisa terhubung ke server (http://127.0.0.1:8000/). Pastikan backend menyala (docker compose up / php -S) dan HP/emulator satu jaringan."

    fun interface Callback<T> {
        fun onResult(result: Result<T>)
    }

    private fun request(method: String, path: String, body: JSONObject?, callback: Callback<JSONObject>) {
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(BuildConfig.API_BASE_URL.trimEnd('/') + path)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 10000
                    readTimeout = 10000
                    setRequestProperty("Accept", "application/json")
                }
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
                }
                val responseCode = connection.responseCode
                val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.use { input ->
                    BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).readText()
                } ?: ""
                val json = JSONObject(text.ifBlank { "{}" })
                if (responseCode !in 200..299) {
                    val serverMessage = json.optString("message").takeIf { it.isNotBlank() }
                    throw IllegalStateException(serverMessage ?: "Server membalas HTTP $responseCode")
                }
                mainHandler.post { callback.onResult(Result.success(json)) }
            } catch (e: Exception) {
                val message = if (e is ConnectException && e !is SocketTimeoutException) {
                    e.message ?: "Terjadi kesalahan jaringan."
                } else {
                    NETWORK_ERROR
                }
                mainHandler.post { callback.onResult(Result.failure(IllegalStateException(message))) }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun <T> requestList(
        method: String,
        path: String,
        body: JSONObject?,
        mapper: (JSONObject) -> T,
        callback: Callback<List<T>>
    ) {
        request(method, path, body) { result ->
            result.fold(
                onSuccess = { json ->
                    val array = json.optJSONArray("data") ?: JSONArray()
                    val list = mutableListOf<T>()
                    for (i in 0 until array.length()) {
                        list.add(mapper(array.getJSONObject(i)))
                    }
                    callback.onResult(Result.success(list))
                },
                onFailure = { callback.onResult(Result.failure(it)) }
            )
        }
    }

    private fun <T> requestObject(
        method: String,
        path: String,
        body: JSONObject?,
        mapper: (JSONObject) -> T,
        callback: Callback<T>
    ) {
        request(method, path, body) { result ->
            result.fold(
                onSuccess = { json ->
                    val data = json.optJSONObject("data")
                    if (data == null) {
                        callback.onResult(Result.failure(IllegalStateException(json.optString("message", "Respons server kosong."))))
                    } else {
                        callback.onResult(Result.success(mapper(data)))
                    }
                },
                onFailure = { callback.onResult(Result.failure(it)) }
            )
        }
    }

    private fun requestSimple(method: String, path: String, body: JSONObject?, callback: Callback<String>) {
        request(method, path, body) { result ->
            result.fold(
                onSuccess = { json -> callback.onResult(Result.success(json.optString("message", "Berhasil"))) },
                onFailure = { callback.onResult(Result.failure(it)) }
            )
        }
    }

    fun getSummary(callback: Callback<Summary>) {
        request("GET", "/api/summary", null) { result ->
            result.fold(
                onSuccess = { json ->
                    val data = json.optJSONObject("data")
                    if (data == null) {
                        callback.onResult(Result.failure(IllegalStateException("Respons server tidak berisi data ringkasan.")))
                    } else {
                        try {
                            callback.onResult(Result.success(Summary.fromJson(data)))
                        } catch (e: Exception) {
                            callback.onResult(Result.failure(e))
                        }
                    }
                },
                onFailure = { callback.onResult(Result.failure(it)) }
            )
        }
    }

    fun getCourses(callback: Callback<List<Course>>) {
        requestList("GET", "/api/courses", null, Course::fromJson, callback)
    }

    fun createCourse(nama: String, dosen: String?, semester: Int?, callback: Callback<Course>) {
        val body = JSONObject().put("nama_matkul", nama).put("dosen", dosen ?: JSONObject.NULL).put("semester", semester ?: JSONObject.NULL)
        requestObject("POST", "/api/courses", body, Course::fromJson, callback)
    }

    fun updateCourse(id: Int, nama: String, dosen: String?, semester: Int?, callback: Callback<Course>) {
        val body = JSONObject().put("nama_matkul", nama).put("dosen", dosen ?: JSONObject.NULL).put("semester", semester ?: JSONObject.NULL)
        requestObject("PUT", "/api/courses/$id", body, Course::fromJson, callback)
    }

    fun deleteCourse(id: Int, callback: Callback<String>) {
        requestSimple("DELETE", "/api/courses/$id", null, callback)
    }

    fun getCategories(callback: Callback<List<Category>>) {
        requestList("GET", "/api/categories", null, Category::fromJson, callback)
    }

    fun createCategory(nama: String, callback: Callback<Category>) {
        requestObject("POST", "/api/categories", JSONObject().put("nama", nama), Category::fromJson, callback)
    }

    fun updateCategory(id: Int, nama: String, callback: Callback<Category>) {
        requestObject("PUT", "/api/categories/$id", JSONObject().put("nama", nama), Category::fromJson, callback)
    }

    fun deleteCategory(id: Int, callback: Callback<String>) {
        requestSimple("DELETE", "/api/categories/$id", null, callback)
    }

    fun getTasks(courseId: Int?, categoryId: Int?, status: String?, callback: Callback<List<TaskItem>>) {
        val query = mutableListOf<String>()
        if (courseId != null) query.add("course_id=$courseId")
        if (categoryId != null) query.add("category_id=$categoryId")
        if (!status.isNullOrBlank()) query.add("status=" + URLEncoder.encode(status, "UTF-8"))
        val path = "/api/tasks" + if (query.isEmpty()) "" else "?" + query.joinToString("&")
        requestList("GET", path, null, TaskItem::fromJson, callback)
    }

    fun createTask(task: TaskItem, callback: Callback<TaskItem>) {
        requestObject("POST", "/api/tasks", taskToJson(task), TaskItem::fromJson, callback)
    }

    fun updateTask(task: TaskItem, callback: Callback<TaskItem>) {
        requestObject("PUT", "/api/tasks/${task.id}", taskToJson(task), TaskItem::fromJson, callback)
    }

    fun deleteTask(id: Int, callback: Callback<String>) {
        requestSimple("DELETE", "/api/tasks/$id", null, callback)
    }

    private fun taskToJson(task: TaskItem): JSONObject = JSONObject()
        .put("judul", task.judul)
        .put("deskripsi", task.deskripsi ?: JSONObject.NULL)
        .put("deadline", task.deadline)
        .put("status", task.status)
        .put("course_id", task.courseId)
        .put("category_id", task.categoryId)

    fun getSchedules(context: Context, callback: Callback<List<ScheduleItem>>) {
        requestList("GET", "/api/schedules", null, ScheduleItem::fromJson) { result ->
            if (result.isSuccess) {
                cacheSchedules(context, result.getOrThrow())
            }
            callback.onResult(result)
        }
    }

    fun createSchedule(schedule: ScheduleItem, callback: Callback<ScheduleItem>) {
        requestObject("POST", "/api/schedules", scheduleToJson(schedule), ScheduleItem::fromJson, callback)
    }

    fun updateSchedule(schedule: ScheduleItem, callback: Callback<ScheduleItem>) {
        requestObject("PUT", "/api/schedules/${schedule.id}", scheduleToJson(schedule), ScheduleItem::fromJson, callback)
    }

    fun deleteSchedule(id: Int, callback: Callback<String>) {
        requestSimple("DELETE", "/api/schedules/$id", null, callback)
    }

    private fun scheduleToJson(schedule: ScheduleItem): JSONObject = JSONObject()
        .put("course_id", schedule.courseId)
        .put("hari", schedule.hari)
        .put("jam_mulai", schedule.jamMulai)
        .put("ruang", schedule.ruang ?: JSONObject.NULL)

    fun importSchedulesCsv(csvText: String, callback: Callback<String>) {
        requestSimple("POST", "/api/schedules/import-csv", JSONObject().put("csv", csvText), callback)
    }

    fun cacheSchedules(context: Context, schedules: List<ScheduleItem>) {
        val array = JSONArray()
        schedules.forEach { array.put(it.toJson()) }
        context.getSharedPreferences(PREF_CACHE, 0).edit().putString(KEY_SCHEDULES, array.toString()).apply()
    }

    fun cachedSchedules(context: Context): List<ScheduleItem> {
        val raw = context.getSharedPreferences(PREF_CACHE, 0).getString(KEY_SCHEDULES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map { ScheduleItem.fromJson(array.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
