package com.example.httpsender

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.example.httpsender.vm.MultiTaskDownloader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class SampleUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // 首行紧接标签栏，滑动后指示器中心与新标题对齐，允许像素取整误差。
    @Test fun swipeAndAlign() {
        val tab = compose.onNodeWithText("RxJava").assertIsSelected().fetchSemanticsNode().boundsInRoot
        val first = compose.onNodeWithTag("pages").fetchSemanticsNode().boundsInRoot
        assertEquals(tab.bottom, first.top, 1f)
        compose.onNodeWithTag("pages").performTouchInput { swipeLeft() }
        val selected = compose.onNodeWithText("Await").assertIsSelected().fetchSemanticsNode().boundsInRoot
        val indicator = compose.onNodeWithTag("tab_indicator").fetchSemanticsNode().boundsInRoot
        assertEquals(selected.center.x, indicator.center.x, 1f)
    }

    // 直接比较缩放后的文字边界，避免标签点击区域掩盖长标题两侧的空白。
    @Test fun equalTitleSpacing() {
        val titles = listOf("RxJava", "Await", "Flow", "Multi Download")
        val gap = with(compose.density) { 24.dp.toPx() }
        titles.forEach { selected ->
            compose.onNodeWithText(selected).performClick().assertIsSelected()
            val bounds = titles.map { title ->
                compose.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            }
            // 按屏幕坐标排列，兼容从右向左的布局。
            for ((left, right) in bounds.sortedBy { it.left }.zipWithNext()) {
                // 窄屏下外侧标题可能被裁剪，仅核对可见的相邻边缘。
                if (!left.isEmpty && !right.isEmpty) {
                    assertEquals(gap, right.left - left.right, 2f)
                }
            }
        }
    }

    // 在翻页前半程反向拖动，检查标签栏随手势移动，宽屏没有溢出时保持原位。
    @Test fun tabsFollowDrag() {
        compose.onNodeWithText("Flow").performClick().assertIsSelected()
        val pages = compose.onNodeWithTag("pages")
        val await = compose.onNodeWithText("Await")
        val before = await.fetchSemanticsNode().positionInRoot.x
        val download = compose.onNodeWithText("Multi Download")
        val title = download.fetchSemanticsNode()
        val text = compose.onNodeWithText("Multi Download", useUnmergedTree = true)
        val initialSize = text.fetchSemanticsNode().size
        val clipped = title.boundsInRoot.width < title.size.width - 1f
        pages.performTouchInput {
            down(center)
            moveTo(center.copy(x = width * 0.3f))
            moveTo(center.copy(x = width * 0.08f))
        }
        compose.onNodeWithText("Flow").assertIsSelected()
        // 长标题的占位随缩放变化，文字本身保持同一排版尺寸。
        assertEquals(initialSize, text.fetchSemanticsNode().size)
        val during = await.fetchSemanticsNode().positionInRoot.x
        pages.performTouchInput {
            moveTo(center.copy(x = width * 0.45f))
        }
        assertEquals(initialSize, text.fetchSemanticsNode().size)
        val reverse = await.fetchSemanticsNode().positionInRoot.x
        pages.performTouchInput { cancel() }
        // 末项原本被裁剪时必须向左移动，反向拖动时立即向右回退。
        if (clipped) {
            assertTrue(during < before)
            assertTrue(reverse > during)
        } else {
            assertTrue(during <= before)
        }
    }

    // 列表延伸到悬浮按钮下方，滚到底后最后一条进度仍在操作区上方。
    @Test fun floatingDownloadActions() {
        val tab = compose.onNodeWithText("Multi Download")
        val text = compose.onNodeWithText("Multi Download", useUnmergedTree = true)
        val initialSize = text.fetchSemanticsNode().size
        val selected = tab.performClick().assertIsSelected().fetchSemanticsNode()
        assertEquals(initialSize, text.fetchSemanticsNode().size)
        assertEquals(selected.size.width.toFloat(), selected.boundsInRoot.width, 1f)
        val download = compose.onNodeWithText("全部下载").assertIsDisplayed()
        val cancel = compose.onNodeWithText("全部取消").assertIsDisplayed()
        val top = download.fetchSemanticsNode().boundsInRoot.top
        val list = compose.onNodeWithTag("download_list")
        assertTrue(list.fetchSemanticsNode().boundsInRoot.bottom > cancel.fetchSemanticsNode().boundsInRoot.bottom)
        list.performScrollToIndex(MultiTaskDownloader.allTask.lastIndex)
        val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        val last = compose.onAllNodes(progress).fetchSemanticsNodes().last().boundsInRoot
        assertTrue(last.height > 0 && last.bottom < top)
        assertEquals(top, download.fetchSemanticsNode().boundsInRoot.top, 1f)
        assertEquals(top, cancel.fetchSemanticsNode().boundsInRoot.top, 1f)
    }

    // 核对各标签选中状态及页面可见操作。
    @Test fun switchPages() {
        compose.onNodeWithText("Flow").performClick().assertIsSelected()
        compose.onNodeWithText("发送表单请求").assertIsDisplayed()
        compose.onNodeWithTag("pages").performTouchInput { swipeLeft() }
        val title = compose.onNodeWithText("Multi Download").assertIsSelected().assertIsDisplayed().fetchSemanticsNode()
        val last = title.boundsInRoot
        // 裁剪后的可见宽度必须与标签实际测量宽度一致。
        assertEquals(title.size.width.toFloat(), last.width, 1f)
        val line = compose.onNodeWithTag("tab_indicator").fetchSemanticsNode().boundsInRoot
        assertEquals(last.center.x, line.center.x, 1f)
        compose.onNodeWithText("全部下载").assertIsDisplayed()
        compose.onNodeWithText("全部取消").assertIsDisplayed()
        compose.onNodeWithText("Await").performClick().assertIsSelected()
        // Pager 可能预加载相邻页，只统计实际进入视口的操作。
        val buttons = compose.onAllNodesWithText("清空日志").fetchSemanticsNodes()
        assertEquals(1, buttons.count { !it.boundsInRoot.isEmpty })
    }
}

