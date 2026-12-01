package eu.kanade.tachiyomi.animeextension.all.x1hub

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class DirectFallbackTest {
    @Test
    fun successfulDirectResponseNeverReadsGatewayConfiguration() = runBlocking {
        val result = DirectFallback.load({ "direct" }) { error("Gateway must not be consulted") }
        assertEquals("direct", result)
    }

    @Test
    fun networkAndRecoverableHttpErrorsTryBackupOnlyOnce() = runBlocking {
        for (error in listOf(IOException("timeout"), HttpStatusException(403), HttpStatusException(408), HttpStatusException(502))) {
            var calls = 0
            assertEquals("gateway", DirectFallback.load<String>({ throw error }) { calls++; "gateway" })
            assertEquals(1, calls)
            val failure = IOException("backup failed")
            assertSame(failure, assertThrows(IOException::class.java) {
                runBlocking { DirectFallback.load({ throw error }) { throw failure } }
            })
        }
    }

    @Test
    fun missingPagesAndCooldownNeverUseBackup() = runBlocking {
        for (error in listOf(HttpStatusException(404), HttpStatusException(401), HttpStatusException(429), CooldownException(60000))) {
            assertSame(error, assertThrows(IOException::class.java) {
                runBlocking { DirectFallback.load({ throw error }) { error("Backup must not run") } }
            })
        }
    }

    @Test
    fun emptySearchAndProgrammingErrorsKeepTheirOriginalMeaning() = runBlocking {
        assertEquals(emptyList<String>(), DirectFallback.load({ emptyList<String>() }) { error("Empty results are valid") })
        assertThrows(IllegalStateException::class.java) {
            runBlocking { DirectFallback.load({ error("bug") }) { error("Backup must not run") } }
        }
        Unit
    }

    @Test
    fun cancellationAndCancelledNetworkFailureNeverUseBackup() = runBlocking {
        assertThrows(CancellationException::class.java) {
            runBlocking { DirectFallback.load({ throw CancellationException() }) { error("Backup must not run") } }
        }
        val entered = CompletableDeferred<Unit>()
        var backups = 0
        val operation = launch {
            DirectFallback.load(
                direct = {
                    entered.complete(Unit)
                    try { awaitCancellation() } catch (_: CancellationException) { throw IOException("socket closed") }
                },
                backup = { backups++; "gateway" },
            )
        }
        entered.await()
        operation.cancelAndJoin()
        assertEquals(0, backups)
    }

    @Test
    fun challengeHtmlWithAHeadingCannotBecomeSuccessfulDetails() {
        assertThrows(IOException::class.java) {
            Parser.details("<h1>Just a moment</h1><script>window._cf_chl_opt = {};</script>", "https://site.test/videos/1/")
        }
    }
}
