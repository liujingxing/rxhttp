package com.example.httpsender.utils;

import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.example.httpsender.AppHolder;


/**
 * User: hqs
 * Date: 2016/5/10
 * Time: 19:07
 */
public class Preferences {

    private static SharedPreferences sharedPreferences;
    private static SharedPreferences.Editor editor;

    // 封装偏好存储。
    private Preferences() {
    }

    // 延迟获取偏好存储实例。
    private static SharedPreferences getInstance() {
        // 首次访问时打开偏好存储。
        if (sharedPreferences == null) {
            synchronized (Preferences.class) {
                // 首次访问时打开偏好存储。
                if (sharedPreferences == null) {
                    sharedPreferences = PreferenceManager.getDefaultSharedPreferences(AppHolder.getInstance());
                }
            }
        }
        return sharedPreferences;
    }

    // 获取可复用的编辑器。
    public static SharedPreferences.Editor getEditor() {
        // 首次写入时创建编辑器。
        if (editor == null) {
            editor = getInstance().edit();
        }
        return editor;
    }

    // 读取参数值。
    public static String getValue(String key, String defaultValue) {
        return getInstance().getString(key, defaultValue);
    }

    // 设置参数值。
    public static void setValue(String key, String value) {
        getEditor().putString(key, value).commit();
    }

    // 读取参数值。
    public static int getValue(String key, int defaultValue) {
        return getInstance().getInt(key, defaultValue);
    }

    // 设置参数值。
    public static void setValue(String key, int value) {
        getEditor().putInt(key, value).commit();
    }

    // 持久化浮点数。
    public static void setFloat(String key, float value) {
        getEditor().putFloat(key, value).commit();
    }

    // 读取持久化的浮点数。
    public static float getFloat(String key, float defaultValue) {
       return getInstance().getFloat(key, defaultValue);
    }

    // 读取参数值。
    public static boolean getValue(String key, boolean defaultValue) {
        return getInstance().getBoolean(key, defaultValue);
    }

    // 设置参数值。
    public static void setValue(String key, boolean value) {
        getEditor().putBoolean(key, value).commit();
    }

    // 读取参数值。
    public static long getValue(String key, long defaultValue) {
        return getInstance().getLong(key, defaultValue);
    }

    // 设置参数值。
    public static void setValue(String key, long value) {
        getEditor().putLong(key, value).commit();
    }
}
