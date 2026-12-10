package io.github.gycrosskit.location.amap

import android.content.Context
import android.os.SystemClock
import io.github.gycrosskit.location.AndroidLocationClient
import io.github.gycrosskit.location.LocationClient
import io.github.gycrosskit.location.LocationOptions
import io.github.gycrosskit.location.LocationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val AMAP_BUDGET_MILLIS = 8_000L
private const val MINIMUM_TOTAL_MILLIS = 12_000L

/**
 * Android 单次定位，系统定位阶段超时后尝试一次高德，结果沿用 [LocationResult]。
 *
 * [apiKey] 是当前 Android 应用的高德 SDK Key。宿主仅在已披露高德定位 SDK、
 * 已展示隐私政策且用户已同意后启用此客户端。
 */
class AmapFallbackLocationClient internal constructor(
    private val system: LocationClient,
    private val amap: LocationClient?,
    private val elapsedRealtime: () -> Long,
) : LocationClient {
    constructor(context: Context, apiKey: String) : this(
        system = AndroidLocationClient(context),
        amap = if (apiKey.isBlank()) null else AmapSingleLocationClient(context, apiKey),
        elapsedRealtime = SystemClock::elapsedRealtime,
    )

    override suspend fun currentLocation(options: LocationOptions): LocationResult = withContext(Dispatchers.Main.immediate) {
        if (amap == null || options.timeoutMillis < MINIMUM_TOTAL_MILLIS) {
            return@withContext system.currentLocation(options)
        }

        val deadline = elapsedRealtime() + options.timeoutMillis
        val result = system.currentLocation(options.copy(timeoutMillis = options.timeoutMillis - AMAP_BUDGET_MILLIS))
        if (result != LocationResult.TimedOut) return@withContext result

        // 系统监听清理后再交出剩余时间，同一请求不会叠加两个完整超时。
        val remaining = deadline - elapsedRealtime()
        if (remaining <= 0) return@withContext LocationResult.TimedOut
        amap.currentLocation(options.copy(timeoutMillis = remaining))
    }
}
