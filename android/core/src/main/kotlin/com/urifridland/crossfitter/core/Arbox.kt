package com.urifridland.crossfitter.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.logging.Logger

private val log = Logger.getLogger("arbox")

sealed class ArboxException(message: String) : IOException(message) {
    class SessionExpired : ArboxException("Your Arbox session has expired. Sign in again.")
    class Rejected(val status: Int, val reason: String) : ArboxException("Arbox answered: $reason ($status)")
    class UnexpectedFormat(detail: String) :
        ArboxException("Arbox sent something this app can't read ($detail). Its private API may have changed.")
}

/** Talks to the private API behind the Arbox members app. It is undocumented and may change without notice. Calls block. */
class ArboxClient(private val transport: (Request) -> Response = ::overHttp) {
    @Serializable
    data class Tokens(val access: String, val refresh: String? = null) {
        override fun toString() = "Tokens(hidden)"
    }

    class Request(val method: String, val url: String, val headers: Map<String, String>, val body: String?)
    class Response(val status: Int, val body: String)

    fun login(email: String, password: String): Tokens = try {
        parseLogin(send("POST", "user/login", buildJsonObject { put("email", email); put("password", password) }, null))
    } catch (_: ArboxException.SessionExpired) {
        throw ArboxException.Rejected(401, WRONG_LOGIN)
    } catch (e: ArboxException.Rejected) {
        throw if (e.reason == "inCorrectLoginDetails") ArboxException.Rejected(e.status, WRONG_LOGIN) else e
    }

    fun workout(day: Day, tokens: Tokens): DayWorkout {
        val body = send("POST", "logbook/workouts", buildJsonObject { put("date", day.toString()) }, tokens)
        val tracks = parseWorkouts(body)
        log.info("Arbox workouts for $day: ${body.length} characters, ${tracks.size} tracks")
        return DayWorkout(day, tracks)
    }

    /** The user's classes between two days, across every location of their gym. */
    fun bookings(first: Day, last: Day, tokens: Tokens): List<Booking> {
        val locations = parseLocations(send("GET", "boxes/locations", null, tokens))
        val bookings = locations.flatMap { location ->
            parseBookings(send("POST", "schedule/betweenDates", buildJsonObject {
                put("from", "${first}T00:00:00.000Z")
                put("to", "${last}T23:59:59.000Z")
                put("locations_box_id", location.id)
                put("boxes_id", location.gym)
            }, tokens))
        }
        log.info("Arbox bookings $first to $last: ${bookings.size} in ${locations.size} locations")
        return bookings.sortedWith(compareBy({ it.day }, { it.start }))
    }

    private fun send(method: String, path: String, body: JsonObject?, tokens: Tokens?): String {
        val headers = buildMap {
            put("content-type", "application/json")
            put("accept", "application/json")
            put("whitelabel", "Arbox")
            put("version", "13")
            put("referername", "app")
            tokens?.let { put("accesstoken", it.access) }
            tokens?.refresh?.let { put("refreshtoken", it) }
        }
        val response = transport(Request(method, BASE + path, headers, body?.toString()))
        if (response.status !in 200..299) {
            val message = errorMessage(response.body) ?: "HTTP error"
            log.severe("Arbox $method $path returned HTTP ${response.status}, authenticated=${tokens != null}, message=$message")
            throw if (response.status == 401) ArboxException.SessionExpired() else ArboxException.Rejected(response.status, message)
        }
        return response.body
    }

    data class Location(val gym: Int, val id: Int)

    companion object {
        private const val BASE = "https://apiappv2.arboxapp.com/api/v2/"
        private const val WRONG_LOGIN = "Wrong email or password"

        private fun overHttp(request: Request): Response {
            val connection = URI(request.url).toURL().openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 20_000
                connection.readTimeout = 20_000
                connection.requestMethod = request.method
                request.headers.forEach(connection::setRequestProperty)
                if (request.body != null) {
                    connection.doOutput = true
                    connection.outputStream.use { it.write(request.body.toByteArray()) }
                }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                return Response(status, stream?.use { it.readBytes().decodeToString() } ?: "")
            } finally {
                connection.disconnect()
            }
        }

