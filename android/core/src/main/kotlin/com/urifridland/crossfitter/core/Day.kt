package com.urifridland.crossfitter.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import java.time.DateTimeException
import java.time.LocalDate

/** A calendar date without a time zone, so a PR never shifts to another day when travelling. */
typealias Day = LocalDate

/** Omits nulls and keeps defaults, because the iPhone app reads the same backup file. */
val CoreJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

object DaySerializer : KSerializer<Day> {
    override val descriptor = PrimitiveSerialDescriptor("Day", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Day) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Day {
        val text = decoder.decodeString()
        try {
            return LocalDate.parse(text)
        } catch (e: DateTimeException) {
            throw SerializationException("Expected yyyy-MM-dd, got '$text'", e)
        }
    }
}
