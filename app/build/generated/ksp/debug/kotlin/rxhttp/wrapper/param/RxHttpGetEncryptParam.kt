package rxhttp.wrapper.`param`

import android.graphics.Point
import com.example.httpsender.`param`.GetEncryptParam
import java.io.IOException
import kotlin.Array
import kotlin.CharSequence
import kotlin.IllegalArgumentException
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.jvm.Throws

/**
 * Github
 * https://github.com/liujingxing/rxhttp
 * https://github.com/liujingxing/rxlife
 */
public class RxHttpGetEncryptParam : RxHttpNoBodyParam {
  public constructor(`param`: GetEncryptParam) : super(param)

  @Throws(
    IOException::class,
    IllegalArgumentException::class,
  )
  public fun <T : Point, R : CharSequence> test(
    a: List<R>,
    map: Map<T, R>,
    vararg b: Array<T>,
  ): RxHttpGetEncryptParam = apply {
    (param as GetEncryptParam).test(a, map, *b) 
  }
}
