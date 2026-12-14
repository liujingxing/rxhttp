package com.example.httpsender.entity

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import kotlin.jvm.JvmName

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@JsonIgnoreUnknownKeys
@Serializable
class Article {
    var apkLink: String? = null
    var audit: Int = 0
    var author: String? = null
    var chapterId: Int = 0
    var chapterName: String? = null

    @get:JvmName("isCollect")
    var collect: Boolean = false

    var courseId: Int = 0
    var desc: String? = null
    var envelopePic: String? = null

    @get:JvmName("isFresh")
    var fresh: Boolean = false

    var id: Int = 0
    var link: String? = null
    var niceDate: String? = null
    var niceShareDate: String? = null
    var origin: String? = null
    var prefix: String? = null
    var projectLink: String? = null
    var publishTime: Long = 0
    var shareDate: Long = 0
    var shareUser: String? = null
    var superChapterId: Int = 0
    var superChapterName: String? = null
    var title: String? = null
    var type: Int = 0
    var userId: Int = 0
    var visible: Int = 0
    var zan: Int = 0

    // 比较参与对象判等的标识字段。
    override fun equals(other: Any?): Boolean = other is Article && id == other.id

    // 按与判等一致的字段计算散列值。
    override fun hashCode(): Int = id
}
