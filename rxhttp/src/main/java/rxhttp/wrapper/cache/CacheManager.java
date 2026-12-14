package rxhttp.wrapper.cache;

import static java.util.concurrent.TimeUnit.MILLISECONDS;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Closeable;
import java.io.File;
import java.io.Flushable;
import java.io.IOException;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

import okhttp3.CipherSuite;
import okhttp3.Handshake;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.TlsVersion;
import okhttp3.internal.cache.CacheRequest;
import okhttp3.internal.cache.DiskLruCache;
import okhttp3.internal.http.RealResponseBody;
import okhttp3.internal.http.StatusLine;
import okhttp3.internal.platform.Platform;
import okio.Buffer;
import okio.BufferedSink;
import okio.BufferedSource;
import okio.ByteString;
import okio.ForwardingSink;
import okio.ForwardingSource;
import okio.Okio;
import okio.Sink;
import okio.Source;
import okio.Timeout;
import rxhttp.wrapper.OkHttpCompat;
import rxhttp.wrapper.utils.Utils;

/**
 * User: ljx
 * Date: 2019-12-14
 * Time: 16:59
 */
public class CacheManager implements Closeable, Flushable {

    private static final int VERSION = 201105;
    private static final int ENTRY_METADATA = 0;
    private static final int ENTRY_BODY = 1;
    private static final int ENTRY_COUNT = 2;

    public final InternalCache internalCache = new InternalCache() {
        // 按缓存键或地址查找响应。
        @Nullable
        @Override
        public Response get(Request request, String key) throws IOException {
            return CacheManager.this.get(request, key);
        }

        // 保存缓存条目。
        @Override
        public Response put(Response response, String key) throws IOException {
            return CacheManager.this.put(response, key);
        }

        // 删除匹配的缓存记录。
        @Override
        public void remove(String key) throws IOException {
            CacheManager.this.remove(key);
        }

        // 清除全部缓存记录。
        @Override
        public void removeAll() throws IOException {
            CacheManager.this.evictAll();
        }

        // 返回当前缓存大小。
        @Override
        public long size() throws IOException {
            return CacheManager.this.size();
        }
    };

    private final DiskLruCache cache;

    /**
     * Create a cache of at most {@code maxSize} bytes in {@code directory}.
     *
     * @param directory File
     * @param maxSize   long
     */
    public CacheManager(File directory, long maxSize) {
        this.cache = OkHttpCompat.newDiskLruCache(directory, VERSION, ENTRY_COUNT, maxSize);
    }


    // 将缓存键映射为固定长度的磁盘标识。
    public static String md5(String key) {
        return ByteString.encodeUtf8(key).md5().hex();
    }

    // 按缓存键或地址查找响应。
    @Nullable
    private Response get(Request request, String key) {
        // 优先采用显式缓存键。
        String md5Key = md5(key != null ? key : request.url().toString());
        DiskLruCache.Snapshot snapshot;
        CacheManager.Entry entry;
        try {
            snapshot = cache.get(md5Key);
            // 未找到磁盘快照时按缓存未命中处理。
            if (snapshot == null) {
                return null;
            }
        } catch (IOException e) {
            // Give up because the cache cannot be read.
            return null;
        }

        try {
            entry = new CacheManager.Entry(snapshot.getSource(ENTRY_METADATA));
        } catch (IOException e) {
            Utils.closeQuietly(snapshot);
            return null;
        }

        return entry.response(request, snapshot);
    }

    // 保存缓存条目。
    private Response put(Response networkResponse, String key) throws IOException {
        CacheRequest cacheRequest = putResponse(networkResponse, key); //写响应头、message等信息
        return cacheWritingResponse(cacheRequest, networkResponse);   //写
    }

