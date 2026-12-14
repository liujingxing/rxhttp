package com.example.httpsender;


import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * 异常处理帮助类
 * User: ljx
 * Date: 2019/04/29
 * Time: 11:15
 */
public class ExceptionHelper {

    // 检查设备是否有活动网络。
    public static boolean isNetworkConnected(Context context) {
        // 缺少上下文时无法查询网络。
        if (context == null) return false;
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        // 系统服务不可用时按离线处理。
        if (manager == null) return false;
        Network network = manager.getActiveNetwork();
        // 没有活动网络时按离线处理。
        if (network == null) return false;
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
