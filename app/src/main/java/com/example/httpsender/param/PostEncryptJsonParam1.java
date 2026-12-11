package com.example.httpsender.param;

import io.ktor.http.content.OutgoingContent;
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

    public PostEncryptJsonParam1(String url) {
        super(url, Method.POST);
    }

    @Override
    public OutgoingContent getRequestBody() {
        return null;
    }

    public void test() {

    }

    @Override
    public PostEncryptJsonParam1 add(String key, Object value) {
        return this;
    }
}
