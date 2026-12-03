package ink.blavingad.orchard.data.remote

import ink.blavingad.orchard.data.Account
import ink.blavingad.orchard.data.AccountRepository
import ink.blavingad.orchard.data.model.Me
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

val OrchardJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    isLenient = true
}

fun apiBase(baseUrl: String): String {
    val trimmed = baseUrl.trim().trimEnd('/')
    val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    return if (withScheme.endsWith("/apiv1")) "$withScheme/" else "$withScheme/apiv1/"
}

/** A resolved account: the API plus what's needed to open raw streams. */
class Session(
    val account: Account,
    val api: OrchardApi,
    val client: OkHttpClient,
    val token: String,
) {
    val apiBase: String = apiBase(account.baseUrl)
    val webBase: String = account.baseUrl.trimEnd('/')
}

/**
 * Builds API clients for the active account. Retrofit instances are cached
 * per (instance, token) pair and the decrypted token is held in memory, so
 * a request no longer pays for a Keystore decrypt.
 */
@Singleton
class ApiFactory @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    private val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val sessions = ConcurrentHashMap<String, Session>()

    suspend fun session(): Session {
        val account = accountRepository.activeAccount.first()
            ?: throw IllegalStateException("No account configured")
        sessions[account.key]?.let { return it }
        val token = accountRepository.decryptToken(account)
        return build(account, token).also { sessions[account.key] = it }
    }

    suspend fun api(): OrchardApi = session().api

    private fun build(account: Account, token: String): Session {
        val client = clientFor(token)
        return Session(account, retrofit(account.baseUrl, client), client, token)
    }

    private fun clientFor(token: String): OkHttpClient = baseClient.newBuilder()
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "application/json")
                    .build()
            )
        }
        .build()

    private fun retrofit(baseUrl: String, client: OkHttpClient): OrchardApi = Retrofit.Builder()
        .baseUrl(apiBase(baseUrl))
        .client(client)
        .addConverterFactory(OrchardJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(OrchardApi::class.java)

    /** Validates a token against an instance before the account is saved. */
    suspend fun validate(baseUrl: String, token: String): Me =
        retrofit(baseUrl, clientFor(token)).me()

    fun forget(account: Account) {
        sessions.remove(account.key)
    }
}

private val Account.key: String get() = "$id@$baseUrl"

/** Throws [HttpException] for a non-2xx answer to a call whose body we ignore. */
fun Response<ResponseBody>.ensureOk() {
    if (!isSuccessful) throw HttpException(this)
    body()?.close()
}

/** Turns any failure into one short sentence a person can act on. */
fun Throwable.friendly(): String = when (this) {
    is HttpException -> {
        val serverMessage = runCatching {
            val raw = response()?.errorBody()?.string().orEmpty()
            val obj = OrchardJson.parseToJsonElement(raw) as? JsonObject
            val msg = obj?.get("message")
            when (msg) {
                is JsonPrimitive -> msg.content
                null -> null
                else -> msg.jsonArray.joinToString("; ") { it.jsonPrimitive.content }
            }
        }.getOrNull()
        when {
            !serverMessage.isNullOrBlank() -> serverMessage
            code() == 401 -> "Your token was rejected. Sign in again."
            code() == 403 -> "Your role or token scope doesn't allow this."
            code() == 404 -> "Not found. It may have been deleted."
            code() == 429 -> "Too many requests. Try again in a moment."
            code() >= 500 -> "Orchard had a problem (${code()}). Try again."
            else -> "Request failed (${code()})"
        }
    }
    is IOException -> "Can't reach the instance. Check your connection."
    else -> message ?: "Something went wrong"
}
