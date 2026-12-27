package com.urifridland.crossfitter.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Runs the client against canned responses; nothing here reaches Arbox. */
class ArboxClientTest {
    private var last: ArboxClient.Request? = null
    private val tokens = ArboxClient.Tokens("test-access", "test-refresh")
    private val day = Day.parse("2026-12-27")

    private fun client(status: Int, body: String) = ArboxClient {
        last = it
        ArboxClient.Response(status, body)
    }

    @Test fun fetchesWorkoutWithSession() {
        val workout = client(200, """{"data":[[[{"comment":"Fran","box_categories":{"name":"WOD"}}]]]}""").workout(day, tokens)
        assertEquals(listOf("Fran"), workout.tracks.map { it.text })
        assertEquals("https://apiappv2.arboxapp.com/api/v2/logbook/workouts", last!!.url)
        assertEquals("""{"date":"2026-12-27"}""", last!!.body)
        assertEquals("test-access", last!!.headers["accesstoken"])
    }

    @Test fun readsOnlyClassesTheUserBooked() {
        val json = """{"data":[{"id":1,"date":"2026-12-27","time":"18:00","end_time":"19:00","user_booked":77,"user_in_standby":null,"box_categories":{"name":"CrossFit"}},{"id":2,"date":"2026-12-28","time":"07:00","end_time":"08:00","user_booked":null,"user_in_standby":5}]}"""
        assertEquals(listOf(Booking(day, "CrossFit", 1080, 1140)), ArboxClient.parseBookings(json))
        assertTrue(ArboxClient.parseBookings("""{"data":[]}""").isEmpty())
        assertFailsWith<ArboxException> { ArboxClient.parseBookings("""{"data":[{"id":1}]}""") }
        assertEquals(
            listOf(ArboxClient.Location(9, 14), ArboxClient.Location(9, 15)),
            ArboxClient.parseLocations("""{"data":[{"id":9,"locations_box":[{"id":14},{"id":15}]}]}"""))
    }

    @Test fun unauthorizedMeansExpiredSessionButWrongPasswordAtLogin() {
        val client = client(401, """{"statusCode":401,"error":{"message":"Unauthorized","messageToUser":"Forbidden","code":401},"data":null}""")
        assertFailsWith<ArboxException.SessionExpired> { client.workout(day, tokens) }
        assertEquals("Arbox answered: Wrong email or password (401)", assertFailsWith<ArboxException.Rejected> { client.login("a@example.com", "x") }.message)
        val real = client(512, """{"error":{"messageToUser":"inCorrectLoginDetails"}}""")
        assertEquals("Arbox answered: Wrong email or password (512)", assertFailsWith<ArboxException.Rejected> { real.login("a@example.com", "x") }.message)
    }

    @Test fun parsesNestedArboxWorkouts() {
        val json = """{"data":[[[{"comment":"Back squat<br>5x5 @ 80%","box_categories":{"name":"WOD "},"box_sections":{"name":"Strength"}}],[{"comment":"","box_categories":{"name":"WOD"}}]],[[{"comment":"Fran","box_categories":{"name":"Lifting"},"box_sections":null}]]]}"""
        assertEquals(
            listOf(WorkoutTrack("WOD", "Strength", "Back squat\n5x5 @ 80%"), WorkoutTrack("Lifting", "", "Fran")),
            ArboxClient.parseWorkouts(json))
        assertTrue(ArboxClient.parseWorkouts("""{"data":[]}""").isEmpty())
        assertFailsWith<ArboxException> { ArboxClient.parseWorkouts("""{"data":[{"body":"Fran"}]}""") }
        assertFailsWith<ArboxException> { ArboxClient.parseWorkouts("<html>") }
    }

    @Test fun parsesLogin() =
        assertEquals(ArboxClient.Tokens("abc", "def"), ArboxClient.parseLogin("""{"data":{"token":"abc","refreshToken":"def"}}"""))
}
