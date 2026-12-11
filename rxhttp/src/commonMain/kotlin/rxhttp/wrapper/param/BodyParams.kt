package rxhttp.wrapper.param

import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.http.content.TextContent
import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.entity.KeyValuePair

class BodyParam(url: String, method: Method) : AbstractBodyParam<BodyParam>(url, method) {
    private var body: Any? = null

    fun setBody(value: Any): BodyParam = apply { body = value }
    fun setBody(value: OutgoingContent): BodyParam = apply { body = value }

    override fun getRequestBody(): OutgoingContent {
        val value = checkNotNull(body) { "Call setBody before sending this request" }
        return value as? OutgoingContent ?: convert(value)
    }

    override fun add(key: String, value: Any?) = this
}

open class FormParam(url: String, method: Method) : AbstractBodyParam<FormParam>(url, method) {
    val bodyParam = mutableListOf<KeyValuePair>()
    val partList = mutableListOf<PartData>()
    var multiType: ContentType? = null
        private set

    override fun add(key: String, value: Any?): FormParam = apply {
        if (value != null) bodyParam.add(KeyValuePair(key, value))
    }

    fun addEncoded(key: String, value: Any?): FormParam = apply {
        if (value != null) bodyParam.add(KeyValuePair(key, value, true))
    }

    fun addAllEncoded(map: Map<String, *>): FormParam = apply {
        map.forEach { (key, value) -> addEncoded(key, value) }
    }

    fun removeAllBody(key: String): FormParam = apply { bodyParam.removeAll { it.key == key } }
    fun removeAllBody(): FormParam = apply { bodyParam.clear() }
    fun set(key: String, value: Any?): FormParam = removeAllBody(key).add(key, value)
    fun setEncoded(key: String, value: Any?): FormParam = removeAllBody(key).addEncoded(key, value)
    fun setMultiType(type: ContentType?): FormParam = apply { multiType = type }
    fun isMultipart(): Boolean = multiType != null
    fun addPart(part: PartData): FormParam = apply {
        partList.add(part)
        if (multiType == null) multiType = ContentType.MultiPart.FormData
    }

    override fun getRequestBody(): OutgoingContent {
        val type = multiType
        if (type != null) {
            val fields = formData {
                for ((key, value, encoded) in bodyParam) {
                    append(
                        if (encoded) key.decodeURLQueryComponent(plusIsSpace = true) else key,
                        if (encoded) value.toString().decodeURLQueryComponent(plusIsSpace = true) else value.toString(),
                    )
                }
            }
            val body = MultiPartFormDataContent(fields + partList)
            return if (type == ContentType.MultiPart.FormData) body else MultiPartFormDataContent(
                fields + partList, body.boundary, type.withParameter("boundary", body.boundary),
            )
        }
        val form = bodyParam.joinToString("&") { (key, value, encoded) ->
            if (encoded) "$key=$value"
            else "${key.encodeURLParameter(spaceToPlus = false)}=${value.toString().encodeURLParameter(spaceToPlus = false)}"
        }
        return TextContent(form, ContentType.Application.FormUrlEncoded)
    }

    override fun buildCacheKey(): String = resolveUrl(cachePairs(queryParam + bodyParam)).toString()
}

open class JsonParam(url: String, method: Method) : AbstractBodyParam<JsonParam>(url, method) {
    val bodyParam = linkedMapOf<String, Any?>()

    override fun add(key: String, value: Any?): JsonParam = apply { bodyParam[key] = value }
    fun addAll(json: String): JsonParam = addAll(Json.parseToJsonElement(json) as JsonObject)
    fun addAll(json: JsonObject): JsonParam = addAll(json.toMap())
    fun addJsonElement(key: String, json: String): JsonParam = add(key, Json.parseToJsonElement(json))
    override fun getRequestBody(): OutgoingContent = if (bodyParam.isEmpty()) emptyBody() else convert(bodyParam)
    override fun buildCacheKey(): String = resolveUrl(
        cachePairs(queryParam) + KeyValuePair("json", jsonString(bodyParam.filterKeys { it !in RxHttpPlugins.getExcludeCacheKeys() })),
    ).toString()
}

open class JsonArrayParam(url: String, method: Method) : AbstractBodyParam<JsonArrayParam>(url, method) {
    val bodyParam = mutableListOf<Any?>()

    fun add(value: Any?): JsonArrayParam = apply { bodyParam.add(value) }
    override fun add(key: String, value: Any?): JsonArrayParam = add(mapOf(key to value))

    fun addAll(json: String): JsonArrayParam = when (val parsed = Json.parseToJsonElement(json)) {
        is JsonObject -> addAll(parsed)
        is JsonArray -> addAll(parsed)
        else -> throw IllegalArgumentException("Expected a JSON object or array")
    }

    fun addAll(json: JsonObject): JsonArrayParam = addAll(json.toMap())
    fun addAll(json: JsonArray): JsonArrayParam = addAll(json.toList())
    fun addAll(list: List<*>): JsonArrayParam = apply { bodyParam.addAll(list) }
    fun addJsonElement(json: String): JsonArrayParam = add(Json.parseToJsonElement(json))
    fun addJsonElement(key: String, json: String): JsonArrayParam = add(key, Json.parseToJsonElement(json))
    override fun getRequestBody(): OutgoingContent = if (bodyParam.isEmpty()) emptyBody() else convert(bodyParam)
    override fun buildCacheKey(): String = resolveUrl(
        cachePairs(queryParam) + KeyValuePair("json", jsonString(bodyParam.map { value ->
            if (value is Map<*, *>) value.filterKeys { it !in RxHttpPlugins.getExcludeCacheKeys() } else value
        })),
    ).toString()
}

private fun emptyBody(): OutgoingContent = ByteArrayContent(ByteArray(0))

private fun jsonString(value: Any): String {
    val body = RxHttpPlugins.getConverter().convert(value)
    return (body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString()
        ?: throw IllegalStateException("JSON cache keys require a converter with a byte-array representation")
}
