package io.github.gycrosskit.location.amap

import io.github.gycrosskit.location.LocationClient
import io.github.gycrosskit.location.LocationFix
import io.github.gycrosskit.location.LocationOptions
import io.github.gycrosskit.location.LocationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AmapFallbackLocationClientTest {
    private val options = LocationOptions(maxAgeMillis = 0)
    private val systemFix = LocationResult.Available(LocationFix(31.2, 121.5, 20.0, 1_000))
    private val amapFix = LocationResult.Available(LocationFix(31.198, 121.504, 550.0, 1_099))

    @Test
    fun systemSuccessAndNonTimeoutFailuresNeverStartAmap() = verify {
        listOf(systemFix, LocationResult.PermissionMissing, LocationResult.ServiceDisabled,
            LocationResult.Unavailable).forEach { reply ->
            val client = client(system = { reply }, amap = { error("Unexpected AMap request") })
            assertSame(reply, client.currentLocation(options))
        }
    }

    @Test
    fun nativeTimeoutPassesOnlyRemainingBudgetAndReturnsVendorDataUnchanged() = verify {
        val stages = mutableListOf<Pair<String, Long>>()
        val client = client(
            system = { opt ->
                assertEquals(0L, opt.cacheMaxAgeMillis)
                stages += "system" to opt.timeoutMillis
                delay(4_123)
                LocationResult.TimedOut
            },
            amap = { opt ->
                stages += "amap" to opt.timeoutMillis
                amapFix
            },
        )

        assertSame(amapFix, client.currentLocation(options))
        assertEquals(listOf("system" to 4_000L, "amap" to 7_877L), stages)
    }

    @Test
    fun noFallbackOrShortDeadlineLeavesFullBudgetToSystem() = verify {
        var observed: LocationOptions? = null
        val system: suspend (LocationOptions) -> LocationResult = {
            observed = it
            LocationResult.TimedOut
        }
        val amap: suspend (LocationOptions) -> LocationResult = { error("Unexpected AMap request") }

        client(system, amap = null).currentLocation(options)
        assertSame(options, observed)

        val shortRequest = options.copy(timeoutMillis = 3_000)
        client(system, amap).currentLocation(shortRequest)
        assertSame(shortRequest, observed)
    }

    @Test
    fun expiredBudgetSkipsAmap() = verify {
        val expired = client(
            system = { delay(options.timeoutMillis); LocationResult.TimedOut },
            amap = { error("Unexpected AMap request after deadline") },
        )
        assertEquals(LocationResult.TimedOut, expired.currentLocation(options))
    }

    @Test
    fun vendorFailureIsReturnedAfterExactlyOneRequest() = verify {
        var attempts = 0
        val client = client(
            system = { LocationResult.TimedOut },
            amap = { attempts++; LocationResult.Unavailable },
        )
        assertEquals(LocationResult.Unavailable, client.currentLocation(options))
        assertEquals(1, attempts)
    }

    @Test
    fun ownerCancellationStopsCurrentStageWithoutStartingAnother() = verify {
        var started = false
        var released = false
        val waitingOnAmap = client(
            system = { delay(it.timeoutMillis); LocationResult.TimedOut },
            amap = {
                started = true
                try {
                    awaitCancellation()
                } finally {
                    released = true
                }
            },
        )
        val job = async { waitingOnAmap.currentLocation(options) }
        advanceTimeBy(4_000)
        runCurrent()
        assertTrue(started)
        job.cancelAndJoin()
        assertTrue(released)

        var fallbackStarted = false
        val waitingOnSystem = client(
            system = { awaitCancellation() },
            amap = { fallbackStarted = true; amapFix },
        )
        val another = async { waitingOnSystem.currentLocation(options) }
        runCurrent()
        another.cancelAndJoin()
        assertFalse(fallbackStarted)
    }

    private fun verify(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            block()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun TestScope.client(
        system: suspend (LocationOptions) -> LocationResult,
        amap: (suspend (LocationOptions) -> LocationResult)?,
    ) = AmapFallbackLocationClient(
        system = object : LocationClient {
            override suspend fun currentLocation(options: LocationOptions) = system(options)
        },
        amap = amap?.let { locate ->
            object : LocationClient {
                override suspend fun currentLocation(options: LocationOptions) = locate(options)
            }
        },
        elapsedRealtime = { currentTime },
    )
}
