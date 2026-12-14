package com.example.httpsender;

import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;


/**
 * 可在任意线程执行本类方法
 * User: ljx
 * Date: 2017/3/8
 * Time: 10:31
 */
public class Tip {

    private static Handler mHandler = new Handler(Looper.getMainLooper());
    private static Toast mToast;

    // 在界面上显示提示。
    public static void show(int msgResId) {
        show(msgResId, false);
    }

    // 在界面上显示提示。
    public static void show(int msgResId, boolean timeLong) {
        show(AppHolder.getInstance().getString(msgResId), timeLong);
    }

    // 在界面上显示提示。
    public static void show(CharSequence msg) {
        show(msg, false);
    }

    // 在界面上显示提示。
    public static void show(final CharSequence msg, final boolean timeLong) {
        runOnUiThread(() -> {
            // 复用已有提示对象避免堆叠。
            if (mToast != null) {
                mToast.cancel();
            }
            // 根据调用方的时长选项配置提示。
            int duration = timeLong ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT;
            mToast = Toast.makeText(AppHolder.getInstance(), msg, duration);
            mToast.show();
        });
    }

    // 将界面操作切换到主线程。
    private static void runOnUiThread(Runnable runnable) {
        // 已在主线程时直接更新界面。
        if (Looper.getMainLooper() == Looper.myLooper()) {
            runnable.run();
        } else {
            mHandler.post(runnable);
        }
    }
}
