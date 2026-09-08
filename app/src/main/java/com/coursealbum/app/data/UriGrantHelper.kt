package com.coursealbum.app.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore

/**
 * 相册 URI 授权工具。
 *
 * 背景：系统照片选择器（Photo Picker）返回的 URI 默认只携带"临时授权"，
 * 有效期到"设备重启 / 应用停止"为止（官方文档），此后图片仍留在相册，
 * 但 App 再读取会因 Permission Denial 失败，表现为"照片已失效"。
 * 修复方式：在拿到授权（导入照片）时立即调用 takePersistableUriPermission
 * 提升为永久授权；系统上限为每应用 5000 条，超出后按时间从旧到新回收（系统限制）。
 */
object UriGrantHelper {

    /**
     * 归一化为长期可用的 URI：
     * 1. 尝试把原 URI 的临时授权提升为永久授权（官方推荐方案），成功则直接使用原 URI；
     * 2. 若系统不支持持久化，尝试解析为相册标准媒体 URI
     *    （content://media/external/images/media/<id>），仅当"当前可读"才采用；
     * 3. 兜底退回原 URI（与旧行为一致）。
     */
    fun resolveDurableUri(context: Context, original: Uri): Uri {
        if (tryPersist(context, original)) return original
        return try {
            var id = -1L
            context.contentResolver.query(
                original,
                arrayOf(MediaStore.Images.Media._ID),
                null, null, null,
            )?.use { c -> if (c.moveToFirst()) id = c.getLong(0) }
            if (id <= 0) return original
            val canonical = ContentUris.withAppendedId(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id,
            )
            if (canonical != original && isReadable(context, canonical)) canonical else original
        } catch (_: Exception) {
            original
        }
    }

    /**
     * 启动时全量升级：把数据库中"临时授权仍然存活"的历史照片批量提升为永久授权（幂等）。
     * 已失效的记录（临时授权已随重启过期）无法挽救，只能删除后重新添加。
     *
     * @return 本次成功升级的条数
     */
    fun upgradeAll(context: Context, uris: Collection<String>): Int {
        val resolver = context.contentResolver
        val persisted = try {
            resolver.persistedUriPermissions.map { it.uri.toString() }.toHashSet()
        } catch (_: Exception) {
            emptySet()
        }
        var taken = 0
        for (s in uris) {
            if (s in persisted) continue
            if (tryPersist(context, Uri.parse(s))) taken++
        }
        return taken
    }

    /** 尝试把（仍存活的）临时授权提升为永久授权 */
    private fun tryPersist(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
        true
    } catch (_: Exception) {
        // 授权已过期 / 未携带可持久化标志：静默跳过
        false
    }

    private fun isReadable(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.close()
        true
    } catch (_: Exception) {
        false
    }
}
