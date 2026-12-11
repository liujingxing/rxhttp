package com.example.httpsender

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import rxhttp.wrapper.param.RxHttp
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS

@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun executesRequestOnAndroid() = runBlocking {
        val loopback = InetAddress.getByName("127.0.0.1")
        val worker = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 1, loopback).use { server ->
                val request = worker.submit<String> {
                    server.accept().use { client ->
                        client.soTimeout = 5_000
                        val input = client.getInputStream().bufferedReader(Charsets.US_ASCII)
                        val firstLine = requireNotNull(input.readLine())
                        while (!input.readLine().isNullOrEmpty()) {
                            // Read all request headers before sending a response.
                        }
                        val response = "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok"
                        client.getOutputStream().write(response.toByteArray(Charsets.US_ASCII))
                        firstLine
                    }
                }
                RxHttp.get("http://127.0.0.1:${server.localPort}/ping")
                    .setAssemblyEnabled(false)
                    .requestTimeout(5_000)
                    .newCall()
                    .useResponse { response ->
                        assertEquals(HttpStatusCode.OK, response.status)
                        assertEquals("ok", response.bodyAsText())
                    }
                assertEquals("GET /ping HTTP/1.1", request.get(5, SECONDS))
            }
        } finally {
            worker.shutdownNow()
        }
    }
}
