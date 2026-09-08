package com.coursealbum.app

import android.app.Application
import android.content.Context
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.coursealbum.app.data.AppDatabase
import com.coursealbum.app.data.CourseRepository
import com.coursealbum.app.data.UriGrantHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 简易依赖容器（轻量应用不引入 Hilt） */
class AppContainer(context: Context) {
    private val db = AppDatabase.get(context)
    val repository = CourseRepository(db.courseDao(), db.photoDao())
}

class CourseAlbumApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        installCrashLogger()
        upgradePhotoUriGrants()
    }

    /**
     * 启动时把历史照片的"临时相册授权"批量提升为永久授权（幂等、失败静默）。
     * 兼容旧版本已导入的照片：只要临时授权还没过期（照片仍正常显示），
     * 本次启动后即转为永久，重启不再失效。已显示失效的记录无法挽救，需删除后重新添加。
     */
    private fun upgradePhotoUriGrants() {
        applicationScope.launch {
            runCatching {
                val uris = container.repository.allPhotoUris()
                if (uris.isNotEmpty()) {
                    UriGrantHelper.upgradeAll(this@CourseAlbumApp, uris)
                }
            }
        }
    }

    /** 崩溃日志写入 filesDir/crash.log（上限 256KB，超出后保留最新部分），便于无 adb 环境下排查问题 */
    private fun installCrashLogger() {
        val default = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val file = File(filesDir, "crash.log")
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                file.appendText(
                    "\n=== $stamp ===\n" +
                        Log.getStackTraceString(throwable) + "\n",
                )
                if (file.length() > 256L * 1024) {
                    // 只保留最新 256KB，防止日志无限增长
                    val bytes = file.readBytes()
                    file.writeBytes(bytes.copyOfRange(bytes.size - 256 * 1024, bytes.size))
                }
            }
            default?.uncaughtException(thread, throwable)
        }
    }

    /**
     * 轻量级图片加载器：
     * - 内存缓存上限 12%（会话内滚动性能）
     * - 磁盘缓存上限 16MB：照片本体在系统相册（本地文件，系统自带缓存），
     *   App 不再二次复制大文件，磁盘缓存仅用于少量跨启动加速
     * - 按需采样解码，不加载原图全尺寸，控制内存占用
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .respectCacheHeaders(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizeBytes(16L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .build()
}
