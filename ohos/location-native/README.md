# @gycrosskit/location-native

> 本文对应 `2.0.0`，发布及精确渠道消费以对应发行回执为准。

下列命令使用私有 OHPM，须核验精确版本是否可安装。

前台单次定位，支持超时、缓存时效和取消。当前 HAR target/compatible SDK 为 HarmonyOS API 22。

先使用调用方现有的私仓只读 scope 配置，再安装精确版本：

```sh
ohpm install @gycrosskit/location-native@2.0.0
```

```typescript
import { LocationClient, LocationOptions } from '@gycrosskit/location-native';
const client = new LocationClient();
const request = client.currentLocation(new LocationOptions());
const result = await request.result;
// 页面销毁时取消尚未完成的请求：
request.cancel();
```

宿主提前声明和申请 APPROXIMATELY_LOCATION，精确定位另加 LOCATION。每次检查授权和服务，结果状态为 available/permission_missing/service_disabled/timed_out/unavailable/cancelled。

`maxAgeMillis` 默认 300000 毫秒。设为 0 时跳过实例和系统缓存，直接监听系统更新。使用正值时，缓存须有合法坐标，时间戳须非负且不晚于当前时间，年龄不得超过该值。旧参数 `useCachedLocation=false` 等效于 `maxAgeMillis=0`。实时回调只检查坐标范围并保留系统的精度和时间戳。旧参数 `maxAccuracyMeters` 仍校验入参，结果使用系统返回的精度。

本模块提供前台坐标，不包含后台定位、坐标转换或地址查询。原生导出 GycLocationModule，配合独立 Maven location-kuikly 使用。Maven 不自动携带 HAR。

[完整接入指南](https://github.com/gycrosskit/location/blob/main/docs/接入指南.md) · [开发与验证](https://github.com/gycrosskit/location/blob/main/docs/开发与验证.md) · [版本](https://github.com/gycrosskit/location/releases) · [问题反馈](https://github.com/gycrosskit/location/issues)。

Apache-2.0，见 [LICENSE](LICENSE)。
