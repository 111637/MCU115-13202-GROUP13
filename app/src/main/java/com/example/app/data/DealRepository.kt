package com.example.app.data

import android.content.ContentValues
import android.content.Context
import com.example.app.database.DatabaseHelper
import com.example.app.model.DealDataSource
import com.example.app.model.DealSearchResult
import com.example.app.model.DealSortOrder
import com.example.app.model.DiscountItem
import com.example.app.provider.CampusDataContentProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DealRepository(
    context: Context,
    private val dbHelper: DatabaseHelper,
    private val remoteDataSource: RemoteDealDataSource = HttpRemoteDealDataSource()
) {
    private val appContext = context.applicationContext

    /**
     * Network-first search with automatic upsert into SQLite Deals table.
     * Falls back to local cache when offline/unreachable; seeds default mock deals if DB is sparse.
     */
    suspend fun searchDeals(
        query: String,
        location: String,
        sortOrder: DealSortOrder = DealSortOrder.DEFAULT,
        preferCacheOnly: Boolean = false
    ): DealSearchResult = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()

        if (!preferCacheOnly) {
            try {
                val remoteItems = remoteDataSource.fetchDeals(trimmedQuery, location)
                if (remoteItems.isNotEmpty()) {
                    upsertDealsPreservingBookmark(remoteItems)
                    val synced = sortDeals(queryCachedDeals(trimmedQuery, location), sortOrder)
                    return@withContext DealSearchResult(
                        items = synced,
                        dataSource = DealDataSource.REMOTE_NETWORK,
                        message = "已自網路取得 ${remoteItems.size} 筆最新優惠並同步至本機"
                    )
                }
            } catch (_: Exception) {
                // Intentionally fall through to local SQLite cache / seed fallback
            }
        }

        val cachedAllCount = countAllDeals()
        if (cachedAllCount < SeedDealsProvider.getDefaultSeedDeals().size) {
            // Ensure first-run offline users get a complete fallback catalog in local DB
            upsertDealsPreservingBookmark(SeedDealsProvider.getDefaultSeedDeals())
            val seededFiltered = sortDeals(queryCachedDeals(trimmedQuery, location), sortOrder)
            return@withContext DealSearchResult(
                items = seededFiltered,
                dataSource = DealDataSource.SEED_FALLBACK,
                message = "目前離線或未連線 API，已載入內建範例優惠並寫入本機資料庫"
            )
        }

        val cached = sortDeals(queryCachedDeals(trimmedQuery, location), sortOrder)
        DealSearchResult(
            items = cached,
            dataSource = DealDataSource.LOCAL_CACHE,
            message = "離線模式：已自本機 SQLite 快取讀取 ${cached.size} 筆優惠"
        )
    }

    fun getCachedDeals(
        query: String = "",
        location: String = "全部區域",
        sortOrder: DealSortOrder = DealSortOrder.DEFAULT
    ): List<DiscountItem> = sortDeals(queryCachedDeals(query.trim(), location), sortOrder)

    fun toggleSaved(dealId: Long, saved: Boolean): Boolean {
        val db = dbHelper.writableDatabase
        val rows = db.update(
            DatabaseHelper.TABLE_DEALS,
            ContentValues().apply {
                put("is_saved", if (saved) 1 else 0)
                put("updated_at", DatabaseHelper.nowIso())
            },
            "deal_id = ?",
            arrayOf(dealId.toString())
        )
        if (rows > 0) {
            appContext.contentResolver.notifyChange(CampusDataContentProvider.DEALS_URI, null)
        }
        return rows > 0
    }

    fun getSavedDeals(): List<DiscountItem> {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            """
            SELECT deal_id, title, merchant_name, original_price, discount_price,
                   category, location, source, valid_until, is_saved, updated_at
            FROM ${DatabaseHelper.TABLE_DEALS}
            WHERE is_saved = 1
            ORDER BY updated_at DESC
            """.trimIndent(),
            null
        )
        return readDeals(cursor)
    }

    private fun upsertDealsPreservingBookmark(deals: List<DiscountItem>) {
        val db = dbHelper.writableDatabase
        val now = DatabaseHelper.nowIso()
        db.beginTransaction()
        try {
            deals.forEach { deal ->
                val existingCursor = db.rawQuery(
                    "SELECT deal_id, is_saved FROM ${DatabaseHelper.TABLE_DEALS} WHERE title = ? LIMIT 1",
                    arrayOf(deal.title)
                )
                val existingPair = existingCursor.use {
                    if (it.moveToFirst()) it.getLong(0) to (it.getInt(1) == 1) else null
                }

                val values = ContentValues().apply {
                    put("title", deal.title)
                    put("merchant_name", deal.merchantName)
                    put("original_price", deal.originalPrice)
                    put("discount_price", deal.discountPrice)
                    put("category", deal.category)
                    put("location", deal.location)
                    put("source", deal.source)
                    put("valid_until", deal.validUntil)
                    put("is_saved", if (existingPair?.second ?: deal.isSaved) 1 else 0)
                    put("updated_at", deal.updatedAt.ifBlank { now })
                }

                if (existingPair != null) {
                    db.update(
                        DatabaseHelper.TABLE_DEALS,
                        values,
                        "deal_id = ?",
                        arrayOf(existingPair.first.toString())
                    )
                } else {
                    db.insert(DatabaseHelper.TABLE_DEALS, null, values)
                }
            }
            db.setTransactionSuccessful()
            appContext.contentResolver.notifyChange(CampusDataContentProvider.DEALS_URI, null)
        } finally {
            db.endTransaction()
        }
    }

    private fun queryCachedDeals(query: String, location: String): List<DiscountItem> {
        val db = dbHelper.readableDatabase
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        if (query.isNotBlank()) {
            clauses.add("(title LIKE ? OR category LIKE ? OR merchant_name LIKE ?)")
            val like = "%$query%"
            args.add(like)
            args.add(like)
            args.add(like)
        }
        if (location != "全部區域" && location.isNotBlank()) {
            clauses.add("location = ?")
            args.add(location)
        }

        val whereClause = if (clauses.isEmpty()) "" else "WHERE ${clauses.joinToString(" AND ")}"
        val cursor = db.rawQuery(
            """
            SELECT deal_id, title, merchant_name, original_price, discount_price,
                   category, location, source, valid_until, is_saved, updated_at
            FROM ${DatabaseHelper.TABLE_DEALS}
            $whereClause
            ORDER BY deal_id ASC
            """.trimIndent(),
            args.toTypedArray()
        )
        return readDeals(cursor)
    }

    private fun countAllDeals(): Int {
        val cursor = dbHelper.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM ${DatabaseHelper.TABLE_DEALS}",
            null
        )
        return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    private fun sortDeals(items: List<DiscountItem>, sortOrder: DealSortOrder): List<DiscountItem> {
        return when (sortOrder) {
            DealSortOrder.DEFAULT -> items
            DealSortOrder.PRICE_LOW_TO_HIGH -> items.sortedBy { it.discountPrice }
            DealSortOrder.BIGGEST_SAVINGS -> items.sortedByDescending { it.savedAmount }
        }
    }

    private fun readDeals(cursor: android.database.Cursor): List<DiscountItem> {
        val list = mutableListOf<DiscountItem>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    DiscountItem(
                        id = it.getLong(0),
                        title = it.getString(1),
                        merchantName = it.getString(2) ?: "",
                        originalPrice = it.getDouble(3),
                        discountPrice = it.getDouble(4),
                        category = it.getString(5),
                        location = it.getString(6),
                        source = it.getString(7),
                        validUntil = it.getString(8),
                        isSaved = it.getInt(9) == 1,
                        updatedAt = it.getString(10) ?: ""
                    )
                )
            }
        }
        return list
    }
}
