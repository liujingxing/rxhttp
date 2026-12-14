package rxhttp.wrapper.callback;

import java.io.IOException;

public interface Function<T, R> {

    // 将输入转换为调用方所需的结果。
    R apply(T t) throws IOException;
}
