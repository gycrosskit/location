import android.content.Context
import com.tencent.kuikly.core.render.android.IKuiklyRenderExport
import io.github.gycrosskit.location.amap.AmapFallbackLocationClient
import io.github.gycrosskit.location.kuikly.registerLocationModule

fun registerOptionalAmapLocation(
    export: IKuiklyRenderExport,
    context: Context,
    key: String,
) = export.registerLocationModule(AmapFallbackLocationClient(context, key))
