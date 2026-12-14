package com.example.httpsender;


import com.example.httpsender.entity.ErrorInfo;

import io.reactivex.rxjava3.functions.Consumer;


/**
 * RxJava 错误回调 ,加入网络异常处理
 * User: ljx
 * Date: 2019/04/29
 * Time: 11:15
 */
public interface OnError extends Consumer<Throwable> {

    // 将异常封装为界面可用的错误信息。
    @Override
    default void accept(Throwable throwable) throws Exception {
        onError(new ErrorInfo(throwable));
    }

    // 处理封装后的请求异常。
    void onError(ErrorInfo error) throws Exception;
}
