package com.coursealbum.app.ui

import android.app.Application
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.coursealbum.app.CourseAlbumApp
import com.coursealbum.app.data.CourseRepository
import com.coursealbum.app.data.CourseWithCount
import com.coursealbum.app.data.KIND_CLASS
import com.coursealbum.app.data.PhotoEntity
import com.coursealbum.app.data.UriGrantHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

sealed interface Screen {
    data object CourseList : Screen
    data object CourseDetail : Screen
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo: CourseRepository = (app as CourseAlbumApp).container.repository

    // ---------- 课程列表 ----------
    val courses: StateFlow<List<CourseWithCount>> =
        repo.observeCourses().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---------- 页面导航 ----------
    var screen by mutableStateOf<Screen>(Screen.CourseList)
        private set

    var selectedCourse by mutableStateOf<CourseWithCount?>(null)
        private set

    private val courseIdFlow = MutableStateFlow<Long?>(null)

    val coursePhotos: StateFlow<List<PhotoEntity>> =
        courseIdFlow
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observePhotos(id) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---------- 全屏看图 ----------
    var viewerPhotos by mutableStateOf<List<PhotoEntity>>(emptyList())
        private set
    var viewerIndex by mutableStateOf(0)
        private set

    // ---------- 添加照片流程 ----------
    var pendingUris by mutableStateOf<List<Uri>>(emptyList())
        private set
    var showAddSheet by mutableStateOf(false)
        private set

    // ---------- 课程操作 ----------
    fun openCourse(course: CourseWithCount) {
        selectedCourse = course
        courseIdFlow.value = course.id
        screen = Screen.CourseDetail
    }

    fun addCourse(name: String, color: Int) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.addCourse(name, color) }
    }

    fun deleteCourse(course: CourseWithCount) {
        viewModelScope.launch { repo.deleteCourse(course) }
        if (selectedCourse?.id == course.id) back()
    }

    fun back() {
        when (screen) {
            Screen.CourseList -> Unit
            Screen.CourseDetail -> {
                screen = Screen.CourseList
                selectedCourse = null
                courseIdFlow.value = null
                closeViewer()
            }
        }
    }

    // ---------- 添加照片 ----------
    fun onPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        pendingUris = uris
        showAddSheet = true
    }

    fun dismissAddSheet() {
        showAddSheet = false
        pendingUris = emptyList()
    }

    fun confirmAdd(kind: Int) {
        val course = selectedCourse ?: return
        val uris = pendingUris
        showAddSheet = false
        pendingUris = emptyList()
        viewModelScope.launch {
            val app = getApplication<Application>()
            // URI 授权归一化（把临时授权转永久，防止重启后"照片已失效"）与日期解析都在 IO 线程
            val (durableUris, dates) = withContext(Dispatchers.IO) {
                val durable = uris.map { UriGrantHelper.resolveDurableUri(app, it).toString() }
                durable to uris.map { resolveDayStart(it) }
            }
            repo.addPhotos(course.id, durableUris, kind, dates)
        }
    }

    // ---------- 看图 ----------
    fun openViewer(photos: List<PhotoEntity>, index: Int) {
        if (photos.isEmpty()) return
        viewerPhotos = photos
        viewerIndex = index.coerceIn(0, photos.size - 1)
    }

    fun closeViewer() {
        viewerPhotos = emptyList()
    }

    fun deletePhoto(photo: PhotoEntity) {
        viewModelScope.launch { repo.deletePhoto(photo) }
        // 同步从看图列表移除，避免出现已删除的残留项
        viewerPhotos = viewerPhotos.filterNot { it.id == photo.id }
        if (viewerPhotos.isEmpty()) closeViewer()
    }

    /**
     * 解析照片拍摄日期并归一到当天 0 点（毫秒），
     * 查询失败则回退为当前时间。
     */
    private fun resolveDayStart(uri: Uri): Long {
        var ts = System.currentTimeMillis()
        try {
            getApplication<Application>().contentResolver
                .query(uri, arrayOf(MediaStore.Images.Media.DATE_TAKEN), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val v = c.getLong(0)
                        if (v > 0) ts = v
                    }
                }
        } catch (_: Exception) {
            // 非媒体 URI 等异常情况，使用当前时间
        }
        val cal = Calendar.getInstance()
        cal.timeInMillis = ts
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
