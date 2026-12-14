package com.example.httpsender.param;

import okhttp3.RequestBody;
import rxhttp.wrapper.annotation.Param;
import rxhttp.wrapper.param.AbstractBodyParam;
import rxhttp.wrapper.param.Method;

/**
 * User: ljx
 * Date: 2019-09-11
 * Time: 11:52
 */
@Param(methodName = "postEncryptJson1")
public class PostEncryptJsonParam1 extends AbstractBodyParam<PostEncryptJsonParam1> {

    // 初始化自定义JSON参数。
    public PostEncryptJsonParam1(String url) {
        super(url, Method.POST);
    }

    // 仅演示生成接口，未提供可发送的正文。
    @Override
    public RequestBody getRequestBody() {
        return null;
    }

    // 提供无返回值的生成示例。
    public void test() {

    }

    // 示例占位方法，当前不保存参数。
    @Override
    public PostEncryptJsonParam1 add(String key, Object value) {
        return null;
    }
}
