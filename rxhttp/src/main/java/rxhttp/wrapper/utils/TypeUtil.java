package rxhttp.wrapper.utils;

import org.jetbrains.annotations.Nullable;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

import rxhttp.wrapper.entity.OkResponse;

/**
 * User: ljx
 * Date: 2022/10/23
 * Time: 19:20
 */
public class TypeUtil {

    // 提取父类的实际泛型参数。
    public static Type[] getActualTypeParameters(Class<?> clazz) {
        Type superclass = clazz.getGenericSuperclass();
        // 从参数化父类读取实际类型参数。
        if (superclass instanceof ParameterizedType) {
            ParameterizedType parameterized = (ParameterizedType) superclass;
            return parameterized.getActualTypeArguments();
        }
        throw new RuntimeException("Missing type parameter.");
    }

    // 识别响应包装并提取内部类型。
    @Nullable
    public static Type getActualType(Type type) {
        // 展开参数化类型以识别外层包装。
        if (type instanceof ParameterizedType) {
            ParameterizedType parameterized = (ParameterizedType) type;
            // 剥离响应包装后再解析内部数据。
            if (parameterized.getRawType() == OkResponse.class) {
                return parameterized.getActualTypeArguments()[0];
            }
        }
        return null;
    }
}
