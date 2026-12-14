package com.rxhttp.compiler.kapt.maven

import com.rxhttp.compiler.KaptProcessor

/**
 * User: ljx
 * Date: 2020/8/8
 * Time: 10:30
 */
class AnnotationRxJava2Processor : KaptProcessor() {

    // 选择生成代码使用的RxJava版本。
    override fun getRxJavaVersion(map: Map<String, String>) = "rxjava2"

    // 判断是否生成Android相关代码。
    override fun isAndroidPlatform() = false
}