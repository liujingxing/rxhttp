package com.example.httpsender.vm

import androidx.lifecycle.MutableLiveData
import com.example.httpsender.Tip
import com.example.httpsender.entity.DownloadTask
import com.example.httpsender.utils.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import rxhttp.RxHttpPlugins
import rxhttp.toDownloadFlow
import rxhttp.wrapper.param.RxHttp
import java.io.File
import java.util.*

/**
 * User: ljx
 * Date: 2020/7/12
 * Time: 18:00
 */
object MultiTaskFlowDownloader {

    const val IDLE = 0             //未开始，闲置状态
    const val WAITING = 1          //等待中状态
    const val DOWNLOADING = 2      //下载中
    const val PAUSED = 3           //已暂停
    const val COMPLETED = 4        //已完成
    const val FAIL = 5             //下载失败
    const val CANCEL = 6           //取消状态，等待时被取消

    private const val MAX_TASK_COUNT = 3   //最大并发数

    @JvmStatic
    val liveTask = MutableLiveData<DownloadTask>() //用于刷新UI

    @JvmStatic
    val allTask = ArrayList<DownloadTask>() //所有下载任务
    private val waitTask = LinkedList<DownloadTask>() //等待下载的任务
    private val downloadingTask = LinkedList<DownloadTask>() //下载中的任务

    //记录每个文件的总大小，key为文件url
    private val lengthMap = HashMap<String, Long>()

    // 添加任务并恢复本地进度。
    @JvmStatic
    fun addTasks(tasks: ArrayList<DownloadTask>) {
        val allTaskList = allTask
        tasks.forEach {
            // 避免同一任务重复入队。
            if (!allTaskList.contains(it)) {
                val md5Key = it.url.downloadPreferenceKey()
                val length = Preferences.getValue(md5Key, -1L)
                // 有已知长度才能恢复下载进度。
                if (length != -1L) {
                    it.totalSize = length
                    it.currentSize = File(it.localPath).length()
                    it.progress = it.currentSize * 1.0f / it.totalSize
                    lengthMap[it.url] = length

                    // 本地已有内容时恢复任务状态。
                    if (it.currentSize > 0) {
                        it.state = PAUSED
                    }
                    // 根据字节数区分完成和暂停。
                    if (it.totalSize == it.currentSize) {
                        //如果当前size等于总size，则任务文件下载完成，注意: 这个判断不是100%准确，最好能对文件做md5校验
                        it.state = COMPLETED
                    }
                }
                allTaskList.add(it)
            }
        }
    }

    //开始下载所有任务
    @JvmStatic
    fun startAllDownloadTask() {
        val allTaskList = allTask
        allTaskList.forEach {
            // 略过已完成及正在执行的任务。
            if (it.state != COMPLETED && it.state != DOWNLOADING) {
                download(it)
            }
        }
    }

    // 按并发限制调度单个下载。
    @JvmStatic
    fun download(task: DownloadTask) {
        // 并发已满时放入等待队列。
        if (downloadingTask.size >= MAX_TASK_COUNT) {
            //超过最大下载数，添加进等待队列
            task.state = WAITING
            updateTask(task)
            waitTask.offer(task)
            return
        }

        task.state = DOWNLOADING
        updateTask(task)
        downloadingTask.add(task)

        CoroutineScope(Dispatchers.Main).launch {
            try {
                RxHttp.get(task.url)
                    .tag(task.url)
                    .toDownloadFlow(task.localPath, true)
                    .onProgress {
                        task.progress = it.fraction
                        task.currentSize = it.currentSize
                        task.totalSize = it.totalSize
                        updateTask(task)
                        val key = task.url
                        // 仅当总长变化时刷新恢复记录。
                        if (lengthMap[key] != task.totalSize) {
                            lengthMap[key] = task.totalSize
                            saveTotalSize(lengthMap)
                        }
                    }.catch {
                        Tip.show("下载失败")
                        task.state = FAIL
                    }.collect {
                        Tip.show("下载成功")
                        task.state = COMPLETED
                    }
            } finally {
                updateTask(task)
                downloadingTask.remove(task)
                waitTask.poll()?.let { download(it) }
            }
        }
    }


    // 持久化文件总长度。
    private fun saveTotalSize(map: HashMap<String, Long>) {
        val editor = Preferences.getEditor()
        for ((key, value) in map) {
            val md5Key = key.downloadPreferenceKey()
            editor.putLong(md5Key, value)
        }
        editor.commit()
    }


    //关闭所有任务
    @JvmStatic
    fun cancelAllTask() {
        var iterator = waitTask.iterator()
        while (iterator.hasNext()) {
            val task = iterator.next()
            task.state = CANCEL
            iterator.remove()
            updateTask(task)
        }

        iterator = downloadingTask.iterator()
        while (iterator.hasNext()) {
            val task = iterator.next()
            iterator.remove()
            RxHttpPlugins.cancelAll(task.url)
            task.state = CANCEL
            updateTask(task)
        }
    }

    //等待中->取消下载
    @JvmStatic
    fun removeWaitTask(task: DownloadTask) {
        waitTask.remove(task)
        task.state = CANCEL
        updateTask(task)
    }

    //暂停下载
    @JvmStatic
    fun pauseTask(task: DownloadTask) {
        //根据tag取消下载
        RxHttpPlugins.cancelAll(task.url)
        task.state = PAUSED
        updateTask(task)
    }

    // 检查是否仍有执行中的任务。
    @JvmStatic
    fun haveTaskExecuting(): Boolean {
        return waitTask.size > 0 || downloadingTask.size > 0
    }

    //发送通知，更新UI
    private fun updateTask(task: DownloadTask) {
        liveTask.value = task
    }
}