    // 写入响应元数据并准备正文缓存。
    @Nullable
    private CacheRequest putResponse(Response response, String key) {
        CacheManager.Entry entry = new CacheManager.Entry(response);
        DiskLruCache.Editor editor = null;
        try {
            // 优先采用显式缓存键。
            String md5Key = md5(key != null ? key : response.request().url().toString());
            editor = cache.edit(md5Key);
            // 无法取得磁盘写入权时跳过本次缓存。
            if (editor == null) {
                return null;
            }
            entry.writeTo(editor);
            return new CacheManager.CacheRequestImpl(editor);
        } catch (IOException e) {
            abortQuietly(editor);
            return null;
        }
    }

    // 在调用方读取正文时同步写入缓存。
    private okhttp3.Response cacheWritingResponse(final CacheRequest cacheRequest, okhttp3.Response response)
        throws IOException {
        // Some apps return a null body; for compatibility we treat that like a null cache request.
        // 无法写缓存时保留网络结果。
        if (cacheRequest == null) return response;
        Sink cacheBodyUnbuffered = cacheRequest.body();
        ResponseBody body = response.body();
        // 没有正文时无需复制响应流。
        if (body == null) return response;

        final BufferedSource source = body.source();
        final BufferedSink cacheBody = Okio.buffer(cacheBodyUnbuffered);

        Source cacheWritingSource = new Source() {
            boolean cacheRequestClosed;

            // 将数据读入目标缓冲区。
            @Override
            public long read(@NotNull Buffer sink, long byteCount) throws IOException {
                long bytesRead;
                try {
                    bytesRead = source.read(sink, byteCount);
                } catch (IOException e) {
                    // 防止缓存事务重复结束。
                    if (!cacheRequestClosed) {
                        cacheRequestClosed = true;
                        cacheRequest.abort(); // Failed to write a complete cache response.
                    }
                    throw e;
                }

                // 读到流末尾后提交完整缓存。
                if (bytesRead == -1) {
                    // 防止缓存事务重复结束。
                    if (!cacheRequestClosed) {
                        cacheRequestClosed = true;
                        cacheBody.close(); // The cache response is complete!
                    }
                    return -1;
                }

                sink.copyTo(cacheBody.buffer(), sink.size() - bytesRead, bytesRead);
                cacheBody.emitCompleteSegments();
                return bytesRead;
            }

            // 复用底层流的超时设置。
            @NotNull
            @Override
            public Timeout timeout() {
                return source.timeout();
            }

            // 关闭当前资源及其关联流。
            @Override
            public void close() throws IOException {
                //这里本应传入ExchangeCodec.DISCARD_STREAM_TIMEOUT_MILLIS常量，但为兼容老版本，故直接传入常量对应的值100
                if (!cacheRequestClosed
                    && !Utils.discard(this, 100, MILLISECONDS)) {
                    cacheRequestClosed = true;
                    cacheRequest.abort();
                }
                source.close();
            }
        };

        String contentType = response.header("Content-Type");
        long contentLength = response.body().contentLength();
        return response.newBuilder()
            .body(new RealResponseBody(contentType, contentLength, Okio.buffer(cacheWritingSource)))
            .build();
    }

    // 删除匹配的缓存记录。
    private void remove(String key) throws IOException {
        cache.remove(md5(key));
    }

    // 忽略回滚过程中的清理异常。
    private void abortQuietly(@Nullable DiskLruCache.Editor editor) {
        // Give up because the cache cannot be written.
        try {
            // 已取得编辑器时才能回滚。
            if (editor != null) {
                editor.abort();
            }
        } catch (IOException ignored) {
        }
    }

    /**
     * Initialize the cache. This will include reading the journal files from the storage and building
     * up the necessary in-memory cache information.
     *
     * <p>The initialization time may vary depending on the journal file size and the current actual
     * cache size. The application needs to be aware of calling this function during the
     * initialization phase and preferably in a background worker thread.
     *
     * <p>Note that if the application chooses to not call this method to initialize the cache. By
     * default, the okhttp will perform lazy initialization upon the first usage of the cache.
     *
     * @throws IOException 初始化失败
     */
    public void initialize() throws IOException {
        cache.initialize();
    }

    /**
     * Closes the cache and deletes all of its stored values. This will delete all files in the cache
     * directory including files that weren't created by the cache.
     */
    private void delete() throws IOException {
        cache.delete();
    }

