@file:UseSerializers(DaySerializer::class)

package com.urifridland.crossfitter.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json

/** The file kept outside the app, in the same format as the iPhone app's. */
@Serializable
data class Backup(
    val benchmarks: List<BenchmarkEntry>,
    val crossfitStart: Day? = null,
    val lifts: List<LiftEntry>,
) {
    constructor(book: RecordBook, crossfitStart: Day?) : this(book.benchmarks, crossfitStart, book.lifts)

    val book get() = RecordBook(lifts, benchmarks)

    fun encoded(): String = pretty.encodeToString(serializer(), this)

    companion object {
        private val pretty = Json(CoreJson) { prettyPrint = true }
        fun decode(text: String): Backup = CoreJson.decodeFromString(serializer(), text)
    }
}
