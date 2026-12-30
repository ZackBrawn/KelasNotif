package com.kelasnotif.app.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.ScheduleItem
import com.kelasnotif.app.api.TaskItem
import com.kelasnotif.app.util.DateUtil
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.max

class CalendarFragment : Fragment() {
    private lateinit var pbCalendar: ProgressBar
    private lateinit var tvMonthTitle: TextView
    private lateinit var layoutGrid: LinearLayout
    private lateinit var tvAgendaTitle: TextView
    private lateinit var tvAgendaCount: TextView
    private lateinit var tvAgendaPill: TextView
    private lateinit var tvAgendaEmpty: TextView

    private var displayedMonth: YearMonth = YearMonth.now()
    private var selectedDate: LocalDate = LocalDate.now()
    private var schedules: List<ScheduleItem> = emptyList()
    private var tasks: List<TaskItem> = emptyList()
    private var deadlinesByTaskId: Map<Int, LocalDateTime> = emptyMap()
    private var loaded: Boolean = false
    private val agendaAdapter = AgendaAdapter()

    private enum class AgendaType { KELAS, TUGAS }

    private data class AgendaItem(
        val key: String,
        val sortKey: LocalTime,
        val timeLabel: String,
        val timeSub: String,
        val title: String,
        val subtitle: String,
        val type: AgendaType
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_calendar, container, false)
        pbCalendar = view.findViewById(R.id.pb_calendar)
        tvMonthTitle = view.findViewById(R.id.tv_month_title)
        layoutGrid = view.findViewById(R.id.layout_calendar_grid)
        tvAgendaTitle = view.findViewById(R.id.tv_agenda_title)
        tvAgendaCount = view.findViewById(R.id.tv_agenda_count)
        tvAgendaPill = view.findViewById(R.id.tv_agenda_today_pill)
        tvAgendaEmpty = view.findViewById(R.id.tv_agenda_empty)
        val rvAgenda = view.findViewById<RecyclerView>(R.id.rv_agenda)
        rvAgenda.layoutManager = LinearLayoutManager(requireContext())
        rvAgenda.adapter = agendaAdapter
        view.findViewById<ImageButton>(R.id.btn_prev_month).setOnClickListener {
            displayedMonth = displayedMonth.minusMonths(1)
            renderCalendar()
        }
        view.findViewById<ImageButton>(R.id.btn_next_month).setOnClickListener {
            displayedMonth = displayedMonth.plusMonths(1)
            renderCalendar()
        }
        return view
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    private fun loadData() {
        pbCalendar.visibility = View.VISIBLE
        ApiClient.getSchedules(requireContext()) { scheduleResult ->
            if (!isAdded) return@getSchedules
            scheduleResult.fold(
                onSuccess = { schedules = it },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal memuat jadwal: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
            ApiClient.getTasks(null, null, null) { taskResult ->
                if (!isAdded) return@getTasks
                pbCalendar.visibility = View.GONE
                taskResult.fold(
                    onSuccess = { items ->
                        tasks = items
                        deadlinesByTaskId = items.mapNotNull { task -> parseDeadline(task.deadline)?.let { task.id to it } }.toMap()
                    },
                    onFailure = { error ->
                        Toast.makeText(context, "Gagal memuat tugas: ${error.message}", Toast.LENGTH_LONG).show()
                    }
                )
                loaded = true
                renderCalendar()
            }
        }
    }

    private fun parseDeadline(deadline: String): LocalDateTime? = try {
        LocalDateTime.parse(deadline, API_DATETIME_FORMATTER)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun renderCalendar() {
        val context = requireContext()
        layoutGrid.removeAllViews()
        val firstDay = displayedMonth.atDay(1)
        tvMonthTitle.text = displayedMonth.format(MONTH_FORMATTER)
        val classDays = schedules.map { it.hari }.toSet()
        val deadlineDates = deadlinesByTaskId.values.map { it.toLocalDate() }.toSet()
        val firstDayOffset = firstDay.dayOfWeek.value - 1
        val gridStart = firstDay.minusDays(firstDayOffset.toLong())
        val totalCells = ((displayedMonth.lengthOfMonth() + firstDayOffset + 6) / 7) * 7
        val today = LocalDate.now()
        var i = 0
        while (i < totalCells) {
            val weekRow = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                orientation = LinearLayout.HORIZONTAL
                weightSum = 7f
            }
            for (i2 in 0 until 7) {
                val date = gridStart.plusDays(i.toLong())
                val inMonth = YearMonth.from(date) == displayedMonth
                val selected = date == selectedDate
                val hasClass = classDays.contains(date.dayOfWeek.value)
                val hasDeadline = deadlineDates.contains(date)
                val cell = LinearLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(2), dp(8), dp(2), dp(8))
                    if (selected) {
                        background = ContextCompat.getDrawable(context, R.drawable.bg_day_selected)
                    }
                    contentDescription = date.format(CELL_DATE_FORMATTER) +
                        (if (hasClass) ", ada kelas" else "") +
                        (if (hasDeadline) ", ada tenggat tugas" else "")
                    isSelected = selected
                    setOnClickListener {
                        selectedDate = date
                        if (YearMonth.from(date) != displayedMonth) {
                            displayedMonth = YearMonth.from(date)
                        }
                        renderCalendar()
                    }
                }
                val dayView = TextView(context).apply {
                    text = date.dayOfMonth.toString()
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTypeface(typeface, if (date == today) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(
                        Color.parseColor(
                            when {
                                selected -> "#FFFFFF"
                                inMonth -> if (date == today) "#2F7D6D" else "#17302B"
                                else -> "#9DB4AA"
                            }
                        )
                    )
                }
                cell.addView(dayView)
                val dotRow = LinearLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(8))
                    gravity = Gravity.CENTER
                    orientation = LinearLayout.HORIZONTAL
                }
                if (hasClass) {
                    dotRow.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(7), dp(7))
                        background = ContextCompat.getDrawable(context, R.drawable.bg_dot_teal)
                    })
                }
                if (hasDeadline) {
                    dotRow.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                            if (hasClass) marginStart = dp(4)
                        }
                        background = ContextCompat.getDrawable(context, R.drawable.bg_dot_red)
                    })
                }
                cell.addView(dotRow)
                weekRow.addView(cell)
                i++
            }
            layoutGrid.addView(weekRow)
        }
        renderAgenda()
    }

    private fun renderAgenda() {
        tvAgendaTitle.text = selectedDate.format(AGENDA_DATE_FORMATTER)
        tvAgendaPill.visibility = if (selectedDate == LocalDate.now()) View.VISIBLE else View.GONE
        val items = mutableListOf<AgendaItem>()
        for (schedule in schedules.filter { it.hari == selectedDate.dayOfWeek.value }) {
            items.add(
                AgendaItem(
                    key = "class-${schedule.id}",
                    sortKey = DateUtil.parseJam(schedule.jamMulai) ?: LocalTime.MAX,
                    timeLabel = DateUtil.formatJam(schedule.jamMulai).replace(':', '.'),
                    timeSub = schedule.ruang ?: "-",
                    title = schedule.namaMatkul ?: "Kelas",
                    subtitle = schedule.dosen ?: "Pengingat 1 jam sebelum kelas",
                    type = AgendaType.KELAS
                )
            )
        }
        for (task in tasks) {
            val deadline = deadlinesByTaskId[task.id]?.takeIf { it.toLocalDate() == selectedDate } ?: continue
            val time = deadline.toLocalTime()
            items.add(
                AgendaItem(
                    key = "task-${task.id}",
                    sortKey = time,
                    timeLabel = time.format(AGENDA_TIME_FORMATTER),
                    timeSub = "Tenggat",
                    title = task.judul,
                    subtitle = task.namaMatkul ?: "-",
                    type = AgendaType.TUGAS
                )
            )
        }
        val sorted = items.sortedBy { it.sortKey }
        agendaAdapter.submit(sorted)
        tvAgendaCount.text = "${sorted.size} agenda terjadwal"
        tvAgendaEmpty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
        if (loaded) {
            tvAgendaEmpty.text = "Tidak ada kelas atau tenggat pada hari ini."
        }
    }

    private inner class AgendaAdapter : ListAdapter<AgendaItem, AgendaAdapter.ViewHolder>(AGENDA_DIFF_CALLBACK) {
        fun submit(newItems: List<AgendaItem>) {
            submitList(newItems.toList())
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_agenda, parent, false))

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(getItem(position))
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            private val tvTime: TextView = view.findViewById(R.id.tv_agenda_time)
            private val tvTimeSub: TextView = view.findViewById(R.id.tv_agenda_time_sub)
            private val tvTitle: TextView = view.findViewById(R.id.tv_agenda_title)
            private val tvSubtitle: TextView = view.findViewById(R.id.tv_agenda_subtitle)
            private val tvType: TextView = view.findViewById(R.id.tv_agenda_type)

            fun bind(item: AgendaItem) {
                tvTime.text = item.timeLabel
                tvTimeSub.text = item.timeSub
                tvTitle.text = item.title
                tvSubtitle.text = item.subtitle
                if (item.type == AgendaType.KELAS) {
                    tvTime.setTextColor(Color.parseColor("#2F7D6D"))
                    tvType.text = "Kelas"
                    tvType.background = ContextCompat.getDrawable(itemView.context, R.drawable.bg_chip_neutral)
                    tvType.setTextColor(Color.parseColor("#2F7D6D"))
                } else {
                    tvTime.setTextColor(Color.parseColor("#C84A38"))
                    tvType.text = "Tugas"
                    tvType.background = ContextCompat.getDrawable(itemView.context, R.drawable.bg_chip_red)
                    tvType.setTextColor(Color.parseColor("#C84A38"))
                }
            }
        }
    }

    companion object {
        private val API_DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
        private val MONTH_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID"))
        private val CELL_DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID"))
        private val AGENDA_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("id", "ID"))
        private val AGENDA_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH.mm", Locale("id", "ID"))
        private val AGENDA_DIFF_CALLBACK = object : DiffUtil.ItemCallback<AgendaItem>() {
            override fun areItemsTheSame(oldItem: AgendaItem, newItem: AgendaItem): Boolean = oldItem.key == newItem.key
            override fun areContentsTheSame(oldItem: AgendaItem, newItem: AgendaItem): Boolean = oldItem == newItem
        }
    }
}
