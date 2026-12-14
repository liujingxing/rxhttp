package com.example.httpsender.param;

import rxhttp.wrapper.annotation.Param;
import rxhttp.wrapper.param.FormParam;
import rxhttp.wrapper.param.Method;

/**
 * 此类中自己声明的所有public方法(构造方法除外)都会在RxHttp$PostEncryptFormParam类中一一生成，
 * 并一一对应调用。如: RxHttp$PostEncryptFormParam.test(int,int)方法内部会调用本类的test(int,int)方法
 * User: ljx
 * Date: 2019-09-11
 * Time: 11:52
 */
@Param(methodName = "postEncryptForm")
public class PostEncryptFormParam extends FormParam {

    // 初始化加密表单参数。
    public PostEncryptFormParam(String url) {
        super(url, Method.POST);
    }

    // 初始化加密表单参数。
    public PostEncryptFormParam(String url, Method method) {
        super(url, method);
    }

    // 演示自定义参数方法的生成。
    public PostEncryptFormParam test1(String s) {
        return this;
    }

    // 验证生成代码对 long 和 float 参数的转发。
    public PostEncryptFormParam test2(long a, float b) {
        return this;
    }

    // 用求和结果验证生成方法能转发非链式返回值。
    public int add(int a, int b) {
        return a + b;
    }
}
