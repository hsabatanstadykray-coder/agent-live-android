package app.agentlive.data

import android.content.Context
import android.content.SharedPreferences

class Preferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("agent_live_prefs", Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString("base_url", DEFAULT_BASE_URL).orEmpty().trimEnd('/')
        set(value) = prefs.edit().putString("base_url", value.trim().trimEnd('/')).apply()

    var jwt: String
        get() = prefs.getString("jwt", "").orEmpty()
        set(value) = prefs.edit().putString("jwt", value).apply()

    var sessionToken: String
        get() = prefs.getString("session_token", "").orEmpty()
        set(value) = prefs.edit().putString("session_token", value).apply()

    var email: String
        get() = prefs.getString("email", "").orEmpty()
        set(value) = prefs.edit().putString("email", value).apply()

    var userId: String
        get() = prefs.getString("user_id", "").orEmpty()
        set(value) = prefs.edit().putString("user_id", value).apply()

    var password: String
        get() = prefs.getString("password", "").orEmpty()
        set(value) = prefs.edit().putString("password", value).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.from(prefs.getString("theme_mode", ThemeMode.SYSTEM.key))
        set(value) = prefs.edit().putString("theme_mode", value.key).apply()

    var verbose: Boolean
        get() = prefs.getBoolean("verbose", true)
        set(value) = prefs.edit().putBoolean("verbose", value).apply()

    var lastConversationId: String
        get() = prefs.getString("last_conversation", "").orEmpty()
        set(value) = prefs.edit().putString("last_conversation", value).apply()

    fun session(): AccountSession = AccountSession(
        email = email,
        userId = userId,
        jwt = jwt,
        sessionToken = sessionToken,
        password = password,
        baseUrl = baseUrl
    )

    fun saveSession(session: AccountSession) {
        baseUrl = session.baseUrl
        jwt = session.jwt
        sessionToken = session.sessionToken
        email = session.email
        userId = session.userId
        password = session.password
    }

    fun clearSession() {
        prefs.edit()
            .remove("jwt")
            .remove("session_token")
            .remove("email")
            .remove("user_id")
            .remove("password")
            .remove("last_conversation")
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}