class DownloadProgressTest {
    @get:Rule val compose = createComposeRule()

    // 使用固定半程任务，验证轨道末端与未下载区域同色，且与已下载部分不同。
    @SdkSuppress(minSdkVersion = 26)
    @Test fun progressWithoutStopMarker() {
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalLayoutDirection provides LayoutDirection.Ltr) {
                RxHttpTheme { DownloadsScreen() }
            }
        }
        val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        val pixels = compose.onNode(progress).captureToImage().toPixelMap()
        val y = pixels.height / 2
        val track = pixels[pixels.width * 3 / 4, y]
        assertNotEquals(pixels[pixels.width / 4, y], track)
        // 半程分界线之后应立即显示轨道，末端圆角中心也不应出现终点标记。
        assertEquals(track, pixels[pixels.width / 2 + 1, y])
        val endInset = with(compose.density) { 2.dp.roundToPx() }
        assertEquals(track, pixels[pixels.width - endInset, y])
    }
}

class RequestPanelTest {
    @get:Rule val compose = createComposeRule()

    // 通过本地回调验证动作分发和日志清空。
    @Test fun runActionAndClearLog() {
        compose.setContent {
            var log by remember { mutableStateOf("") }
            RxHttpTheme {
                RequestPanel(log, { log = "" }) { log = "执行 ${it.label}" }
            }
        }
        compose.onNodeWithText("Get请求").performClick()
        compose.onNodeWithText("执行 Get请求").assertIsDisplayed()
        compose.onNodeWithText("清空日志").performClick()
        compose.onNodeWithText("执行 Get请求").assertDoesNotExist()
    }
}
