package com.kelasnotif.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.api.ScheduleItem
import com.kelasnotif.app.api.Summary
import com.kelasnotif.app.notification.Notifier
import com.kelasnotif.app.util.DateUtil
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class HomeFragment : Fragment() {
    private lateinit var pbHome: ProgressBar
    private lateinit var tvStatus: TextView
    private lateinit var tvUpcomingEmpty: TextView
    private lateinit var tvTodayEmpty: TextView
    private lateinit var tvHomeDate: TextView
    private lateinit var tvHomeGreeting: TextView
    private lateinit var tvFocusLabel: TextView
    private lateinit var tvFocusTitle: TextView
    private lateinit var tvFocusMeta: TextView
    private val upcomingAdapter = TaskAdapter(showActions = false)
    private val todayAdapter = ScheduleAdapter()
    private var todaySchedules: List<ScheduleItem> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)
        pbHome = view.findViewById(R.id.pb_home)
        tvStatus = view.findViewById(R.id.tv_home_status)
        tvUpcomingEmpty = view.findViewById(R.id.tv_upcoming_empty)
        tvTodayEmpty = view.findViewById(R.id.tv_today_empty)
        tvHomeDate = view.findViewById(R.id.tv_home_date)
        tvHomeGreeting = view.findViewById(R.id.tv_home_greeting)
        tvFocusLabel = view.findViewById(R.id.tv_focus_label)
        tvFocusTitle = view.findViewById(R.id.tv_focus_title)
        tvFocusMeta = view.findViewById(R.id.tv_focus_meta)
        val localeId = Locale("id", "ID")
        tvHomeDate.text = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", localeId)).uppercase(localeId)
        val hour = LocalTime.now().hour
        tvHomeGreeting.text = when (hour) {
            in 0..10 -> "Selamat pagi!"
            in 11..14 -> "Selamat siang!"
            in 15..18 -> "Selamat sore!"
            else -> "Selamat malam!"
        }
        val bottomNav = requireActivity().findViewById<BottomNavigationView?>(R.id.bottom_nav)
        view.findViewById<TextView>(R.id.tv_link_upcoming).setOnClickListener {
            bottomNav?.selectedItemId = R.id.nav_tasks
        }
        view.findViewById<TextView>(R.id.tv_link_today).setOnClickListener {
            bottomNav?.selectedItemId = R.id.nav_schedules
        }
        view.findViewById<ImageButton>(R.id.btn_notifications_home).setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, NotificationsFragment())
                .addToBackStack(null)
                .commitAllowingStateLoss()
        }
        val rvUpcoming = view.findViewById<RecyclerView>(R.id.rv_upcoming)
        rvUpcoming.layoutManager = LinearLayoutManager(requireContext())
        rvUpcoming.adapter = upcomingAdapter
        val rvToday = view.findViewById<RecyclerView>(R.id.rv_today)
        rvToday.layoutManager = LinearLayoutManager(requireContext())
        rvToday.adapter = todayAdapter
        view.findViewById<Button>(R.id.btn_test_notification).setOnClickListener { testNotificationNow() }
        return view
    }

    override fun onResume() {
        super.onResume()
        loadSummary()
    }

    private fun loadSummary() {
        pbHome.visibility = View.VISIBLE
        tvStatus.text = "Memuat dari server lokal…"
        ApiClient.getSummary { result ->
            if (!isAdded) return@getSummary
            pbHome.visibility = View.GONE
            result.fold(
                onSuccess = { summary ->
                    bindSummary(summary)
                    ApiClient.getSchedules(requireContext()) { scheduleResult ->
                        if (isAdded) {
                            scheduleResult.onSuccess { updateFocusFromSchedules(it) }
                        }
                    }
                },
                onFailure = { error ->
                    tvStatus.text = "Gagal memuat: ${error.message}"
                    tvFocusLabel.text = "FOKUS BERIKUTNYA"
                    tvFocusTitle.text = "Server belum terhubung"
                    tvFocusMeta.text = "Nyalakan backend lalu buka kembali tab ini."
                }
            )
        }
    }

    private fun bindSummary(summary: Summary) {
        val overdueInfo = if (summary.overdue > 0) " ${summary.overdue} tugas terlambat." else ""
        tvStatus.text = "Hari ini ada ${summary.todaySchedules.size} kelas dan ${summary.upcoming3Days.size} tenggat terdekat.$overdueInfo"
        val nextClass = summary.todaySchedules.firstOrNull()
        val nextTask = summary.upcoming3Days.firstOrNull()
        when {
            nextClass != null -> {
                tvFocusLabel.text = "FOKUS BERIKUTNYA"
                tvFocusTitle.text = nextClass.namaMatkul ?: "Kelas"
                tvFocusMeta.text = "${DateUtil.formatJam(nextClass.jamMulai).replace(':', '.')} • ${nextClass.ruang ?: "-"}"
            }
            nextTask != null -> {
                tvFocusLabel.text = "TENGAT BERIKUTNYA"
                tvFocusTitle.text = nextTask.judul
                tvFocusMeta.text = DateUtil.formatDeadline(nextTask.deadline)
            }
            else -> {
                tvFocusLabel.text = "FOKUS BERIKUTNYA"
                tvFocusTitle.text = "Tidak ada kelas hari ini"
                tvFocusMeta.text = "Tambahkan jadwal di tab Jadwal bila perlu pengingat."
            }
        }
        upcomingAdapter.submit(summary.upcoming3Days)
        tvUpcomingEmpty.visibility = if (summary.upcoming3Days.isEmpty()) View.VISIBLE else View.GONE
        todaySchedules = summary.todaySchedules
        todayAdapter.submit(summary.todaySchedules)
        tvTodayEmpty.visibility = if (summary.todaySchedules.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateFocusFromSchedules(schedules: List<ScheduleItem>) {
        val todayHari = DateUtil.hariIni()
        val now = LocalTime.now()
        val next = schedules.mapNotNull { schedule ->
            val jam = DateUtil.parseJam(schedule.jamMulai)
            if (jam == null) {
                null
            } else {
                val daysAhead = ((schedule.hari - todayHari) + 7) % 7
                if (daysAhead == 0 && jam.isBefore(now)) null else Triple(daysAhead, jam, schedule)
            }
        }.minWithOrNull(compareBy<Triple<Int, LocalTime, ScheduleItem>> { it.first }.thenBy { it.second })?.third ?: return
        tvFocusLabel.text = "FOKUS BERIKUTNYA"
        tvFocusTitle.text = next.namaMatkul ?: "Kelas"
        val meta = "${DateUtil.formatJam(next.jamMulai).replace(':', '.')} • ${next.ruang ?: "-"}"
        tvFocusMeta.text = if (next.hari == todayHari) meta else "${DateUtil.namaHari(next.hari)} • $meta"
    }

    private fun testNotificationNow() {
        val context = context ?: return
        val schedule = ApiClient.cachedSchedules(context).firstOrNull() ?: todaySchedules.firstOrNull()
        if (schedule == null) {
            Toast.makeText(context, "Belum ada jadwal di database. Tambahkan jadwal dulu di tab Jadwal.", Toast.LENGTH_LONG).show()
            return
        }
        val nama = schedule.namaMatkul ?: "Kelas"
        val isi = "Kelas ${DateUtil.namaHari(schedule.hari)} pukul ${DateUtil.formatJam(schedule.jamMulai)} di ruang ${schedule.ruang ?: "-"} dimulai 1 jam lagi. Bersiap ya! (tes notifikasi)"
        Notifier.showClassReminder(context, TEST_NOTIFICATION_ID, nama, isi)
        Toast.makeText(context, "Notifikasi tes dikirim untuk $nama", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val TEST_NOTIFICATION_ID = 9001
    }
}
