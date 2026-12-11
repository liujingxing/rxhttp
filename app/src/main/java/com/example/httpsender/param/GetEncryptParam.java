package com.example.httpsender.param;

import android.graphics.Point;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import io.ktor.http.Url;
import io.ktor.http.URLUtilsKt;
import rxhttp.wrapper.annotation.Param;
import rxhttp.wrapper.entity.KeyValuePair;
import rxhttp.wrapper.param.Method;
import rxhttp.wrapper.param.NoBodyParam;

/**
 * 加密get请求
 * User: ljx
 * Date: 2019-09-12
 * Time: 17:25
 */
@Param(methodName = "getEncrypt")
public class GetEncryptParam extends NoBodyParam {

    public GetEncryptParam(String url) {
        super(url, Method.GET);
    }

    @SafeVarargs
    public final <T extends Point, R extends CharSequence> GetEncryptParam test(List<R> a, Map<T, R> map, T[]... b) throws IOException, IllegalArgumentException {
        return this;
    }

    @Override
    public Url getHttpUrl() {
        StringBuilder paramsBuilder = new StringBuilder(); //存储加密后的参数
        List<KeyValuePair> queryParam = getQueryParam();
        if (queryParam != null) {
            for (KeyValuePair pair : getQueryParam()) {
                //这里遍历所有添加的参数，可对参数进行加密操作
                String key = pair.getKey();
                Object value = pair.getValue();
                //加密逻辑自己写
            }
        }
        String simpleUrl = getSimpleUrl();  //拿到请求Url
        if (paramsBuilder.length() == 0) return super.getHttpUrl();
        return URLUtilsKt.Url(simpleUrl + "?" + paramsBuilder);  //将加密后的参数和url组拼成HttpUrl对象并返回
    }
}
