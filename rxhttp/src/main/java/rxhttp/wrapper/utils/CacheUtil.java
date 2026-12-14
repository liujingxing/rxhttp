package rxhttp.wrapper.utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import rxhttp.RxHttpPlugins;
import rxhttp.wrapper.entity.KeyValuePair;

/**
 * User: ljx
 * Date: 2019-12-21
 * Time: 15:41
 */
public class CacheUtil {

    //过滤要剔除的cacheKey
    @SuppressWarnings("unchecked")
    public static <T> List<T> excludeCacheKey(List<T> objects) {
        // 缺少对象集合时无需过滤。
        if (objects == null) return null;
        List<String> excludeCacheKeys = RxHttpPlugins.getExcludeCacheKeys();
        // 没有排除项时保留全部参数。
        if (excludeCacheKeys.isEmpty()) return objects;
        List<Object> newList = new ArrayList<>();
        for (Object object : objects) {
            // 按键过滤表单参数。
            if (object instanceof KeyValuePair) {
                KeyValuePair pair = (KeyValuePair) object;
                // 排除不影响缓存身份的键。
                if (excludeCacheKeys.contains(pair.getKey())) continue;
            // 按键过滤映射内容。
            } else if (object instanceof Map) {
                Map<?, ?> map = excludeCacheKey((Map<?, ?>) object);
                // 空映射无需过滤。
                if (map == null || map.size() == 0) continue;
            // 按字段过滤JSON对象。
            } else if (object instanceof JsonObject) {
                JsonObject jsonObject = excludeCacheKey((JsonObject) object);
                // 空对象无需过滤。
                if (jsonObject == null || jsonObject.size() == 0) continue;
            }
            newList.add(object);
        }
        return (List<T>) newList;
    }

    //过滤要剔除的cacheKey
    public static Map<?, ?> excludeCacheKey(Map<?, ?> param) {
        // 缺少参数时无需构建过滤结果。
        if (param == null) return null;
        List<String> excludeCacheKeys = RxHttpPlugins.getExcludeCacheKeys();
        // 没有排除项时保留全部参数。
        if (excludeCacheKeys.isEmpty()) return param;
        Map<String, Object> newParam = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : param.entrySet()) {
            String key = entry.getKey().toString();
            // 忽略不参与缓存键的字段。
            if (excludeCacheKeys.contains(key)) continue;
            newParam.put(key, entry.getValue());
        }
        return newParam;
    }

    //过滤要剔除的cacheKey
    private static JsonObject excludeCacheKey(JsonObject jsonObject) {
        // 缺少JSON对象时无需遍历。
        if (jsonObject == null) return null;
        List<String> excludeCacheKeys = RxHttpPlugins.getExcludeCacheKeys();
        // 没有排除项时保留全部参数。
        if (excludeCacheKeys.isEmpty()) return jsonObject;
        JsonObject newParam = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : jsonObject.entrySet()) {
            String key = entry.getKey();
            // 忽略不参与缓存键的字段。
            if (excludeCacheKeys.contains(key)) continue;
            newParam.add(key, entry.getValue());
        }
        return newParam;
    }
}
