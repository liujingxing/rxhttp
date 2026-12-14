package rxhttp.wrapper.parse;

import java.lang.reflect.Type;

import rxhttp.wrapper.utils.TypeUtil;


/**
 * User: ljx
 * Date: 2022/10/19
 * Time: 20:17
 */
public abstract class TypeParser<T> implements Parser<T> {

    protected final Type[] types;

    // 确定解析时使用的泛型参数。
    public TypeParser() {
        types = TypeUtil.getActualTypeParameters(getClass());
    }

    // 确定解析时使用的泛型参数。
    protected TypeParser(Type... types) {
        this.types = types;
    }
}
