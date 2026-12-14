package rxhttp.wrapper.entity;


import org.jetbrains.annotations.Nullable;

/**
 * User: ljx
 * Date: 2019-11-15
 * Time: 22:44
 */
public class KeyValuePair {

    private final String key;
    private final Object value;
    private final boolean isEncoded;

    // 保存键、值及编码状态。
    public KeyValuePair(String key, @Nullable Object object) {
        this(key, object, false);
    }

    // 保存键、值及编码状态。
    public KeyValuePair(String key, @Nullable Object value, boolean isEncoded) {
        this.key = key;
        this.value = value;
        this.isEncoded = isEncoded;
    }

    // 获取参数名。
    public String getKey() {
        return key;
    }

    // 读取参数值。
    public Object getValue() {
        return value;
    }

    // 判断是否已完成编码。
    public boolean isEncoded() {
        return isEncoded;
    }

    // 比较两个实例的业务标识。
    @Override
    public boolean equals(Object obj) {
        // 同一对象无需逐项比较。
        if (obj == this) return true;
        // 排除其他类型的键值对象。
        if (!(obj instanceof KeyValuePair)) return false;
        KeyValuePair keyValuePair = (KeyValuePair) obj;
        return keyValuePair.getKey().equals(getKey());
    }

    // 根据参与相等比较的字段计算散列值。
    @Override
    public int hashCode() {
        return key.hashCode();
    }
}
