package com.example.httpsender

import android.util.Log
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.HttpUrl
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * User: ljx
 * Date: 2022/4/22
 * Time: 16:05
 */
class LoggingEventListener : EventListener() {
    private var startNs: Long = 0

    // 记录调用起点。
    override fun callStart(call: Call) {
        startNs = System.nanoTime()

        logWithTime("callStart: ${call.request()}")
    }

    // 记录代理选择开始。
    override fun proxySelectStart(call: Call, url: HttpUrl) {
        logWithTime("proxySelectStart: $url")
    }

    // 记录选定的代理。
    override fun proxySelectEnd(call: Call, url: HttpUrl, proxies: List<Proxy>) {
        logWithTime("proxySelectEnd: $proxies")
    }

    // 记录DNS查询开始。
    override fun dnsStart(call: Call, domainName: String) {
        logWithTime("dnsStart: $domainName")
    }

    // 记录DNS解析结果。
    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        logWithTime("dnsEnd: $inetAddressList")
    }

    // 记录连接建立起点。
    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        logWithTime("connectStart: $inetSocketAddress $proxy")
    }

    // 记录TLS握手开始。
    override fun secureConnectStart(call: Call) {
        logWithTime("secureConnectStart")
    }

    // 记录TLS握手结果。
    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
        logWithTime("secureConnectEnd: $handshake")
    }

    // 记录连接建立完成。
    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?
    ) {
        logWithTime("connectEnd: $protocol")
    }

    // 记录连接失败原因。
    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException
    ) {
        logWithTime("connectFailed: $protocol $ioe")
    }

    // 记录获取可用连接。
    override fun connectionAcquired(call: Call, connection: Connection) {
        logWithTime("connectionAcquired: $connection")
    }

    // 记录释放占用的连接。
    override fun connectionReleased(call: Call, connection: Connection) {
        logWithTime("connectionReleased")
    }

    // 记录开始发送请求头。
    override fun requestHeadersStart(call: Call) {
        logWithTime("requestHeadersStart")
    }

    // 记录请求头发送完成。
    override fun requestHeadersEnd(call: Call, request: Request) {
        logWithTime("requestHeadersEnd")
    }

    // 记录开始发送正文。
    override fun requestBodyStart(call: Call) {
        logWithTime("requestBodyStart")
    }

    // 记录已发送字节数。
    override fun requestBodyEnd(call: Call, byteCount: Long) {
        logWithTime("requestBodyEnd: byteCount=$byteCount")
    }

    // 记录请求发送失败。
    override fun requestFailed(call: Call, ioe: IOException) {
        logWithTime("requestFailed: $ioe")
    }

    // 记录开始接收响应头。
    override fun responseHeadersStart(call: Call) {
        logWithTime("responseHeadersStart")
    }

    // 记录响应头接收完成。
    override fun responseHeadersEnd(call: Call, response: Response) {
        logWithTime("responseHeadersEnd: $response")
    }

    // 记录开始读取响应体。
    override fun responseBodyStart(call: Call) {
        logWithTime("responseBodyStart")
    }

    // 记录已接收字节数。
    override fun responseBodyEnd(call: Call, byteCount: Long) {
        logWithTime("responseBodyEnd: byteCount=$byteCount")
    }

    // 记录读取响应失败。
    override fun responseFailed(call: Call, ioe: IOException) {
        logWithTime("responseFailed: $ioe")
    }

    // 记录调用结束。
    override fun callEnd(call: Call) {
        logWithTime("callEnd")
    }

    // 记录调用失败原因。
    override fun callFailed(call: Call, ioe: IOException) {
        logWithTime("callFailed: $ioe")
    }

    // 记录调用取消。
    override fun canceled(call: Call) {
        logWithTime("canceled")
    }

    // 记录缓存策略无法满足请求。
    override fun satisfactionFailure(call: Call, response: Response) {
        logWithTime("satisfactionFailure: $response")
    }

    // 记录缓存命中。
    override fun cacheHit(call: Call, response: Response) {
        logWithTime("cacheHit: $response")
    }

    // 记录缓存未命中。
    override fun cacheMiss(call: Call) {
        logWithTime("cacheMiss")
    }

    // 记录需要再次验证的缓存命中。
    override fun cacheConditionalHit(call: Call, cachedResponse: Response) {
        logWithTime("cacheConditionalHit: $cachedResponse")
    }

    // 为网络事件附加相对调用时间。
    private fun logWithTime(message: String) {
        val timeMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
        Log.e("LJX", "[$timeMs ms] $message")
    }
}