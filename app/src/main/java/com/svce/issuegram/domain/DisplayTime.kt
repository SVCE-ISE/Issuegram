package com.svce.issuegram.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DisplayTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d · h:mm a", Locale.getDefault())

fun displayTime(value: String?): String {
    if (value.isNullOrBlank()) return ""
    return try {
        DisplayTimeFormatter.withZone(ZoneId.systemDefault()).format(Instant.parse(value))
    } catch (_: Exception) {
        value
    }
}
