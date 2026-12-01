package eu.kanade.tachiyomi.animeextension.all.x1hub

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class ImageFallbackTest {
    private val clients = mutableListOf<OkHttpClient>()
    private val request = Request.Builder().url("https://site.test/contents/videos_screenshots/1.jpg")
        .header("Cookie", "private").header("Authorization", "private").header("Referer", "https://site.test/").build()

    @After
    fun closeClients() {
        clients.forEach { it.dispatcher.executorService.shutdownNow(); it.connectionPool.evictAll() }
    }

    @Test
    fun disabledBackupLeavesLargeDirectImagesAvailableAndCanBeEnabledLater() {
        var enabled = false
        val size = 8 * 1024 * 1024 + 1
        val backup = client { response(it, 200, "image/jpeg") }
        val interceptor = ImageFallbackInterceptor("site.test", backup, enabled = { enabled }) { _, _ ->
            "http://127.0.0.1/asset"
        }
        val source = OkHttpClient.Builder().addInterceptor(interceptor).addInterceptor { chain ->
            response(chain, 200, "image/jpeg").newBuilder()
                .body(ByteArray(size).toResponseBody("image/jpeg".toMediaType())).build()
        }.build().also { clients += it }
        source.newCall(request).execute().use { assertEquals(size.toLong(), it.body.contentLength()) }
        enabled = true
        source.newCall(request).execute().use { assertEquals("image", it.body.string()) }
    }

    @Test
    fun successfulImagesAndOtherRequestsDoNotContactBackup() {
        val source = source({ response(it, 200, "image/jpeg") }) { _, _ -> error("Backup must not run") }
        source.newCall(request).execute().use { assertEquals("image", it.body.string()) }
        source.newCall(request.newBuilder().url("https://other.test/contents/videos/1.jpg").build()).execute().close()
        source.newCall(request.newBuilder().url("https://site.test/videos/1/").build()).execute().close()
        source.newCall(request.newBuilder().url("https://site.test/contents/videos/1/video.mp4").build()).execute().close()
    }

    @Test
    fun blockedImageUsesAnIndependentRequestWithoutSourceCredentials() {
        val tickets = AtomicInteger()
        val backup = client { chain ->
            assertNull(chain.request().header("Cookie"))
            assertNull(chain.request().header("Authorization"))
            assertNull(chain.request().header("Referer"))
            response(chain, 200, "image/jpeg")
        }
        val source = source({ response(it, 403, "text/html") }, backup) { _, _ ->
            tickets.incrementAndGet()
            "http://127.0.0.1:8787/asset"
        }
        source.newCall(request).execute().use {
            assertEquals(200, it.code)
            assertEquals(request.url, it.request.url)
            assertEquals("image", it.body.string())
        }
        assertEquals(1, tickets.get())
    }

    @Test
    fun brokenDirectImageBodyIsClosedAndReplacedBeforeDelivery() {
        var closed = false
        val broken = object : ResponseBody() {
            override fun contentType() = "image/jpeg".toMediaType()
            override fun contentLength() = -1L
            private val input = object : Source {
                override fun read(sink: Buffer, byteCount: Long): Long = throw IOException("connection reset")
                override fun timeout() = Timeout.NONE
                override fun close() { closed = true }
            }.buffer()
            override fun source() = input
        }
        val backup = client { response(it, 200, "image/jpeg") }
        val source = source({ response(it, 200, "image/jpeg").newBuilder().body(broken).build() }, backup) { _, _ ->
            "http://127.0.0.1/asset"
        }
        source.newCall(request).execute().use { assertEquals("image", it.body.string()) }
        assertTrue(closed)
    }

    @Test
    fun successfulHtmlFallsBackAndOversizedBackupIsRejected() {
        val backup = client { chain ->
            response(chain, 200, "image/jpeg").newBuilder()
                .body(ByteArray(8 * 1024 * 1024 + 1).toResponseBody("image/jpeg".toMediaType())).build()
        }
        val source = source({ response(it, 200, "text/html") }, backup) { _, _ -> "http://127.0.0.1/asset" }
        assertThrows(IOException::class.java) { source.newCall(request).execute().close() }
    }

    @Test
    fun notFoundAndRateLimitsDoNotUseBackup() {
        val source = source({ chain ->
            val code = chain.request().header("Test-Status")!!.toInt()
            response(chain, code, "text/html").newBuilder().header("Retry-After", "120").build()
        }) { _, _ -> error("Backup must not run") }
        for (code in listOf(429, 503)) {
            source.newCall(request.newBuilder().header("Test-Status", "$code").build()).execute().use {
                assertEquals(code, it.code)
                assertEquals("120", it.header("Retry-After"))
            }
        }
        assertThrows(IOException::class.java) {
            source.newCall(request.newBuilder().header("Test-Status", "404").build()).execute().close()
        }
    }

    @Test
    fun hostCancellationCancelsPendingGatewayTicketCreation() {
        val entered = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        val source = source({ response(it, 403, "text/html") }) { _, _ ->
            entered.countDown()
            try { awaitCancellation() } finally { stopped.countDown() }
        }
        val call = source.newCall(request)
        val result = CompletableDeferred<Throwable>()
        val worker = thread {
            try { call.execute().close(); result.complete(AssertionError("Expected cancellation")) }
            catch (error: Throwable) { result.complete(error) }
        }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            call.cancel()
            assertTrue(stopped.await(5, TimeUnit.SECONDS))
            worker.join(5000)
            assertTrue(result.isCompleted)
            assertTrue(kotlinx.coroutines.runBlocking { result.await() } is IOException)
        } finally {
            call.cancel()
            worker.join(5000)
        }
    }

    @Test
    fun hostCancellationCancelsTheIndependentAssetCall() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val backupCall = AtomicReference<okhttp3.Call>()
        val backup = client { chain ->
            backupCall.set(chain.call())
            entered.countDown()
            check(release.await(5, TimeUnit.SECONDS))
            response(chain, 200, "image/jpeg")
        }
        val source = source({ response(it, 403, "text/html") }, backup) { _, _ -> "http://127.0.0.1/asset" }
        val call = source.newCall(request)
        val worker = thread { try { call.execute().close() } catch (_: IOException) { } }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            call.cancel()
            worker.join(5000)
            assertTrue(backupCall.get().isCanceled())
        } finally {
            release.countDown()
            call.cancel()
            worker.join(5000)
        }
    }

    private fun client(handler: (Interceptor.Chain) -> Response) =
        OkHttpClient.Builder().addInterceptor { handler(it) }.build().also { clients += it }

    private fun source(
        direct: (Interceptor.Chain) -> Response,
        backup: OkHttpClient = client { error("Backup must not download") },
        ticket: suspend (Request, IOException) -> String,
    ) = OkHttpClient.Builder().addInterceptor(ImageFallbackInterceptor("site.test", backup, ticket = ticket))
        .addInterceptor { direct(it) }.build().also { clients += it }

    private fun response(chain: Interceptor.Chain, code: Int, type: String): Response =
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("test")
            .header("Content-Type", type).body("image".toResponseBody(type.toMediaType())).build()
}
