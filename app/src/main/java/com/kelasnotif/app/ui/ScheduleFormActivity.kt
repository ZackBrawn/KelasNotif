package com.kelasnotif.app.ui

import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Course
import com.kelasnotif.app.api.ScheduleItem
import com.kelasnotif.app.notification.AlarmScheduler
import com.kelasnotif.app.util.DateUtil
import java.time.LocalTime

class ScheduleFormActivity : AppCompatActivity() {
    private lateinit var spinnerCourse: Spinner
    private lateinit var spinnerDay: Spinner
    private lateinit var btnTime: Button
    private lateinit var tvFormTitle: TextView
    private lateinit var etRuang: TextInputEditText
    private var courses: List<Course> = emptyList()
    private var selectedTime: LocalTime = LocalTime.of(8, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schedule_form)
        spinnerCourse = findViewById(R.id.spinner_schedule_course)
        spinnerDay = findViewById(R.id.spinner_schedule_day)
        btnTime = findViewById(R.id.btn_schedule_time)
        tvFormTitle = findViewById(R.id.tv_schedule_form_title)
        etRuang = findViewById(R.id.et_schedule_room)
        spinnerDay.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, DateUtil.NAMA_HARI)

        val editId = intent.getIntExtra(EXTRA_SCHEDULE_ID, 0)
        if (editId != 0) {
            tvFormTitle.text = "Ubah jadwal"
            findViewById<Button>(R.id.btn_save_schedule).text = "Simpan perubahan"
            val hari = intent.getIntExtra(EXTRA_HARI, 1)
            spinnerDay.setSelection((hari - 1).coerceIn(0, 6))
            DateUtil.parseJam(intent.getStringExtra(EXTRA_JAM_MULAI) ?: "")?.let { selectedTime = it }
            etRuang.setText(intent.getStringExtra(EXTRA_RUANG))
        } else {
            spinnerDay.setSelection(DateUtil.hariIni() - 1)
        }
        updateTimeButton()
        btnTime.setOnClickListener {
            TimePickerDialog(this, { _, hour, minute ->
                selectedTime = LocalTime.of(hour, minute)
                updateTimeButton()
            }, selectedTime.hour, selectedTime.minute, true).show()
        }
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
                        Toast.makeText(this, "Belum ada mata kuliah. Tambahkan dulu sebelum membuat jadwal.", Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = { error ->
                    Toast.makeText(this, "Gagal memuat mata kuliah: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        findViewById<Button>(R.id.btn_save_schedule).setOnClickListener { save() }
    }

    private fun updateTimeButton() {
        btnTime.text = "Jam mulai: ${DateUtil.formatJam(selectedTime.toString())}"
    }

    private fun save() {
        val course = courses.getOrNull(spinnerCourse.selectedItemPosition)
        if (course == null) {
            Toast.makeText(this, "Pilih matkul dulu (tambah matkul di tab Matkul).", Toast.LENGTH_LONG).show()
            return
        }
        val hari = spinnerDay.selectedItemPosition + 1
        val schedule = ScheduleItem(
            id = intent.getIntExtra(EXTRA_SCHEDULE_ID, 0),
            courseId = course.id,
            hari = hari,
            jamMulai = selectedTime.toString(),
            ruang = etRuang.text.toString().trim().takeIf { it.isNotBlank() },
            namaMatkul = course.namaMatkul,
            dosen = course.dosen
        )
        val callback = ApiClient.Callback<ScheduleItem> { result ->
            result.fold(
                onSuccess = { saved ->
                    AlarmScheduler.scheduleOne(this, saved)
                    Toast.makeText(this, "Jadwal tersimpan. Pengingat dipasang 1 jam sebelum kelas (${DateUtil.namaHari(saved.hari)} ${DateUtil.formatJam(saved.jamMulai)}).", Toast.LENGTH_LONG).show()
                    finish()
                },
                onFailure = { error ->
                    Toast.makeText(this, "Gagal menyimpan: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
        if (schedule.id == 0) {
            ApiClient.createSchedule(schedule, callback)
        } else {
            ApiClient.updateSchedule(schedule, callback)
        }
    }

    companion object {
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        const val EXTRA_COURSE_ID = "course_id"
        const val EXTRA_HARI = "hari"
        const val EXTRA_JAM_MULAI = "jam_mulai"
        const val EXTRA_RUANG = "ruang"
    }
}
