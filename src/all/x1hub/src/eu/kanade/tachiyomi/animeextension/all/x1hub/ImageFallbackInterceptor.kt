package eu.kanade.tachiyomi.animeextension.all.x1hub

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException
import kotlin.coroutines.resumeWithException

/** Covers loaded independently by the host use the same direct-first policy. */
internal class ImageFallbackInterceptor(
    private val host: String,
    private val transport: OkHttpClient,
    private val enabled: () -> Boolean = { true },
    private val ticket: suspend (Request, IOException) -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (
            request.method != "GET" || request.url.host != host ||
            !request.url.encodedPath.startsWith("/contents/videos") ||
            request.url.encodedPath.substringAfterLast('.').lowercase() !in IMAGE_EXTENSIONS ||
            !enabled()
        ) {
            return chain.proceed(request)
        }
        return try {
            runBlocking {
                val operation = coroutineContext.job
                // The backup uses an independent client. Forward cancellation from the host's call.
                val cancellation = launch(Dispatchers.Default) {
                    while (isActive) {
                        if (chain.call().isCanceled()) {
                            operation.cancel()
                            break
                        }
                        delay(50)
                    }
                }
                try {
                    DirectFallback.load(
                        direct = {
                            val response = chain.proceed(request)
                            if (!response.isSuccessful) {
                                val status = response.code
                                val retry = response.header("Retry-After")
                                if (status == 429 || (status == 503 && retry != null)) return@load response
                                response.close()
                                throw HttpStatusException(status)
                            }
                            if (!response.header("Content-Type").orEmpty().startsWith("image/", ignoreCase = true)) {
                                response.close()
                                throw IOException("縮圖回傳了非圖片內容。")
                            }
                            response.use {
                                val bytes = readBody(it)
                                it.newBuilder().body(bytes.toResponseBody(it.body.contentType())).build()
                            }
                        },
                        backup = { error -> download(request, ticket(request, error)) },
                    )
                } finally {
                    cancellation.cancel()
                }
            }
        } catch (error: CancellationException) {
            throw IOException("縮圖載入已取消。", error)
        }
    }

    private suspend fun download(original: Request, url: String): Response = suspendCancellableCoroutine { continuation ->
        // No source headers or credentials belong on a gateway asset request.
        val call = transport.newCall(Request.Builder().url(url).header("Cache-Control", "no-store").build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(IOException("Scrapling 縮圖讀取失敗。"))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use {
                        val type = it.body.contentType()
                        if (!it.isSuccessful || type?.type != "image") throw IOException("Scrapling 未回傳可用的縮圖。")
                        val bytes = readBody(it)
                        Response.Builder().request(original).protocol(it.protocol).code(200).message("OK")
                            .header("Content-Type", type.toString()).header("Cache-Control", "no-store")
                            .body(bytes.toResponseBody(type)).build()
                    }
                    continuation.resume(result) { _, abandoned, _ -> abandoned.close() }
                } catch (_: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(IOException("Scrapling 縮圖讀取失敗。"))
                }
            }
        })
    }

    private fun readBody(response: Response): ByteArray {
        val source = response.body.source()
        val buffer = Buffer()
        while (buffer.size <= MAX_BYTES && source.read(buffer, minOf(8192, MAX_BYTES + 1 - buffer.size)) != -1L) {
            // A complete image is needed before a failed direct body can be replaced safely.
        }
        if (buffer.size > MAX_BYTES) throw IOException("縮圖超過大小限制。")
        return buffer.readByteArray()
    }

    private companion object {
        const val MAX_BYTES = 8L * 1024 * 1024
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif")
    }
}
