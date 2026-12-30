package com.kelasnotif.app.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.min
import kotlin.math.max

object DateUtil {
    private val localeId = Locale("id", "ID")
    private val apiDateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val apiTimeFormatters = listOf(
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US),
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    )
    private val displayTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", localeId)
    private val tampilDateTime = DateTimeFormatter.ofPattern("dd MMM yyyy • HH:mm", localeId)

    val NAMA_HARI = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

    fun namaHari(hari: Int): String = NAMA_HARI.getOrNull(hari - 1) ?: "-"

    fun hariIni(): Int = LocalDate.now().dayOfWeek.value

    fun formatDeadline(deadline: String): String = try {
        LocalDateTime.parse(deadline, apiDateTime).format(tampilDateTime)
    } catch (e: DateTimeParseException) {
        deadline
    }

    fun formatJam(jam: String): String = parseJam(jam)?.format(displayTimeFormatter) ?: jam

    fun toApiDateTime(dt: LocalDateTime): String = dt.format(apiDateTime)

    fun parseJam(jam: String): LocalTime? {
        for (formatter in apiTimeFormatters) {
            try {
                return LocalTime.parse(jam, formatter)
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    fun nextAlarmDateTime(hari: Int, jamMulai: LocalTime): LocalDateTime {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val targetDayOfWeek = DayOfWeek.of(hari.coerceIn(1, 7))
        val daysAhead = (targetDayOfWeek.value - today.dayOfWeek.value + 7) % 7
        val alarmTime = jamMulai.minusMinutes(60)
        var targetDate = today.plusDays(daysAhead.toLong())
        if (alarmTime.isAfter(jamMulai)) {
            targetDate = targetDate.minusDays(1)
        }
        var candidate = targetDate.atTime(alarmTime)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(7)
        }
        return candidate
    }
}
