
package com.example.libra

import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.data.model.Book
import com.example.libra.data.repository.BookRepository
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class BookDetailsActivity : AppCompatActivity() {

    private lateinit var bookCoverImage: ImageView

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {

        const val EXTRA_ID = "book_id"
        const val EXTRA_TITLE = "book_title"
        const val EXTRA_AUTHOR = "book_author"
        const val EXTRA_YEAR = "book_year"
        const val EXTRA_DESCRIPTION = "book_description"
        const val EXTRA_COVER = "book_cover"
        const val EXTRA_CATEGORY = "book_category"
        const val EXTRA_GENRE = "book_genre"
        const val EXTRA_AVAILABLE = "book_available"

        fun newIntent(
            context: android.content.Context,
            book: Book
        ): android.content.Intent {

            return android.content.Intent(
                context,
                BookDetailsActivity::class.java
            ).apply {

                putExtra(EXTRA_ID, book.id)
                putExtra(EXTRA_TITLE, book.title)
                putExtra(EXTRA_AUTHOR, book.author)
                putExtra(EXTRA_YEAR, book.year ?: -1)
                putExtra(EXTRA_DESCRIPTION, book.description)

                putExtra(
                    EXTRA_COVER,
                    BookRepository.getCoverUrl(book)
                )

                putExtra(EXTRA_CATEGORY, book.categoryName)
                putExtra(EXTRA_GENRE, book.genre)
                putExtra(EXTRA_AVAILABLE, book.availableCopies)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_book_details)

        initializeViews()
        displayBookInformation()
        setupListeners()
    }

    private fun initializeViews() {
        bookCoverImage = findViewById(R.id.bookCoverImage)
    }

    private fun displayBookInformation() {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val author = intent.getStringExtra(EXTRA_AUTHOR).orEmpty()
        val description = intent.getStringExtra(EXTRA_DESCRIPTION)
        val category = intent.getStringExtra(EXTRA_CATEGORY)
        val genre = intent.getStringExtra(EXTRA_GENRE)
        val year = intent.getIntExtra(EXTRA_YEAR, -1)
        val available = intent.getIntExtra(EXTRA_AVAILABLE, 0)

        findViewById<TextView>(R.id.bookTitle).text =
            title.ifBlank { "Название неизвестно" }

        findViewById<TextView>(R.id.bookAuthor).text =
            author.ifBlank { "Автор неизвестен" }

        findViewById<TextView>(R.id.bookDescription).text =
            description?.takeIf { it.isNotBlank() }
                ?: "Описание книги отсутствует."

        val genreText = genre?.takeIf { it.isNotBlank() }
            ?: category?.takeIf { it.isNotBlank() }
            ?: "Жанр не указан"

        val yearText = if (year > 0) " · $year г." else ""

        findViewById<TextView>(R.id.bookGenre).text =
            genreText + yearText

        val status = findViewById<TextView>(R.id.bookStatus)

        if (available > 0) {
            status.text = "Доступна: $available"
        } else {
            status.text = "Нет в наличии"
        }

        findViewById<TextView>(R.id.reserveButton).apply {
            isEnabled = available > 0
            alpha = if (available > 0) 1f else 0.5f
        }

        loadCover()
    }

    private fun setupListeners() {

        findViewById<ImageView>(R.id.backButton).setOnClickListener {
            finish()
        }

        findViewById<ImageView>(R.id.favoriteButton)
            .setOnClickListener {
                Toast.makeText(
                    this,
                    "Избранное подключим следующим этапом",
                    Toast.LENGTH_SHORT
                ).show()
            }

        findViewById<TextView>(R.id.reserveButton)
            .setOnClickListener {

                val available = intent.getIntExtra(
                    EXTRA_AVAILABLE,
                    0
                )

                if (available <= 0) {
                    Toast.makeText(
                        this,
                        "Нет доступных экземпляров",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                val bookingIntent = android.content.Intent(
                    this,
                    BookingActivity::class.java
                ).apply {

                    putExtra(
                        BookingActivity.EXTRA_BOOK_ID,
                        intent.getStringExtra(EXTRA_ID)
                    )

                    putExtra(
                        BookingActivity.EXTRA_BOOK_TITLE,
                        intent.getStringExtra(EXTRA_TITLE)
                    )

                    putExtra(
                        BookingActivity.EXTRA_BOOK_AUTHOR,
                        intent.getStringExtra(EXTRA_AUTHOR)
                    )

                    putExtra(
                        BookingActivity.EXTRA_AVAILABLE,
                        available
                    )

                    putExtra(
                        BookingActivity.EXTRA_COVER,
                        intent.getStringExtra(EXTRA_COVER)
                    )
                }

                startActivity(bookingIntent)
            }
    }

    private fun loadCover() {
        val coverUrl = intent.getStringExtra(EXTRA_COVER)
            ?: return

        executor.execute {
            try {
                val connection =
                    URL(coverUrl).openConnection() as HttpURLConnection

                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10000
                    connection.readTimeout = 15000

                    connection.connect()

                    if (connection.responseCode in 200..299) {
                        val bitmap = connection.inputStream.use {
                            BitmapFactory.decodeStream(it)
                        }

                        mainHandler.post {
                            if (!isFinishing && !isDestroyed &&
                                bitmap != null
                            ) {
                                bookCoverImage.setImageBitmap(bitmap)
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "LIBRA_DETAILS",
                    "Ошибка загрузки обложки: ${e.message}",
                    e
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
