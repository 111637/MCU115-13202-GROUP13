package com.example.myapplication.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.engine.MockTranslationEngine
import com.example.myapplication.engine.TranslationEngine
import com.example.myapplication.model.Language
import com.example.myapplication.model.TranslationHistoryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class TranslatorUiState(
    val sourceText: String = "",
    val translatedText: String = "",
    val sourceLanguage: Language = Language.AUTO,
    val targetLanguage: Language = Language.TRADITIONAL_CHINESE,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val history: List<TranslationHistoryItem> = emptyList(),
    val isSpeaking: Boolean = false
)

class TranslatorViewModel(
    application: Application,
    private val translationEngine: TranslationEngine
) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    constructor(application: Application) : this(application, MockTranslationEngine())

    private val _uiState = MutableStateFlow(TranslatorUiState())
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    init {
        tts = TextToSpeech(application, this)
        // 預載範例歷史紀錄
        _uiState.value = _uiState.value.copy(
            history = listOf(
                TranslationHistoryItem(
                    sourceText = "Hello, how are you today?",
                    translatedText = "你好，今天過得怎麼樣？",
                    fromLanguage = Language.ENGLISH,
                    toLanguage = Language.TRADITIONAL_CHINESE
                ),
                TranslationHistoryItem(
                    sourceText = "ありがとう",
                    translatedText = "謝謝你",
                    fromLanguage = Language.JAPANESE,
                    toLanguage = Language.TRADITIONAL_CHINESE
                )
            )
        )
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
        }
    }

    fun onSourceTextChanged(newText: String) {
        _uiState.value = _uiState.value.copy(
            sourceText = newText,
            errorMessage = null
        )
    }

    fun onSourceLanguageSelected(language: Language) {
        _uiState.value = _uiState.value.copy(sourceLanguage = language)
    }

    fun onTargetLanguageSelected(language: Language) {
        _uiState.value = _uiState.value.copy(targetLanguage = language)
    }

    fun swapLanguages() {
        val currentState = _uiState.value
        // 如果來源是 Auto，預設切換為英文
        val newSource = if (currentState.sourceLanguage == Language.AUTO) Language.ENGLISH else currentState.targetLanguage
        val newTarget = if (currentState.sourceLanguage == Language.AUTO) Language.TRADITIONAL_CHINESE else currentState.sourceLanguage

        _uiState.value = currentState.copy(
            sourceLanguage = newSource,
            targetLanguage = newTarget,
            sourceText = currentState.translatedText,
            translatedText = currentState.sourceText
        )
    }

    fun translate() {
        val currentState = _uiState.value
        val textToTranslate = currentState.sourceText.trim()
        if (textToTranslate.isEmpty()) return

        _uiState.value = currentState.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val result = translationEngine.translate(
                text = textToTranslate,
                from = currentState.sourceLanguage,
                to = currentState.targetLanguage
            )

            result.fold(
                onSuccess = { translated ->
                    val historyItem = TranslationHistoryItem(
                        sourceText = textToTranslate,
                        translatedText = translated,
                        fromLanguage = currentState.sourceLanguage,
                        toLanguage = currentState.targetLanguage
                    )
                    _uiState.value = _uiState.value.copy(
                        translatedText = translated,
                        isLoading = false,
                        history = listOf(historyItem) + _uiState.value.history
                    )
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage ?: "翻譯失敗，請檢查網路設定。"
                    )
                }
            )
        }
    }

    fun clearInput() {
        _uiState.value = _uiState.value.copy(
            sourceText = "",
            translatedText = "",
            errorMessage = null
        )
    }

    fun copyToClipboard(text: String, label: String = "Translated Text") {
        if (text.isBlank()) return
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(getApplication(), "已複製到剪貼簿", Toast.LENGTH_SHORT).show()
    }

    fun speak(text: String, language: Language) {
        if (!isTtsReady || text.isBlank()) {
            Toast.makeText(getApplication(), "語音發音服務準備中...", Toast.LENGTH_SHORT).show()
            return
        }

        val locale = when (language.code) {
            "zh-TW", "zh" -> Locale.TAIWAN
            "en" -> Locale.US
            "ja" -> Locale.JAPAN
            "ko" -> Locale.KOREA
            "fr" -> Locale.FRANCE
            "de" -> Locale.GERMANY
            "es" -> Locale("es", "ES")
            "it" -> Locale.ITALY
            "th" -> Locale("th", "TH")
            "vi" -> Locale("vi", "VN")
            else -> Locale.getDefault()
        }

        tts?.language = locale
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "TTS_ID")
    }

    fun selectHistoryItem(item: TranslationHistoryItem) {
        _uiState.value = _uiState.value.copy(
            sourceText = item.sourceText,
            translatedText = item.translatedText,
            sourceLanguage = item.fromLanguage,
            targetLanguage = item.toLanguage
        )
    }

    fun toggleFavorite(itemId: String) {
        val updatedHistory = _uiState.value.history.map { item ->
            if (item.id == itemId) item.copy(isFavorite = !item.isFavorite) else item
        }
        _uiState.value = _uiState.value.copy(history = updatedHistory)
    }

    fun removeHistoryItem(itemId: String) {
        val updatedHistory = _uiState.value.history.filterNot { it.id == itemId }
        _uiState.value = _uiState.value.copy(history = updatedHistory)
    }

    fun clearAllHistory() {
        _uiState.value = _uiState.value.copy(history = emptyList())
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
    }
}
