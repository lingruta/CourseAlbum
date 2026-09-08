package com.coursealbum.app.data

import kotlinx.coroutines.flow.Flow

/** 数据仓库：课程与照片元数据的唯一入口 */
class CourseRepository(
    private val courseDao: CourseDao,
    private val photoDao: PhotoDao,
) {

    fun observeCourses(): Flow<List<CourseWithCount>> = courseDao.observeWithCount()

    fun observePhotos(courseId: Long): Flow<List<PhotoEntity>> = photoDao.observeByCourse(courseId)

    /** 全部照片 URI（用于启动时批量升级相册授权） */
    suspend fun allPhotoUris(): List<String> = photoDao.getAllUris()

    suspend fun addCourse(name: String, color: Int): Long =
        courseDao.insert(CourseEntity(name = name.trim(), color = color))

    suspend fun deleteCourse(course: CourseWithCount) {
        photoDao.deleteByCourse(course.id)
        courseDao.delete(
            CourseEntity(id = course.id, name = course.name, color = course.color, createdAt = course.createdAt),
        )
    }

    /**
     * 批量添加照片记录（仅元数据）。
     * @param takenDates 与 uris 一一对应的拍摄日期（当天 0 点毫秒）
     */
    suspend fun addPhotos(courseId: Long, uris: List<String>, kind: Int, takenDates: List<Long>) {
        val now = System.currentTimeMillis()
        val photos = uris.mapIndexed { i, uri ->
            PhotoEntity(
                courseId = courseId,
                uri = uri,
                kind = kind,
                takenAt = takenDates.getOrElse(i) { now },
            )
        }
        photoDao.insertAll(photos)
    }

    suspend fun deletePhoto(photo: PhotoEntity) = photoDao.delete(photo)
}
