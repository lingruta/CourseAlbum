package com.coursealbum.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {

    @Query(
        """
        SELECT c.id, c.name, c.color, c.createdAt,
               (SELECT COUNT(*) FROM photos p WHERE p.courseId = c.id) AS photoCount
        FROM courses c ORDER BY c.createdAt ASC
        """
    )
    fun observeWithCount(): Flow<List<CourseWithCount>>

    @Insert
    suspend fun insert(course: CourseEntity): Long

    @Delete
    suspend fun delete(course: CourseEntity)
}

@Dao
interface PhotoDao {

    @Query("SELECT * FROM photos WHERE courseId = :courseId ORDER BY takenAt DESC, addedAt DESC")
    fun observeByCourse(courseId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT uri FROM photos")
    suspend fun getAllUris(): List<String>

    @Insert
    suspend fun insertAll(photos: List<PhotoEntity>)

    @Delete
    suspend fun delete(photo: PhotoEntity)

    @Query("DELETE FROM photos WHERE courseId = :courseId")
    suspend fun deleteByCourse(courseId: Long)
}
