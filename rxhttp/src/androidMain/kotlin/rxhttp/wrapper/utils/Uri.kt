@file:JvmName("UriUtil")

package rxhttp.wrapper.utils

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File
import java.io.FileNotFoundException

/**
 * User: ljx
 * Date: 2020/9/26
 * Time: 14:55
 */

// 获取资源的字节长度。
fun Uri?.length(context: Context): Long = length(context.contentResolver)

//return The size of the media item, return -1 if does not exist, might block.
fun Uri?.length(contentResolver: ContentResolver): Long {
    // 资源地址为空时以 -1 表示长度未知。
    if (this == null) return -1L
    // 文件地址直接读取本地元数据。
    if (scheme == ContentResolver.SCHEME_FILE) {
        return path?.let { File(it).length() } ?: -1L
    }
    return try {
        contentResolver.openFileDescriptor(this, "r").use { it?.statSize ?: -1 }
    } catch (e: FileNotFoundException) {
        -1L
    }
}

// 获取资源的展示名称。
fun Uri.displayName(context: Context): String? =
    // 文件地址直接读取本地元数据。
    if (scheme == ContentResolver.SCHEME_FILE) {
        lastPathSegment
    } else {
        getColumnValue(context.contentResolver, MediaStore.MediaColumns.DISPLAY_NAME)
    }

//Return the value of the specified column，return null if does not exist
internal fun Uri.getColumnValue(contentResolver: ContentResolver, columnName: String): String? {
    return contentResolver.query(this, arrayOf(columnName),
        null, null, null)?.use {
        // 查询有结果时才读取首行。
        if (it.moveToFirst()) it.getString(0) else null
    }
}

//find the Uri by filename and relativePath, return null if find fail.  RequiresApi 29
fun Uri.query(context: Context, filename: String?, relativePath: String?): Uri? {
    // 缺少文件名或相对路径时无法定位资源。
    if (filename.isNullOrEmpty() || relativePath.isNullOrEmpty()) return null
    val realRelativePath = relativePath.let {
        //Remove the prefix slash if it exists
        // 去除相对路径开头的斜杠。
        if (it.startsWith("/")) it.substring(1) else it
    }.let {
        //Suffix adds a slash if it does not exist
        // 规范化目录末尾的分隔符。
        if (it.endsWith("/")) it else "$it/"
    }
    val columnNames = arrayOf(
        MediaStore.MediaColumns._ID,
    )
    return context.contentResolver.query(this, columnNames,
        "relative_path=? AND _display_name=?", arrayOf(realRelativePath, filename), null)?.use {
        // 查询有结果时才读取首行。
        if (it.moveToFirst()) {
            val uriId = it.getLong(0)
            ContentUris.withAppendedId(this, uriId)
        } else null
    }
}