        private operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)
        private val JsonElement?.string get() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
        private val JsonElement?.int get() = (this as? JsonPrimitive)?.intOrNull

        private fun parse(body: String): JsonElement? = try {
            Json.parseToJsonElement(body)
        } catch (_: SerializationException) {
            null
        }

        private fun errorMessage(body: String): String? {
            val error = parse(body)["error"]
            return error["messageToUser"].string ?: error["message"].string
        }

        fun parseLogin(body: String): Tokens {
            val user = parse(body)["data"]
            val token = user["token"].string ?: throw ArboxException.UnexpectedFormat("login response without a token")
            return Tokens(token, user["refreshToken"].string)
        }

        /** Workouts arrive as arrays nested to varying depth; every object with a `comment` is one block of coach text. */
        fun parseWorkouts(body: String): List<WorkoutTrack> {
            val content = parse(body)["data"] ?: throw ArboxException.UnexpectedFormat("workout response without data")
            val tracks = linkedSetOf<WorkoutTrack>()
            var objectCount = 0
            var sawComment = false
            fun collect(node: JsonElement) {
                if (node is JsonArray) node.forEach(::collect)
                if (node !is JsonObject) return
                objectCount++
                sawComment = sawComment || "comment" in node
                val comment = node["comment"].string
                if (comment == null) {
                    node.values.forEach(::collect)
                } else {
                    val text = plainText(comment)
                    if (text.isNotEmpty()) tracks += WorkoutTrack(name(node["box_categories"]) ?: "Workout", name(node["box_sections"]) ?: "", text)
                }
            }
            collect(content)
            if (objectCount > 0 && !sawComment) {
                log.severe("Arbox workout payload had $objectCount objects but no comment field, ${body.length} characters")
                throw ArboxException.UnexpectedFormat("workouts without coach text")
            }
            return tracks.toList()
        }

        fun parseLocations(body: String): List<Location> {
            val locations = (parse(body)["data"] as? JsonArray).orEmpty().flatMap { gym ->
                val gymId = gym["id"].int ?: return@flatMap emptyList()
                (gym["locations_box"] as? JsonArray).orEmpty().mapNotNull { it["id"].int }.map { Location(gymId, it) }
            }
            return locations.ifEmpty { throw ArboxException.UnexpectedFormat("no gym locations") }
        }

        fun parseBookings(body: String): List<Booking> {
            val classes = parse(body)["data"] as? JsonArray ?: throw ArboxException.UnexpectedFormat("schedule without classes")
            if (classes.isNotEmpty() && classes.none { it is JsonObject && "user_booked" in it }) {
                throw ArboxException.UnexpectedFormat("classes without booking status")
            }
            return classes.filter { (it["user_booked"].int ?: 0) != 0 }.map { item ->
                val day = item["date"].string?.take(10)?.let { runCatching { Day.parse(it) }.getOrNull() }
                val start = minutes(item["time"])
                val end = minutes(item["end_time"])
                if (day == null || start == null || end == null) throw ArboxException.UnexpectedFormat("a booked class without a date or time")
                Booking(day, name(item["box_categories"]) ?: "Class", start, end)
            }
        }

        private fun minutes(clock: JsonElement?): Int? {
            val parts = clock.string?.split(":")?.mapNotNull { it.toIntOrNull() } ?: return null
            return if (parts.size >= 2) parts[0] * 60 + parts[1] else null
        }

        private fun name(value: JsonElement?): String? = value["name"].string?.trim()

        private val lineBreak = Regex("""<br\s*/?>|</(?:p|div|li)>""", RegexOption.IGNORE_CASE)
        private val tag = Regex("""</?[a-zA-Z][^>]*>""")

        private fun plainText(html: String): String = html.replace(lineBreak, "\n").replace(tag, "")
            .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
            .replace("\r\n", "\n").trim()
    }
}
