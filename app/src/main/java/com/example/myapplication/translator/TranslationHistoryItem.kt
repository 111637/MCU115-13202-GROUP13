package com.example.myapplication.translator

import java.util.UUID

data class TranslationHistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val sourceText: String,
    val translatedText: String,
    val fromLanguage: Language,
    val toLanguage: Language,
    val timestamp: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false
)
