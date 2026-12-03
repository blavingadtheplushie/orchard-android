package ink.blavingad.orchard.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.util.concurrent.TimeUnit

/** One server-sent event. */
data class SseEvent(val id: String?, val event: String?, val data: String)

/**
 * Minimal SSE reader over OkHttp: opens `path` (relative to `/apiv1/`) and
 * emits each event until the server closes the stream or the collector
 * cancels. No read timeout: the server sends a heartbeat every 25s.
 */
fun Session.sse(path: String): Flow<SseEvent> = callbackFlow {
    val streamClient = client.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    val request = Request.Builder()
        .url(apiBase + path.trimStart('/'))
        .header("Accept", "text/event-stream")
        .header("Cache-Control", "no-cache")
        .build()
    val call = streamClient.newCall(request)

    val job = launch(Dispatchers.IO) {
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val body = response.body.string()
                    throw HttpException(
                        Response.error<Any>(response.code, body.toResponseBody(null))
                    )
                }
                val source = response.body.source()
                var id: String? = null
                var event: String? = null
                val data = StringBuilder()
                while (isActive) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.isEmpty() -> {
                            if (data.isNotEmpty()) {
                                trySend(SseEvent(id, event, data.toString()))
                            }
                            data.setLength(0)
                            event = null
                        }
                        line.startsWith(":") -> Unit
                        line.startsWith("data:") -> {
                            if (data.isNotEmpty()) data.append('\n')
                            data.append(line.removePrefix("data:").removePrefix(" "))
                        }
                        line.startsWith("id:") -> id = line.removePrefix("id:").trim()
                        line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                    }
                }
            }
            close()
        } catch (t: Throwable) {
            close(t)
        }
    }
    awaitClose {
        call.cancel()
        job.cancel()
    }
}.flowOn(Dispatchers.IO)
