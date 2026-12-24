package per.goweii.wanandroid.app.startup

import android.content.Context
import android.os.Build
import androidx.startup.Initializer
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.crossfade
import per.goweii.wanandroid.core.image.ImageProgressInterceptor
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.RetrofitClient
import java.io.File

/**
 * Coil 3 全局 [ImageLoader] 初始化器（挂载于 Jetpack App Startup DAG）。
 *
 * - 复用 [RetrofitClient.getSharedOkHttpClient] 的底层连接池与线程池，并挂载 [ImageProgressInterceptor] 支持大图下载进度；
 * - 注册 GIF 动图解码器（API 28+ 使用系统 [AnimatedImageDecoder]，低版本回退 [GifDecoder]）；
 * - 显式配置 25% 内存缓存与 100 MB 独立磁盘缓存目录（`cacheDir/image_cache`）。
 */
class CoilInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val appContext = context.applicationContext
        SingletonImageLoader.setSafe {
            val sharedClient = RetrofitClient.getInstance(appContext)
                .getSharedOkHttpClient()
                .newBuilder()
                .addNetworkInterceptor(ImageProgressInterceptor)
                .build()

            ImageLoader.Builder(appContext)
                .components {
                    add(OkHttpNetworkFetcherFactory(callFactory = { sharedClient }))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(AnimatedImageDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .memoryCache {
                    MemoryCache.Builder()
                        .maxSizePercent(appContext, 0.25)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appContext.cacheDir, IMAGE_CACHE_DIR))
                        .maxSizeBytes(MAX_DISK_CACHE_BYTES)
                        .build()
                }
                // 兼容老式软件图层/Shader 控件（Banner、CircleImageView、ShadowLayout、SwipeBack、RecreateAnimation、Canvas 截图等）
                .allowHardware(false)
                .crossfade(false)
                .build()
        }
        AppLogger.d("CoilInitializer completed", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        LoggerInitializer::class.java,
        NetworkInitializer::class.java,
    )

    private companion object {
        const val TAG = "CoilInitializer"
        const val IMAGE_CACHE_DIR = "image_cache"
        const val MAX_DISK_CACHE_BYTES = 100L * 1024L * 1024L
    }
}
