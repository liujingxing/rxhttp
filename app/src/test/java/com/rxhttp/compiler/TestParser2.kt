package com.rxhttp.compiler

import com.example.httpsender.entity.Response
import rxhttp.wrapper.annotation.Parser
import java.lang.reflect.Type

/**
 * User: ljx
 * Date: 2023/8/28
 * Time: 11:12
 */
@Parser(name = "test")
class TestParser2<A, B, C>: TestParser1<A, Response<B?>?, C>,
    rxhttp.wrapper.parse.Parser<Response<B?>?> {

    // 保留无参构造入口，供处理器识别默认构造方式。
    protected constructor() : super()

    // 处理器只读取三个类型参数的签名，测试桩无需保存实参。
    constructor(typeT: Type, typeF: Type, typeS: Type)

    // 仅供编译期推导返回类型，测试桩不执行真实解析。
    override fun onParse(response: okhttp3.Response): Response<B?> {
        TODO("Not yet implemented")
    }
}
