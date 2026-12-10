package io.github.gycrosskit.location.amap

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import com.amap.api.location.AMapLocation
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import io.github.gycrosskit.location.LocationClient
import io.github.gycrosskit.location.LocationFix
import io.github.gycrosskit.location.LocationOptions
import io.github.gycrosskit.location.LocationResult
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal class AmapSingleLocationClient(
    context: Context,
    private val apiKey: String,
) : LocationClient {
    private val context = context.applicationContext

    override suspend fun currentLocation(options: LocationOptions): LocationResult {
        val deadline = SystemClock.elapsedRealtime() + options.timeoutMillis
        var client: AMapLocationClient? = null
        return try {
            accessFailure()?.let { return it }
            val budget = deadline - SystemClock.elapsedRealtime()
            if (budget <= 0) return LocationResult.TimedOut

            val reply = withTimeoutOrNull(budget) {
                AMapLocationClient.updatePrivacyShow(context, true, true)
                AMapLocationClient.updatePrivacyAgree(context, true)
                AMapLocationClient.setApiKey(apiKey)
                AMapLocationClientOption.setLocationProtocol(AMapLocationClientOption.AMapLocationProtocol.HTTPS)
                val sdk = AMapLocationClient(context)
                client = sdk
                currentCoroutineContext().ensureActive()
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining <= 0) return@withTimeoutOrNull null

                sdk.setLocationOption(AMapLocationClientOption().apply {
                    setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy)
                    setOnceLocation(true)
                    setNeedAddress(false)
                    setLocationCacheEnable(false)
                    setCacheCallBack(false)
                    setOffset(false)
                    setHttpTimeOut(remaining)
                })
                awaitReply(sdk)
            }
            accessFailure()?.let { return it }
            if (reply == null) LocationResult.TimedOut
            else mapResult(reply.location, options)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            accessFailure() ?: LocationResult.Unavailable
        } finally {
            client?.let { sdk ->
                runCatching { sdk.stopLocation() }
                runCatching { sdk.onDestroy() }
            }
        }
    }

    private suspend fun awaitReply(client: AMapLocationClient): AmapReply = suspendCancellableCoroutine { pending ->
        val delivered = AtomicBoolean()
        client.setLocationListener { location ->
            if (pending.isActive && delivered.compareAndSet(false, true)) pending.resume(AmapReply(location))
        }
        if (pending.isActive) client.startLocation()
    }

    private fun mapResult(location: AMapLocation?, options: LocationOptions): LocationResult {
        if (location == null || location.errorCode != 0) return LocationResult.Unavailable
        val fix = LocationFix(location.latitude, location.longitude, location.accuracy.toDouble(), location.time)
        return if (options.acceptsUpdate(fix)) LocationResult.Available(fix) else LocationResult.Unavailable
    }

    private fun accessFailure(): LocationResult? {
        val hasFine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return LocationResult.PermissionMissing
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return LocationResult.Unavailable
        val enabled = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) manager.isLocationEnabled
            else manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) || manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        }.getOrElse { return LocationResult.Unavailable }
        return if (enabled) null else LocationResult.ServiceDisabled
    }

    private data class AmapReply(val location: AMapLocation?)
}
