package rxhttp.wrapper.callback;

public interface Consumer<T> {

    // 消费上游传入的数据。
    void accept(T t);
}
