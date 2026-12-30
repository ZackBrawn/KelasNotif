package com.kelasnotif.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ScheduleItem
import com.kelasnotif.app.util.DateUtil

class ScheduleAdapter(
    private val onEditClicked: (ScheduleItem) -> Unit = {},
    private val onDeleteClicked: (ScheduleItem) -> Unit = {}
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    sealed class Row {
        data class Header(val hari: Int) : Row()
        data class Item(val schedule: ScheduleItem) : Row()
    }

    private var rows: List<Row> = emptyList()

    fun submit(schedules: List<ScheduleItem>) {
        val grouped = schedules.groupBy { it.hari }.toSortedMap()
        val newRows = mutableListOf<Row>()
        for ((hari, itemsForDay) in grouped) {
            newRows.add(Row.Header(hari))
            for (item in itemsForDay) {
                newRows.add(Row.Item(item))
            }
        }
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = rows.size
            override fun getNewListSize(): Int = newRows.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val oldItem = rows[oldItemPosition]
                val newItem = newRows[newItemPosition]
                return when {
                    oldItem is Row.Header && newItem is Row.Header -> oldItem.hari == newItem.hari
                    oldItem is Row.Item && newItem is Row.Item -> oldItem.schedule.id == newItem.schedule.id
                    else -> false
                }
            }
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                rows[oldItemPosition] == newRows[newItemPosition]
        })
        rows = newRows
        diff.dispatchUpdatesTo(this)
    }

    override fun getItemViewType(position: Int): Int = when (rows[position]) {
        is Row.Header -> TYPE_HEADER
        is Row.Item -> TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderViewHolder(inflater.inflate(R.layout.item_schedule_header, parent, false))
        } else {
            ItemViewHolder(inflater.inflate(R.layout.item_schedule, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.Header -> (holder as HeaderViewHolder).bind(row.hari)
            is Row.Item -> (holder as ItemViewHolder).bind(row.schedule)
        }
    }

    override fun getItemCount(): Int = rows.size

    inner class HeaderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvHeader: TextView = view.findViewById(R.id.tv_header)
        fun bind(hari: Int) {
            tvHeader.text = DateUtil.namaHari(hari)
        }
    }

    inner class ItemViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvTitle: TextView = view.findViewById(R.id.tv_schedule_title)
        private val tvTime: TextView = view.findViewById(R.id.tv_schedule_time)
        private val tvMeta: TextView = view.findViewById(R.id.tv_schedule_meta)
        private val tvAlarm: TextView = view.findViewById(R.id.tv_schedule_alarm)
        private val btnEdit: Button = view.findViewById(R.id.btn_schedule_edit)
        private val btnDelete: Button = view.findViewById(R.id.btn_schedule_delete)

        fun bind(schedule: ScheduleItem) {
            tvTitle.text = schedule.namaMatkul ?: "Matkul #${schedule.courseId}"
            tvTime.text = DateUtil.formatJam(schedule.jamMulai).replace(':', '.')
            tvMeta.text = listOfNotNull(schedule.dosen, schedule.ruang?.let { "Ruang $it" }).joinToString(" • ").ifBlank { "Ruang -" }
            tvAlarm.text = "Pengingat: 1 jam sebelum kelas"
            btnEdit.setOnClickListener { onEditClicked(schedule) }
            btnDelete.setOnClickListener { onDeleteClicked(schedule) }
        }
    }

    companion object {
        const val TYPE_HEADER = 0
        const val TYPE_ITEM = 1
    }
}
