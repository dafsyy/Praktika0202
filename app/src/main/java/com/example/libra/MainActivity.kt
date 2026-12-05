package com.example.libra

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.libra.data.model.Book
import com.example.libra.data.remote.PocketBaseClient
import com.example.libra.data.repository.BookRepository
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var booksContainer: LinearLayout
    private lateinit var categoryContainer: LinearLayout
    private lateinit var searchInput: EditText
    private lateinit var progressBooks: ProgressBar
    private lateinit var tvBooksMessage: TextView

    private val imageExecutor = Executors.newFixedThreadPool(3)

    private var allBooks: List<Book> = emptyList()
    private var selectedCategory = "Все"
    private var searchQuery = ""

    private val categories = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_home)

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        initViews()
        setupSearch()
        setupNavigation()

        checkServerConnection()
        loadBooks()
    }

    // Получение элементов интерфейса
    private fun initViews() {

        booksContainer = findViewById(R.id.booksContainer)
        categoryContainer = findViewById(R.id.categoryContainer)
        searchInput = findViewById(R.id.etBookSearch)
        progressBooks = findViewById(R.id.progressBooks)
        tvBooksMessage = findViewById(R.id.tvBooksMessage)

        findViewById<ImageView>(R.id.ivTopSearch).setOnClickListener {
            searchInput.requestFocus()

            val imm = getSystemService(
                android.content.Context.INPUT_METHOD_SERVICE
            ) as android.view.inputmethod.InputMethodManager

            imm.showSoftInput(
                searchInput,
                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT
            )
        }
    }

    // Проверка соединения с PocketBase
    private fun checkServerConnection() {

        PocketBaseClient.checkConnection { result ->

            result.onSuccess { response ->
                Log.i("LIBRA_API", "Подключение успешно: $response")
            }

            result.onFailure { error ->
                Log.e(
                    "LIBRA_API",
                    "Ошибка подключения: ${error.message}",
                    error
                )
            }
        }
    }

    // Загрузка книг
    private fun loadBooks() {

        showLoading(true)

        BookRepository.getBooks { result ->

            showLoading(false)

            result.onSuccess { books ->

                allBooks = books

                Log.i(
                    "LIBRA_BOOKS",
                    "Загружено книг: ${books.size}"
                )
                books.forEach { book ->
                    Log.i(
                        "LIBRA_BOOKS",
                        "${book.title} — ${book.author}"
                    )
                }

                createCategories()
                displayBooks()

            }.onFailure { error ->

                Log.e(
                    "LIBRA_BOOKS",
                    "Ошибка загрузки: ${error.message}",
                    error
                )

                showMessage(
                    "Не удалось загрузить книги.\nПроверьте подключение к серверу."
                )
            }
        }
    }

    // Индикатор загрузки
    private fun showLoading(show: Boolean) {

        progressBooks.visibility =
            if (show) View.VISIBLE else View.GONE

        if (show) {
            booksContainer.removeAllViews()
            tvBooksMessage.visibility = View.GONE
        }
    }

    // Сообщения пользователю
    private fun showMessage(message: String) {

        tvBooksMessage.text = message
        tvBooksMessage.visibility = View.VISIBLE
    }

    // Создание категорий
    private fun createCategories() {

        categories.clear()
        categories.add("Все")

        allBooks.forEach { book ->

            val category = book.categoryName
                ?.takeIf { it.isNotBlank() }
                ?: book.genre?.takeIf { it.isNotBlank() }

            if (category != null && !categories.contains(category)) {
                categories.add(category)
            }
        }

        if (selectedCategory !in categories) {
            selectedCategory = "Все"
        }

        categoryContainer.removeAllViews()

        categories.forEach { category ->

            val chip = TextView(this)

            chip.text = category
            chip.gravity = Gravity.CENTER
            chip.textSize = 15f
            chip.setPadding(dp(20), 0, dp(20), 0)

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            if (category != categories.first()) {
                params.marginStart = dp(8)
            }

            chip.layoutParams = params

            chip.setOnClickListener {

                selectedCategory = category

                updateCategoryStyles()
                displayBooks()
            }

            categoryContainer.addView(chip)
        }

        updateCategoryStyles()
    }

    // Внешний вид категорий
    private fun updateCategoryStyles() {

        for (i in 0 until categoryContainer.childCount) {

            val chip = categoryContainer.getChildAt(i) as TextView

            val selected = chip.text.toString() == selectedCategory

            chip.background = roundedBackground(
                if (selected) "#194D35" else "#FFFFFF",
                30
            )

            chip.setTextColor(
                Color.parseColor(
                    if (selected) "#FFFFFF" else "#252A27"
                )
            )

            chip.setTypeface(
                null,
                if (selected) Typeface.BOLD else Typeface.NORMAL
            )
        }
    }

    // Настройка поиска
    private fun setupSearch() {

        searchInput.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {

                    searchQuery = s.toString().trim()

                    displayBooks()
                }

                override fun afterTextChanged(s: Editable?) {}
            }
        )
    }

    // Фильтрация и отображение книг
    private fun displayBooks() {

        booksContainer.removeAllViews()

        val filteredBooks = allBooks.filter { book ->

            val matchesSearch =
                book.title.contains(searchQuery, ignoreCase = true) ||
                        book.author.contains(searchQuery, ignoreCase = true)

            val matchesCategory =
                selectedCategory == "Все" ||
                        book.categoryName.equals(
                            selectedCategory,
                            ignoreCase = true
                        ) ||
                        book.genre.equals(
                            selectedCategory,
                            ignoreCase = true
                        )

            matchesSearch && matchesCategory
        }

        if (filteredBooks.isEmpty()) {

            showMessage(
                if (allBooks.isEmpty()) {
                    "В библиотеке пока нет книг."
                } else {
                    "Книги не найдены."
                }
            )

            return
        }

        tvBooksMessage.visibility = View.GONE

        filteredBooks.forEach { book ->
            booksContainer.addView(createBookCard(book))
        }
    }

    // Создание карточки книги
    private fun createBookCard(book: Book): View {

        val card = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))

            background = roundedBackground("#FFFFFF", 16)

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(112)
            ).apply {
                bottomMargin = dp(12)
            }
        }

        // Обложка
        val coverFrame = FrameLayout(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                dp(68),
                dp(88)
            )

            background = roundedBackground("#194D35", 8)
            clipToOutline = true
        }

        val coverImage = ImageView(this).apply {

            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            scaleType = ImageView.ScaleType.CENTER_CROP

            setBackgroundColor(Color.parseColor("#194D35"))

            contentDescription = "Обложка ${book.title}"
        }

        coverFrame.addView(coverImage)

        val coverUrl = BookRepository.getCoverUrl(book)

        if (coverUrl != null) {
            loadCover(coverUrl, coverImage)
        } else {
            showCoverPlaceholder(coverImage)
        }

        card.addView(coverFrame)

        // Информация о книге
        val info = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = dp(14)
            }
        }

        val title = TextView(this).apply {

            text = book.title
            textSize = 16f
            setTextColor(Color.parseColor("#252A27"))
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
        }

        info.addView(title)

        val author = TextView(this).apply {

            text = book.author
            textSize = 14f
            setTextColor(Color.parseColor("#84908A"))
            maxLines = 1

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            params.topMargin = dp(5)
            layoutParams = params
        }

        info.addView(author)

        // Статус доступности
        val status = TextView(this).apply {

            text = if (book.availableCopies > 0) {
                "● Доступна: ${book.availableCopies}"
            } else {
                "● Нет в наличии"
            }
            textSize = 13f

            setTextColor(
                Color.parseColor(
                    if (book.availableCopies > 0) {
                        "#194D35"
                    } else {
                        "#B45B43"
                    }
                )
            )

            setTypeface(null, Typeface.BOLD)

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            params.topMargin = dp(7)
            layoutParams = params
        }

        info.addView(status)

        card.addView(info)

        card.setOnClickListener {

            val intent = BookDetailsActivity.newIntent(
                this,
                book
            )

            startActivity(intent)

            Log.i(
                "LIBRA_BOOK",
                "Открыта книга: ${book.title}, ID: ${book.id}"
            )
        }

        return card
    }

    // Загрузка обложки с PocketBase
    private fun loadCover(
        imageUrl: String,
        imageView: ImageView
    ) {

        imageView.tag = imageUrl

        imageExecutor.execute {

            try {

                val connection =
                    URL(imageUrl).openConnection() as HttpURLConnection

                connection.connectTimeout = 10000
                connection.readTimeout = 15000
                connection.requestMethod = "GET"

                try {

                    if (connection.responseCode !in 200..299) {
                        throw Exception(
                            "HTTP ${connection.responseCode}"
                        )
                    }

                    val bitmap = connection.inputStream.use {
                        BitmapFactory.decodeStream(it)
                    }

                    if (bitmap != null) {

                        runOnUiThread {

                            if (imageView.tag == imageUrl) {
                                imageView.setImageBitmap(bitmap)
                            }
                        }
                    }

                } finally {
                    connection.disconnect()
                }

            } catch (e: Exception) {

                Log.e(
                    "LIBRA_COVER",
                    "Ошибка загрузки обложки: ${e.message}"
                )
            }
        }
    }

    // Заглушка, если обложки нет
    private fun showCoverPlaceholder(imageView: ImageView) {

        imageView.setImageDrawable(null)

        imageView.setBackgroundColor(
            Color.parseColor("#194D35")
        )
    }

    // Скруглённый фон
    private fun roundedBackground(
        color: String,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable().apply {

            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
        }
    }

    // Перевод dp
    private fun dp(value: Int): Int {

        return (value * resources.displayMetrics.density).toInt()
    }

    // Нижняя навигация
    private fun setupNavigation() {

        findViewById<LinearLayout>(R.id.navCatalog)
            .setOnClickListener {
                // Уже открыт каталог
            }

        findViewById<LinearLayout>(R.id.navBookings)
            .setOnClickListener {

                Toast.makeText(
                    this,
                    "Раздел бронирований будет подключён следующим этапом",
                    Toast.LENGTH_SHORT
                ).show()
            }

        findViewById<LinearLayout>(R.id.navProfile)
            .setOnClickListener {

                Toast.makeText(
                    this,
                    "Раздел профиля будет подключён следующим этапом",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    override fun onDestroy() {

        super.onDestroy()

        imageExecutor.shutdown()
    }
}