package io.github.gycrosskit.location

/**
 * 坐标保持定位来源返回的坐标系；不做地理编码或坐标转换。
 * @property latitude 纬度，角度，有效范围 -90..90。
 * @property longitude 经度，角度，有效范围 -180..180。
 * @property accuracyMeters 系统返回的水平精度半径（米），缺失时保留未知值。
 * @property timestampMillis 系统返回的 Unix 毫秒时间。仅复用缓存时要求时间有效。
 */
data class LocationFix(val latitude: Double, val longitude: Double, val accuracyMeters: Double, val timestampMillis: Long)

/**
 * 单次定位的请求条件；构造时拒绝无效参数，不自动弹出权限框。
 * @property timeoutMillis 等待期限，毫秒，1..Int.MAX_VALUE；默认 12000。
 * @property maxAgeMillis 最大缓存年龄，毫秒，非负；默认 300000，0 时直接请求系统定位。
 * @property useCachedLocation 兼容原调用；false 等同于将缓存时长设为 0。
 * @property maxAccuracyMeters iOS 的系统请求精度提示，米，有限且非负；默认 500。
 */
data class LocationOptions(
    val timeoutMillis: Long = 12_000,
    val maxAgeMillis: Long = 300_000,
    val maxAccuracyMeters: Double = 500.0,
    val useCachedLocation: Boolean = true,
) {
    init {
        require(timeoutMillis in 1..Int.MAX_VALUE.toLong())
        require(maxAgeMillis >= 0)
        require(maxAccuracyMeters.isFinite() && maxAccuracyMeters >= 0)
    }

    val cacheMaxAgeMillis: Long get() = if (useCachedLocation) maxAgeMillis else 0

    /**
     * 检查缓存坐标与年龄，超过时长或时间异常时重新定位。
     * @param fix 待验收的原始读数。
     * @param nowMillis 读取时的 Unix epoch 毫秒，不使用单调计时。
     */
    fun accepts(fix: LocationFix, nowMillis: Long): Boolean =
        cacheMaxAgeMillis > 0 && acceptsUpdate(fix) &&
            fix.timestampMillis in 0..nowMillis && nowMillis - fix.timestampMillis <= cacheMaxAgeMillis

    /** 实时回执的精度和时间作为元数据返回，只检查坐标本身。 */
    fun acceptsUpdate(fix: LocationFix): Boolean =
        fix.latitude in -90.0..90.0 && fix.longitude in -180.0..180.0

    @Deprecated("实时位置不再按时间戳判断", ReplaceWith("acceptsUpdate(fix)"))
    @Suppress("UNUSED_PARAMETER")
    fun acceptsUpdate(fix: LocationFix, nowMillis: Long): Boolean = acceptsUpdate(fix)
}

/** 单次定位终态；协程取消抛出 CancellationException，不转换为这里的失败值。 */
sealed interface LocationResult {
    /** 验收通过的原始坐标及系统元数据。 */
    data class Available(val fix: LocationFix) : LocationResult
    /** 缺少授权或等待期间授权被撤销。 */
    data object PermissionMissing : LocationResult
    /** 系统定位服务关闭。 */
    data object ServiceDisabled : LocationResult
    /** 期限内没有符合验收条件的读数。 */
    data object TimedOut : LocationResult
    /** 系统能力不可用或未分类的 SDK 失败。 */
    data object Unavailable : LocationResult
}

/** 权限由宿主提前申请；取消调用协程会释放系统定位监听。 */
interface LocationClient {
    /**
     * 允许缓存时优先返回合格缓存，否则等待系统读数；取消/完成后释放本次系统监听。
     * @param options 本次超时与读数条件，省略时使用 LocationOptions 默认值。
     */
    suspend fun currentLocation(options: LocationOptions = LocationOptions()): LocationResult
}
