package com.maverick.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Town for the weather from the IP lookup answers (made-up places). */
class WeatherLocationTest {
    @Test
    fun ipWhoIs() {
        assertEquals(City("Springfield", 12.5, -3.25), WeatherRepository.parseIpWhoIs("""{"success":true,"city":"Springfield","latitude":12.5,"longitude":-3.25}"""))
        assertNull(WeatherRepository.parseIpWhoIs("""{"success":false,"message":"Reserved range"}"""))
    }

    @Test
    fun ipApi() {
        assertEquals(City("Shelbyville", 1.0, 2.0), WeatherRepository.parseIpApi("""{"city":"Shelbyville","latitude":1.0,"longitude":2.0}"""))
        assertNull(WeatherRepository.parseIpApi("""{"error":true,"reason":"RateLimited"}"""))
        assertNull(WeatherRepository.parseIpApi("""{"city":"Nowhere"}"""))
    }
}
