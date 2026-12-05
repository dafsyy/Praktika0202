package com.example.libra.data.model

data class Book(

    // Уникальный идентификатор книги в PocketBase
    val id: String,

    // Основная информация
    val title: String,
    val author: String,
    val year: Int?,

    // Описание книгиa
    val description: String?,

    // Имя файла обложки в PocketBase
    val cover: String?,

    // Категория (Relation)
    val categoryId: String?,
    val categoryName: String?,

    // Жанр
    val genre: String?,

    // Количество доступных экземпляров
    val availableCopies: Int

)