# 更新日志

## HAR 2.0.2（候选）

- HAR 最低版本调整为 HarmonyOS 5.0.2（API 14），目标 API 22 不变。定位前及超时时使用应用访问令牌复查粗略定位权限，保留缓存与取消行为。

## 2.0.0

- 三端定位统一以 `maxAgeMillis` 控制缓存，时长为 0 时立即发起系统定位，旧 `useCachedLocation=false` 保持兼容。
- 实时结果和 Kuikly 回执校验经纬度，精度和定位时间作为附加信息。缓存复用使用定位时间判断时效，iOS 保留 Core Location 无效坐标处理。
- 先前将 `maxAccuracyMeters` 当作成功门槛的调用方，应按自身业务精度要求处理结果。

## 1.0.3

- 修复 iOS 将无限制的结果验收阈值传入系统请求精度，导致 CoreLocation 拒绝注册定位的问题；分别映射大概位置与精确位置授权，结果验收条件保持不变。
- Maven、Git Pod 与 HAR/OHPM 版本对齐为 `1.0.3`；宿主用户已确认 iOS 真机定位恢复，发布与各渠道消费结果以发行回执为准。

## 1.0.2

- `useCachedLocation` 默认开启缓存，设为 `false` 时每次请求系统定位；`maxAgeMillis` 仅用于缓存；新系统监听回调不再按缓存年龄过滤，仍校验坐标、精度和时间戳。

## Native/HAR 1.0.1

- iOS Git Pod 使用 `native-1.0.1`，HAR/OHPM 使用 `har-1.0.1`；Maven 保留 `1.0.1`，不重发未修改的 KMP 产物。
- Renderer 版本由宿主选择：Pod 声明 `>= 2.29.1, < 3.0`，HAR 声明 `^2.29.1`；范围不代替实际消费验证。
- 旧 Tag/归档/摘要保持不变；发布与精确公开消费状态见对应 Release，设备验收单独记录。

## 1.0.1（待发布）

- 修复 Android API30+ 粗略授权下 GPS 可用性、Provider 切换与定位总开关判断；缓存/新读数仍按原时效与精度过滤，取消释放监听。
- 公开 API 无新增或删除，使用 patch 版本。Maven core/Kuikly 同为 `1.0.1`；未变的 Git Pod 与 HAR 沿用 `1.0.0`，不为空发版。
- Android SDK 回归、冻结产物、新版本公开消费与真机定位分别验收，旧结果不转记为本轮通过。

## 1.0.0（2026-10-26）

- Maven、iOS Pod 与 OHPM 统一版本为 1.0.0；同仓模块使用同版，Kuikly 配套保持 2.29.1。
- 本地源码/产物消费与设备、远程发布验收分别记录；不覆盖旧标签或修改历史发布字节。

## 0.1.5（2026-10-08）

- OHOS先检查系统缓存；iOS CoreLocation暂态错误继续等，权限/服务变化正确分类。
- 更新功能、测试覆盖与平台差异文档；设备业务验收范围保持明确。

## 0.1.2

Kuikly watchdog 以请求期限加 2 秒回执余量、构造器指定最短等待中的较大者结算，避免提前截断长请求；超时明确返回 TimedOut，空原生回执保持 Unavailable。现有 10 秒请求/12 秒桥接等待保持。

| 渠道 | 本轮版本 | 状态 |
| --- | --- | --- |
| Maven core/Kuikly | 0.1.2 | JitPack 全文件/hash 与 Android/OHOS/三 iOS 编译、Simulator 链接通过 |
| HarmonyOS HAR | 0.1.1 | 原生源码未变，沿用旧 Release 已验产物 |


历史版本与验证范围见 [Releases](https://github.com/gycrosskit/location/releases)；真实消费与 Registry 状态见本轮发布验收。
