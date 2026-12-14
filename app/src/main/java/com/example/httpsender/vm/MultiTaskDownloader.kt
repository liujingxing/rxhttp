package com.example.httpsender.vm

import androidx.lifecycle.MutableLiveData
import com.example.httpsender.Tip
import com.example.httpsender.entity.DownloadTask
import com.example.httpsender.utils.Preferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import rxhttp.toDownloadFlow
import rxhttp.wrapper.param.RxHttp
import java.io.File
import java.security.MessageDigest
import java.util.*

/**
 * User: ljx
 * Date: 2020/7/12
 * Time: 18:00
 */
object MultiTaskDownloader {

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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloadingTask = mutableMapOf<DownloadTask, Job>()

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

    // 占用空闲下载名额，满员时排队等待。
    @JvmStatic
    fun download(task: DownloadTask) {
        // 执行队列和等待队列共享去重范围。
        if (task in downloadingTask || task in waitTask) return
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
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                RxHttp.get(task.url)
                    .toDownloadFlow(task.localPath, true)
                    .onProgress {
                        task.speed = it.speed
                        task.remainingTime = it.calculateRemainingTime()
                        task.progress = it.fraction
                        task.currentSize = it.currentSize
                        task.totalSize = it.totalSize
                        updateTask(task)
                        // 只持久化已知且发生变化的总长度。
                        if (it.totalSize >= 0L && lengthMap[task.url] != it.totalSize) {
                            lengthMap[task.url] = it.totalSize
                            saveTotalSize(lengthMap)
                        }
                    }.collect()
                Tip.show("下载完成")
                task.state = COMPLETED
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (_: Exception) {
                Tip.show("下载失败")
                task.state = FAIL
            } finally {
                downloadingTask.remove(task)
                updateTask(task)
                waitTask.poll()?.let(::download)
            }
        }
        downloadingTask[task] = job
        job.start()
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

        for ((task, job) in downloadingTask.toList()) {
            task.state = CANCEL
            job.cancel()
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
        // 任务可能已在暂停操作前结束。
        val job = downloadingTask[task] ?: return
        task.state = PAUSED
        task.speed = 0
        task.remainingTime = -1
        job.cancel()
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

// 由完整地址计算本地进度存储键。
internal fun String.downloadPreferenceKey(): String =
    MessageDigest.getInstance("MD5").digest(encodeToByteArray()).toHexString()