    /**
     * Deletes all values stored in the cache. In-flight writes to the cache will complete normally,
     * but the corresponding responses will not be stored.
     */
    private void evictAll() throws IOException {
        cache.evictAll();
    }


    // 遍历已缓存的请求地址。
    public Iterator<String> urls() throws IOException {
        return new Iterator<String>() {
            final Iterator<DiskLruCache.Snapshot> delegate = cache.snapshots();

            @Nullable String nextUrl;
            boolean canRemove;

            // 预读并判断是否还有可用条目。
            @Override
            public boolean hasNext() {
                // 复用迭代器已预读的地址。
                if (nextUrl != null) return true;

                canRemove = false; // Prevent delegate.remove() on the wrong item!
                while (delegate.hasNext()) {
                    try (DiskLruCache.Snapshot snapshot = delegate.next()) {
                        BufferedSource metadata = Okio.buffer(snapshot.getSource(ENTRY_METADATA));
                        nextUrl = metadata.readUtf8LineStrict();
                        return true;
                    } catch (IOException ignored) {
                        // We couldn't read the metadata for this snapshot; possibly because the host filesystem
                        // has disappeared! Skip it.
                    }
                }

                return false;
            }

            // 返回预读的下一条记录。
            @Override
            public String next() {
                // 没有下一项时遵守迭代器异常约定。
                if (!hasNext()) throw new NoSuchElementException();
                String result = nextUrl;
                nextUrl = null;
                canRemove = true;
                return result;
            }

            // 删除匹配的缓存记录。
            @Override
            public void remove() {
                // 仅允许删除刚返回的元素。
                if (!canRemove) throw new IllegalStateException("remove() before next()");
                delegate.remove();
            }
        };
    }


    // 返回当前缓存大小。
    public long size() throws IOException {
        return cache.size();
    }

    /**
     * @return Max size of the cache (in bytes).
     */
    public long maxSize() {
        return cache.getMaxSize();
    }

    // 将缓冲数据刷新到磁盘。
    @Override
    public void flush() throws IOException {
        cache.flush();
    }

    // 关闭当前资源及其关联流。
    @Override
    public void close() throws IOException {
        cache.close();
    }

    // 返回磁盘缓存目录。
    public File directory() {
        return cache.getDirectory().toFile();
    }

    // 检查缓存是否已经关闭。
    public boolean isClosed() {
        return cache.isClosed();
    }

    private final class CacheRequestImpl implements CacheRequest {
        private final DiskLruCache.Editor editor;
        private final Sink cacheOut;
        private final Sink body;
        boolean done;

        // 为写入事务绑定编辑器。
        CacheRequestImpl(final DiskLruCache.Editor editor) {
            this.editor = editor;
            this.cacheOut = editor.newSink(ENTRY_BODY);
            this.body = new ForwardingSink(cacheOut) {
                // 关闭当前资源及其关联流。
                @Override
                public void close() throws IOException {
                    synchronized (CacheManager.this) {
                        // 事务已结束时忽略重复操作。
                        if (done) {
                            return;
                        }
                        done = true;
                    }
                    super.close();
                    editor.commit();
                }
            };
        }

        // 放弃尚未完成的写入。
        @Override
        public void abort() {
            synchronized (CacheManager.this) {
                // 事务已结束时忽略重复操作。
                if (done) {
                    return;
                }
                done = true;
            }
            Utils.closeQuietly(cacheOut);
            try {
                editor.abort();
            } catch (IOException ignored) {
            }
        }

        // 返回缓存正文的写入流。
        @NotNull
        @Override
        public Sink body() {
            return body;
        }
    }

    private static final class Entry {
        /**
         * Synthetic response header: the local time when the request was sent.
         */
        private static final String SENT_MILLIS = Platform.get().getPrefix() + "-Sent-Millis";

        /**
         * Synthetic response header: the local time when the response was received.
         */
        private static final String RECEIVED_MILLIS = Platform.get().getPrefix() + "-Received-Millis";

