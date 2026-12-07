
package com.example.libra.data.repository

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.example.libra.data.remote.ApiConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.ProtocolException
import java.util.concurrent.Executors

data class ProfileData(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val avatar: String?
)

object ProfileRepository {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun userUrl(id: String): String {
        return "${ApiConfig.API_URL}collections/users/records/$id"
    }

    private fun token(context: Context): String {
        return AuthRepository.getToken(context)
            ?: throw Exception("Необходимо авторизоваться")
    }

    private fun userId(context: Context): String {
        return AuthRepository.getSavedUser(context)?.id
            ?: throw Exception("Пользователь не найден")
    }

    fun loadProfile(
        context: Context,
        callback: (Result<ProfileData>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val id = userId(context)
                val response = request(
                    url = userUrl(id),
                    method = "GET",
                    authToken = token(context)
                )

                parseProfile(response).also {
                    saveLocal(context, it)
                }
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    fun updateProfile(
        context: Context,
        name: String,
        phone: String,
        callback: (Result<ProfileData>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val id = userId(context)

                val data = JSONObject().apply {
                    put("name", name)
                    put("phone", phone)
                }

                val response = request(
                    url = userUrl(id),
                    method = "PATCH",
                    authToken = token(context),
                    json = data
                )

                parseProfile(response).also {
                    saveLocal(context, it)
                }
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    fun updateAvatar(
        context: Context,
        uri: Uri,
        callback: (Result<ProfileData>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val id = userId(context)
                val authToken = token(context)

                val mimeType = context.contentResolver
                    .getType(uri) ?: "image/jpeg"

                val extension = when (mimeType) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/gif" -> "gif"
                    "image/svg+xml" -> "svg"
                    else -> "jpg"
                }

                val fileName =
                    "avatar_${System.currentTimeMillis()}.$extension"

                val boundary =
                    "LIBRA_${System.currentTimeMillis()}"

                val connection = URL(userUrl(id))
                    .openConnection() as HttpURLConnection

                try {
                    setMethod(connection, "PATCH")

                    connection.connectTimeout = 15000
                    connection.readTimeout = 20000
                    connection.doOutput = true

                    connection.setRequestProperty(
                        "Authorization",
                        authToken
                    )

                    connection.setRequestProperty(
                        "Content-Type",
                        "multipart/form-data; boundary=$boundary"
                    )

                    connection.setRequestProperty(
                        "Accept",
                        "application/json"
                    )

                    connection.outputStream.use { output ->

                        val input = context.contentResolver
                            .openInputStream(uri)
                            ?: throw Exception(
                                "Не удалось открыть изображение"
                            )

                        input.use { stream ->

                            val header = buildString {
                                append("--$boundary\r\n")
                                append(
                                    "Content-Disposition: form-data; " +
                                            "name=\"avatar\"; filename=\"$fileName\"\r\n"
                                )
                                append(
                                    "Content-Type: $mimeType\r\n\r\n"
                                )
                            }

                            output.write(
                                header.toByteArray(Charsets.UTF_8)
                            )

                            stream.copyTo(output)

                            output.write(
                                "\r\n--$boundary--\r\n"
                                    .toByteArray(Charsets.UTF_8)
                            )
                        }

                        output.flush()
                    }

                    readResponse(connection).let { response ->
                        val profile = parseProfile(response)
                        saveLocal(context, profile)
                        profile
                    }

                } finally {
                    connection.disconnect()
                }
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    fun getAvatarUrl(profile: ProfileData): String? {
        val fileName = profile.avatar
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return "${ApiConfig.BASE_URL}/api/files/users/" +
                "${profile.id}/${Uri.encode(fileName)}"
    }

    private fun parseProfile(json: JSONObject): ProfileData {
        return ProfileData(
            id = json.optString("id"),
            name = json.optString("name"),
            email = json.optString("email"),
            phone = json.optString("phone"),
            avatar = json.optString("avatar")
                .takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun saveLocal(
        context: Context,
        profile: ProfileData
    ) {
        context.applicationContext
            .getSharedPreferences(
                "libra_auth",
                Context.MODE_PRIVATE
            )
            .edit()
            .putString("user_id", profile.id)
            .putString("name", profile.name)
            .putString("email", profile.email)
            .putString("phone", profile.phone)
            .putString("avatar", profile.avatar)
            .apply()
    }

    private fun setMethod(
        connection: HttpURLConnection,
        method: String
    ) {
        try {
            connection.requestMethod = method
        } catch (_: ProtocolException) {
            val field = HttpURLConnection::class.java
                .getDeclaredField("method")

            field.isAccessible = true
            field.set(connection, method)
        }
    }

    private fun request(
        url: String,
        method: String,
        authToken: String,
        json: JSONObject? = null
    ): JSONObject {

        val connection =
            URL(url).openConnection() as HttpURLConnection

        try {
            setMethod(connection, method)

            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "Authorization",
                authToken
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            if (json != null) {
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )

                connection.outputStream.use {
                    it.write(json.toString().toByteArray(Charsets.UTF_8))
                }
            }

            return readResponse(connection)

        } finally {
            connection.disconnect()
        }
    }

    private fun readResponse(
        connection: HttpURLConnection
    ): JSONObject {

        val code = connection.responseCode

        val responseText = if (code in 200..299) {
            connection.inputStream.bufferedReader().use {
                it.readText()
            }
        } else {
            connection.errorStream?.bufferedReader()?.use {
                it.readText()
            } ?: "Ошибка сервера"
        }

        if (code !in 200..299) {

            val errorJson = try {
                JSONObject(responseText)
            } catch (e: Exception) {
                null
            }

            val message = errorJson?.optString(
                "message",
                "Неизвестная ошибка"
            ) ?: responseText

            val details = StringBuilder()

            val data = errorJson?.optJSONObject("data")

            if (data != null) {
                val keys = data.keys()

                while (keys.hasNext()) {
                    val field = keys.next()
                    val fieldError = data.optJSONObject(field)

                    val description = fieldError?.optString(
                        "message",
                        ""
                    )

                    if (!description.isNullOrBlank()) {
                        details.append("\n")
                        details.append(field)
                        details.append(": ")
                        details.append(description)
                    }
                }
            }

            throw Exception(
                "HTTP $code: $message$details"
            )
        }

        return JSONObject(responseText)
    }
}
