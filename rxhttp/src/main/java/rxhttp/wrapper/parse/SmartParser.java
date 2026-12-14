package rxhttp.wrapper.parse;

import java.io.IOException;
import java.lang.reflect.Type;

import okhttp3.Response;
import rxhttp.wrapper.utils.Converter;
import rxhttp.wrapper.utils.TypeUtil;

/**
 * Convert [Response] to [T]
 * User: ljx
 * Date: 2018/10/23
 * Time: 13:49
 */
public class SmartParser<T> extends TypeParser<T> {

    // 保存目标类型供自动转换。
    protected SmartParser() {
    }

    // 保存目标类型供自动转换。
    public SmartParser(Type type) {
        super(type);
    }

    // 将HTTP响应解析为目标类型。
    @Override
    public T onParse(Response response) throws IOException {
        return Converter.convert(response, types[0]);
    }

    // 包装待解析的目标类型。
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> Parser<T> wrap(Type type) {
        Type actualType = TypeUtil.getActualType(type);
        // 无法提取内部类型时沿用原始类型。
        if (actualType == null) actualType = type;
        SmartParser smartParser = new SmartParser(actualType);
        // 类型没有包装时直接解析。
        return actualType == type ? smartParser : new OkResponseParser(smartParser);
    }
}
