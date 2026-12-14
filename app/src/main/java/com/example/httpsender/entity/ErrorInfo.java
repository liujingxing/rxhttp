package com.example.httpsender.entity;

import android.text.TextUtils;

import com.example.httpsender.AppHolder;
import com.example.httpsender.ExceptionHelper;
import com.example.httpsender.R;
import com.example.httpsender.Tip;
import com.google.gson.JsonSyntaxException;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

import rxhttp.wrapper.exception.HttpStatusCodeException;
import rxhttp.wrapper.exception.ParseException;

/**
 * Http请求错误信息
 * User: ljx
 * Date: 2019-06-26
 * Time: 14:26
 */
public class ErrorInfo {

    private int errorCode;  //仅指服务器返回的错误码
    private String errorMsg; //错误文案，网络错误、请求失败错误、服务器返回的错误等文案
    private Throwable throwable; //异常信息

    // 将网络或业务异常映射为错误码和提示。
    public ErrorInfo(Throwable throwable) {
        this.throwable = throwable;
        String errorMsg = null;
        // 区分域名解析失败和设备离线。
        if (throwable instanceof UnknownHostException) {
            // 离线时优先提示检查网络。
            if (!ExceptionHelper.isNetworkConnected(AppHolder.getInstance())) {
                errorMsg = getString(R.string.network_error);
            } else {
                errorMsg = getString(R.string.notify_no_network);
            }
        // 统一处理连接或读取超时。
        } else if (throwable instanceof SocketTimeoutException || throwable instanceof TimeoutException) {
            //前者是通过OkHttpClient设置的超时引发的异常，后者是对单个请求调用timeout方法引发的超时异常
            errorMsg = getString(R.string.time_out_please_try_again_later);
        // 连接建立失败时提示服务不可达。
        } else if (throwable instanceof ConnectException) {
            errorMsg = getString(R.string.esky_service_exception);
        // 从HTTP异常提取状态码。
        } else if (throwable instanceof HttpStatusCodeException) { //请求失败异常
            String code = throwable.getLocalizedMessage();
            // 续传范围超出资源长度时单独提示。
            if ("416".equals(code)) {
                errorMsg = "请求范围不符合要求";
            } else {
                errorMsg = throwable.getMessage();
            }
        // 将数据格式异常与网络错误区分。
        } else if (throwable instanceof JsonSyntaxException) { //请求成功，但Json语法异常,导致解析失败
            errorMsg = "数据解析失败,请稍后再试";
        // 优先使用业务解析错误信息。
        } else if (throwable instanceof ParseException) { // ParseException异常表明请求成功，但是数据不正确
            String errorCode = throwable.getLocalizedMessage();
            this.errorCode = Integer.parseInt(errorCode);
            errorMsg = throwable.getMessage();
            // 空消息使用默认提示。
            if (TextUtils.isEmpty(errorMsg)) errorMsg = errorCode;//errorMsg为空，显示errorCode
        } else {
            errorMsg = throwable.getMessage();
        }
        this.errorMsg = errorMsg;
    }

    // 读取业务错误码。
    public int getErrorCode() {
        return errorCode;
    }

    // 读取错误提示。
    public String getErrorMsg() {
        return errorMsg;
    }

    // 返回原始异常。
    public Throwable getThrowable() {
        return throwable;
    }

    // 在界面上显示提示。
    public boolean show() {
        // 空消息使用默认提示。
        Tip.show(TextUtils.isEmpty(errorMsg) ? throwable.getMessage() : errorMsg);
        return true;
    }

    /**
     * @param standbyMsg 备用的提示文案
     */
    public boolean show(String standbyMsg) {
        // 空消息使用默认提示。
        Tip.show(TextUtils.isEmpty(errorMsg) ? standbyMsg : errorMsg);
        return true;
    }

    /**
     * @param standbyMsg 备用的提示文案
     */
    public boolean show(int standbyMsg) {
        // 空消息使用默认提示。
        Tip.show(TextUtils.isEmpty(errorMsg) ? AppHolder.getInstance().getString(standbyMsg) : errorMsg);
        return true;
    }

    // 从应用资源中读取本地化提示。
    public String getString(int resId) {
        return AppHolder.getInstance().getString(resId);
    }
}