        private final String url;
        private final Headers varyHeaders;
        private final String requestMethod;
        private final Protocol protocol;
        private final int code;
        private final String message;
        private final Headers responseHeaders;
        private final @Nullable Handshake handshake;
        private final long sentRequestMillis;
        private final long receivedResponseMillis;

        /**
         * Reads an entry from an input stream. A typical entry looks like this:
         * <pre>{@code
         *   http://google.com/foo
         *   GET
         *   2
         *   Accept-Language: fr-CA
         *   Accept-Charset: UTF-8
         *   HTTP/1.1 200 OK
         *   3
         *   Content-Type: image/png
         *   Content-Length: 100
         *   RxHttpCache-Control: max-age=600
         * }</pre>
         *
         * <p>A typical HTTPS file looks like this:
         * <pre>{@code
         *   https://google.com/foo
         *   GET
         *   2
         *   Accept-Language: fr-CA
         *   Accept-Charset: UTF-8
         *   HTTP/1.1 200 OK
         *   3
         *   Content-Type: image/png
         *   Content-Length: 100
         *   Cache-Control: max-age=600
         *
         *   AES_256_WITH_MD5
         *   2
         *   base64-encoded peerCertificate[0]
         *   base64-encoded peerCertificate[1]
         *   -1
         *   TLSv1.2
         * }</pre>
         * The file is newline separated. The first two lines are the URL and the request method. Next
         * is the number of HTTP Vary request header lines, followed by those lines.
         *
         * <p>Next is the response status line, followed by the number of HTTP response header lines,
         * followed by those lines.
         *
         * <p>HTTPS responses also contain SSL session information. This begins with a blank line, and
         * then a line containing the cipher suite. Next is the length of the peer certificate chain.
         * These certificates are base64-encoded and appear each on their own line. The next line
         * contains the length of the local certificate chain. These certificates are also
         * base64-encoded and appear each on their own line. A length of -1 is used to encode a null
         * array. The last line is optional. If present, it contains the TLS version.
         */
        Entry(Source in) throws IOException {
            try {
                BufferedSource source = Okio.buffer(in);
                url = source.readUtf8LineStrict();
                requestMethod = source.readUtf8LineStrict();
                Headers.Builder varyHeadersBuilder = new Headers.Builder();
                int varyRequestHeaderLineCount = readInt(source);
                for (int i = 0; i < varyRequestHeaderLineCount; i++) {
                    addUnsafeNonAscii(varyHeadersBuilder, source.readUtf8LineStrict());
                }
                varyHeaders = varyHeadersBuilder.build();

                StatusLine statusLine = OkHttpCompat.parse(source.readUtf8LineStrict());
                protocol = statusLine.protocol;
                code = statusLine.code;
                message = statusLine.message;
                Headers.Builder responseHeadersBuilder = new Headers.Builder();
                int responseHeaderLineCount = readInt(source);
                for (int i = 0; i < responseHeaderLineCount; i++) {
                    addUnsafeNonAscii(responseHeadersBuilder, source.readUtf8LineStrict());
                }
                String sendRequestMillisString = responseHeadersBuilder.get(SENT_MILLIS);
                String receivedResponseMillisString = responseHeadersBuilder.get(RECEIVED_MILLIS);
                responseHeadersBuilder.removeAll(SENT_MILLIS);
                responseHeadersBuilder.removeAll(RECEIVED_MILLIS);
                // 恢复已记录的发送时间。
                sentRequestMillis = sendRequestMillisString != null
                    ? Long.parseLong(sendRequestMillisString)
                    : 0L;
                // 恢复已记录的接收时间。
                receivedResponseMillis = receivedResponseMillisString != null
                    ? Long.parseLong(receivedResponseMillisString)
                    : 0L;
                responseHeaders = responseHeadersBuilder.build();

                // HTTPS条目额外保存握手信息。
                if (isHttps()) {
                    String blank = source.readUtf8LineStrict();
                    // 校验握手数据前的空行。
                    if (blank.length() > 0) {
                        throw new IOException("expected \"\" but was \"" + blank + "\"");
                    }
                    String cipherSuiteString = source.readUtf8LineStrict();
                    CipherSuite cipherSuite = CipherSuite.forJavaName(cipherSuiteString);
                    List<Certificate> peerCertificates = readCertificateList(source);
                    List<Certificate> localCertificates = readCertificateList(source);
                    // 兼容未保存附加信息的旧条目。
                    TlsVersion tlsVersion = !source.exhausted()
                        ? TlsVersion.forJavaName(source.readUtf8LineStrict())
                        : TlsVersion.SSL_3_0;
                    handshake = Handshake.get(tlsVersion, cipherSuite, peerCertificates, localCertificates);
                } else {
                    handshake = null;
                }
            } finally {
                in.close();
            }
        }

