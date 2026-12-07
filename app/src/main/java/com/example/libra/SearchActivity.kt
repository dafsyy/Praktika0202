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
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.data.model.Book
import com.example.libra.data.repository.BookRepository
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class SearchActivity : AppCompatActivity() {

    private lateinit var searchInput: EditText
    private lateinit var resultsContainer: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var messageText: TextView
    private lateinit var filtersButton: TextView
    private lateinit var sortButton: TextView

    private val imageExecutor = Executors.newFixedThreadPool(3)

    private var allBooks: List<Book> = emptyList()
    private var selectedCategory = "Все"
    private var searchQuery = ""
    private var sortMode = "Без сортировки"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_search)

        initViews()
        setupListeners()
        loadBooks()
    }

    private fun initViews() {
        searchInput = findViewById(R.id.searchInput)
        resultsContainer = findViewById(R.id.searchResultsContainer)
        progressBar = findViewById(R.id.searchProgress)
        messageText = findViewById(R.id.searchMessage)
        filtersButton = findViewById(R.id.filtersButton)
        sortButton = findViewById(R.id.sortButton)

        findViewById<ImageView>(R.id.backButton).setOnClickListener {
            finish()
        }
    }

    private fun setupListeners() {

        searchInput.addTextChangedListener(object : TextWatcher {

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
        })

        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val imm = getSystemService(
                    Context.INPUT_METHOD_SERVICE
                ) as InputMethodManager

                imm.hideSoftInputFromWindow(
                    searchInput.windowToken,
                    0
                )
                true
            } else {
                false
            }
        }

        filtersButton.setOnClickListener {
            showCategoryDialog()
        }

        sortButton.setOnClickListener {
            showSortDialog()
        }
    }

    // Загрузка книг из PocketBase
    private fun loadBooks() {

        progressBar.visibility = View.VISIBLE
        resultsContainer.removeAllViews()
        messageText.visibility = View.GONE

        BookRepository.getBooks { result ->

            if (isFinishing || isDestroyed) return@getBooks

            progressBar.visibility = View.GONE

            result.onSuccess { books ->

                allBooks = books

                Log.i(
                    "LIBRA_SEARCH",
                    "Загружено книг: ${books.size}"
                )

                displayBooks()

            }.onFailure { error ->

                Log.e(
                    "LIBRA_SEARCH",
                    "Ошибка загрузки книг",
                    error
                )

                showMessage(
                    "Не удалось загрузить книги.\nПроверьте подключение к серверу."
                )
            }
        }
    }

    // Фильтрация и сортировка
    private fun displayBooks() {

        resultsContainer.removeAllViews()

        var filteredBooks = allBooks.filter { book ->

            val matchesSearch =
                book.title.contains(searchQuery, ignoreCase = true) ||
                        book.author.contains(searchQuery, ignoreCase = true)

            val category = book.categoryName
                ?: book.genre
                ?: ""

            val matchesCategory =
                selectedCategory == "Все" ||
                        category.equals(selectedCategory, ignoreCase = true)

            matchesSearch && matchesCategory
        }

        filteredBooks = when (sortMode) {
            "По названию А–Я" ->
                filteredBooks.sortedBy { it.title.lowercase() }

            "По названию Я–А" ->
                filteredBooks.sortedByDescending { it.title.lowercase() }

            "Сначала доступные" ->
                filteredBooks.sortedByDescending { it.availableCopies }

            else -> filteredBooks
        }

        if (filteredBooks.isEmpty()) {

            showMessage(
                if (allBooks.isEmpty()) {
                    "В библиотеке пока нет книг."
                } else {
                    "Книги не найдены.\nПопробуйте изменить запрос или фильтр."
                }
            )

            return
        }

        messageText.visibility = View.GONE

        filteredBooks.forEach { book ->
            resultsContainer.addView(createBookCard(book))
        }
    }

    // Карточка книги
    private fun createBookCard(book: Book): View {

        val card = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))

            background = roundedBackground("#FFFFFF", 16)

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(116)
            ).apply {
                bottomMargin = dp(12)
            }
        }

        // Обложка
        val coverFrame = FrameLayout(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                dp(68),
                dp(94)
            )

            background = roundedBackground("#194D35", 8)
            clipToOutline = true
        }

        val coverImage = ImageView(this).apply {

            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.parseColor("#194D35"))
            contentDescription = "Обложка ${book.title}"
        }

        coverFrame.addView(coverImage)

        val coverUrl = BookRepository.getCoverUrl(book)

        if (coverUrl != null) {
            loadCover(coverUrl, coverImage)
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
            textSize = 15f
            setTextColor(Color.parseColor("#252A27"))
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }

        info.addView(title)

        val author = TextView(this).apply {

            text = book.author
            textSize = 13f
            setTextColor(Color.parseColor("#84908A"))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(5)
            }
        }

        info.addView(author)

        val status = TextView(this).apply {

            text = if (book.availableCopies > 0) {
                "● Доступно: ${book.availableCopies}"
            } else {
                "● Нет в наличии"
            }

            textSize = 12f
            setTypeface(null, Typeface.BOLD)

            setTextColor(
                Color.parseColor(
                    if (book.availableCopies > 0) {
                        "#194D35"
                    } else {
                        "#B45B43"
                    }
                )
            )

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(7)
            }
        }

        info.addView(status)
        card.addView(info)

        // Открытие подробной информации
        card.setOnClickListener {

            val intent = BookDetailsActivity.newIntent(
                this,
                book
            )

            startActivity(intent)
        }

        return card
    }

    // Загрузка обложки из PocketBase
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

                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10000
                    connection.readTimeout = 15000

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

                            if (
                                !isFinishing &&
                                !isDestroyed &&
                                imageView.tag == imageUrl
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
                    "LIBRA_SEARCH",
                    "Ошибка загрузки обложки: ${e.message}",
                    e
                )
            }
        }
    }

    // Выбор категории
    private fun showCategoryDialog() {

        val categories = mutableListOf("Все")

        allBooks.forEach { book ->

            val category = book.categoryName
                ?.takeIf { it.isNotBlank() }
                ?: book.genre?.takeIf { it.isNotBlank() }

            if (category != null && category !in categories) {
                categories.add(category)
            }
        }

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Выберите категорию")
            .setSingleChoiceItems(
                categories.toTypedArray(),
                categories.indexOf(selectedCategory).coerceAtLeast(0)
            ) { dialog, which ->

                selectedCategory = categories[which]
                filtersButton.text =
                    if (selectedCategory == "Все") {
                        "Фильтры"
                    } else {
                        selectedCategory
                    }

                displayBooks()
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // Сортировка
    private fun showSortDialog() {

        val options = arrayOf(
            "Без сортировки",
            "По названию А–Я",
            "По названию Я–А",
            "Сначала доступные"
        )

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Сортировка книг")
            .setSingleChoiceItems(
                options,
                options.indexOf(sortMode).coerceAtLeast(0)
            ) { dialog, which ->

                sortMode = options[which]
                sortButton.text =
                    if (sortMode == "Без сортировки") {
                        "Сортировка"
                    } else {
                        sortMode
                    }

                displayBooks()
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showMessage(message: String) {

        messageText.text = message
        messageText.visibility = View.VISIBLE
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
