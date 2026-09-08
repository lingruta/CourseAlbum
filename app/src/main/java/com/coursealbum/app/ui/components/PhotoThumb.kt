package com.coursealbum.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.coursealbum.app.data.KIND_CLASS
import com.coursealbum.app.data.PhotoEntity

/** 课上照片角标色（蓝） */
val ClassBadgeColor = Color(0xFF007AFF)

/** 作业照片角标色（橙） */
val HomeworkBadgeColor = Color(0xFFFF9500)

/** 判断读取失败是否为"相册授权被收回"（照片还在，但 URI 授权过期/被撤销），区别于原图删除 */
fun Throwable.isAccessRevoked(): Boolean =
    this is SecurityException ||
        message?.contains("Permission Denial", ignoreCase = true) == true

/**
 * 照片缩略图：通过 Coil 直接加载相册 URI（采样解码，不占用额外存储）。
 * 底部显示课上/作业角标；原图在相册被删时显示"已失效"。
 */
@Composable
fun PhotoThumb(
    photo: PhotoEntity,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        SubcomposeAsyncImage(
            model = photo.uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { Box(Modifier.fillMaxSize()) },
            error = { state ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (state.result.throwable.isAccessRevoked()) "授权已过期" else "照片已失效",
                        fontSize = 10.sp,
                        color = Color(0xFF8E8E93),
                    )
                }
            },
        )
        val (label, badgeColor) =
            if (photo.kind == KIND_CLASS) "课上" to ClassBadgeColor else "作业" to HomeworkBadgeColor
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