        /**
         * Add a header with the specified name and value. Does validation of header names, allowing
         * non-ASCII values.
         */
        void addUnsafeNonAscii(Headers.Builder builder, String line) {
            int index = line.indexOf(":", 1);
            // 以第一个有效冒号分隔响应头名称和值。
            if (index != -1) {
                builder.addUnsafeNonAscii(line.substring(0, index), line.substring(index + 1));
            // 识别以冒号开头的响应头。
            } else if (line.startsWith(":")) {
                builder.addUnsafeNonAscii("", line.substring(1));
            } else {
                builder.addUnsafeNonAscii("", line);
            }
        }

        // 封装缓存的请求和响应元数据。
        Entry(Response response) {
            this.url = response.request().url().toString();
            this.varyHeaders = HeadersVary.varyHeaders(response);
            this.requestMethod = response.request().method();
            this.protocol = response.protocol();
            this.code = response.code();
            this.message = response.message();
            this.responseHeaders = response.headers();
            this.handshake = response.handshake();
            this.sentRequestMillis = response.sentRequestAtMillis();
            this.receivedResponseMillis = response.receivedResponseAtMillis();
        }

        // 将内容写入目标输出。
        public void writeTo(DiskLruCache.Editor editor) throws IOException {
            BufferedSink sink = Okio.buffer(editor.newSink(ENTRY_METADATA));

            sink.writeUtf8(url)
                .writeByte('\n');
            sink.writeUtf8(requestMethod)
                .writeByte('\n');
            sink.writeDecimalLong(varyHeaders.size())
                .writeByte('\n');
            for (int i = 0, size = varyHeaders.size(); i < size; i++) {
                sink.writeUtf8(varyHeaders.name(i))
                    .writeUtf8(": ")
                    .writeUtf8(varyHeaders.value(i))
                    .writeByte('\n');
            }
            sink.writeUtf8(new StatusLine(protocol, code, message).toString())
                .writeByte('\n');
            sink.writeDecimalLong(responseHeaders.size() + 2)
                .writeByte('\n');
            for (int i = 0, size = responseHeaders.size(); i < size; i++) {
                sink.writeUtf8(responseHeaders.name(i))
                    .writeUtf8(": ")
                    .writeUtf8(responseHeaders.value(i))
                    .writeByte('\n');
            }
            sink.writeUtf8(SENT_MILLIS)
                .writeUtf8(": ")
                .writeDecimalLong(sentRequestMillis)
                .writeByte('\n');
            sink.writeUtf8(RECEIVED_MILLIS)
                .writeUtf8(": ")
                .writeDecimalLong(receivedResponseMillis)
                .writeByte('\n');

            // HTTPS条目额外保存握手信息。
            if (isHttps()) {
                sink.writeByte('\n');
                sink.writeUtf8(handshake.cipherSuite().javaName())
                    .writeByte('\n');
                writeCertList(sink, handshake.peerCertificates());
                writeCertList(sink, handshake.localCertificates());
                sink.writeUtf8(handshake.tlsVersion().javaName()).writeByte('\n');
            }
            sink.close();
        }

        // 判断当前条目是否需要保存握手信息。
        private boolean isHttps() {
            return url.startsWith("https://");
        }

