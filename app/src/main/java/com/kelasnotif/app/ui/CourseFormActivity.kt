package com.kelasnotif.app.ui

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Course

class CourseFormActivity : AppCompatActivity() {
    private lateinit var etNama: TextInputEditText
    private lateinit var etDosen: TextInputEditText
    private lateinit var etSemester: TextInputEditText
    private lateinit var tvFormTitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_course_form)
        etNama = findViewById(R.id.et_course_name)
        etDosen = findViewById(R.id.et_course_lecturer)
        etSemester = findViewById(R.id.et_course_semester)
        tvFormTitle = findViewById(R.id.tv_course_form_title)
        val editId = intent.getIntExtra(EXTRA_COURSE_ID, 0)
        if (editId != 0) {
            tvFormTitle.text = "Ubah mata kuliah"
            findViewById<Button>(R.id.btn_save_course).text = "Simpan perubahan"
            etNama.setText(intent.getStringExtra(EXTRA_NAMA))
            etDosen.setText(intent.getStringExtra(EXTRA_DOSEN))
            val semester = intent.getIntExtra(EXTRA_SEMESTER, 0)
            if (semester != 0) etSemester.setText(semester.toString())
        }
        findViewById<Button>(R.id.btn_save_course).setOnClickListener {
            val nama = etNama.text.toString().trim()
            if (nama.isEmpty()) {
                etNama.error = "Nama matkul wajib diisi"
                etNama.requestFocus()
                return@setOnClickListener
            }
            val dosen = etDosen.text.toString().trim().takeIf { it.isNotBlank() }
            val semesterText = etSemester.text.toString().trim()
            val semester = if (semesterText.isBlank()) null else semesterText.toIntOrNull()
            if (semesterText.isNotBlank() && (semester == null || semester < 1)) {
                etSemester.error = "Semester harus berupa angka positif"
                etSemester.requestFocus()
                return@setOnClickListener
            }
            val callback = ApiClient.Callback<Course> { result ->
                result.fold(
                    onSuccess = {
                        Toast.makeText(this, "Matkul tersimpan.", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onFailure = { error ->
                        Toast.makeText(this, "Gagal menyimpan: ${error.message}", Toast.LENGTH_LONG).show()
                    }
                )
            }
            if (editId == 0) {
                ApiClient.createCourse(nama, dosen, semester, callback)
            } else {
                ApiClient.updateCourse(editId, nama, dosen, semester, callback)
            }
        }
    }

    companion object {
        const val EXTRA_COURSE_ID = "course_id"
        const val EXTRA_NAMA = "nama_matkul"
        const val EXTRA_DOSEN = "dosen"
        const val EXTRA_SEMESTER = "semester"
    }
}
