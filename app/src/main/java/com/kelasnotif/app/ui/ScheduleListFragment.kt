package com.kelasnotif.app.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.ScheduleItem
import com.kelasnotif.app.notification.AlarmScheduler
import com.kelasnotif.app.util.DateUtil
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ScheduleListFragment : Fragment() {
    private val importCsvLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        handleCsvUri(uri)
    }
    private lateinit var layoutWeekStrip: LinearLayout
    private lateinit var pbSchedules: ProgressBar
    private lateinit var tvDayCount: TextView
    private lateinit var tvDayTitle: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvTodayPill: TextView
    private var allSchedules: List<ScheduleItem> = emptyList()
    private var selectedHari: Int = DateUtil.hariIni()
    private val scheduleAdapter = ScheduleAdapter(
        onEditClicked = { openForm(it) },
        onDeleteClicked = { confirmDelete(it) }
    )

    private fun handleCsvUri(uri: Uri?) {
        val context = context ?: return
        if (uri == null) return
        try {
            val csvText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (csvText.isBlank()) {
                Toast.makeText(context, "File CSV kosong.", Toast.LENGTH_LONG).show()
            } else {
                ApiClient.importSchedulesCsv(csvText) { result ->
                    result.fold(
                        onSuccess = { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            loadSchedules()
                        },
                        onFailure = { error ->
                            Toast.makeText(context, "Impor CSV gagal: ${error.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Tidak bisa membaca file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_schedules, container, false)
        pbSchedules = view.findViewById(R.id.pb_schedules)
        tvEmpty = view.findViewById(R.id.tv_schedule_empty)
        tvSubtitle = view.findViewById(R.id.tv_jadwal_subtitle)
        layoutWeekStrip = view.findViewById(R.id.layout_week_strip)
        tvDayTitle = view.findViewById(R.id.tv_selected_day_title)
        tvDayCount = view.findViewById(R.id.tv_selected_day_count)
        tvTodayPill = view.findViewById(R.id.tv_today_pill)
        val rvSchedules = view.findViewById<RecyclerView>(R.id.rv_schedules)
        rvSchedules.layoutManager = LinearLayoutManager(requireContext())
        rvSchedules.adapter = scheduleAdapter
        view.findViewById<FloatingActionButton>(R.id.fab_add_schedule).setOnClickListener { openForm(null) }
        view.findViewById<Button>(R.id.btn_refresh_schedules).setOnClickListener { loadSchedules() }
        view.findViewById<Button>(R.id.btn_import_csv).setOnClickListener {
            importCsvLauncher.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values"))
        }
        view.findViewById<Button>(R.id.btn_manage_courses).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, CourseListFragment())
                .addToBackStack(null)
                .commitAllowingStateLoss()
        }
        buildWeekStrip()
        return view
    }

    override fun onResume() {
        super.onResume()
        loadSchedules()
    }

    private fun buildWeekStrip() {
        layoutWeekStrip.removeAllViews()
        val context = requireContext()
        val today = LocalDate.now()
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val shortDays = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        for (index in 0 until 7) {
            val date = monday.plusDays(index.toLong())
            val hari = index + 1
            val selected = hari == selectedHari
            val isToday = date == today
            val cell = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = dp(6)
                }
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(10), dp(6), dp(10))
                background = ContextCompat.getDrawable(context, if (selected) R.drawable.bg_day_selected else R.drawable.bg_chip_neutral)
                contentDescription = "${shortDays[index]} ${date.dayOfMonth}"
                isSelected = selected
                setOnClickListener {
                    selectedHari = hari
                    buildWeekStrip()
                    updateDayInfo()
                }
            }
            val dayView = TextView(context).apply {
                text = shortDays[index]
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(if (selected) "#D7EDE3" else "#6E837C"))
            }
            val dateView = TextView(context).apply {
                text = date.dayOfMonth.toString()
                textSize = 17f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(if (selected) "#FFFFFF" else if (isToday) "#2F7D6D" else "#17302B"))
            }
            cell.addView(dayView)
            cell.addView(dateView)
            layoutWeekStrip.addView(cell)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun updateDayInfo() {
        val today = LocalDate.now()
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val selectedDate = monday.plusDays((selectedHari - 1).toLong())
        tvDayTitle.text = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("id", "ID")))
        val filtered = allSchedules.filter { it.hari == selectedHari }
        tvDayCount.text = "${filtered.size} kelas"
        tvTodayPill.visibility = if (selectedDate == today) View.VISIBLE else View.GONE
        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        scheduleAdapter.submit(filtered)
    }

    private fun loadSchedules() {
        val context = context ?: return
        pbSchedules.visibility = View.VISIBLE
        ApiClient.getSchedules(context) { result ->
            pbSchedules.visibility = View.GONE
            result.fold(
                onSuccess = { list ->
                    allSchedules = list
                    tvSubtitle.text = "${list.size} kelas terjadwal minggu ini • pengingat 1 jam sebelum kelas"
                    AlarmScheduler.scheduleAll(context, list)
                    updateDayInfo()
                },
                onFailure = { error ->
                    Toast.makeText(context, "Gagal memuat jadwal: ${error.message}", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    private fun confirmDelete(schedule: ScheduleItem) {
        val context = context ?: return
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus jadwal?")
            .setMessage("Jadwal ${schedule.namaMatkul ?: ""} akan dihapus dan alarm pengingatnya dibatalkan.")
            .setPositiveButton("Hapus") { _, _ ->
                ApiClient.deleteSchedule(schedule.id) { result ->
                    result.fold(
                        onSuccess = {
                            AlarmScheduler.cancel(context, schedule.id)
                            loadSchedules()
                        },
                        onFailure = { error ->
                            Toast.makeText(context, "Gagal menghapus: ${error.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun openForm(schedule: ScheduleItem?) {
        val intent = Intent(requireContext(), ScheduleFormActivity::class.java)
        if (schedule != null) {
            intent.putExtra("schedule_id", schedule.id)
            intent.putExtra("course_id", schedule.courseId)
            intent.putExtra("hari", schedule.hari)
            intent.putExtra("jam_mulai", schedule.jamMulai)
            intent.putExtra("ruang", schedule.ruang ?: "")
        }
        startActivity(intent)
    }
}
