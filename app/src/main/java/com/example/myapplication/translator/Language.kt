package com.example.myapplication.translator

data class Language(
    val code: String,
    val nameZh: String,
    val nameEn: String,
    val flagEmoji: String
) {
    companion object {
        val AUTO = Language("auto", "自動偵測", "Auto Detect", "🌐")
        val TRADITIONAL_CHINESE = Language("zh-TW", "繁體中文", "Traditional Chinese", "🇹🇼")
        val ENGLISH = Language("en", "英文", "English", "🇺🇸")
        val JAPANESE = Language("ja", "日文", "Japanese", "🇯🇵")
        val KOREAN = Language("ko", "韓文", "Korean", "🇰🇷")
        val FRENCH = Language("fr", "法文", "French", "🇫🇷")
        val GERMAN = Language("de", "德文", "German", "🇩🇪")
        val SPANISH = Language("es", "西班牙文", "Spanish", "🇪🇸")
        val ITALIAN = Language("it", "義大利文", "Italian", "🇮🇹")
        val THAI = Language("th", "泰文", "Thai", "🇹🇭")
        val VIETNAMESE = Language("vi", "越南文", "Vietnamese", "🇻🇳")

        val supportedSourceLanguages = listOf(
            AUTO,
            TRADITIONAL_CHINESE,
            ENGLISH,
            JAPANESE,
            KOREAN,
            FRENCH,
            GERMAN,
            SPANISH,
            ITALIAN,
            THAI,
            VIETNAMESE
        )

        val supportedTargetLanguages = listOf(
            TRADITIONAL_CHINESE,
            ENGLISH,
            JAPANESE,
            KOREAN,
            FRENCH,
            GERMAN,
            SPANISH,
            ITALIAN,
            THAI,
            VIETNAMESE
        )
    }
}
