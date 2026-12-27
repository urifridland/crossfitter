@file:UseSerializers(DaySerializer::class)

package com.urifridland.crossfitter.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Everything the watch shows, sent from the phone as one replaceable snapshot. */
@Serializable
data class WatchSnapshot(
    val book: RecordBook = RecordBook(),
    val workouts: List<DayWorkout> = emptyList(),
    /** Entries the phone already received from the watch, including ones deleted since. */
    val receivedIds: List<String> = emptyList(),
    val crossfitStart: Day? = null,
) {
    /** Compressed, because the Wear data layer rejects items above 100 KB. */
    fun encoded(): ByteArray = ByteArrayOutputStream().also { bytes ->
        GZIPOutputStream(bytes).use { it.write(CoreJson.encodeToString(serializer(), this).toByteArray()) }
    }.toByteArray()

    companion object {
        const val PATH = "/snapshot"

        fun decode(data: ByteArray): WatchSnapshot =
            CoreJson.decodeFromString(serializer(), GZIPInputStream(data.inputStream()).use { it.readBytes().decodeToString() })
    }
}

/** One result logged on the watch. */
@Serializable
data class WatchEntry(val lift: LiftEntry? = null, val benchmark: BenchmarkEntry? = null) {
    val id get() = lift?.id ?: benchmark!!.id
    val path get() = "$PATH_PREFIX$id"

    fun encoded(): ByteArray = CoreJson.encodeToString(serializer(), this).toByteArray()

    companion object {
        const val PATH_PREFIX = "/entry/"

        fun decode(data: ByteArray): WatchEntry = CoreJson.decodeFromString(serializer(), data.decodeToString())
    }
}
