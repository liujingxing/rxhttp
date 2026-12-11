package com.example.httpsender

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.example.httpsender.entity.DownloadTask
import com.example.httpsender.entity.Url
import com.example.httpsender.vm.MultiTaskDownloader
import com.example.httpsender.vm.MultiTaskDownloader.CANCEL
import com.example.httpsender.vm.MultiTaskDownloader.COMPLETED
import com.example.httpsender.vm.MultiTaskDownloader.DOWNLOADING
import com.example.httpsender.vm.MultiTaskDownloader.FAIL
import com.example.httpsender.vm.MultiTaskDownloader.PAUSED
import com.example.httpsender.vm.MultiTaskDownloader.WAITING
import java.io.File
import java.util.Locale

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
private val downloadUrls = listOf(
    "${Url.DOWNLOAD_URL}?111",
    "${Url.DOWNLOAD_URL}?222",
    "${Url.DOWNLOAD_URL}?333",
    "${Url.DOWNLOAD_URL}?444",
    "${Url.DOWNLOAD_URL}?555",
    "${Url.DOWNLOAD_URL}?666",
    "${Url.DOWNLOAD_URL}?777",
    "${Url.DOWNLOAD_URL}?888",
    "${Url.DOWNLOAD_URL}?999",
    "${Url.DOWNLOAD_URL}?101",
    "${Url.DOWNLOAD_URL}?102",
    "${Url.DOWNLOAD_URL}?103",
    "${Url.DOWNLOAD_URL}?104",
    "${Url.DOWNLOAD_URL}?105",
    "${Url.DOWNLOAD_URL}?106",
    "${Url.DOWNLOAD_URL}?107",
    "${Url.DOWNLOAD_URL}?108",
    Url.DOWNLOAD_URL,
)

// 页面首次进入时向调度器注册示例任务，已有任务按 URL 复用。
@Composable
internal fun DownloadsScreen() {
    // 设计时只展示本地样例，避免注册任务、读取存储或发起下载。
    if (LocalInspectionMode.current) {
        DownloadList(remember { listOf(previewTask()) })
        return
    }
    val context = LocalContext.current
    val tasks = remember(context) {
        val initial = downloadUrls.mapIndexedTo(ArrayList()) { index, url ->
            DownloadTask(url).apply {
                localPath = File(context.externalCacheDir, "$index.${url.substringAfterLast('.')}").path
            }
        }
        MultiTaskDownloader.addTasks(initial)
        MultiTaskDownloader.allTask
    }
    DownloadList(tasks)
}

// 以 URL 定位列表项，任务状态变化只需刷新对应行。
@Composable
private fun DownloadList(tasks: List<DownloadTask>) {
    val preview = LocalInspectionMode.current
    // 仅让按钮悬浮在列表上，Scaffold 将实测操作区高度传给列表末尾。
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
            ) {
                // 交互预览不启动批量下载。
                SampleButton("全部下载") { if (!preview) MultiTaskDownloader.startAllDownloadTask() }
                // 交互预览不取消真实任务。
                SampleButton("全部取消") { if (!preview) MultiTaskDownloader.cancelAllTask() }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("download_list"),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            items(tasks, key = { it.url }) { task ->
                DownloadRow(task) {
                    // 交互预览不能修改真实队列。
                    if (preview) return@DownloadRow
                    // 等待时移出队列，下载时暂停，已完成时仅提示，其余状态允许启动。
                    when (task.state) {
                        WAITING -> MultiTaskDownloader.removeWaitTask(task)
                        DOWNLOADING -> MultiTaskDownloader.pauseTask(task)
                        COMPLETED -> Tip.show("该任务已完成")
                        else -> MultiTaskDownloader.download(task)
                    }
                }
            }
        }
    }
}

// 显示任务进度、大小和当前可执行的操作。
@Composable
private fun DownloadRow(task: DownloadTask, onClick: () -> Unit) {
    val (status, action) = task.rowLabels()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 100.dp).background(MaterialTheme.colorScheme.surface)
            .padding(start = 20.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(status, style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = { task.progress.coerceIn(0f, 1f) },
                // 只裁圆整条进度条的外端，内部用平头衔接，避免圆形端点额外留白。
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                color = MaterialTheme.colorScheme.secondary,
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
                // 隐藏默认终点标记，未下载的轨道只显示底色。
                drawStopIndicator = {},
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("%.1f%%".format(task.progress * 100), style = MaterialTheme.typography.bodySmall)
                Text(
                    "%.1fM/%.1fM".format(task.currentSize / 1048576.0, task.totalSize / 1048576.0),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        SampleButton(action, onClick)
    }
}

// 等待与传输中分别允许取消和暂停，终态按是否完成决定下一步操作。
internal fun DownloadTask.rowLabels() = when (state) {
    WAITING -> "等待中.." to "取消"
    DOWNLOADING -> transferStatus() to "暂停"
    PAUSED -> "已暂停" to "继续下载"
    COMPLETED -> "已完成" to "已完成"
    FAIL -> "下载失败" to "重新下载"
    CANCEL -> "已取消" to "继续下载"
    else -> "未开始" to "开始"
}

// 用合适的速率单位展示下载速度和可用的时间估算。
private fun DownloadTask.transferStatus(): String {
    // 达到每秒 1 MiB 后改用 MB/s 显示。
    val rate = if (speed >= 1048576) "%.2fMB/s".format(speed / 1048576.0) else "${speed / 1024}KB/s"
    // 剩余时间不可用时只显示速率。
    if (remainingTime <= 0) return rate
    val time = String.format(Locale.getDefault(), "%02d:%02d:%02d",
        remainingTime / 3600, remainingTime / 60 % 60, remainingTime % 60)
    return "$rate 预估还需$time"
}

// 用固定进度预览任务，不依赖真实文件或网络。
private fun previewTask() = DownloadTask(Url.DOWNLOAD_URL).apply {
    state = DOWNLOADING
    progress = 0.5f
    currentSize = 1048576
    totalSize = 2097152
    speed = 524288
    remainingTime = 2
}

// 检查下载页面、列表与底部操作区的布局。
@PreviewLightDark
@Composable
private fun DownloadsScreenPreview() {
    RxHttpTheme { DownloadsScreen() }
}

// 空列表仍应保留底部批量操作区。
@PreviewLightDark
@Composable
private fun DownloadListPreview() {
    RxHttpTheme { DownloadList(emptyList()) }
}

// 单独预览正在下载时的进度、速率和暂停按钮。
@PreviewLightDark
@Composable
private fun DownloadRowPreview() {
    RxHttpTheme { DownloadRow(remember { previewTask() }) {} }
}
