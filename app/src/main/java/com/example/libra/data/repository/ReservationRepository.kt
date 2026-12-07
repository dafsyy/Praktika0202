package com.example.libra.data.repository

import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.example.libra.data.remote.ApiConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

data class Reservation(
    val id: String,
    val bookId: String,
    val bookTitle: String,
    val bookAuthor: String,
    val coverUrl: String?,
    val status: String,
    val reservationDate: String,
    val expiryDate: String
)

object ReservationRepository {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun getReservations(
        userId: String,
        token: String,
        callback: (Result<List<Reservation>>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val filter = URLEncoder.encode(
                    "user = '$userId'",
                    "UTF-8"
                )

                val requestUrl =
                    "${ApiConfig.API_URL}collections/reservation/records" +
                            "?filter=$filter&expand=book&perPage=100&sort=-created"

                val connection =
                    URL(requestUrl).openConnection() as HttpURLConnection

                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 15000
                    connection.readTimeout = 15000

                    connection.setRequestProperty(
                        "Accept",
                        "application/json"
                    )

                    connection.setRequestProperty(
                        "Authorization",
                        token
                    )

                    val responseCode = connection.responseCode

                    val responseText =
                        if (responseCode in 200..299) {
                            connection.inputStream.bufferedReader().use {
                                it.readText()
                            }
                        } else {
                            connection.errorStream
                                ?.bufferedReader()
                                ?.use { it.readText() }
                                .orEmpty()
                        }

                    if (responseCode !in 200..299) {
                        throw Exception(
                            "Ошибка загрузки бронирований: HTTP $responseCode. $responseText"
                        )
                    }

                    parseReservations(responseText)

                } finally {
                    connection.disconnect()
                }
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    private fun parseReservations(
        response: String
    ): List<Reservation> {

        val json = JSONObject(response)
        val items = json.getJSONArray("items")

        val reservations = mutableListOf<Reservation>()

        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)

            val expand = item.optJSONObject("expand")
            val book = expand?.optJSONObject("book")

            val bookId = when (val bookValue = item.opt("book")) {
                is JSONObject -> bookValue.optString("id")
                else -> item.optString("book")
            }

            val coverFile = book?.optString("cover")
                ?.takeIf { it.isNotBlank() && it != "null" }

            val coverUrl = if (
                !bookId.isNullOrBlank() &&
                coverFile != null
            ) {
                "${ApiConfig.BASE_URL}/api/files/books/" +
                        "$bookId/${Uri.encode(coverFile)}"
            } else {
                null
            }

            reservations.add(
                Reservation(
                    id = item.optString("id"),
                    bookId = bookId.orEmpty(),
                    bookTitle = book?.optString("title")
                        ?.takeIf { it.isNotBlank() }
                        ?: "Название неизвестно",
                    bookAuthor = book?.optString("author")
                        ?.takeIf { it.isNotBlank() }
                        ?: "Автор неизвестен",
                    coverUrl = coverUrl,
                    status = item.optString("status", "pending"),
                    reservationDate = item.optString("reservation_date"),
                    expiryDate = item.optString("expiry_date")
                )
            )
        }

        return reservations
    }
}
