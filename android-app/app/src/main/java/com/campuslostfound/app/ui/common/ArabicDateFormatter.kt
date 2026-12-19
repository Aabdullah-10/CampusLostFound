package com.campuslostfound.app.ui.common

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ArabicDateFormatter {
    private val cairoZone: ZoneId = ZoneId.of("Africa/Cairo")
    private val arLocale: Locale = Locale("ar", "EG")
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE\u060C d MMMM yyyy", arLocale)
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm", arLocale)

    fun formatFull(raw: String?): String {
        val dt = parseToCairo(raw) ?: return ""
        val datePart = dt.format(dateFormatter)
        val hour = dt.hour
        val period = if (hour < 12) "\u0635\u0628\u0627\u062d\u0627\u064b" else "\u0645\u0633\u0627\u0621\u064b"
        val timePart = dt.format(timeFormatter)
        return toArabicIndic("$datePart - \u0627\u0644\u0633\u0627\u0639\u0629 $timePart $period")
    }

    fun formatRelative(raw: String?): String {
        val dt = parseToCairo(raw) ?: return ""
        val now = java.time.ZonedDateTime.now(cairoZone)
        val minutes = java.time.Duration.between(dt, now).toMinutes()
        if (minutes < 0) return formatFull(raw)
        if (minutes < 1) return "\u0627\u0644\u0622\u0646"
        val hours = minutes / 60
        val days = hours / 24
        return when {
            minutes < 60 -> minutesLabel(minutes)
            hours < 24 -> hoursLabel(hours)
            days <= 10 -> daysLabel(days)
            else -> formatFull(raw)
        }
    }

    fun formatFullWithRelative(raw: String?): String {
        val full = formatFull(raw)
        if (full.isBlank()) return ""
        val rel = formatRelative(raw)
        if (rel.isBlank() || rel == full) return full
        return "$full ($rel)"
    }

    private fun minutesLabel(value: Long): String {
        return when (value) {
            1L -> "\u0645\u0646\u0630 \u062f\u0642\u064a\u0642\u0629"
            2L -> "\u0645\u0646\u0630 \u062f\u0642\u064a\u0642\u062a\u064a\u0646"
            in 3L..10L -> "\u0645\u0646\u0630 ${n(value)} \u062f\u0642\u0627\u0626\u0642"
            else -> "\u0645\u0646\u0630 ${n(value)} \u062f\u0642\u064a\u0642\u0629"
        }
    }

    private fun hoursLabel(value: Long): String {
        return when (value) {
            1L -> "\u0645\u0646\u0630 \u0633\u0627\u0639\u0629"
            2L -> "\u0645\u0646\u0630 \u0633\u0627\u0639\u062a\u064a\u0646"
            in 3L..10L -> "\u0645\u0646\u0630 ${n(value)} \u0633\u0627\u0639\u0627\u062a"
            else -> "\u0645\u0646\u0630 ${n(value)} \u0633\u0627\u0639\u0629"
        }
    }

    private fun daysLabel(value: Long): String {
        return when (value) {
            1L -> "\u0645\u0646\u0630 \u064a\u0648\u0645"
            2L -> "\u0645\u0646\u0630 \u064a\u0648\u0645\u064a\u0646"
            in 3L..10L -> "\u0645\u0646\u0630 ${n(value)} \u0623\u064a\u0627\u0645"
            else -> "\u0645\u0646\u0630 ${n(value)} \u064a\u0648\u0645"
        }
    }

    private fun n(value: Long): String = toArabicIndic(value.toString())

    fun toArabicIndic(input: String): String {
        val out = StringBuilder(input.length)
        for (c in input) {
            out.append(
                when (c) {
                    '0' -> '\u0660'
                    '1' -> '\u0661'
                    '2' -> '\u0662'
                    '3' -> '\u0663'
                    '4' -> '\u0664'
                    '5' -> '\u0665'
                    '6' -> '\u0666'
                    '7' -> '\u0667'
                    '8' -> '\u0668'
                    '9' -> '\u0669'
                    else -> c
                }
            )
        }
        return out.toString()
    }

    private fun parseToCairo(raw: String?): java.time.ZonedDateTime? {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return null
        return try {
            Instant.parse(value).atZone(cairoZone)
        } catch (_: Exception) {
            try {
                OffsetDateTime.parse(value).atZoneSameInstant(cairoZone)
            } catch (_: Exception) {
                try {
                    LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).withZoneSameInstant(cairoZone)
                } catch (_: Exception) {
                    try {
                        val local = LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"))
                        local.atZone(ZoneId.systemDefault()).withZoneSameInstant(cairoZone)
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }
    }
}
