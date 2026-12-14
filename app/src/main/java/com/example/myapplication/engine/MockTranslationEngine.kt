package com.example.myapplication.engine

import com.example.myapplication.model.Language
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 彈性翻譯引擎實作：
 * 1. 優先嘗試線上免費 API (MyMemory Translation API) 獲得實時精確翻譯。
 * 2. 若離線或網路失敗，自動降級至內建模擬字典與規則引擎，確保 App 永遠流暢不崩潰。
 * 3. 預留 Gemini / LLM / Custom API 介面擴充位。
 */
class MockTranslationEngine : TranslationEngine {

    override suspend fun translate(text: String, from: Language, to: Language): Result<String> {
        if (text.isBlank()) {
            return Result.success("")
        }

        return withContext(Dispatchers.IO) {
            try {
                // 嘗試線上 API
                val onlineResult = fetchFromOnlineApi(text.trim(), from.code, to.code)
                if (!onlineResult.isNullOrBlank()) {
                    return@withContext Result.success(onlineResult)
                }
            } catch (e: Exception) {
                // 網路失敗時 log 並降級到離線模擬
                e.printStackTrace()
            }

            // 降級至本地離線模擬翻譯
            try {
                delay(300) // 模擬網路延遲
                val offlineResult = fallbackOfflineTranslate(text.trim(), from, to)
                Result.success(offlineResult)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun fetchFromOnlineApi(text: String, fromCode: String, toCode: String): String? {
        val sourceCode = if (fromCode == "auto") "" else fromCode
        val langPair = if (sourceCode.isEmpty()) "autodetect|$toCode" else "$sourceCode|$toCode"
        val encodedText = URLEncoder.encode(text, "UTF-8")
        val urlString = "https://api.mymemory.translated.net/get?q=$encodedText&langpair=$langPair"

        val url = URL(urlString)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }

        return if (connection.responseCode == 200) {
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)
            val responseData = json.optJSONObject("responseData")
            val translated = responseData?.optString("translatedText")
            if (!translated.isNullOrBlank() && !translated.contains("MYMEMORY WARNING")) {
                translated
            } else {
                null
            }
        } else {
            null
        }
    }

    private fun fallbackOfflineTranslate(text: String, from: Language, to: Language): String {
        // 常見對照離線小字典
        val sampleMap = mapOf(
            "hello" to mapOf("zh-TW" to "你好", "ja" to "こんにちは", "ko" to "안녕하세요", "fr" to "Bonjour", "es" to "Hola"),
            "good morning" to mapOf("zh-TW" to "早安", "ja" to "おはようございます", "ko" to "좋은 아침", "fr" to "Bonjour"),
            "thank you" to mapOf("zh-TW" to "謝謝你", "ja" to "ありがとうございます", "ko" to "감사합니다", "fr" to "Merci"),
            "goodbye" to mapOf("zh-TW" to "再見", "ja" to "さようなら", "ko" to "안녕히 가세요", "fr" to "Au revoir"),
            "你好" to mapOf("en" to "Hello", "ja" to "こんにちは", "ko" to "안녕하세요", "fr" to "Bonjour"),
            "謝謝" to mapOf("en" to "Thank you", "ja" to "ありがとうございます", "ko" to "감사합니다"),
            "早安" to mapOf("en" to "Good morning", "ja" to "おはようございます", "ko" to "좋은 아침")
        )

        val lowerText = text.lowercase()
        sampleMap[lowerText]?.get(to.code)?.let {
            return it
        }

        // 若不在常規字典，生成清晰的標註模擬字串
        val targetName = to.nameZh
        return "[離線翻譯-$targetName] $text"
    }
}
