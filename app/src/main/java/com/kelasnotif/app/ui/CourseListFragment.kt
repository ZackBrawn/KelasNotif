package com.kelasnotif.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Course

class CourseListFragment : Fragment() {
    private val courseAdapter = CourseAdapter(
        onEditClicked = { openForm(it) },
        onDeleteClicked = { confirmDelete(it) }
    )
    private lateinit var pbCourses: ProgressBar
    private lateinit var tvEmpty: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_courses, container, false)
        pbCourses = view.findViewById(R.id.pb_courses)
        tvEmpty = view.findViewById(R.id.tv_course_empty)
        val rvCourses = view.findViewById<RecyclerView>(R.id.rv_courses)
        rvCourses.layoutManager = LinearLayoutManager(requireContext())
        rvCourses.adapter = courseAdapter
        view.findViewById<FloatingActionButton>(R.id.fab_add_course).setOnClickListener { openForm(null) }
        view.findViewById<ImageButton>(R.id.btn_back_courses).setOnClickListener { parentFragmentManager.popBackStack() }
        return view
    }

    override fun onResume() {
        super.onResume()
        loadCourses()
    }

    private fun loadCourses() {
        pbCourses.visibility = View.VISIBLE
        ApiClient.getCourses { result ->
            pbCourses.visibility = View.GONE
            result.fold(
                onSuccess = { list ->
                    courseAdapter.submit(list)
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal memuat matkul: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    private fun confirmDelete(course: Course) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus matkul?")
            .setMessage("\"${course.namaMatkul}\" akan dihapus. Bila matkul ini masih punya tugas, penghapusan ditolak server (ON DELETE RESTRICT). Jadwalnya akan ikut terhapus (CASCADE).")
            .setPositiveButton("Hapus") { _, _ ->
                ApiClient.deleteCourse(course.id) { result ->
                    result.fold(
                        onSuccess = { loadCourses() },
                        onFailure = { error ->
                            Toast.makeText(context, "Gagal menghapus: ${error.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun openForm(course: Course?) {
        val intent = Intent(requireContext(), CourseFormActivity::class.java)
        if (course != null) {
            intent.putExtra("course_id", course.id)
            intent.putExtra("nama_matkul", course.namaMatkul)
            intent.putExtra(CourseFormActivity.EXTRA_DOSEN, course.dosen ?: "")
            intent.putExtra(CourseFormActivity.EXTRA_SEMESTER, course.semester ?: 0)
        }
        startActivity(intent)
    }
}
