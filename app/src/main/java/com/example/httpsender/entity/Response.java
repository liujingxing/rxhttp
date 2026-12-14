package com.example.httpsender.entity;


/**
 * User: ljx
 * Date: 2018/10/21
 * Time: 13:16
 */
public class Response<T> {

    private int    errorCode;
    private String errorMsg;
    private T      data;

    // 读取服务端状态码。
    public int getCode() {
        return errorCode;
    }

    // 读取服务端消息。
    public String getMsg() {
        return errorMsg;
    }

    // 获取响应中的业务数据。
    public T getData() {
        return data;
    }

    // 设置业务错误码。
    public void setErrorCode(int errorCode) {
        this.errorCode = errorCode;
    }

    // 设置业务错误消息。
    public void setErrorMsg(String errorMsg) {
        this.errorMsg = errorMsg;
    }

    // 写入响应数据。
    public void setData(T data) {
        this.data = data;
    }
}
