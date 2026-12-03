package com.example.data

/**
 * Normalizes a phone number to digits only, including country code (no "+").
 * Bangladesh local format 01XXXXXXXXX becomes 8801XXXXXXXXX.
 * Returns null when the number looks invalid.
 */
fun normalizePhone(raw: String): String? {
    val trimmed = raw.trim()
    val hasPlus = trimmed.startsWith("+")
    var digits = trimmed.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    if (!hasPlus) {
        if (digits.startsWith("00")) {
            digits = digits.removePrefix("00")
        } else if (digits.length == 11 && digits.startsWith("01")) {
            digits = "88$digits"
        }
    }
    return if (digits.length in 8..15) digits else null
}

fun formatPhone(normalized: String): String = "+$normalized"
