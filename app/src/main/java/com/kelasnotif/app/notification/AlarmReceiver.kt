package com.kelasnotif.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kelasnotif.app.api.ApiClient
import com.kelasnotif.app.util.DateUtil

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getIntExtra(EXTRA_SCHEDULE_ID, 0)
        val namaMatkul = intent.getStringExtra(EXTRA_NAMA_MATKUL) ?: "Kelas"
        val jamMulai = intent.getStringExtra(EXTRA_JAM_MULAI) ?: "-"
        val ruang = intent.getStringExtra(EXTRA_RUANG) ?: "-"
        val hari = intent.getIntExtra(EXTRA_HARI, 0)
        val isi = if (hari in 1..7) {
            "Kelas ${DateUtil.namaHari(hari)} pukul $jamMulai di ruang $ruang dimulai 1 jam lagi. Bersiap ya!"
        } else {
            "Kelas pukul $jamMulai di ruang $ruang dimulai 1 jam lagi. Bersiap ya!"
        }
        Notifier.showClassReminder(context, scheduleId, namaMatkul, isi)
        ApiClient.cachedSchedules(context).firstOrNull { it.id == scheduleId }?.let {
            AlarmScheduler.scheduleOne(context, it)
        }
    }

    companion object {
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        const val EXTRA_NAMA_MATKUL = "nama_matkul"
        const val EXTRA_JAM_MULAI = "jam_mulai"
        const val EXTRA_RUANG = "ruang"
        const val EXTRA_HARI = "hari"
    }
}
