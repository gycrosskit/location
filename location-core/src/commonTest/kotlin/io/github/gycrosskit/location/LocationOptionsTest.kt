package io.github.gycrosskit.location

import kotlin.test.*

class LocationOptionsTest {
    @Test fun validatesAllOptionBoundsBeforeStartingNativeLocation() {
        for (timeout in listOf(-1L, 0L, Int.MAX_VALUE.toLong() + 1)) {
            assertFailsWith<IllegalArgumentException> { LocationOptions(timeoutMillis = timeout) }
        }
        assertFailsWith<IllegalArgumentException> { LocationOptions(maxAgeMillis = -1) }
        for (accuracy in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { LocationOptions(maxAccuracyMeters = accuracy) }
        }
        val realtime = LocationOptions(timeoutMillis = Int.MAX_VALUE.toLong(), maxAgeMillis = 0)
        val fix = LocationFix(-90.0, 180.0, 0.0, Long.MAX_VALUE)
        assertFalse(realtime.accepts(fix, Long.MAX_VALUE))
        assertFalse(LocationOptions(useCachedLocation = false).accepts(fix, Long.MAX_VALUE))
        assertTrue(LocationOptions(maxAgeMillis = Long.MAX_VALUE).accepts(fix.copy(timestampMillis = 0), Long.MAX_VALUE))
    }

    @Test fun cachedLocationUsesTimestampAndCoordinatesWithinConfiguredAge() {
        val options = LocationOptions(maxAgeMillis = 100)
        val fix = LocationFix(30.0, 120.0, -1.0, 900)
        assertTrue(options.accepts(fix, 1000))
        assertFalse(options.accepts(fix.copy(timestampMillis = 899), 1000))
        assertFalse(options.accepts(fix.copy(timestampMillis = -1), 1000))
        assertFalse(options.accepts(fix.copy(timestampMillis = 1001), 1000))
        assertFalse(options.accepts(fix.copy(latitude = Double.NaN), 1000))
        assertFalse(options.accepts(fix.copy(longitude = 181.0), 1000))
    }

    @Test fun currentLocationAcceptanceOnlyChecksCoordinates() {
        val options = LocationOptions(maxAgeMillis = 100, maxAccuracyMeters = 20.0)
        val fix = LocationFix(30.0, 120.0, Double.NaN, -1)
        assertTrue(options.acceptsUpdate(fix))
        assertTrue(options.acceptsUpdate(fix.copy(accuracyMeters = 20_000.0, timestampMillis = Long.MAX_VALUE)))
        assertFalse(options.acceptsUpdate(fix.copy(latitude = 91.0)))
        assertFalse(options.acceptsUpdate(fix.copy(longitude = Double.NEGATIVE_INFINITY)))
    }

}
