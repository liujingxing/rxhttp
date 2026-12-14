package rxhttp.wrapper.utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;


public class JSONStringer {

    /**
     * The output data, containing at most one top-level array or object.
     */
    final StringBuilder out = new StringBuilder();

    /**
     * Unlike the original implementation, this stack isn't limited to 20
     * levels of nesting.
     */
    private final List<Scope> stack = new ArrayList<>();

    /**
     * A string containing a full set of spaces for a single level of
     * indentation, or null for no pretty printing.
     */
    private final String indent;

    private SerializeCallback mSerializeCallback;

    // 初始化JSON写入状态和缩进策略。
    public JSONStringer() {
        indent = null;
    }

    // 初始化JSON写入状态和缩进策略。
    JSONStringer(int indentSpaces) {
        char[] indentChars = new char[indentSpaces];
        Arrays.fill(indentChars, ' ');
        indent = new String(indentChars);
    }

    // 注册自定义对象序列化回调。
    public JSONStringer setSerializeCallback(SerializeCallback serializeCallback) {
        mSerializeCallback = serializeCallback;
        return this;
    }

    // 按值类型写入对应的JSON表示。
    public JSONStringer write(Collection<?> list) throws JSONException {
        array();
        for (Object value : list) {
            value(value);
        }
        endArray();
        return this;
    }

