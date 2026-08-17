package com.coursealbum.app.ui

import androidx.compose.runtime.Composable
import com.coursealbum.app.ui.screens.AddPhotosSheet
import com.coursealbum.app.ui.screens.CourseDetailScreen
import com.coursealbum.app.ui.screens.CourseListScreen
import com.coursealbum.app.ui.screens.PhotoViewerScreen

/** 应用根：简单状态导航（列表 ↔ 详情），看图页与添加弹层作为覆盖层 */
@Composable
fun AppRoot(vm: AppViewModel) {
    when (vm.screen) {
        Screen.CourseList -> CourseListScreen(vm)
        Screen.CourseDetail -> CourseDetailScreen(vm)
    }
    if (vm.viewerPhotos.isNotEmpty()) PhotoViewerScreen(vm)
    if (vm.showAddSheet) AddPhotosSheet(vm)
}
