package com.kelasnotif.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Category
import com.kelasnotif.app.api.Course
import com.kelasnotif.app.api.TaskItem
import com.kelasnotif.app.util.DateUtil
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TaskFormActivity : AppCompatActivity() {
    private lateinit var etJudul: TextInputEditText
    private lateinit var etDeskripsi: TextInputEditText
    private lateinit var btnDeadline: Button
    private lateinit var tvFormTitle: TextView
    private lateinit var spinnerCourse: Spinner
    private lateinit var spinnerCategory: Spinner
    private lateinit var spinnerStatus: Spinner
    private var selectedDeadline: LocalDateTime? = null
    private var courses: List<Course> = emptyList()
    private var categories: List<Category> = emptyList()
    private val statuses = listOf("belum", "proses", "selesai")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_task_form)
        etJudul = findViewById(R.id.et_task_title)
        etDeskripsi = findViewById(R.id.et_task_desc)
        btnDeadline = findViewById(R.id.btn_task_deadline)
        tvFormTitle = findViewById(R.id.tv_task_form_title)
        spinnerCourse = findViewById(R.id.spinner_task_course)
        spinnerCategory = findViewById(R.id.spinner_task_category)
        spinnerStatus = findViewById(R.id.spinner_task_status)
        spinnerStatus.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, statuses)

        val editId = intent.getIntExtra(EXTRA_TASK_ID, 0)
        if (editId != 0) {
            tvFormTitle.text = "Ubah tugas"
            findViewById<Button>(R.id.btn_save_task).text = "Simpan perubahan"
            etJudul.setText(intent.getStringExtra(EXTRA_JUDUL))
            etDeskripsi.setText(intent.getStringExtra(EXTRA_DESKRIPSI))
            val deadlineText = intent.getStringExtra(EXTRA_DEADLINE)
            if (!deadlineText.isNullOrBlank()) {
                try {
                    selectedDeadline = LocalDateTime.parse(deadlineText, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    updateDeadlineButton()
                } catch (_: Exception) {
                }
            }
            val statusIndex = statuses.indexOf(intent.getStringExtra("status"))
            if (statusIndex >= 0) spinnerStatus.setSelection(statusIndex)
        } else {
            selectedDeadline = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0)
            updateDeadlineButton()
        }
        btnDeadline.setOnClickListener { pickDeadline() }

        ApiClient.getCourses { result ->
            result.fold(
                onSuccess = { list ->
                    courses = list
                    spinnerCourse.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, list.map { it.namaMatkul })
                    if (editId != 0) {
                        val index = list.indexOfFirst { it.id == intent.getIntExtra("course_id", 0) }
                        if (index >= 0) spinnerCourse.setSelection(index)
                    }
                    if (list.isEmpty()) {
                        Toast.makeText(this, "Belum ada mata kuliah. Tambahkan dulu sebelum membuat tugas.", Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = { error ->
                    Toast.makeText(this, "Gagal memuat mata kuliah: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        ApiClient.getCategories { result ->
            result.fold(
                onSuccess = { list ->
                    categories = list
                    spinnerCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, list.map { it.nama })
                    if (editId != 0) {
                        val index = list.indexOfFirst { it.id == intent.getIntExtra(EXTRA_CATEGORY_ID, 0) }
                        if (index >= 0) spinnerCategory.setSelection(index)
                    }
                    if (list.isEmpty()) {
                        Toast.makeText(this, "Belum ada kategori. Kelola kategori dari tab Tugas.", Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = { error ->
                    Toast.makeText(this, "Gagal memuat kategori: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        findViewById<Button>(R.id.btn_save_task).setOnClickListener { save() }
    }

    private fun pickDeadline() {
        val current = selectedDeadline ?: LocalDateTime.now().plusDays(1)
        DatePickerDialog(this, { _, year, month, day ->
            TimePickerDialog(this, { _, hour, minute ->
                selectedDeadline = LocalDateTime.of(year, month + 1, day, hour, minute)
                updateDeadlineButton()
            }, current.hour, current.minute, true).show()
        }, current.year, current.monthValue - 1, current.dayOfMonth).show()
    }

    private fun updateDeadlineButton() {
        btnDeadline.text = "Deadline: ${selectedDeadline?.let { DateUtil.formatDeadline(DateUtil.toApiDateTime(it)) } ?: "-"}"
    }

    private fun save() {
        val judul = etJudul.text.toString().trim()
        if (judul.isEmpty()) {
            etJudul.error = "Judul tugas wajib diisi"
            etJudul.requestFocus()
            return
        }
        val course = courses.getOrNull(spinnerCourse.selectedItemPosition)
        if (course == null) {
            Toast.makeText(this, "Pilih matkul dulu (tambah matkul di tab Matkul).", Toast.LENGTH_LONG).show()
            return
        }
        val category = categories.getOrNull(spinnerCategory.selectedItemPosition)
        if (category == null) {
            Toast.makeText(this, "Pilih kategori dulu (tombol Kelola Kategori di tab Tugas).", Toast.LENGTH_LONG).show()
            return
        }
        val deadline = selectedDeadline
        if (deadline == null) {
            Toast.makeText(this, "Pilih deadline dulu.", Toast.LENGTH_LONG).show()
            return
        }
        val task = TaskItem(
            id = intent.getIntExtra(EXTRA_TASK_ID, 0),
            judul = judul,
            deskripsi = etDeskripsi.text.toString().trim().takeIf { it.isNotBlank() },
            deadline = DateUtil.toApiDateTime(deadline),
            status = statuses[spinnerStatus.selectedItemPosition],
            courseId = course.id,
            categoryId = category.id,
            namaMatkul = course.namaMatkul,
            namaKategori = category.nama,
            isOverdue = false
        )
        val callback = ApiClient.Callback<TaskItem> { result ->
            result.fold(
                onSuccess = {
                    Toast.makeText(this, "Tugas tersimpan.", Toast.LENGTH_SHORT).show()
                    finish()
                },
                onFailure = { error ->
                    Toast.makeText(this, "Gagal menyimpan: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        if (task.id == 0) ApiClient.createTask(task, callback) else ApiClient.updateTask(task, callback)
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_JUDUL = "judul"
        const val EXTRA_DESKRIPSI = "deskripsi"
        const val EXTRA_DEADLINE = "deadline"
        const val EXTRA_COURSE_ID = "course_id"
        const val EXTRA_CATEGORY_ID = "category_id"
        const val EXTRA_STATUS = "status"
    }
}
