package com.example.httpsender.kt

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import android.util.Log

/**
 * User: ljx
 * Date: 2020/9/24
 * Time: 15:33
 */

// 部分内容提供器只返回部分元数据，缺列时仍保留同一行的其他字段。
private fun Cursor.mediaValue(column: String): String? {
    val index = getColumnIndex(column)
    // 缺失列的索引为 -1，不能传给 getString。
    return if (index < 0) null else getString(index)
}

// 按名称片段查找资源，将匹配值单独绑定以兼容含引号的文件名。
fun Uri.dimQuery(context: Context, displayName: String) {
    val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
    context.contentResolver.query(this, null, selection, arrayOf("%$displayName%"), null)?.use { cursor ->
        while (cursor.moveToNext()) {
            val id = cursor.mediaValue(MediaStore.MediaColumns._ID)
            val name = cursor.mediaValue(MediaStore.MediaColumns.DISPLAY_NAME)
            val data = cursor.mediaValue(MediaStore.MediaColumns.DATA)
            // 媒体库记录的长度可能已过期，仅用于日志展示。
            val size = cursor.mediaValue(MediaStore.MediaColumns.SIZE)
            val dateAdded = cursor.mediaValue(MediaStore.MediaColumns.DATE_ADDED)
            val dateModified = cursor.mediaValue(MediaStore.MediaColumns.DATE_MODIFIED)
            Log.e("LJX", "id=$id  size=$size  name=$name  data=$data  dateAdded=$dateAdded  dateModified=$dateModified")
        }
    }
}

// 使用与模糊查询相同的名称匹配条件删除资源。
fun Uri.dimDelete(context: Context, displayName: String) {
    val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
    val delete = context.contentResolver.delete(this, selection, arrayOf("%$displayName%"))
    Log.e("LJX", "delete=$delete")
}

// 仅删除名称完全匹配的资源。
fun Uri.delete(context: Context, displayName: String) {
    val delete = context.contentResolver.delete(this, "${MediaStore.MediaColumns.DISPLAY_NAME}=?", arrayOf(displayName))
    Log.e("LJX", "delete=$delete")
}
