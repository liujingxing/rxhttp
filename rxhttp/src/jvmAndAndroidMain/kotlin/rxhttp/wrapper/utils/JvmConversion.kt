package rxhttp.wrapper.utils

import io.ktor.client.statement.HttpResponse
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import rxhttp.wrapper.parse.SmartParser
import java.lang.reflect.Type
import kotlin.reflect.KClass

suspend fun <T> HttpResponse.convert(type: Type): T = SmartParser.wrap<T>(type).onParse(this)

suspend fun <T> HttpResponse.convertTo(rawType: KClass<*>, vararg types: Type): T = convertTo(rawType.java, *types)

suspend fun <T> HttpResponse.convertTo(rawType: Type, vararg types: Type): T =
    convert(ParameterizedTypeImpl.get(rawType, *types))

suspend fun <T> HttpResponse.convertToParameterized(rawType: KClass<*>, vararg types: Type): T =
    convertToParameterized(rawType.java, *types)

suspend fun <T> HttpResponse.convertToParameterized(rawType: Type, vararg types: Type): T =
    convert(rawType.parameterizedBy(*types))
