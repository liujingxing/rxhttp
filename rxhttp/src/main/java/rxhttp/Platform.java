package rxhttp;

import android.os.Build;
import android.util.Log;

import java.io.PrintWriter;
import java.io.StringWriter;

import rxhttp.wrapper.utils.LogUtil;

/**
 * User: ljx
 * Date: 2019-12-29
 * Time: 16:07
 */
public class Platform {
    private static final Platform PLATFORM = findPlatform();

    // 返回当前运行平台的适配器。
    public static Platform get() {
        return PLATFORM;
    }

    // 初始化平台适配器。
    private Platform() {
    }

    // 根据运行时能力选择平台实现。
    private static Platform findPlatform() {
        try {
            Class.forName("android.os.Build");
            // 区分真实Android系统和JVM桩类。
            if (Build.VERSION.SDK_INT != 0) {
                return new Android();
            }
        } catch (ClassNotFoundException ignored) {
        }
        return new Platform();
    }

    //是否Android平台
    public boolean isAndroid() {
        return false;
    }

    // 检查系统版本是否低于指定级别。
    public boolean sdkLessThan(int api) {
        return false;
    }

    // 记录信息日志。
    public void logi(String tag, String message) {
        System.out.println(tag + ": " + message);
    }

    // 记录调试日志。
    public void logd(String tag, String message) {
        System.out.println(tag + ": " + message);
    }

    // 记录错误日志。
    public void loge(String tag, String message) {
        System.out.println(tag + ": " + message);
    }

    // 记录错误日志。
    public void loge(String tag, String message, Throwable e) {
        System.err.println(tag + ": " + message);
        e.printStackTrace();
    }

    // 记录错误日志。
    public void loge(String tag, Throwable e) {
        e.printStackTrace();
    }

    static final class Android extends Platform {
        // 初始化Android日志适配器。
        Android() {
            super();
        }

        // 判断当前运行环境是否为Android。
        @Override
        public boolean isAndroid() {
            return true;
        }

        // 检查系统版本是否低于指定级别。
        @Override
        public boolean sdkLessThan(int api) {
            return Build.VERSION.SDK_INT < api;
        }

        // 记录信息日志。
        @Override
        public void logi(String tag, String message) {
            log(Log.INFO, tag, message);
        }

        // 记录调试日志。
        @Override
        public void logd(String tag, String message) {
            log(Log.DEBUG, tag, message);
        }

        // 记录错误日志。
        @Override
        public void loge(String tag, String message) {
            log(Log.ERROR, tag, message);
        }

        // 记录错误日志。
        @Override
        public void loge(String tag, String message, Throwable e) {
            log(Log.ERROR, tag, message);
            printThrowable(e, tag);
        }

        // 记录错误日志。
        @Override
        public void loge(String tag, Throwable e) {
            printThrowable(e, tag);
        }

        // 按平台日志策略输出消息。
        private void log(int priority, String tag, String content) {
            int p = 3 * 1024;
            int i = 0;
            while (content.getBytes().length > p) {
                String logContent = new String(content.getBytes(), 0, p);
                //最后一个字符有可能是乱码(中文被截取一个字节等原因)，故移除
                logContent = logContent.substring(0, logContent.length() - 1);
                Log.println(priority, tag, logContent);
                // 关闭分段时一次输出整条日志。
                if (!LogUtil.isSegmentPrint()) return;
                Log.v(tag, "<---------------------------------- Segment " + (++i) + " ---------------------------------->");
                content = content.substring(logContent.length());
            }
            // 缓冲区仍有内容时继续输出。
            if (content.length() > 0)
                Log.println(priority, tag, content);
        }

        // 输出异常堆栈。
        private void printThrowable(Throwable ex, String tag) {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            ex.printStackTrace(pw);
            pw.flush();
            String s = sw.toString();
            int position = 0;
            int len = s.length();
            while (position < len) {
                int index = s.indexOf('\n', position);
                // 找不到换行符时使用剩余文本。
                if (index == -1) index = len;
                log(Log.ERROR, tag, s.substring(position, index));
                position = index + 1;
            }
        }
    }
}
