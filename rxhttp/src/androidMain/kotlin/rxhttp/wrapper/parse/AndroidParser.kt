package rxhttp.wrapper.parse

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.lang.reflect.Type

internal actual fun platformBinaryDecoder(type: Type): ((ByteArray) -> Any?)? =
    if (type == Bitmap::class.java) {
        { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
    } else null
