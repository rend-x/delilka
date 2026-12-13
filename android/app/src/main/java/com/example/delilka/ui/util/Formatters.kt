package com.example.delilka.ui.util

import kotlin.math.abs

fun Long.toRubString(showPlusSign: Boolean = false): String {
    val absMinor = abs(this)
    val rubles = absMinor / 100
    val kopecks = absMinor % 100

    val rublesFormatted = rubles.toString()
        .reversed()
        .chunked(3)
        .joinToString(" ")
        .reversed()

    val sign = when {
        this < 0L -> "−"
        this > 0L && showPlusSign -> "+"
        else -> ""
    }

    return if (kopecks == 0L) {
        "$sign$rublesFormatted ₽"
    } else {
        "$sign$rublesFormatted,${kopecks.toString().padStart(2, '0')} ₽"
    }
}

fun formatMembersCount(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "участников"
        mod10 == 1 -> "участник"
        mod10 in 2..4 -> "участника"
        else -> "участников"
    }
    return "$count $word"
}