    // 按值类型写入对应的JSON表示。
    public JSONStringer write(Map<?, ?> map) throws JSONException {
        object();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            key(entry.getKey().toString()).value(entry.getValue());
        }
        endObject();
        return this;
    }

    // 按值类型写入对应的JSON表示。
    public JSONStringer write(JSONArray jsonArray) throws JSONException {
        array();
        int length = jsonArray.length();
        for (int i = 0; i < length; i++) {
            value(jsonArray.opt(i));
        }
        endArray();
        return this;
    }

    // 按值类型写入对应的JSON表示。
    public JSONStringer write(JSONObject jsonObject) throws JSONException {
        object();
        Iterator<?> iterator = jsonObject.keys();
        while (iterator.hasNext()) {
            String key = iterator.next().toString();
            key(key).value(jsonObject.opt(key));
        }
        endObject();
        return this;
    }

    /**
     * Begins encoding a new array. Each call to this method must be paired with
     * a call to {@link #endArray}.
     *
     * @return this stringer.
     */
    public JSONStringer array() throws JSONException {
        return open(Scope.EMPTY_ARRAY, "[");
    }

    /**
     * Ends encoding the current array.
     *
     * @return this stringer.
     */
    public JSONStringer endArray() throws JSONException {
        return close(Scope.EMPTY_ARRAY, Scope.NONEMPTY_ARRAY, "]");
    }

    /**
     * Begins encoding a new object. Each call to this method must be paired
     * with a call to {@link #endObject}.
     *
     * @return this stringer.
     */
    public JSONStringer object() throws JSONException {
        return open(Scope.EMPTY_OBJECT, "{");
    }

    /**
     * Ends encoding the current object.
     *
     * @return this stringer.
     */
    public JSONStringer endObject() throws JSONException {
        return close(Scope.EMPTY_OBJECT, Scope.NONEMPTY_OBJECT, "}");
    }

    /**
     * Enters a new scope by appending any necessary whitespace and the given
     * bracket.
     */

    JSONStringer open(Scope empty, String openBracket) throws JSONException {
        // 同一文档只允许一个根值。
        if (stack.isEmpty() && out.length() > 0) {
            throw new JSONException("Nesting problem: multiple top-level roots");
        }
        beforeValue();
        stack.add(empty);
        out.append(openBracket);
        return this;
    }

    /**
     * Closes the current scope by appending any necessary whitespace and the
     * given bracket.
     */

    JSONStringer close(Scope empty, Scope nonempty, String closeBracket) throws JSONException {
        Scope context = peek();
        // 检查结束符与当前容器是否匹配。
        if (context != nonempty && context != empty) {
            throw new JSONException("Nesting problem");
        }

        stack.remove(stack.size() - 1);
        // 非空容器闭合前恢复外层缩进。
        if (context == nonempty) {
            newline();
        }
        out.append(closeBracket);
        return this;
    }

    /**
     * Returns the value on the top of the stack.
     */

    private Scope peek() throws JSONException {
        // 栈为空时无法读取当前作用域。
        if (stack.isEmpty()) {
            throw new JSONException("Nesting problem");
        }
        return stack.get(stack.size() - 1);
    }

    /**
     * Replace the value on the top of the stack with the given value.
     */

    private void replaceTop(Scope topOfStack) {
        stack.set(stack.size() - 1, topOfStack);
    }

    /**
     * Encodes {@code value}.
     *
     * @param value a {@link Collection}, {@link Map}, String, Boolean,
     *              Integer, Long, Double or null. May not be {@link Double#isNaN() NaNs}
     *              or {@link Double#isInfinite() infinities}.
     * @return this stringer.
     */
    public JSONStringer value(Object value) throws JSONException {
        // 栈为空时无法读取当前作用域。
        if (stack.isEmpty()) {
            throw new JSONException("Nesting problem");
        }

        // 按索引递归写入数组。
        if (value instanceof JSONArray) {
            write((JSONArray) value);
            return this;
        // 按键递归写入对象。
        } else if (value instanceof JSONObject) {
            write((JSONObject) value);
            return this;
        // 集合使用JSON数组表示。
        } else if (value instanceof Collection) {
            write((Collection<?>) value);
            return this;
        // 映射逐项写入JSON对象。
        } else if (value instanceof Map) {
            write((Map<?, ?>) value);
            return this;
        }

        beforeValue();

        // 空值和布尔值无需引号。
        if (value == null
            || value instanceof Boolean
            || value == JSONObject.NULL) {
            out.append(value);

        // 数字按JSON数值规则输出。
        } else if (value instanceof Number) {
            out.append(JSONObject.numberToString((Number) value));

        // 自定义对象交由注册的序列化器。
        } else if (mSerializeCallback != null) {
            // 字符串需要加引号并转义。
            if (value instanceof String) {
                string(value.toString());
            } else {
                String serialize = mSerializeCallback.serialize(value);
                out.append(serialize);
            }
        } else {
            string(value.toString());
        }

        return this;
    }

    /**
     * Encodes {@code value} to this stringer.
     *
     * @return this stringer.
     */
    public JSONStringer value(boolean value) throws JSONException {
        // 栈为空时无法读取当前作用域。
        if (stack.isEmpty()) {
            throw new JSONException("Nesting problem");
        }
        beforeValue();
        out.append(value);
        return this;
    }

    /**
     * Encodes {@code value} to this stringer.
     *
     * @param value a finite value. May not be {@link Double#isNaN() NaNs} or
     *              {@link Double#isInfinite() infinities}.
     * @return this stringer.
     */
    public JSONStringer value(double value) throws JSONException {
        // 栈为空时无法读取当前作用域。
        if (stack.isEmpty()) {
            throw new JSONException("Nesting problem");
        }
        beforeValue();
        out.append(JSONObject.numberToString(value));
        return this;
    }

    /**
     * Encodes {@code value} to this stringer.
     *
     * @return this stringer.
     */
    public JSONStringer value(long value) throws JSONException {
        // 栈为空时无法读取当前作用域。
        if (stack.isEmpty()) {
            throw new JSONException("Nesting problem");
        }
        beforeValue();
        out.append(value);
        return this;
    }

    // 写入带引号和转义的字符串。
    private void string(String value) {
        out.append("\"");
        for (int i = 0, length = value.length(); i < length; i++) {
            char c = value.charAt(i);

            /*
             * From RFC 4627, "All Unicode characters may be placed within the
             * quotation marks except for the characters that must be escaped:
             * quotation mark, reverse solidus, and the control characters
             * (U+0000 through U+001F)."
             */
            // 对引号、反斜杠和控制字符分别转义。
            switch (c) {
                case '"':
                case '\\':
//                case '/':
                    out.append('\\').append(c);
                    break;

                case '\t':
                    out.append("\\t");
                    break;

                case '\b':
                    out.append("\\b");
                    break;

                case '\n':
                    out.append("\\n");
                    break;

                case '\r':
                    out.append("\\r");
                    break;

                case '\f':
                    out.append("\\f");
                    break;

                default:
                    // 控制字符使用Unicode转义。
                    if (c <= 0x1F) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                    break;
            }

        }
        out.append("\"");
    }

    // 按容器嵌套深度换行并缩进。
    private void newline() {
        // 紧凑模式省略额外空白。
        if (indent == null) {
            return;
        }

        out.append("\n");
        for (int i = 0; i < stack.size(); i++) {
            out.append(indent);
        }
    }

    /**
     * Encodes the key (property name) to this stringer.
     *
     * @param name the name of the forthcoming value. May not be null.
     * @return this stringer.
     */
    public JSONStringer key(String name) throws JSONException {
        // 字段名不能为null。
        if (name == null) {
            throw new JSONException("Names must be non-null");
        }
        beforeKey();
        string(name);
        return this;
    }

    /**
     * Inserts any necessary separators and whitespace before a name. Also
     * adjusts the stack to expect the key's value.
     */

    private void beforeKey() throws JSONException {
        Scope context = peek();
        // 后续对象成员前补充分隔符。
        if (context == Scope.NONEMPTY_OBJECT) { // first in object
            out.append(',');
        // 仅对象作用域可写入字段名。
        } else if (context != Scope.EMPTY_OBJECT) { // not in an object!
            throw new JSONException("Nesting problem");
        }
        newline();
        replaceTop(Scope.DANGLING_KEY);
    }

    /**
     * Inserts any necessary separators and whitespace before a literal value,
     * inline array, or inline object. Also adjusts the stack to expect either a
     * closing bracket or another element.
     */

    private void beforeValue() throws JSONException {
        // 根值不需要父容器分隔符。
        if (stack.isEmpty()) {
            return;
        }

        Scope context = peek();
        // 首项写入后切换为非空数组。
        if (context == Scope.EMPTY_ARRAY) { // first in array
            replaceTop(Scope.NONEMPTY_ARRAY);
            newline();
        // 后续数组元素之间写入逗号。
        } else if (context == Scope.NONEMPTY_ARRAY) { // another in array
            out.append(',');
            newline();
        // 键后必须紧跟分隔符和值。
        } else if (context == Scope.DANGLING_KEY) { // value for key
            // 紧凑模式省略额外空白。
            out.append(indent == null ? ":" : ": ");
            replaceTop(Scope.NONEMPTY_OBJECT);
        // 拒绝在不允许写值的位置输出。
        } else if (context != Scope.NULL) {
            throw new JSONException("Nesting problem");
        }
    }

    /**
     * Returns the encoded JSON string.
     *
     * <p>If invoked with unterminated arrays or unclosed objects, this method's
     * return value is undefined.
     *
     * <p><strong>Warning:</strong> although it contradicts the general contract
     * of {@link Object#toString}, this method returns null if the stringer
     * contains no data.
     */
    @Override
    public String toString() {
        // 尚未写入根值时没有有效文档。
        return out.length() == 0 ? null : out.toString();
    }

    /**
     * Lexical scoping elements within this stringer, necessary to insert the
     * appropriate separator characters (ie. commas and colons) and to detect
     * nesting errors.
     */
    enum Scope {

        /**
         * An array with no elements requires no separators or newlines before
         * it is closed.
         */
        EMPTY_ARRAY,

        /**
         * A array with at least one value requires a comma and newline before
         * the next element.
         */
        NONEMPTY_ARRAY,

        /**
         * An object with no keys or values requires no separators or newlines
         * before it is closed.
         */
        EMPTY_OBJECT,

        /**
         * An object whose most recent element is a key. The next element must
         * be a value.
         */
        DANGLING_KEY,

        /**
         * An object with at least one name/value pair requires a comma and
         * newline before the next element.
         */
        NONEMPTY_OBJECT,

        /**
         * A special bracketless array needed by JSONStringer.join() and
         * JSONObject.quote() only. Not used for JSON encoding.
         */
        NULL,
    }

   public interface SerializeCallback {
       // 将当前值写为JSON片段。
       String serialize(Object object);
   }
}
