package com.coursealbum.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 照片类型：课上拍摄 */
const val KIND_CLASS = 0

/** 照片类型：课后作业 */
const val KIND_HOMEWORK = 1

/**
 * 课程。
 * 只存名称与主题色等元数据，不存任何图片文件。
 */
@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ARGB 颜色值（Int），如 0xFF007AFF */
    val color: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * 照片记录：仅保存系统相册图片的 content:// URI 引用，
 * 不复制原图，不额外占用用户存储。
 */
@Entity(tableName = "photos", indices = [Index("courseId"), Index("takenAt")])
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    /** 相册图片 URI，如 content://media/external/images/media/123 */
    val uri: String,
    /** KIND_CLASS / KIND_HOMEWORK */
    val kind: Int,
    /** 拍摄日期（当天 0 点毫秒），用于时间线与日历分组 */
    val takenAt: Long,
    val addedAt: Long = System.currentTimeMillis(),
)

/** 课程 + 照片数量（列表页展示用投影） */
data class CourseWithCount(
    val id: Long,
    val name: String,
    val color: Int,
    val createdAt: Long,
    val photoCount: Int,
)
