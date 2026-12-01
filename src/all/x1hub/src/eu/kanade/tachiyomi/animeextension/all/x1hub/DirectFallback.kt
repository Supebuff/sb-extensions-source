package eu.kanade.tachiyomi.animeextension.all.x1hub

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

internal class HttpStatusException(val status: Int) : IOException("網站回應 HTTP $status，請稍後再試。")

internal object DirectFallback {
    suspend fun <T> load(direct: suspend () -> T, backup: suspend (IOException) -> T): T = try {
        direct()
    } catch (error: IOException) {
        currentCoroutineContext().ensureActive()
        if (
            error is CooldownException ||
            (error is HttpStatusException && error.status !in setOf(403, 408) && error.status !in 500..599)
        ) {
            throw error
        }
        backup(error)
    }
}
