package dev.spainclaro.tanoshi.auth

import android.content.Context
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom

/**
 * Single-device sign-in for Yashi.
 *
 * Yashi has no login page: on every launch the app provisions a local account
 * on the embedded server (the first account becomes admin) and signs in, then
 * injects the token into the web UI. The password is random per install and
 * stored in the app's private preferences.
 */
object LocalAuth {
    private const val PREFS = "yashi"
    private const val USERNAME = "yashi"
    private const val PASSWORD_KEY = "local_password"

    fun ensureToken(context: Context, port: Int): Result<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var password = prefs.getString(PASSWORD_KEY, null)
        if (password.isNullOrEmpty()) {
            password = randomPassword()
            prefs.edit().putString(PASSWORD_KEY, password).apply()
        }

        var lastError = "the server did not answer"
        repeat(30) {
            try {
                login(port, password)?.let { return Result.success(it) }

                // First run: the server has no accounts, so this creates the
                // admin. If an account already exists (for example data left by
                // an earlier install), fall back to a regular account.
                register(port, password, isAdmin = true)
                login(port, password)?.let { return Result.success(it) }

                register(port, password, isAdmin = false)
                login(port, password)?.let { return Result.success(it) }
                lastError = "the login endpoint rejected the local account"
            } catch (t: Throwable) {
                lastError = t.message ?: t.javaClass.simpleName
            }
            Thread.sleep(700)
        }
        return Result.failure(IllegalStateException("Could not sign in locally: $lastError"))
    }

    private fun login(port: Int, password: String): String? {
        val response = gql(
            port,
            "query { login(login: {username: \"$USERNAME\", password: \"$password\"}) }",
        )
        if (response.optJSONArray("errors")?.length() ?: 0 > 0) return null
        val token = response.optJSONObject("data")?.optString("login").orEmpty()
        return token.takeIf { it.isNotBlank() }
    }

    private fun register(port: Int, password: String, isAdmin: Boolean) {
        gql(
            port,
            "mutation { register(login: {username: \"$USERNAME\", password: \"$password\"}, " +
                "isAdmin: $isAdmin) }",
        )
    }

    private fun gql(port: Int, query: String): JSONObject {
        val connection = URL("http://127.0.0.1:$port/graphql").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 4_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("User-Agent", "Yashi-App")
            val body = JSONObject().put("query", query).toString()
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
            val stream = if (connection.responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun randomPassword(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val random = SecureRandom()
        return (1..32).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }
}
