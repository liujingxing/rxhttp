package com.example.httpsender;

import android.app.Application;

/**
 * User: ljx
 * Date: 2019/3/31
 * Time: 09:11
 */
//@HiltAndroidApp
public class AppHolder extends Application {

    private static AppHolder instance;

    // 获取应用共享实例。
    public static AppHolder getInstance() {
        return instance;
    }

    // 保存应用实例并配置全局请求客户端。
    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        RxHttpManager.init(this);
    }

}