        // 从缓存中恢复证书链。
        private List<Certificate> readCertificateList(BufferedSource source) throws IOException {
            int length = readInt(source);
            // 兼容未写入证书列表的旧格式。
            if (length == -1)
                return Collections.emptyList(); // OkHttp v1.2 used -1 to indicate null.

            try {
                CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
                List<Certificate> result = new ArrayList<>(length);
                for (int i = 0; i < length; i++) {
                    String line = source.readUtf8LineStrict();
                    Buffer bytes = new Buffer();
                    bytes.write(ByteString.decodeBase64(line));
                    result.add(certificateFactory.generateCertificate(bytes.inputStream()));
                }
                return result;
            } catch (CertificateException e) {
                throw new IOException(e.getMessage());
            }
        }

        // 将证书链编码后写入缓存。
        private void writeCertList(BufferedSink sink, List<Certificate> certificates)
            throws IOException {
            try {
                sink.writeDecimalLong(certificates.size())
                    .writeByte('\n');
                for (int i = 0, size = certificates.size(); i < size; i++) {
                    byte[] bytes = certificates.get(i).getEncoded();
                    String line = ByteString.of(bytes).base64();
                    sink.writeUtf8(line)
                        .writeByte('\n');
                }
            } catch (CertificateEncodingException e) {
                throw new IOException(e.getMessage());
            }
        }

        // 核对请求与缓存条目是否兼容。
        public boolean matches(Request request, Response response) {
            return url.equals(request.url().toString())
                && requestMethod.equals(request.method())
                && HeadersVary.varyMatches(response, varyHeaders, request);
        }

        // 根据缓存元数据重建响应。
        public Response response(Request request, DiskLruCache.Snapshot snapshot) {
            String contentType = responseHeaders.get("Content-Type");
            String contentLength = responseHeaders.get("Content-Length");

            return new Response.Builder()
                .request(request)
                .protocol(protocol)
                .code(code)
                .message(message)
                .headers(responseHeaders)
                .body(new CacheManager.CacheResponseBody(snapshot, contentType, contentLength))
                .handshake(handshake)
                .sentRequestAtMillis(sentRequestMillis)
                .receivedResponseAtMillis(receivedResponseMillis)
                .build();
        }
    }

    // 校验并读取缓存中的整数。
    private static int readInt(BufferedSource source) throws IOException {
        try {
            long result = source.readDecimalLong();
            String line = source.readUtf8LineStrict();
            // 拒绝越界或带多余内容的整数。
            if (result < 0 || result > Integer.MAX_VALUE || !line.isEmpty()) {
                throw new IOException("expected an int but was \"" + result + line + "\"");
            }
            return (int) result;
        } catch (NumberFormatException e) {
            throw new IOException(e.getMessage());
        }
    }

    private static class CacheResponseBody extends ResponseBody {
        final DiskLruCache.Snapshot snapshot;
        private final BufferedSource bodySource;
        private final @Nullable String contentType;
        private final @Nullable String contentLength;

        // 将正文的生命周期绑定到磁盘快照。
        CacheResponseBody(final DiskLruCache.Snapshot snapshot,
                          String contentType, String contentLength) {
            this.snapshot = snapshot;
            this.contentType = contentType;
            this.contentLength = contentLength;

            Source source = snapshot.getSource(ENTRY_BODY);
            bodySource = Okio.buffer(new ForwardingSource(source) {
                // 关闭当前资源及其关联流。
                @Override
                public void close() throws IOException {
                    snapshot.close();
                    super.close();
                }
            });
        }

        // 返回正文的媒体类型。
        @Override
        public MediaType contentType() {
            // 响应头存在时解析媒体类型。
            return contentType != null ? MediaType.parse(contentType) : null;
        }

        // 返回正文的字节长度。
        @Override
        public long contentLength() {
            try {
                // 响应头存在时解析正文长度。
                return contentLength != null ? Long.parseLong(contentLength) : -1;
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        // 提供正文读取流。
        @NotNull
        @Override
        public BufferedSource source() {
            return bodySource;
        }
    }
}
