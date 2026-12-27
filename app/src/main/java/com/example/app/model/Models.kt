package com.example.app.model

data class User(
    val id: Long = 0,
    val username: String,
    val email: String,
    val roleDept: String = "大學部",
    val monthlyBudget: Double = 0.0,
    val createdAt: String = ""
)

data class Expense(
    val id: Long = 0,
    val userId: Long = 0,
    val dealId: Long? = null,
    val title: String,
    val amount: Double,
    val category: String,
    val paymentMethod: String = "現金",
    val date: String,
    val note: String = "",
    val createdAt: String = ""
)

data class DiscountItem(
    val id: Long = 0,
    val title: String,
    val merchantName: String = "",
    val originalPrice: Double,
    val discountPrice: Double,
    val category: String,
    val location: String,
    val source: String,
    val validUntil: String? = null,
    val isSaved: Boolean = false,
    val updatedAt: String = ""
) {
    val savedAmount: Double
        get() = (originalPrice - discountPrice).coerceAtLeast(0.0)

    val discountRateLabel: String
        get() = if (originalPrice > 0) {
            val ratio = (discountPrice / originalPrice) * 10
            String.format(java.util.Locale.getDefault(), "%.1f 折", ratio)
        } else {
            "特價"
        }
}

data class UsageSession(
    val sessionId: Long = 0,
    val userId: Long? = null,
    val startWallTimeMs: Long,
    val startElapsedMs: Long,
    val endWallTimeMs: Long? = null,
    val endElapsedMs: Long? = null,
    val totalDurationSec: Long = 0,
    val appVersion: String = "1.0",
    val isClosed: Boolean = false
)

data class PageDwellLog(
    val dwellId: Long = 0,
    val sessionId: Long,
    val pageName: String,
    val enterWallTimeMs: Long,
    val enterElapsedMs: Long,
    val exitWallTimeMs: Long? = null,
    val exitElapsedMs: Long? = null,
    val durationSec: Long = 0
)

data class FeedbackItem(
    val id: Long = 0,
    val userId: Long? = null,
    val username: String,
    val category: String,
    val rating: Int,
    val message: String,
    val timestamp: String
)

enum class DealDataSource(val label: String) {
    REMOTE_NETWORK("網路即時搜尋（已同步本機）"),
    LOCAL_CACHE("離線模式（本機資料庫快取）"),
    SEED_FALLBACK("無法連線（載入內建範例資料）")
}

enum class DealSortOrder(val label: String) {
    DEFAULT("預設排序"),
    PRICE_LOW_TO_HIGH("優惠價低 → 高"),
    BIGGEST_SAVINGS("省下金額高 → 低")
}

data class DealSearchResult(
    val items: List<DiscountItem>,
    val dataSource: DealDataSource,
    val message: String
)

sealed interface AuthResult {
    data class Success(val user: User) : AuthResult
    data class Error(val message: String) : AuthResult
}
