package rxhttp.wrapper.entity

import java.io.File

open class UpFile(
    open val key: String,
    open val file: File,
    open val filename: String?,
    open val skipSize: Long,
) {
    constructor(key: String, path: String) : this(key, File(path))
    constructor(key: String, file: File) : this(key, file, file.name)
    constructor(key: String, file: File, filename: String?) : this(key, file, filename, 0)
}
