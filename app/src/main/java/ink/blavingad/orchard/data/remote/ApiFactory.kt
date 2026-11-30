package ink.blavingad.orchard.data.remote

import ink.blavingad.orchard.data.AccountRepository
import ink.blavingad.orchard.data.model.Me
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds an [OrchardApi] for the active account. The base URL and the token
 * are read from the account repository on every call, so switching accounts
 * or instances needs no rebuild.
 */
@Singleton
class ApiFactory @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(accountRepository))
            .addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            )
            .build()
    }

    suspend fun api(): OrchardApi {
        val account = accountRepository.activeAccount.first()
            ?: throw IllegalStateException("no account configured")
        return apiFor(account.baseUrl)
    }

    fun apiFor(baseUrl: String): OrchardApi {
        val url = if (baseUrl.endsWith("/apiv1")) baseUrl else baseUrl.trimEnd('/') + "/apiv1/"
        return Retrofit.Builder()
            .baseUrl(url)
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OrchardApi::class.java)
    }

    /** Validates a token against an instance before the account is saved. */
    suspend fun validate(baseUrl: String, token: String): Me {
        val probe = apiFor(baseUrl).let { api ->
            // one-shot client with the given token
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("Authorization", "Bearer $token")
                            .build()
                    )
                }
                .build()
            Retrofit.Builder()
                .baseUrl(if (baseUrl.endsWith("/apiv1")) baseUrl else baseUrl.trimEnd('/') + "/apiv1/")
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(OrchardApi::class.java)
        }
        return probe.me()
    }
}

private class AuthInterceptor(
    private val accountRepository: AccountRepository,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // The SSE log stream also needs the header; OkHttp applies interceptors to it too.
        val token = kotlinx.coroutines.runBlocking {
            val account = accountRepository.activeAccount.first()
            account?.let { accountRepository.decryptToken(it) }
        }
        val authed = if (token != null) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else request
        return chain.proceed(authed)
    }
}
