package com.example.httpsender

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.httpsender.requests.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class MainActivity : ComponentActivity() {
    // 每个请求页独立持有结果和操作，切页时保留日志。
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 两套主题的标签栏都是深色，透明状态栏始终使用浅色图标。
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            RxHttpTheme { SamplePager() }
        }
    }
}

// 正式页面和预览使用相同的系统主题与昼夜资源。
@Composable
internal fun RxHttpTheme(content: @Composable () -> Unit) {
    // 默认表面和前景随系统模式切换，示例专属颜色由资源限定符选择。
    val base = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    val colors = base.copy(
        primary = colorResource(R.color.colorPrimary),
        primaryContainer = colorResource(R.color.colorPrimaryDark),
        onPrimaryContainer = colorResource(android.R.color.white),
        secondary = colorResource(R.color.colorAccent),
        surfaceVariant = colorResource(R.color.log_background),
        surfaceContainer = colorResource(R.color.task_background),
    )
    MaterialTheme(colorScheme = colors) {
        Surface(content = content)
    }
}

// 标签点击和横向滑动共享同一分页状态。
@Composable
private fun SamplePager() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val preview = LocalInspectionMode.current
    // 重组和切页保留每页的日志，宿主更换时重新绑定生命周期。
    val pages = remember(context, owner) {
        listOf(
            "RxJava" to RxJavaRequests(context, owner),
            "Await" to AwaitRequests(context),
            "Flow" to FlowRequests(context),
        )
    }
    val titles = pages.map { it.first } + "Multi Download"
    val pager = rememberPagerState { titles.size }
    val tabScroll = rememberScrollState()
    // 记录缩放后的标签占位宽度，供指示器和滚动定位共用。
    val widths = remember(titles) { titles.map { 0 }.toMutableStateList() }
    // 先分别限制相邻标题的目标位置，再插值，避免末页接近选中时才突然滚动。
    fun interpolateCenters(offset: Float, limit: Float): Float {
        val position = (pager.currentPage + pager.currentPageOffsetFraction)
            .coerceIn(0f, widths.lastIndex.toFloat())
        val start = position.toInt()
        val next = minOf(start + 1, widths.lastIndex)
        val center = (0 until start).sumOf { widths[it] } + widths[start] / 2f
        val nextCenter = center + (widths[start] + widths[next]) / 2f
        val from = (center - offset).coerceIn(0f, limit)
        val to = (nextCenter - offset).coerceIn(0f, limit)
        return from + (to - from) * (position - start)
    }
    // 停手时仍可单独拖动标签栏。
    LaunchedEffect(pager, tabScroll, widths) {
        snapshotFlow {
            interpolateCenters(tabScroll.viewportSize / 2f, tabScroll.maxValue.toFloat()).roundToInt()
        }.collectLatest { target -> tabScroll.scrollTo(target) }
    }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val horizontal = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        // 让背景延伸到系统栏下方，仅标题和触控区域避开状态栏、刘海和侧边导航栏。
        Box(
            Modifier.fillMaxWidth().background(colors.primaryContainer)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .horizontalScroll(tabScroll),
        ) {
            Row(Modifier.selectableGroup()) {
                titles.forEachIndexed { index, title ->
                    // 仅相邻标题的进度会变化，其他标题无需跟随每帧偏移重组。
                    val progress by remember(pager, index) {
                        derivedStateOf {
                            1f - abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f)
                        }
                    }
                    Box(
                        Modifier.sizeIn(minWidth = 48.dp, minHeight = 50.dp)
                            .onSizeChanged { widths[index] = it.width }
                            .selectable(pager.currentPage == index, role = Role.Tab) {
                                scope.launch { pager.animateScrollToPage(index) }
                            }.padding(horizontal = 12.dp).padding(bottom = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            title,
                            // 固定字号排版，只为缩放后的文字预留宽度，避免长标题两侧额外留白。
                            modifier = Modifier.layout { measurable, constraints ->
                                val text = measurable.measure(constraints)
                                val scale = (16f + 8f * progress) / 24f
                                val width = (text.width * scale).roundToInt()
                                layout(width, text.height) {
                                    // 以原始文字中心缩放，垂直位置不随选中状态变化。
                                    text.placeWithLayer((width - text.width) / 2, 0) {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                }
                            },
                            color = lerp(colorResource(R.color.inactive_tab), colors.onPrimaryContainer, progress),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            // 与标题共用滚动坐标，按布局方向从起点定位圆角指示条。
            Spacer(
                Modifier.align(Alignment.BottomStart).padding(bottom = 3.dp)
                    .offset { IntOffset((interpolateCenters(0f, Float.MAX_VALUE) - 12.dp.toPx()).roundToInt(), 0) }
                    .size(24.dp, 4.dp).background(colors.onPrimaryContainer, CircleShape)
                    .testTag("tab_indicator"),
            )
        }
        HorizontalPager(
            state = pager,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(horizontal).testTag("pages"),
        ) { index ->
            // 最后一页使用独立的下载列表，其余页面共享请求面板。
            if (index == pages.size) {
                DownloadsScreen()
            } else {
                val requests = pages[index].second
                RequestPanel(requests.result, requests::clear) { action ->
                    // 交互预览允许切换页面，不发起真实请求。
                    if (!preview) scope.launch { requests.execute(action) }
                }
            }
        }
    }
}

// 统一请求和下载操作按钮的样式。
@Composable
internal fun SampleButton(label: String, onClick: () -> Unit) {
    ElevatedButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraSmall,
        colors = ButtonDefaults.elevatedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label)
    }
}

// 分栏显示操作和可复制的日志，两个区域独立滚动。
@Composable
internal fun RequestPanel(result: String, clear: () -> Unit, run: (RequestAction) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        .padding(horizontal = 10.dp)) {
        val actionWidth = minOf(maxWidth * 0.48f, 185.dp)
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                Modifier.width(actionWidth).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RequestAction.entries.forEach { action ->
                    SampleButton(action.label) { run(action) }
                }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .verticalScroll(rememberScrollState()).padding(5.dp),
                ) {
                    SelectionContainer {
                        Text(result, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                SampleButton("清空日志", clear)
            }
        }
    }
}

// 单独检查主题的默认表面与正文前景色。
@PreviewLightDark
@Composable
private fun RxHttpThemePreview() {
    RxHttpTheme { Text("RxHttp", Modifier.padding(16.dp)) }
}

// 检查两种模式下的分页、选中指示和主题背景。
@PreviewLightDark
@Composable
private fun SamplePagerPreview() {
    RxHttpTheme { SamplePager() }
}

// 单独检查日志区、长文本和清空按钮。
@PreviewLightDark
@Composable
private fun RequestPanelPreview() {
    RxHttpTheme { RequestPanel("请求成功\n已加载 20 条记录", {}) {} }
}

// 预览长按钮文案在两种配色下的可读性。
@PreviewLightDark
@Composable
private fun SampleButtonPreview() {
    RxHttpTheme { SampleButton("Android 10 断点下载") {} }
}
