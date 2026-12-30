package com.kelasnotif.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.Summary
import com.kelasnotif.app.util.DateUtil
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

class NotificationsFragment : Fragment() {
    private val adapter = NotificationAdapter()
    private lateinit var pbNotifications: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var tvSubtitle: TextView

    private enum class NotifType { OVERDUE, DUE_SOON, CLASS }

    private data class NotifItem(
        val key: String,
        val type: NotifType,
        val title: String,
        val desc: String,
        val timeLabel: String,
        val targetTabId: Int
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_notifications, container, false)
        pbNotifications = view.findViewById(R.id.pb_notifications)
        tvSubtitle = view.findViewById(R.id.tv_notif_subtitle)
        tvEmpty = view.findViewById(R.id.tv_notif_empty)
        val rvNotifications = view.findViewById<RecyclerView>(R.id.rv_notifications)
        rvNotifications.layoutManager = LinearLayoutManager(requireContext())
        rvNotifications.adapter = adapter
        view.findViewById<ImageButton>(R.id.btn_back_notif).setOnClickListener { parentFragmentManager.popBackStack() }
        return view
    }

    override fun onResume() {
        super.onResume()
        loadNotifications()
    }

    private fun loadNotifications() {
        pbNotifications.visibility = View.VISIBLE
        ApiClient.getTasks(null, null, null) { taskResult ->
            if (!isAdded) return@getTasks
            ApiClient.getSummary { summaryResult ->
                if (!isAdded) return@getSummary
                pbNotifications.visibility = View.GONE
                bind(taskResult, summaryResult)
            }
        }
    }

    private fun bind(taskResult: Result<List<com.kelasnotif.app.api.TaskItem>>, summaryResult: Result<Summary>) {
        val items = mutableListOf<NotifItem>()
        val today = LocalDate.now()
        var loadError: String? = null
        taskResult.fold(
            onSuccess = { tasks ->
                tasks.filter { it.isOverdue }.forEach { task ->
                    items.add(
                        NotifItem(
                            key = "overdue-${task.id}",
                            type = NotifType.OVERDUE,
                            title = "Tugas terlambat: ${task.judul}",
                            desc = "${task.namaMatkul ?: "-"} harusnya dikumpulkan sebelum tenggat berikut.",
                            timeLabel = "Tenggat: ${DateUtil.formatDeadline(task.deadline)}",
                            targetTabId = R.id.nav_tasks
                        )
                    )
                }
                tasks.filter { !it.isOverdue && it.status != "selesai" }.forEach { task ->
                    val deadlineDate = parseDeadlineDate(task.deadline) ?: return@forEach
                    val isToday = deadlineDate == today
                    if (!deadlineDate.isBefore(today) && !deadlineDate.isAfter(today.plusDays(3))) {
                        items.add(
                            NotifItem(
                                key = "due-${task.id}",
                                type = NotifType.DUE_SOON,
                                title = (if (isToday) "Tenggat hari ini: " else "Tenggat terdekat: ") + task.judul,
                                desc = task.namaMatkul ?: "-",
                                timeLabel = DateUtil.formatDeadline(task.deadline),
                                targetTabId = R.id.nav_tasks
                            )
                        )
                    }
                }
            },
            onFailure = { error ->
                loadError = "Gagal memuat tugas: ${error.message}"
            }
        )
        summaryResult.fold(
            onSuccess = { summary ->
                summary.todaySchedules.forEach { schedule ->
                    items.add(
                        NotifItem(
                            key = "class-${schedule.id}",
                            type = NotifType.CLASS,
                            title = "Kelas hari ini: ${schedule.namaMatkul ?: "Kelas"}",
                            desc = "Ruang ${schedule.ruang ?: "-"} • pengingat 1 jam sebelum kelas",
                            timeLabel = "Mulai ${DateUtil.formatJam(schedule.jamMulai).replace(':', '.')}",
                            targetTabId = R.id.nav_schedules
                        )
                    )
                }
            },
            onFailure = { error ->
                loadError = listOfNotNull(loadError, "Gagal memuat jadwal: ${error.message}").joinToString("\n")
            }
        )
        adapter.submit(items) { targetTabId ->
            val bottomNav = requireActivity().findViewById<BottomNavigationView?>(R.id.bottom_nav)
            bottomNav?.selectedItemId = targetTabId
        }
        tvSubtitle.text = loadError ?: if (items.isEmpty()) "Tidak ada pengingat aktif" else "${items.size} pengingat aktif"
        tvEmpty.visibility = if (items.isNotEmpty()) View.GONE else View.VISIBLE
        if (items.isNotEmpty() || loadError == null) {
            tvEmpty.text = "Tidak ada pengingat saat ini. Semua aman."
        } else {
            tvEmpty.text = "Pengingat belum dapat dimuat. Periksa koneksi ke backend."
        }
    }

    private fun parseDeadlineDate(deadline: String): LocalDate? = try {
        LocalDateTime.parse(deadline, API_DATETIME_FORMATTER).toLocalDate()
    } catch (e: DateTimeParseException) {
        null
    }

    private inner class NotificationAdapter : ListAdapter<NotifItem, NotificationAdapter.ViewHolder>(NOTIF_DIFF_CALLBACK) {
        private var onClick: (Int) -> Unit = {}

        fun submit(newItems: List<NotifItem>, onClick: (Int) -> Unit) {
            this.onClick = onClick
            submitList(newItems.toList())
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_notification, parent, false))

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(getItem(position))
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            private val dot: View = view.findViewById(R.id.view_notif_dot)
            private val tvTitle: TextView = view.findViewById(R.id.tv_notif_title)
            private val tvDesc: TextView = view.findViewById(R.id.tv_notif_desc)
            private val tvTime: TextView = view.findViewById(R.id.tv_notif_time)

            fun bind(item: NotifItem) {
                val dotDrawable = when (item.type) {
                    NotifType.OVERDUE -> R.drawable.bg_dot_red
                    NotifType.DUE_SOON -> R.drawable.bg_dot_amber
                    NotifType.CLASS -> R.drawable.bg_dot_teal
                }
                dot.background = ContextCompat.getDrawable(itemView.context, dotDrawable)
                tvTitle.text = item.title
                tvDesc.text = item.desc
                tvTime.text = item.timeLabel
                itemView.setOnClickListener { onClick(item.targetTabId) }
            }
        }
    }

    companion object {
        private val API_DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
        private val NOTIF_DIFF_CALLBACK = object : DiffUtil.ItemCallback<NotifItem>() {
            override fun areItemsTheSame(oldItem: NotifItem, newItem: NotifItem): Boolean = oldItem.key == newItem.key
            override fun areContentsTheSame(oldItem: NotifItem, newItem: NotifItem): Boolean = oldItem == newItem
        }
    }
}
