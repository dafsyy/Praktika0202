package com.example.libra.data.repository

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.libra.data.remote.ApiConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

data class AuthUser(
    val id: String,
    val name: String,
    val username: String,
    val email: String,
    val phone: String
)

object AuthRepository {

    private const val PREFS_NAME = "libra_auth"
    private const val KEY_TOKEN = "token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_NAME = "name"
    private const val KEY_USERNAME = "username"
    private const val KEY_EMAIL = "email"
    private const val KEY_PHONE = "phone"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun register(
        context: Context,
        name: String,
        email: String,
        password: String,
        callback: (Result<AuthUser>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {

                val username = generateUsername(email)

                // Создание пользователя
                val registrationData = JSONObject().apply {
                    put("name", name)
                    put("username", username)
                    put("email", email)
                    put("password", password)
                    put("passwordConfirm", password)
                }

                postRequest(
                    "${ApiConfig.API_URL}collections/users/records",
                    registrationData
                )

                // Автоматическая авторизация
                val loginData = JSONObject().apply {
                    put("identity", email)
                    put("password", password)
                }

                val response = postRequest(
                    "${ApiConfig.API_URL}collections/users/auth-with-password",
                    loginData
                )

                val user = parseUser(response)
                saveSession(context, response, user)

                user
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    fun login(
        context: Context,
        identity: String,
        password: String,
        callback: (Result<AuthUser>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {

                val requestData = JSONObject().apply {
                    put("identity", identity)
                    put("password", password)
                }

                val response = postRequest(
                    "${ApiConfig.API_URL}collections/users/auth-with-password",
                    requestData
                )

                val user = parseUser(response)
                saveSession(context, response, user)

                user
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    fun getToken(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, null)
    }

    fun getSavedUser(context: Context): AuthUser? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val userId = prefs.getString(KEY_USER_ID, null)
            ?: return null

        return AuthUser(
            id = userId,
            name = prefs.getString(KEY_NAME, "") ?: "",
            username = prefs.getString(KEY_USERNAME, "") ?: "",
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            phone = prefs.getString(KEY_PHONE, "") ?: ""
        )
    }

    fun logout(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    private fun generateUsername(email: String): String {
        val base = email.substringBefore("@")
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "")
            .ifBlank { "libra_user" }
            .take(20)

        val suffix = (System.currentTimeMillis() % 100000000)
            .toString()

        return "${base}_$suffix"
    }

    private fun saveSession(
        context: Context,
        response: JSONObject,
        user: AuthUser
    ) {
        val token = response.getString("token")

        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_NAME, user.name)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_PHONE, user.phone)
            .apply()
    }

    private fun parseUser(response: JSONObject): AuthUser {
        val record = response.getJSONObject("record")

        return AuthUser(
            id = record.optString("id"),
            name = record.optString("name", ""),
            username = record.optString("username", ""),
            email = record.optString("email", ""),
            phone = record.optString("phone", "")
        )
    }

    private fun postRequest(
        requestUrl: String,
        data: JSONObject
    ): JSONObject {

        val connection =
            URL(requestUrl).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            OutputStreamWriter(
                connection.outputStream,
                Charsets.UTF_8
            ).use { writer ->
                writer.write(data.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode

            val responseText = if (responseCode in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: "Неизвестная ошибка сервера"
            }

            if (responseCode !in 200..299) {

                val errorMessage = try {
                    val errorJson = JSONObject(responseText)
                    val details = errorJson.optJSONObject("data")

                    if (details != null && details.length() > 0) {
                        val messages = mutableListOf<String>()

                        val keys = details.keys()

                        while (keys.hasNext()) {
                            val key = keys.next()
                            val fieldError = details.optJSONObject(key)

                            if (fieldError != null) {
                                messages.add(
                                    "$key: ${fieldError.optString("message")}"
                                )
                            }
                        }

                        if (messages.isNotEmpty()) {
                            messages.joinToString("\n")
                        } else {
                            errorJson.optString(
                                "message",
                                "Ошибка HTTP $responseCode"
                            )
                        }
                    } else {
                        errorJson.optString(
                            "message",
                            "Ошибка HTTP $responseCode"
                        )
                    }

                } catch (_: Exception) {
                    "Ошибка HTTP $responseCode: $responseText"
                }

                throw Exception(errorMessage)
            }

            return JSONObject(responseText)

        } finally {
            connection.disconnect()
        }
    }
}
