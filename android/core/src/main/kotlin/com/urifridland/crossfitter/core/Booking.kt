@file:UseSerializers(DaySerializer::class)

package com.urifridland.crossfitter.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.util.Locale

/** A class the user is signed up for. Waiting lists do not count. */
@Serializable
data class Booking(
    val day: Day,
    /** Class type, e.g. "CrossFit". */
    val name: String,
    /** Minutes after midnight, gym time. */
    val start: Int,
    val end: Int,
) {
    val timeText get() = "${clock(start)}–${clock(end)}"

    private fun clock(minutes: Int) = "%02d:%02d".format(Locale.ROOT, minutes / 60, minutes % 60)
}

/** When to ask for a result: at the chosen time, or shortly after the day's last class if that ends later. */
fun List<Booking>.reminderMinutes(day: Day, preferred: Int): Int =
    filter { it.day == day }.maxOfOrNull { minOf(it.end + 15, 24 * 60 - 1) }?.coerceAtLeast(preferred) ?: preferred
