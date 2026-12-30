package com.kelasnotif.app.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.kelasnotif.app.R
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.notification.AlarmScheduler

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.setOnItemSelectedListener { item ->
            val fragment = when (item.itemId) {
                R.id.nav_schedules -> ScheduleListFragment()
                R.id.nav_tasks -> TaskListFragment()
                R.id.nav_calendar -> CalendarFragment()
                else -> HomeFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit()
            true
        }
        if (savedInstanceState == null) {
            bottomNav.selectedItemId = R.id.nav_home
        }
        requestNotificationPermissionIfNeeded()
        syncSchedulesAndAlarms()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_POST_NOTIFICATIONS)
            }
        }
    }

    private fun syncSchedulesAndAlarms() {
        ApiClient.getSchedules(this) { result ->
            result.onSuccess { AlarmScheduler.scheduleAll(this, it) }
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(
                    this,
                    "Izin alarm tepat waktu belum aktif. Pengingat tetap dijadwalkan (tidak tepat), atau aktifkan di Pengaturan > Aplikasi > KelasNotif > Alarm & pengingat.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    companion object {
        const val REQUEST_POST_NOTIFICATIONS = 1001
    }
}
