package com.kelasnotif.app.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.TaskItem
import com.kelasnotif.app.util.DateUtil
import java.util.Locale

class TaskAdapter(
    private val showActions: Boolean = true,
    private val onStatusClicked: (TaskItem) -> Unit = {},
    private val onEditClicked: (TaskItem) -> Unit = {},
    private val onDeleteClicked: (TaskItem) -> Unit = {}
) : ListAdapter<TaskItem, TaskAdapter.ViewHolder>(DIFF_CALLBACK) {

    fun submit(newItems: List<TaskItem>) {
        submitList(newItems.toList())
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_task, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvCircle: TextView = view.findViewById(R.id.tv_task_circle)
        private val tvTitle: TextView = view.findViewById(R.id.tv_task_title)
        private val tvMeta: TextView = view.findViewById(R.id.tv_task_meta)
        private val tvDeadline: TextView = view.findViewById(R.id.tv_task_deadline)
        private val tvStatus: TextView = view.findViewById(R.id.tv_task_status)
        private val btnStatus: Button = view.findViewById(R.id.btn_task_status)
        private val btnEdit: Button = view.findViewById(R.id.btn_task_edit)
        private val btnDelete: Button = view.findViewById(R.id.btn_task_delete)

        fun bind(task: TaskItem) {
            tvTitle.text = task.judul
            tvMeta.text = listOfNotNull(task.namaMatkul, task.namaKategori).joinToString(" • ").ifBlank { "Tanpa matkul/kategori" }
            tvDeadline.text = "Deadline: ${DateUtil.formatDeadline(task.deadline)}" + if (task.isOverdue) "  -  TERLAMBAT" else ""
            tvDeadline.setTextColor(Color.parseColor(if (task.isOverdue) "#C84A38" else "#6E837C"))
            tvStatus.text = task.status.uppercase(Locale.ROOT)
            tvStatus.setTextColor(
                Color.parseColor(
                    when {
                        task.isOverdue -> "#C84A38"
                        task.status == "selesai" -> "#1FA97A"
                        task.status == "proses" -> "#D97706"
                        else -> "#2F7D6D"
                    }
                )
            )
            val circleDrawable = when {
                task.status == "selesai" -> R.drawable.bg_circle_done
                task.isOverdue -> R.drawable.bg_circle_overdue
                else -> R.drawable.bg_circle_outline
            }
            tvCircle.setBackground(ContextCompat.getDrawable(itemView.context, circleDrawable))
            tvCircle.text = if (task.status == "selesai") "✓" else ""
            tvCircle.contentDescription = when (task.status) {
                "selesai" -> "Tandai ${task.judul} belum selesai"
                "proses" -> "Tandai ${task.judul} selesai"
                else -> "Tandai ${task.judul} sedang dikerjakan"
            }
            tvCircle.isClickable = showActions
            tvCircle.isFocusable = showActions
            tvCircle.setOnClickListener(if (showActions) View.OnClickListener { onStatusClicked(task) } else null)
            val visibility = if (showActions) View.VISIBLE else View.GONE
            btnStatus.visibility = visibility
            btnEdit.visibility = visibility
            btnDelete.visibility = visibility
            btnStatus.setOnClickListener { onStatusClicked(task) }
            btnEdit.setOnClickListener { onEditClicked(task) }
            btnDelete.setOnClickListener { onDeleteClicked(task) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<TaskItem>() {
            override fun areItemsTheSame(oldItem: TaskItem, newItem: TaskItem): Boolean = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: TaskItem, newItem: TaskItem): Boolean = oldItem == newItem
        }
    }
}
