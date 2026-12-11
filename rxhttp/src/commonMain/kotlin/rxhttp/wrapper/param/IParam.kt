package rxhttp.wrapper.param

import okhttp3.CacheControl

@Suppress("UNCHECKED_CAST")
interface IParam<P : Param<P>> {
    fun setUrl(url: String): P
    fun add(key: String?, value: Any?): P
    fun addPath(name: String?, value: Any?): P
    fun addEncodedPath(name: String?, value: Any?): P

    fun addAll(map: Map<String, *>): P {
        for ((key, value) in map) add(key, value)
        return this as P
    }

    fun addQuery(key: String?, value: Any?): P
    fun addEncodedQuery(key: String?, value: Any?): P
    fun removeAllQuery(key: String?): P

    fun setQuery(key: String?, value: Any?): P {
        removeAllQuery(key)
        return addQuery(key, value)
    }

    fun setEncodedQuery(key: String?, value: Any?): P {
        removeAllQuery(key)
        return addEncodedQuery(key, value)
    }

    fun addAllQuery(key: String?, values: List<*>?): P {
        if (values == null) return addQuery(key, null)
        for (value in values) addQuery(key, value)
        return this as P
    }

    fun addAllEncodedQuery(key: String?, values: List<*>?): P {
        if (values == null) return addEncodedQuery(key, null)
        for (value in values) addEncodedQuery(key, value)
        return this as P
    }

    fun addAllQuery(map: Map<String, *>): P {
        for ((key, value) in map) addQuery(key, value)
        return this as P
    }

    fun addAllEncodedQuery(map: Map<String, *>): P {
        for ((key, value) in map) addEncodedQuery(key, value)
        return this as P
    }

    fun isAssemblyEnabled(): Boolean
    fun setAssemblyEnabled(enabled: Boolean): P
    fun tag(tag: Any?): P = tag(Any::class.java, tag)
    fun <T> tag(type: Class<in T>, tag: T?): P
    fun cacheControl(cacheControl: CacheControl): P
}
