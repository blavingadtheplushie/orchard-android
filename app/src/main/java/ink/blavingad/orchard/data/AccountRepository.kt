package ink.blavingad.orchard.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ink.blavingad.orchard.data.model.Me
import ink.blavingad.orchard.data.remote.TokenCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "orchard")

@Serializable
data class Account(
    val id: String,
    val baseUrl: String,
    val tokenEncrypted: String,
    val username: String? = null,
    val email: String? = null,
    val avatarUrl: String? = null,
    val orgId: String? = null,
    val orgName: String? = null,
)

class AccountRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val ACCOUNTS_KEY = stringPreferencesKey("accounts_json")
    private val ACTIVE_KEY = stringPreferencesKey("active_account_id")

    val accounts: Flow<List<Account>> = context.dataStore.data.map { prefs ->
        prefs[ACCOUNTS_KEY]?.let { raw ->
            runCatching { json.decodeFromString<List<Account>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    val activeAccountId: Flow<String?> = context.dataStore.data.map { it[ACTIVE_KEY] }

    val activeAccount: Flow<Account?> = context.dataStore.data.map { prefs ->
        val list = prefs[ACCOUNTS_KEY]?.let { raw ->
            runCatching { json.decodeFromString<List<Account>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()
        val activeId = prefs[ACTIVE_KEY]
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }

    suspend fun addAccount(baseUrl: String, token: String, me: Me): Account {
        val account = Account(
            id = me.id,
            baseUrl = baseUrl.trimEnd('/'),
            tokenEncrypted = TokenCrypto.encrypt(token),
            username = me.username,
            email = me.email,
            avatarUrl = me.imageUrl,
            orgId = me.sessionOrganizationId ?: me.homeOrganizationId,
            orgName = null,
        )
        val current = accounts.first().toMutableList()
        current.removeAll { it.id == account.id }
        current.add(account)
        val encoded = json.encodeToString(current.toList())
        context.dataStore.edit { prefs ->
            prefs[ACCOUNTS_KEY] = encoded
            prefs[ACTIVE_KEY] = account.id
        }
        return account
    }
    suspend fun removeAccount(accountId: String) {
        context.dataStore.edit { prefs ->
            val list = prefs[ACCOUNTS_KEY]?.let { raw ->
                runCatching { json.decodeFromString<List<Account>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val remaining = list.filterNot { it.id == accountId }
            prefs[ACCOUNTS_KEY] = json.encodeToString(remaining)
            if (prefs[ACTIVE_KEY] == accountId) {
                prefs[ACTIVE_KEY] = remaining.firstOrNull()?.id ?: ""
            }
        }
    }

    suspend fun setActive(accountId: String) {
        context.dataStore.edit { it[ACTIVE_KEY] = accountId }
    }

    fun decryptToken(account: Account): String = TokenCrypto.decrypt(account.tokenEncrypted)
}
