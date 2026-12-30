package com.kelasnotif.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.Course

class CourseAdapter(
    private val onEditClicked: (Course) -> Unit = {},
    private val onDeleteClicked: (Course) -> Unit = {}
) : ListAdapter<Course, CourseAdapter.ViewHolder>(DIFF_CALLBACK) {

    fun submit(newItems: List<Course>) {
        submitList(newItems.toList())
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_course, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvName: TextView = view.findViewById(R.id.tv_course_name)
        private val tvMeta: TextView = view.findViewById(R.id.tv_course_meta)
        private val btnEdit: Button = view.findViewById(R.id.btn_course_edit)
        private val btnDelete: Button = view.findViewById(R.id.btn_course_delete)

        fun bind(course: Course) {
            tvName.text = course.namaMatkul
            val meta = mutableListOf<String>()
            course.dosen?.let { meta.add("Dosen: $it") }
            course.semester?.let { meta.add("Semester $it") }
            tvMeta.text = meta.joinToString(" • ").ifBlank { "Belum ada keterangan dosen/semester" }
            btnEdit.setOnClickListener { onEditClicked(course) }
            btnDelete.setOnClickListener { onDeleteClicked(course) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Course>() {
            override fun areItemsTheSame(oldItem: Course, newItem: Course): Boolean = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Course, newItem: Course): Boolean = oldItem == newItem
        }
    }
}
