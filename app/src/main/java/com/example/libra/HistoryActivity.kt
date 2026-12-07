
package com.example.libra

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.data.repository.AuthRepository
import com.example.libra.data.repository.Reservation
import com.example.libra.data.repository.ReservationRepository
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class HistoryActivity : AppCompatActivity() {

    private lateinit var booksContainer: LinearLayout
    private lateinit var totalBooks: TextView
    private lateinit var yearBooks: TextView

    private val imageExecutor = Executors.newFixedThreadPool(3)

    private var reservations: List<Reservation> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        initializeViews()
        setupNavigation()
        loadHistory()
    }

    private fun initializeViews() {
        booksContainer = findViewById(R.id.historyBooksContainer)
        totalBooks = findViewById(R.id.historyTotalBooks)
        yearBooks = findViewById(R.id.historyYearBooks)
    }

    private fun setupNavigation() {
        BottomNavigation.setup(
            this,
            BottomNavigation.Tab.BOOKINGS
        )
    }

    private fun loadHistory() {

        val user = AuthRepository.getSavedUser(this)
        val token = AuthRepository.getToken(this)

        if (user == null || token.isNullOrBlank()) {
            showMessage("Войдите в аккаунт, чтобы увидеть историю")
            return
        }

        showMessage("Загружаем историю...")

        ReservationRepository.getReservations(
            userId = user.id,
            token = token
        ) { result ->

            if (isFinishing || isDestroyed) return@getReservations

            result.onSuccess { loadedReservations ->

                reservations = loadedReservations.filter {
                    isHistoryStatus(it.status)
                }

                updateStatistics()
                displayHistory()

                Log.i(
                    "LIBRA_HISTORY",
                    "Загружено записей истории: ${reservations.size}"
                )
            }

            result.onFailure { error ->

                Log.e(
                    "LIBRA_HISTORY",
                    "Ошибка загрузки истории",
                    error
                )

                showMessage(
                    "Не удалось загрузить историю.\n${error.message}"
                )
            }
        }
    }

    private fun isHistoryStatus(status: String): Boolean {
        return status.lowercase(Locale.ROOT) in setOf(
            "completed",
            "cancelled",
            "canceled",
            "returned",
            "expired"
        )
    }

    private fun updateStatistics() {

        totalBooks.text = "${reservations.size} книг"

        val currentYear = Calendar.getInstance()
            .get(Calendar.YEAR)
            .toString()

        val booksThisYear = reservations.count { reservation ->

            val date = reservation.reservationDate

            date.startsWith(currentYear)
        }

        yearBooks.text = "$booksThisYear книг"
    }

    private fun displayHistory() {

        booksContainer.removeAllViews()

        if (reservations.isEmpty()) {
            showMessage("История выдачи пока пуста")
            return
        }

        reservations.forEachIndexed { index, reservation ->

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(if (index == 0) 16 else 12)
            }

            booksContainer.addView(
                createBookCard(reservation),
                params
            )
        }
    }

    private fun createBookCard(
        reservation: Reservation
    ): View {

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = roundedBackground("#FFFFFF", 16)
        }

        val coverFrame = FrameLayout(this).apply {
            background = roundedBackground("#E9E5DA", 8)
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }

        val coverImage = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                dp(66),
                dp(94)
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = roundedBackground("#194D35", 5)
            contentDescription = "Обложка книги"
        }

        coverFrame.addView(coverImage)

        card.addView(
            coverFrame,
            LinearLayout.LayoutParams(
                dp(76),
                dp(104)
            )
        )

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }

        val title = TextView(this).apply {
            text = reservation.bookTitle
            textSize = 15f
            setTextColor(Color.parseColor("#194D35"))
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
        }

        val author = TextView(this).apply {
            text = reservation.bookAuthor
            textSize = 12f
            setTextColor(Color.parseColor("#84908A"))
            maxLines = 1
        }

        val date = TextView(this).apply {
            text = "Получена: ${formatDate(reservation.reservationDate)}"
            textSize = 12f
            setTextColor(Color.parseColor("#84908A"))
        }

        val status = TextView(this).apply {
            text = getStatusText(reservation.status)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(getStatusColor(reservation.status))
            setPadding(
                dp(10),
                dp(5),
                dp(10),
                dp(5)
            )
            background = roundedBackground(
                "#D9E6D5",
                8
            )
        }

        info.addView(title)

        info.addView(author, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(5)
        })

        info.addView(date, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(10)
        })

        info.addView(status, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(8)
        })

        card.addView(
            info,
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        reservation.coverUrl?.let { url ->
            loadCover(url, coverImage)
        }

        return card
    }

    private fun getStatusText(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "completed" -> "Завершено"
            "returned" -> "Возвращена"
            "cancelled", "canceled" -> "Отменена"
            "expired" -> "Срок истёк"
            else -> status
        }
    }

    private fun getStatusColor(status: String): Int {
        return when (status.lowercase(Locale.ROOT)) {
            "cancelled", "canceled", "expired" ->
                Color.parseColor("#B45B43")

            else ->
                Color.parseColor("#194D35")
        }
    }

    private fun formatDate(value: String): String {

        if (value.isBlank()) return "Не указана"

        return try {
            val input = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
            )

            val output = SimpleDateFormat(
                "dd.MM.yyyy",
                Locale("ru")
            )

            output.format(input.parse(value.take(10))!!)
        } catch (_: Exception) {
            value.take(10)
        }
    }

    private fun loadCover(
        imageUrl: String,
        imageView: ImageView
    ) {

        imageView.tag = imageUrl

        imageExecutor.execute {

            try {
                val connection =
                    URL(imageUrl).openConnection() as HttpURLConnection

                try {
                    connection.connectTimeout = 10000
                    connection.readTimeout = 15000
                    connection.requestMethod = "GET"

                    if (connection.responseCode in 200..299) {

                        val bitmap = connection.inputStream.use {
                            BitmapFactory.decodeStream(it)
                        }

                        runOnUiThread {
                            if (!isFinishing &&
                                !isDestroyed &&
                                imageView.tag == imageUrl &&
                                bitmap != null
                            ) {
                                imageView.setImageBitmap(bitmap)
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }

            } catch (e: Exception) {
                Log.e(
                    "LIBRA_HISTORY",
                    "Ошибка загрузки обложки",
                    e
                )
            }
        }
    }

    private fun showMessage(message: String) {

        booksContainer.removeAllViews()

        val text = TextView(this).apply {
            this.text = message
            textSize = 14f
            setTextColor(Color.parseColor("#84908A"))
            gravity = Gravity.CENTER
            setPadding(
                dp(12),
                dp(30),
                dp(12),
                dp(30)
            )
        }

        booksContainer.addView(text)
    }

    private fun roundedBackground(
        color: String,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        super.onDestroy()
        imageExecutor.shutdown()
    }
}
