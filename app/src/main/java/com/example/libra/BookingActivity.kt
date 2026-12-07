
package com.example.libra

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.data.remote.ApiConfig
import com.example.libra.data.repository.AuthRepository
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

class BookingActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_BOOK_ID = "booking_book_id"
        const val EXTRA_BOOK_TITLE = "booking_book_title"
        const val EXTRA_BOOK_AUTHOR = "booking_book_author"
        const val EXTRA_AVAILABLE = "booking_available"
        const val EXTRA_COVER = "booking_book_cover"
    }

    private lateinit var bookingBookTitle: TextView
    private lateinit var bookingBookAuthor: TextView
    private lateinit var bookingBookCoverImage: ImageView
    private lateinit var pickupDate: TextView
    private lateinit var returnDate: TextView
    private lateinit var confirmBookingButton: TextView

    private val executor = Executors.newSingleThreadExecutor()

    private val selectedPickupDate = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_MONTH, 1)
    }

    private val dateFormatter = SimpleDateFormat(
        "d MMMM yyyy",
        Locale("ru")
    )

    private var isBookingInProgress = false

    private val bookId: String
        get() = intent.getStringExtra(EXTRA_BOOK_ID).orEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_booking)

        initializeViews()
        displayBookInformation()
        loadBookCover()
        updateDates()
        setupListeners()
    }

    private fun initializeViews() {
        bookingBookTitle = findViewById(R.id.bookingBookTitle)
        bookingBookAuthor = findViewById(R.id.bookingBookAuthor)
        bookingBookCoverImage = findViewById(R.id.bookingBookCoverImage)
        pickupDate = findViewById(R.id.pickupDate)
        returnDate = findViewById(R.id.returnDate)
        confirmBookingButton = findViewById(R.id.confirmBookingButton)
    }

    private fun displayBookInformation() {
        val title = intent.getStringExtra(EXTRA_BOOK_TITLE).orEmpty()
        val author = intent.getStringExtra(EXTRA_BOOK_AUTHOR).orEmpty()
        val available = intent.getIntExtra(EXTRA_AVAILABLE, 0)

        bookingBookTitle.text =
            title.ifBlank { "Название неизвестно" }

        bookingBookAuthor.text =
            author.ifBlank { "Автор неизвестен" }

        if (available <= 0) {
            confirmBookingButton.isEnabled = false
            confirmBookingButton.alpha = 0.5f
            confirmBookingButton.text = "Нет доступных экземпляров"
        }
    }

    private fun loadBookCover() {
        val coverUrl = intent.getStringExtra(EXTRA_COVER)

        if (coverUrl.isNullOrBlank()) {
            Log.w("LIBRA_BOOKING", "URL обложки не передан")
            return
        }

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

                        runOnUiThread {
                            if (!isFinishing && !isDestroyed && bitmap != null) {
                                bookingBookCoverImage.setImageBitmap(bitmap)
                            }
                        }
                    } else {
                        Log.e(
                            "LIBRA_BOOKING",
                            "Не удалось загрузить обложку. HTTP ${connection.responseCode}"
                        )
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                Log.e(
                    "LIBRA_BOOKING",
                    "Ошибка загрузки обложки: ${e.message}",
                    e
                )
            }
        }
    }

    private fun setupListeners() {
        findViewById<ImageView>(R.id.backButton).setOnClickListener {
            finish()
        }

        pickupDate.setOnClickListener {
            showDatePicker()
        }

        confirmBookingButton.setOnClickListener {
            createBooking()
        }
    }

    private fun showDatePicker() {
        val today = Calendar.getInstance()

        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selectedPickupDate.set(
                    year,
                    month,
                    dayOfMonth,
                    0,
                    0,
                    0
                )
                selectedPickupDate.set(Calendar.MILLISECOND, 0)

                updateDates()
            },
            selectedPickupDate.get(Calendar.YEAR),
            selectedPickupDate.get(Calendar.MONTH),
            selectedPickupDate.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.minDate = today.timeInMillis
            show()
        }
    }

    private fun updateDates() {
        pickupDate.text = dateFormatter.format(
            selectedPickupDate.time
        )

        val calculatedReturnDate =
            selectedPickupDate.clone() as Calendar

        calculatedReturnDate.add(
            Calendar.DAY_OF_MONTH,
            14
        )

        returnDate.text =
            "До ${dateFormatter.format(calculatedReturnDate.time)}"
    }

    private fun createBooking() {
        if (isBookingInProgress) return

        if (bookId.isBlank()) {
            Toast.makeText(
                this,
                "Не удалось определить книгу",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val user = AuthRepository.getSavedUser(this)
        val token = AuthRepository.getToken(this)

        if (user == null || token.isNullOrBlank()) {
            Toast.makeText(
                this,
                "Войдите в аккаунт, чтобы забронировать книгу",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val available = intent.getIntExtra(EXTRA_AVAILABLE, 0)

        if (available <= 0) {
            Toast.makeText(
                this,
                "Нет доступных экземпляров",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        isBookingInProgress = true
        setButtonLoading(true)

        val reservationDate = formatPocketBaseDate(
            selectedPickupDate
        )

        val expiryCalendar =
            selectedPickupDate.clone() as Calendar

        expiryCalendar.add(Calendar.DAY_OF_MONTH, 14)

        val expiryDate = formatPocketBaseDate(
            expiryCalendar
        )

        executor.execute {
            val result = runCatching {
                val requestData = JSONObject().apply {
                    put("user", user.id)
                    put("book", bookId)
                    put("status", "pending")
                    put("reservation_date", reservationDate)
                    put("expiry_date", expiryDate)
                }

                val connection = URL(
                    "${ApiConfig.API_URL}collections/reservation/records"
                ).openConnection() as HttpURLConnection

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

                    connection.setRequestProperty(
                        "Authorization",
                        token
                    )

                    connection.outputStream.use { output ->
                        output.write(
                            requestData.toString().toByteArray(Charsets.UTF_8)
                        )
                    }

                    val responseCode = connection.responseCode

                    val responseText = if (responseCode in 200..299) {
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
                            "HTTP $responseCode: $responseText"
                        )
                    }

                    JSONObject(responseText)
                } finally {
                    connection.disconnect()
                }
            }

            runOnUiThread {
                isBookingInProgress = false
                setButtonLoading(false)

                result.onSuccess {
                    Toast.makeText(
                        this,
                        "Книга успешно забронирована!",
                        Toast.LENGTH_LONG
                    ).show()

                    setResult(RESULT_OK)
                    finish()
                }

                result.onFailure { error ->
                    Log.e(
                        "LIBRA_BOOKING",
                        "Ошибка создания бронирования",
                        error
                    )

                    Toast.makeText(
                        this,
                        "Не удалось создать бронь: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun formatPocketBaseDate(calendar: Calendar): String {
        val formatter = SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        )

        return "${formatter.format(calendar.time)}T00:00:00.000Z"
    }

    private fun setButtonLoading(loading: Boolean) {
        confirmBookingButton.isEnabled = !loading
        confirmBookingButton.alpha = if (loading) 0.6f else 1f

        confirmBookingButton.text = if (loading) {
            "Создание бронирования..."
        } else {
            "Подтвердить бронирование"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
