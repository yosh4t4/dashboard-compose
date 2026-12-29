package local.dashboard.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Its message is shown on the screen, so it never contains a URL: a private calendar address is a secret. */
class LoadException(message: String) : IOException(message)

/** What to tell the user about any failure, without leaking an address. */
fun Throwable.shown(): String = (this as? LoadException)?.message ?: "取得に失敗しました"

/** Like [runCatching], but lets a cancelled coroutine end. */
inline fun <T> attempt(block: () -> T): Result<T> = runCatching(block).onFailure { if (it is CancellationException) throw it }

fun interface Http {
    suspend fun bytes(url: String): ByteArray
}

suspend fun Http.text(url: String) = bytes(url).toString(Charsets.UTF_8)

private const val MAX_BYTES = 8 * 1024 * 1024

object HttpsClient : Http {
    override suspend fun bytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        try {
            download(URL(url))
        } catch (e: UnknownHostException) {
            throw LoadException("ネットワークに接続できません")
        }
    }

    private fun download(url: URL): ByteArray {
        if (url.protocol != "https") throw LoadException("https のみ対応")
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        try {
            if (connection.responseCode != 200) throw LoadException("HTTP ${connection.responseCode}")
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16_384)
            connection.inputStream.use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > MAX_BYTES) throw LoadException("データが大きすぎます")
                }
            }
            return out.toByteArray()
        } finally {
            connection.disconnect()
        }
    }
}
