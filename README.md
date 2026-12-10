# GY CrossKit Location

新版 Maven 发布由 Jenkins 生成同版本归档、`source-receipt.json` 和 `SHA256SUMS`。JitPack 核对标签来源、归档尺寸和摘要后安装同一份制品。历史发布按原版本 Tag 复验。

Kuikly 由宿主统一选择版本；组件构建基线、允许范围及消费验证边界见[功能与平台差异](docs/功能与平台差异.md#kuikly-版本与宿主选择)。

> 本文对应 `2.0.0`，发布及精确渠道消费以对应发行回执为准。

组件构建最低基线为 Kuikly 2.29.1；允许范围、宿主选择及 2.30 消费边界见[功能与平台差异](docs/功能与平台差异.md#kuikly-版本与宿主选择)。历史 Tag 与验收记录保持原范围。

Maven 为 `2.0.0`，iOS 通过 Git Pod `native-2.0.0` 接入；API 20 兼容 HAR／私有 OHPM 候选为 `2.0.1`。既有 [Maven 1.0.0](https://github.com/gycrosskit/location/releases/tag/1.0.0) 与 [HAR 1.0.0](https://github.com/gycrosskit/location/releases/tag/har-1.0.0) 保留原 Tag 和字节；OHPM Registry 是否可安装须独立核验。

## 当前功能与平台边界

core 提供前台单次定位、可选缓存、坐标校验与取消；不提供地图或页面 UI，location-kuikly提供三端调用侧与 Android/iOS receiver。

当前测试覆盖、执行时点和未验收项集中见[验证范围](docs/功能与平台差异.md#验证范围)，复现命令见[开发与验证](docs/开发与验证.md)。

[历史完整源码审查](docs/完整源码审查.md) 列出全部生产文件、公开调用链、实际验证与未测项。

前台单次定位，提供权限/服务状态、取消、超时、缓存时效和坐标校验。保留系统原始坐标；权限申请、地址查询、坐标转换和业务精度要求由宿主负责。

## 平台与要求

| 平台 | 接入方式 | 系统要求 |
| --- | --- | --- |
| Android | KMP `location-core`，`LocationManager` | API 24+ |
| iOS | KMP `location-core`，`CoreLocation` | iOS 14+（使用实例 `authorizationStatus` API） |
| HarmonyOS | 原生 `location-native` HAR，`geoLocationManager` | HAR 目标 API 22，最低兼容 API 20 |

KMP 使用 Kotlin `2.2.21-1.0.0`、coroutines `1.10.2`。`location-kuikly` 提供三端调用侧与 Android/iOS receiver，core 的 `ohosArm64` 变体只含公共 API。不提供 Swift Package；JVM 变体只含公共 API/数据与测试逻辑，无 JVM 定位实现。

Android 可选安装 `location-amap`，在系统定位阶段超时后尝试一次高德，沿用 `LocationClient` 和 Kuikly 模块回执。Key、隐私同意和依赖接线见 [Android 可选高德兜底](docs/接入指南.md#android-可选高德兜底)。

## 架构与调用流程

`LocationClient` 统一单次定位契约，Android/iOS 使用系统定位，OHOS 经 HAR `LocationClient` 与 Kuikly `GycLocationModule` 接线。宿主负责前台授权和坐标业务处理，每个请求独立清理监听。

缓存、精度、取消与平台差异见[功能合同](docs/功能与平台差异.md)，注册示例见[接入指南](docs/接入指南.md)。源码职责和关系统一由 [AOCI 索引](aoci.txt)维护。

## 安装

以下为 `2.0.0` 的 Maven 坐标。

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        maven("https://jitpack.io")
        maven("https://maven.eazytec-cloud.com/nexus/repository/maven-public/")
        google()
        mavenCentral()
    }
}
```

```kotlin
commonMain.dependencies {
    implementation("com.github.gycrosskit.location:location-core:2.0.0")
}
ohosArm64Main.dependencies {
    implementation("com.github.gycrosskit.location:location-kuikly:2.0.0")
}
```

HarmonyOS 原生包候选 `2.0.1` 通过私仓独立安装；历史 [1.0.0 Release HAR](https://github.com/gycrosskit/location/releases/tag/har-1.0.0) 与 Registry 可安装性分别核验，下方命令须在调用方已配置私仓只读 scope 的会话中执行，并以精确 Registry 查询/安装结果为准：

```sh
ohpm install @gycrosskit/location-native@2.0.1
```

## 最小使用

```kotlin
import io.github.gycrosskit.location.*

val client: LocationClient = AndroidLocationClient(context)
// iOS 平台入口用 IosLocationClient()。
// 先取得权限，再在页面生命周期绑定的协程中调用：
val result = client.currentLocation(LocationOptions(
    timeoutMillis = 12_000,
    maxAgeMillis = 0,
))
when (result) {
    is LocationResult.Available -> {
        val latitude = result.fix.latitude
        val longitude = result.fix.longitude
        // 交给宿主使用，fix 还包含精度和 Unix 毫秒时间。
    }
    LocationResult.PermissionMissing -> { /* 申请权限或展示引导 */ }
    LocationResult.ServiceDisabled -> { /* 展示系统定位服务引导 */ }
    LocationResult.TimedOut, LocationResult.Unavailable -> { /* 提示重试 */ }
}
```

HarmonyOS 的 `LocationClient.currentLocation` 返回带 `result` Promise 和 `cancel()` 的请求，见接入指南。

## 权限与生命周期

iOS 等待定位期间授权改为 `Restricted` 与 `Denied` 均返回 `PermissionMissing`。

Android 声明并取得 `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`；iOS 填写 `NSLocationWhenInUseUsageDescription` 并提前授权；HarmonyOS 申请 `ohos.permission.APPROXIMATELY_LOCATION`，精确定位另加 `ohos.permission.LOCATION`。

定位缓存由 `maxAgeMillis` 控制。设为 `0` 时跳过显式读取组件缓存及系统上次位置，发起实时请求；设为正值时，优先使用未过期且坐标有效的缓存，缓存不可用时发起实时请求。默认缓存时长为 300 秒；旧参数 `useCachedLocation=false` 等同于时长 `0`。系统启动定位后仍可能先回调已有读数。

成功结果始终带有有效经纬度。实时回调的精度和时间戳作为系统元数据返回；只有复用缓存时才根据时间戳判断时效。iOS 会丢弃 Core Location 以负精度标记的无效坐标；原 `maxAccuracyMeters` 继续用于 iOS 的系统请求精度提示。

KMP 请求完成、超时或协程取消时释放本次监听，HarmonyOS 由页面销毁时调用请求的 `cancel()`。Android 监听设备上授权允许的 GPS 和网络定位源。Android 11 起粗略授权可接收 GPS 的系统模糊化位置，API24–29 粗略授权仅使用网络。定位只面向前台单次请求，缓存保存在内存中，设备行为单独验收。

## 文档与帮助

- [接入指南](docs/接入指南.md)：平台初始化、权限声明和生命周期。
- [开发与验证](docs/开发与验证.md)：源码构建、检查命令与验收范围。
- [版本与发行说明](https://github.com/gycrosskit/location/releases)、[问题反馈](https://github.com/gycrosskit/location/issues)。

Apache-2.0，见 [LICENSE](LICENSE)。

<a id="011-候选kuikly-单次定位"></a>

## Kuikly 单次定位

使用 `location-kuikly` 与原生 `GycLocationModule`，每个 Page 各注册一个对应 Module；依赖版本见上方安装章节。

```kotlin
val location = io.github.gycrosskit.location.kuikly.LocationModule(bridgeTimeoutMillis = 12_000)
val result = location.currentLocation(LocationOptions(timeoutMillis = 10_000, maxAgeMillis = 0))
// pageWillDestroy: location.dispose()
```

宿主映射业务坐标和结果。协程取消、超时和 dispose 同时取消原生定位，按 requestId 隔离每次请求。桥接回执确保经纬度有效，缺失的精度或时间戳以 `-1` 表示未知。
## 历史发布记录

以下记录保留对应版本、渠道与验收时点，不替代顶部当前功能和安装基线。

- <a id="013-发布状态"></a>[0.1.3 发布验收](docs/0.1.3发布验收.md)。
- <a id="012-历史-prerelease"></a>[0.1.2 发布验收与 watchdog 合同](docs/发布验收-0.1.2.md)、[对应更新日志](CHANGELOG.md#012)。
- <a id="011-历史-prerelease"></a>[0.1.1 Kuikly 候选与远程发布验收](verification-consumer/候选验收.md)。

## 自动回归

源码回归使用 `component-ci/verify`，见[统一远程验证（Jenkins）](https://github.com/gycrosskit/.github/blob/main/docs/统一远程验证.md)，按已推送源码 ref/SHA 选择对应组件；平台命令与参数以受信 Jenkins recipe 为准。实际执行范围、测试数量、结果与耗时以绑定源码/CI SHA 的构建回执为准，轻量检查或跳过不算平台测试通过。

新版本按[发布流程](https://github.com/gycrosskit/.github/blob/main/docs/发布流程.md)执行 `component-ci/release`。按渠道绑定准确的源码 SHA、版本和必要的 Tag，在同一次 Run 冻结候选并核对远端制品，保留发布和消费回执。

OHOS KLIB 编译不代表 HAR 构建、ohpm 上架或真机验收。HAR 通过统一入口独立构建与消费，各阶段以对应准确源码 SHA 的回执为准。

阶段、缓存、有限网络重试、失败记录与证据边界见[共用 CI 规则](https://github.com/gycrosskit/.github/blob/main/docs/持续集成门禁.md)；本库实际平台命令以 Jenkins 的固定版本 recipe 为准。源码通过、远程消费、HAR/ohpm 与设备验收分别记录。

历史 `0.1.3` 的 iOS KLIB 引用了 SDK 26 的 `_LocationEssentials`。当前源码与发布消费者统一以 Xcode/iOS SDK 27.1 编译，仍实查该框架，Simulator 验收采用共用 CI 的 runtime 27.0 基线；不绑定某台机器的 Xcode 安装路径。该构建 SDK 变更不提高组件现有 iOS 14+ 的 deployment target，也不新增系统 API。此处配置已调整，真实 SDK 验收结果仍以本轮准确 SHA 的回执为准。
