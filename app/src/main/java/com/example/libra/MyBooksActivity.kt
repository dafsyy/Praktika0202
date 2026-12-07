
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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.data.repository.AuthRepository
import com.example.libra.data.repository.Reservation
import com.example.libra.data.repository.ReservationRepository
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executors
import android.content.Intent
import com.example.libra.data.repository.ProfileRepository

class MyBooksActivity : AppCompatActivity() {

    private lateinit var reservationsContainer: LinearLayout
    private lateinit var tabBookings: TextView
    private lateinit var tabHistory: TextView
    private lateinit var userName: TextView
    private lateinit var loadingText: TextView

    private lateinit var editProfileButton: TextView

    private lateinit var avatarImage: ImageView

    private val imageExecutor = Executors.newFixedThreadPool(3)

    private var reservations: List<Reservation> = emptyList()
    private var showingHistory = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_my_books)

        initializeViews()
        setupTabs()
        setupNavigation()
        loadReservations()
    }

    private fun initializeViews() {
        reservationsContainer =
            findViewById(R.id.reservationsContainer)

        tabBookings = findViewById(R.id.tabBookings)
        tabHistory = findViewById(R.id.tabHistory)

        userName = findViewById(R.id.myBooksUserName)

        avatarImage = findViewById(R.id.myBooksAvatar)

        editProfileButton = findViewById(R.id.editProfileButton)

        editProfileButton.setOnClickListener {
            startActivity(
                Intent(this, ProfileActivity::class.java)
            )
        }

        loadingText = TextView(this).apply {
            text = "Загружаем бронирования..."
            textSize = 14f
            setTextColor(Color.parseColor("#84908A"))
            gravity = Gravity.CENTER
            setPadding(0, dp(30), 0, dp(30))
        }

        reservationsContainer.addView(loadingText)

        val user = AuthRepository.getSavedUser(this)

        userName.text = user?.name
            ?.takeIf { it.isNotBlank() }
            ?: "Пользователь LIBRA"
    }

    private fun loadProfileAvatar() {
        ProfileRepository.loadProfile(this) { result ->

            if (isFinishing || isDestroyed) return@loadProfile

            result.onSuccess { profile ->

                val avatarUrl = ProfileRepository.getAvatarUrl(profile)

                if (avatarUrl.isNullOrBlank()) {
                    avatarImage.setImageResource(
                        R.drawable.ic_avatar_placeholder
                    )
                    avatarImage.tag = null
                } else {
                    loadCover(avatarUrl, avatarImage)
                }

            }.onFailure { error ->
                Log.e(
                    "LIBRA_PROFILE",
                    "Не удалось обновить аватар",
                    error
                )
            }
        }
    }

    private fun setupTabs() {
        tabBookings.setOnClickListener {
            if (!showingHistory) return@setOnClickListener

            showingHistory = false
            updateTabs()
            displayReservations()
        }

        tabHistory.setOnClickListener {
            if (showingHistory) return@setOnClickListener

            showingHistory = true
            updateTabs()
            displayReservations()
        }
    }

    private fun updateTabs() {
        if (showingHistory) {
            tabHistory.setBackgroundResource(
                R.drawable.bg_mybooks_tab_active
            )
            tabHistory.setTextColor(Color.WHITE)

            tabBookings.setBackgroundResource(
                R.drawable.bg_mybooks_tab_inactive
            )
            tabBookings.setTextColor(
                Color.parseColor("#252A27")
            )
        } else {
            tabBookings.setBackgroundResource(
                R.drawable.bg_mybooks_tab_active
            )
            tabBookings.setTextColor(Color.WHITE)

            tabHistory.setBackgroundResource(
                R.drawable.bg_mybooks_tab_inactive
            )
            tabHistory.setTextColor(
                Color.parseColor("#252A27")
            )
        }
    }

    private fun loadReservations() {
        val user = AuthRepository.getSavedUser(this)
        val token = AuthRepository.getToken(this)

        if (user == null || token.isNullOrBlank()) {
            showMessage("Войдите в аккаунт, чтобы увидеть бронирования")
            return
        }

        reservationsContainer.removeAllViews()
        showMessage("Загружаем бронирования...")

        ReservationRepository.getReservations(
            userId = user.id,
            token = token
        ) { result ->

            if (isFinishing || isDestroyed) return@getReservations

            result.onSuccess { loadedReservations ->
                reservations = loadedReservations
                displayReservations()

                Log.i(
                    "LIBRA_RESERVATIONS",
                    "Загружено записей: ${reservations.size}"
                )
            }

            result.onFailure { error ->
                Log.e(
                    "LIBRA_RESERVATIONS",
                    "Ошибка загрузки",
                    error
                )

                showMessage(
                    "Не удалось загрузить бронирования.\n${error.message}"
                )
            }
        }
    }

    private fun displayReservations() {
        reservationsContainer.removeAllViews()

        val filtered = reservations.filter { reservation ->
            if (showingHistory) {
                isHistoryStatus(reservation.status)
            } else {
                !isHistoryStatus(reservation.status)
            }
        }

        if (filtered.isEmpty()) {
            showMessage(
                if (showingHistory) {
                    "История пока пуста"
                } else {
                    "У вас пока нет активных бронирований"
                }
            )
            return
        }

        filtered.forEachIndexed { index, reservation ->
            reservationsContainer.addView(
                createReservationCard(reservation),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(112)
                ).apply {
                    topMargin = if (index == 0) dp(20) else dp(12)
                }
            )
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

    private fun createReservationCard(
        reservation: Reservation
    ): View {

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = getRoundedBackground("#FFFFFF", 16)
        }

        val coverFrame = FrameLayout(this).apply {
            background = getRoundedBackground("#E9E5DA", 8)
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }

        val coverImage = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = getRoundedBackground("#194D35", 5)
            contentDescription = "Обложка книги"
        }

        coverFrame.addView(
            coverImage,
            FrameLayout.LayoutParams(
                dp(64),
                dp(84)
            )
        )

        card.addView(
            coverFrame,
            LinearLayout.LayoutParams(
                dp(74),
                dp(94)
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
            setTextColor(Color.parseColor("#252A27"))
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
        }

        val author = TextView(this).apply {
            text = reservation.bookAuthor
            textSize = 12f
            setTextColor(Color.parseColor("#84908A"))
            maxLines = 1
        }

        val dates = TextView(this).apply {
            text = formatDates(reservation)
            textSize = 12f
            setTextColor(Color.parseColor("#84908A"))
        }

        val status = TextView(this).apply {
            text = getStatusText(reservation.status)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(getStatusColor(reservation.status))
        }

        info.addView(title)
        info.addView(author)
        info.addView(dates)
        info.addView(status)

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

    private fun formatDates(reservation: Reservation): String {
        val pickup = formatDate(reservation.reservationDate)
        val expiry = formatDate(reservation.expiryDate)

        return if (pickup.isNotBlank() && expiry.isNotBlank()) {
            "$pickup — $expiry"
        } else {
            "Даты не указаны"
        }
    }

    private fun formatDate(value: String): String {
        if (value.isBlank()) return ""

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

    private fun getStatusText(status: String): String {
        return when (status.lowercase(Locale.ROOT)) {
            "pending" -> "● Ожидает подтверждения"
            "confirmed" -> "● Подтверждено"
            "active" -> "● Активно"
            "completed" -> "● Завершено"
            "cancelled", "canceled" -> "● Отменено"
            "returned" -> "● Возвращено"
            "expired" -> "● Срок истёк"
            else -> "● $status"
        }
    }

    private fun getStatusColor(status: String): Int {
        return when (status.lowercase(Locale.ROOT)) {
            "cancelled", "canceled", "expired" ->
                Color.parseColor("#B45B43")

            "completed", "returned" ->
                Color.parseColor("#84908A")

            else ->
                Color.parseColor("#194D35")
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
                    "LIBRA_RESERVATIONS",
                    "Ошибка загрузки обложки",
                    e
                )
            }
        }
    }

    private fun showMessage(message: String) {
        reservationsContainer.removeAllViews()

        val text = TextView(this).apply {
            this.text = message
            textSize = 14f
            setTextColor(Color.parseColor("#84908A"))
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(35), dp(12), dp(35))
        }

        reservationsContainer.addView(text)
    }

    private fun setupNavigation() {
        BottomNavigation.setup(
            this,
            BottomNavigation.Tab.MY_BOOKS
        )
    }

    private fun getRoundedBackground(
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

    override fun onResume() {
        super.onResume()

        if (::userName.isInitialized) {
            userName.text = AuthRepository.getSavedUser(this)
                ?.name
                ?.takeIf { it.isNotBlank() }
                ?: "Пользователь LIBRA"
        }

        if (::avatarImage.isInitialized) {
            loadProfileAvatar()
        }

        if (::reservationsContainer.isInitialized) {
            loadReservations()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        imageExecutor.shutdown()
    }
}
