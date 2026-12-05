package com.example.libra.data.repository

import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import com.example.libra.data.model.Book
import com.example.libra.data.remote.ApiConfig
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object BookRepository {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Получение списка книг из PocketBase.
     */
    fun getBooks(
        callback: (Result<List<Book>>) -> Unit
    ) {
        executor.execute {

            val result = runCatching {

                val url = URL(
                    "${ApiConfig.API_URL}collections/books/records?expand=category&perPage=100"
                )

                val connection =
                    url.openConnection() as HttpURLConnection

                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10000
                    connection.readTimeout = 15000
                    connection.useCaches = false
                    connection.setRequestProperty(
                        "Accept",
                        "application/json"
                    )

                    val responseCode = connection.responseCode

                    val response = if (responseCode in 200..299) {
                        connection.inputStream.bufferedReader().use {
                            it.readText()
                        }
                    } else {
                        val error = connection.errorStream
                            ?.bufferedReader()
                            ?.use { it.readText() }

                        throw Exception(
                            "Ошибка PocketBase: HTTP $responseCode. $error"
                        )
                    }

                    parseBooks(response)

                } finally {
                    connection.disconnect()
                }
            }

            mainHandler.post {
                callback(result)
            }
        }
    }

    /**
     * Преобразование JSON-ответа в список Book.
     */
    private fun parseBooks(
        response: String
    ): List<Book> {

        val json = JSONObject(response)
        val items = json.getJSONArray("items")

        val books = mutableListOf<Book>()

        for (i in 0 until items.length()) {

            val item = items.getJSONObject(i)

            val categoryId = item
                .optString("category")
                .takeIf { it.isNotBlank() && it != "null" }

            val categoryName = getCategoryName(item)

            val book = Book(
                id = item.optString("id"),
                title = item.optString("title"),
                author = item.optString("author"),

                year = if (
                    item.has("year") && !item.isNull("year")
                ) {
                    item.optInt("year")
                } else {
                    null
                },

                description = item
                    .optString("description")
                    .takeIf { it.isNotBlank() && it != "null" },

                cover = item
                    .optString("cover")
                    .takeIf { it.isNotBlank() && it != "null" },

                categoryId = categoryId,
                categoryName = categoryName,

                genre = item
                    .optString("genre")
                    .takeIf { it.isNotBlank() && it != "null" },

                availableCopies = item.optInt("available_copies", 0)
            )

            books.add(book)
        }

        return books
    }

    /**
     * Получение названия категории из expand.category.
     */
    private fun getCategoryName(
        item: JSONObject
    ): String? {

        val expand = item.optJSONObject("expand")
            ?: return null

        val category = expand.opt("category")

        return when (category) {

            is JSONObject -> {
                category.optString("name")
                    .takeIf { it.isNotBlank() && it != "null" }
            }

            is JSONArray -> {
                category.optJSONObject(0)
                    ?.optString("name")
                    ?.takeIf { it.isNotBlank() && it != "null" }
            }

            else -> null
        }
    }

    /**
     * Формирование прямой ссылки на обложку книги.
     */
    fun getCoverUrl(book: Book): String? {

        val fileName = book.cover
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return "${ApiConfig.BASE_URL}/api/files/books/" +
                "${book.id}/${Uri.encode(fileName)}"
    }
}