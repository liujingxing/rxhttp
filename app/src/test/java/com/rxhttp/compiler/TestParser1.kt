package com.rxhttp.compiler

import rxhttp.wrapper.parse.TypeParser

/**
 * User: ljx
 * Date: 2023/8/28
 * Time: 11:12
 */
open class TestParser1<T, F, S> : TypeParser<F> {

    // 保留构造时指定的目标类型。
    protected constructor() : super()
    // 仅供编译期推导返回类型，测试桩不执行真实解析。
    override fun onParse(response: okhttp3.Response): F {
        TODO("Not yet implemented")
    }
}