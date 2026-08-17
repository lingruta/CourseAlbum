package com.coursealbum.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coursealbum.app.data.KIND_CLASS
import com.coursealbum.app.ui.AppViewModel
import com.coursealbum.app.ui.components.SegmentedControl

/** 添加照片确认弹层：选择「课上照片 / 作业照片」分类 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPhotosSheet(vm: AppViewModel) {
    val count = vm.pendingUris.size
    var kind by remember { mutableIntStateOf(KIND_CLASS) }

    ModalBottomSheet(
        onDismissRequest = { vm.dismissAddSheet() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "添加 $count 张照片",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "仅保存相册引用，不占用额外存储空间",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            SegmentedControl(
                options = listOf("课上照片", "作业照片"),
                selected = kind,
                onSelect = { kind = it },
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { vm.confirmAdd(kind) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("添加", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
