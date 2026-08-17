package com.coursealbum.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coursealbum.app.data.PhotoEntity
import com.coursealbum.app.ui.AppViewModel
import com.coursealbum.app.ui.components.PhotoThumb
import com.coursealbum.app.ui.formatDateHeader
import java.util.SortedMap

/**
 * 时间线视图：按拍摄日期倒序分组，每组日期头 + 每行 3 张的缩略图网格。
 * 课上照片显示蓝色角标，作业照片显示橙色角标。
 */
@Composable
fun TimelineTab(
    photos: List<PhotoEntity>,
    courseColor: Color,
    vm: AppViewModel,
) {
    val groups: SortedMap<Long, List<PhotoEntity>> = remember(photos) {
        photos.groupBy { it.takenAt }.toSortedMap(compareByDescending { it })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
    ) {
        var offset = 0
        groups.forEach { (day, list) ->
            item(key = "h$day") {
                TimelineHeader(day = day, count = list.size, color = courseColor)
            }
            list.chunked(3).forEachIndexed { rowIndex, chunk ->
                val rowStart = offset + rowIndex * 3
                item(key = "r$day$rowIndex") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        chunk.forEachIndexed { j, photo ->
                            PhotoThumb(
                                photo = photo,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                onClick = { vm.openViewer(photos, rowStart + j) },
                            )
                        }
                        repeat(3 - chunk.size) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
            offset += list.size
        }
    }
}

@Composable
private fun TimelineHeader(day: Long, count: Int, color: Color) {
    Row(
        modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatDateHeader(day),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "$count 张",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
