package ink.blavingad.orchard.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ink.blavingad.orchard.data.model.Me
import ink.blavingad.orchard.data.remote.TokenCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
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
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val orgId: String? = null,
    val orgName: String? = null,
) {
    val host: String get() = baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val wrapLogs: Boolean = true,
)

class AccountRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val ACCOUNTS_KEY = stringPreferencesKey("accounts_json")
    private val ACTIVE_KEY = stringPreferencesKey("active_account_id")
    private val ORG_KEY = stringPreferencesKey("active_org_slug")
    private val THEME_KEY = stringPreferencesKey("theme_mode")
    private val DYNAMIC_KEY = booleanPreferencesKey("dynamic_color")
    private val WRAP_KEY = booleanPreferencesKey("wrap_logs")

    private fun decode(raw: String?): List<Account> =
        raw?.let { runCatching { json.decodeFromString<List<Account>>(it) }.getOrNull() } ?: emptyList()

    val accounts: Flow<List<Account>> = context.dataStore.data.map { decode(it[ACCOUNTS_KEY]) }

    val activeAccountId: Flow<String?> = context.dataStore.data.map { it[ACTIVE_KEY] }

    val activeAccount: Flow<Account?> = context.dataStore.data.map { prefs ->
        val list = decode(prefs[ACCOUNTS_KEY])
        val activeId = prefs[ACTIVE_KEY]
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }.distinctUntilChanged()

    /** Org slug picked in the dashboard switcher; null means "all orgs". */
    val activeOrgSlug: Flow<String?> = context.dataStore.data.map { it[ORG_KEY]?.ifBlank { null } }

    val prefs: Flow<AppPrefs> = context.dataStore.data.map { p ->
        AppPrefs(
            themeMode = p[THEME_KEY]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[DYNAMIC_KEY] ?: false,
            wrapLogs = p[WRAP_KEY] ?: true,
        )
    }

    suspend fun addAccount(baseUrl: String, token: String, me: Me): Account {
        val account = Account(
            id = me.id,
            baseUrl = baseUrl.trim().trimEnd('/').let {
                if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
            }.removeSuffix("/apiv1"),
            tokenEncrypted = TokenCrypto.encrypt(token),
            username = me.username,
            email = me.email,
            displayName = me.displayName,
            avatarUrl = me.imageUrl,
            orgId = me.sessionOrganizationId ?: me.homeOrganizationId,
        )
        context.dataStore.edit { prefs ->
            val current = decode(prefs[ACCOUNTS_KEY]).filterNot {
                it.id == account.id && it.baseUrl == account.baseUrl
            }
            prefs[ACCOUNTS_KEY] = json.encodeToString(current + account)
            prefs[ACTIVE_KEY] = account.id
            prefs.remove(ORG_KEY)
        }
        return account
    }

    suspend fun removeAccount(accountId: String) {
        context.dataStore.edit { prefs ->
            val remaining = decode(prefs[ACCOUNTS_KEY]).filterNot { it.id == accountId }
            prefs[ACCOUNTS_KEY] = json.encodeToString(remaining)
            if (prefs[ACTIVE_KEY] == accountId) {
                prefs[ACTIVE_KEY] = remaining.firstOrNull()?.id ?: ""
                prefs.remove(ORG_KEY)
            }
        }
    }

    suspend fun setActive(accountId: String) {
        context.dataStore.edit {
            if (it[ACTIVE_KEY] != accountId) it.remove(ORG_KEY)
            it[ACTIVE_KEY] = accountId
        }
    }

    suspend fun setActiveOrg(slug: String?) {
        context.dataStore.edit { if (slug == null) it.remove(ORG_KEY) else it[ORG_KEY] = slug }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[THEME_KEY] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[DYNAMIC_KEY] = enabled }
    }

    suspend fun setWrapLogs(enabled: Boolean) {
        context.dataStore.edit { it[WRAP_KEY] = enabled }
    }

    fun decryptToken(account: Account): String = TokenCrypto.decrypt(account.tokenEncrypted)
}
