package com.example.myapplication.engine

import com.example.myapplication.model.Language

/**
 * 可擴充的翻譯引擎介面。
 * 未來可輕易切換為 Gemini API、Google ML Kit 或其他自訂 Backend。
 */
interface TranslationEngine {
    /**
     * 執行文字翻譯
     * @param text 待翻譯文字
     * @param from 來源語言 (可能是 Auto)
     * @param to 目標語言
     */
    suspend fun translate(text: String, from: Language, to: Language): Result<String>
}
