package com.example.libra.data.remote

import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object PocketBaseClient {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Проверка доступности сервера PocketBase.
     */
    fun checkConnection(
        callback: (Result<String>) -> Unit
    ) {
        executor.execute {

            val result = runCatching {
                val url = URL(ApiConfig.HEALTH_URL)

                val connection = url.openConnection() as HttpURLConnection

                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10000
                    connection.readTimeout = 10000
                    connection.useCaches = false

                    val responseCode = connection.responseCode

                    if (responseCode in 200..299) {
                        connection.inputStream.bufferedReader().use {
                            it.readText()
                        }
                    } else {
                        val error = connection.errorStream
                            ?.bufferedReader()
                            ?.use { it.readText() }

                        throw Exception(
                            "Ошибка сервера: HTTP $responseCode. $error"
                        )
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
}
