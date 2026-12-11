package com.example.httpsender.parser

import com.example.httpsender.entity.Response
import io.ktor.client.statement.HttpResponse
import rxhttp.wrapper.annotation.Parser
import rxhttp.wrapper.exception.ParseException
import rxhttp.wrapper.parse.TypeParser
import rxhttp.wrapper.utils.convertTo
import java.lang.reflect.Type

/**
 * 输入T,输出T,并对code统一判断
 * User: ljx
 * Date: 2018/10/23
 * Time: 13:49
 */
@Parser(name = "Response")
open class ResponseParser<T> : TypeParser<T> {
    /**
     * 从子类的泛型参数推断结果类型。
     */
    protected constructor() : super()

    /**
     * 生成的 Kotlin toFlowResponse<T>() 和 toAwaitResponse<T>() 会调用此构造方法。
     */
    constructor(type: Type) : super(type)

    override suspend fun onParse(response: HttpResponse): T {
        val data: Response<T> = response.convertTo(Response::class, *types)
        var t = data.data //获取data字段
        if (t == null && types[0] === String::class.java) {
            /*
             * 考虑到有些时候服务端会返回：{"errorCode":0,"errorMsg":"关注成功"}  类似没有data的数据
             * 此时code正确，但是data字段为空，直接返回data的话，会报空指针错误，
             * 所以，判断泛型为String类型时，重新赋值，并确保赋值不为null
             */
            @Suppress("UNCHECKED_CAST")
            t = data.msg as T
        }
        if (data.code != 0 || t == null) { //code不等于0，说明数据不正确，抛出异常
            throw ParseException(data.code.toString(), data.msg, response)
        }
        return t
    }
}
