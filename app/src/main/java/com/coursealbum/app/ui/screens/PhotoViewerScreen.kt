package com.coursealbum.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.coursealbum.app.data.KIND_CLASS
import com.coursealbum.app.data.PhotoEntity
import com.coursealbum.app.ui.AppViewModel
import com.coursealbum.app.ui.DragBitmapCache
import com.coursealbum.app.ui.components.ClassBadgeColor
import com.coursealbum.app.ui.components.HomeworkBadgeColor
import com.coursealbum.app.ui.components.isAccessRevoked
import com.coursealbum.app.ui.decodeDragBitmap
import com.coursealbum.app.ui.formatDateFull
import com.coursealbum.app.ui.startPhotoDrag
import kotlinx.coroutines.launch
import android.net.Uri

/** 全屏看图页：黑色背景 + 左右滑动 + 删除记录 + 长按发起系统拖拽（vivo 原子岛/超级拖放） */
@Composable
fun PhotoViewerScreen(vm: AppViewModel) {
    val photos = vm.viewerPhotos
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = vm.viewerIndex) { photos.size }
    val view = LocalView.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler { vm.closeViewer() }

    // 预解码当前页及相邻页的拖拽缩略图（IO 线程 + 缓存，顺序解码避免并发抢 I/O），
    // 让"翻页后立刻长按拖拽"也命中缓存
    LaunchedEffect(pagerState.currentPage) {
        val pages = listOf(
            pagerState.currentPage,
            pagerState.currentPage - 1,
            pagerState.currentPage + 1,
        )
        for (p in pages) {
            val photo = photos.getOrNull(p) ?: continue
            if (DragBitmapCache.get(photo.uri) == null) {
                decodeDragBitmap(context, Uri.parse(photo.uri))
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { i ->
            val photo = photos[i]
            SubcomposeAsyncImage(
                model = photo.uri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    // 长按 → 图片浮起 → 发起系统级跨应用拖拽（OriginOS 原子岛/超级拖放接管）
                    // 缓存命中时立即启动；未命中先以占位拖影启动，解码完成后无缝换入
                    .pointerInput(photo.uri) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                val cached = DragBitmapCache.get(photo.uri)
                                val shadow = startPhotoDrag(view, context, photo, cached)
                                if (cached == null) {
                                    scope.launch {
                                        val bmp = decodeDragBitmap(context, Uri.parse(photo.uri))
                                        if (bmp != null) shadow.setBitmap(bmp)
                                    }
                                }
                            },
                            onDrag = { change, _ -> change.consume() },
                            onDragEnd = {},
                            onDragCancel = {},
                        )
                    },
                loading = { Box(Modifier.fillMaxSize()) },
                error = { state ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (state.result.throwable.isAccessRevoked()) {
                                "相册访问授权已过期\n删除此记录后重新添加即可"
                            } else {
                                "照片已失效\n原图可能已从系统相册删除"
                            },
                            color = Color(0xFF8E8E93),
                            fontSize = 14.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                },
            )
        }

        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.closeViewer() }) {
                Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Default.Delete, contentDescription = "删除", tint = Color.White)
            }
        }

        // 底部信息：日期 + 类型
        photos.getOrNull(pagerState.currentPage)?.let { photo ->
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatDateFull(photo.takenAt),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (photo.kind == KIND_CLASS) ClassBadgeColor else HomeworkBadgeColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (photo.kind == KIND_CLASS) "课上照片" else "作业照片",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        val photo = photos.getOrNull(pagerState.currentPage)
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("删除这张照片记录？", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("仅删除本应用中的记录，相册原图不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    photo?.let { vm.deletePhoto(it) }
                }) { Text("删除", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}
