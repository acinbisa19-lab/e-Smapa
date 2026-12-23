package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val localeId = Locale("id", "ID")
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayFullFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", localeId)
    private val displayShortFormat = SimpleDateFormat("dd MMM yyyy", localeId)
    private val timestampFormat = SimpleDateFormat("dd MMM yyyy HH:mm", localeId)
    private val fileTimestampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    fun todayIso(): String = isoFormat.format(Date())

    fun daysAgoIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return isoFormat.format(cal.time)
    }

    fun startOfWeekIso(): String {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return isoFormat.format(cal.time)
    }

    fun startOfMonthIso(): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return isoFormat.format(cal.time)
    }

    fun millisToIso(millis: Long): String {
        return isoFormat.format(Date(millis))
    }

    fun isoToDisplayFull(iso: String): String {
        return runCatching {
            val d = isoFormat.parse(iso) ?: return iso
            displayFullFormat.format(d)
        }.getOrDefault(iso)
    }

    fun isoToDisplayShort(iso: String): String {
        return runCatching {
            val d = isoFormat.parse(iso) ?: return iso
            displayShortFormat.format(d)
        }.getOrDefault(iso)
    }

    fun formatTimestamp(millis: Long = System.currentTimeMillis()): String {
        return timestampFormat.format(Date(millis))
    }

    fun fileTimestamp(): String = fileTimestampFormat.format(Date())

    fun formatPercent(value: Float): String {
        return String.format(localeId, "%.1f%%", value)
    }

    /**
     * Start year of the current Indonesian academic year (begins in July / Semester Ganjil).
     * Example: Dec 2026 -> 2026 (2026/2027), Mar 2027 -> 2026 (2026/2027), Jul 2027 -> 2027 (2027/2028).
     */
    fun currentAcademicStartYear(cal: Calendar = Calendar.getInstance()): Int {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        return if (month >= Calendar.JULY) year else year - 1
    }

    /**
     * Current semester label: Ganjil (Jul–Dec) or Genap (Jan–Jun).
     */
    fun currentAcademicSemester(cal: Calendar = Calendar.getInstance()): String {
        return if (cal.get(Calendar.MONTH) >= Calendar.JULY) "Ganjil" else "Genap"
    }

    /**
     * 4 rolling academic year & semester options covering the current and previous academic year.
     * Automatically drops the previous year and introduces the new year every July (Semester Ganjil).
     * Example (Dec 2026): ["2026/2027 Ganjil", "2026/2027 Genap", "2025/2026 Ganjil", "2025/2026 Genap"].
     */
    fun availableAcademicYears(cal: Calendar = Calendar.getInstance()): List<String> {
        val startYear = currentAcademicStartYear(cal)
        val current = "$startYear/${startYear + 1}"
        val previous = "${startYear - 1}/$startYear"
        return listOf(
            "$current Ganjil",
            "$current Genap",
            "$previous Ganjil",
            "$previous Genap"
        )
    }

    /**
     * Maps any stored academic year value (including legacy formats like "2026/2027 - Ganjil"
     * or bare "2026/2027") to one of the 4 active rolling options, defaulting to the current
     * academic year and semester if blank or outdated.
     */
    fun resolveAcademicYear(stored: String, cal: Calendar = Calendar.getInstance()): String {
        val options = availableAcademicYears(cal)
        val currentYear = currentAcademicStartYear(cal)
        val currentSemester = currentAcademicSemester(cal)
        val defaultOption = "$currentYear/${currentYear + 1} $currentSemester"

        val normalized = stored.trim()
            .replace("-", " ")
            .replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return defaultOption

        options.firstOrNull { it.equals(normalized, ignoreCase = true) }?.let { return it }

        // If only "YYYY/YYYY" was stored without semester, pair with current semester when valid.
        val withCurrentSemester = "$normalized $currentSemester"
        options.firstOrNull { it.equals(withCurrentSemester, ignoreCase = true) }?.let { return it }

        options.firstOrNull { normalized.startsWith(it.substringBefore(" ")) }?.let { return it }

        return defaultOption
    }
}
