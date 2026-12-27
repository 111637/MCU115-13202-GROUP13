package com.example.app.data

import com.example.app.database.DatabaseHelper
import com.example.app.model.DiscountItem
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

interface RemoteDealDataSource {
    /**
     * Attempts to fetch deals from a remote HTTP endpoint.
     * Throws [IOException] when offline, unreachable, or not configured.
     */
    @Throws(IOException::class)
    fun fetchDeals(query: String, location: String): List<DiscountItem>
}

/**
 * Lightweight HttpURLConnection JSON client.
 * Leave [endpointUrl] blank until a real backend API is deployed; when blank or unreachable,
 * [DealRepository] cleanly falls back to SQLite local cache / seed mock data.
 */
class HttpRemoteDealDataSource(
    private val endpointUrl: String = ""
) : RemoteDealDataSource {

    override fun fetchDeals(query: String, location: String): List<DiscountItem> {
        if (endpointUrl.isBlank()) {
            throw IOException("尚未設定遠端優惠 API 位址，切換至離線快取／範例資料")
        }

        val q = URLEncoder.encode(query, "UTF-8")
        val loc = URLEncoder.encode(location, "UTF-8")
        val fullUrl = "$endpointUrl?q=$q&location=$loc"

        val connection = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 2500
            readTimeout = 2500
            setRequestProperty("Accept", "application/json")
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("遠端伺服器回應錯誤：HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return parseDealsJson(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseDealsJson(rawJson: String): List<DiscountItem> {
        val now = DatabaseHelper.nowIso()
        val array = JSONArray(rawJson)
        val result = mutableListOf<DiscountItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                DiscountItem(
                    title = obj.getString("title"),
                    merchantName = obj.optString("merchant_name", ""),
                    originalPrice = obj.getDouble("original_price"),
                    discountPrice = obj.getDouble("discount_price"),
                    category = obj.optString("category", "其他"),
                    location = obj.optString("location", "校門口商圈"),
                    source = obj.optString("source", "遠端 API"),
                    validUntil = obj.optString("valid_until").takeIf { it.isNotBlank() },
                    isSaved = false,
                    updatedAt = now
                )
            )
        }
        return result
    }
}

object SeedDealsProvider {
    fun getDefaultSeedDeals(): List<DiscountItem> {
        val now = DatabaseHelper.nowIso()
        return listOf(
            DiscountItem(
                title = "學餐巨無霸雞排飯",
                merchantName = "第一餐廳 佳味便當",
                originalPrice = 120.0,
                discountPrice = 90.0,
                category = "餐飲",
                location = "第一餐廳",
                source = "離線範例資料",
                validUntil = "2026-12-31",
                updatedAt = now
            ),
            DiscountItem(
                title = "校園咖啡館 拿鐵大杯",
                merchantName = "二餐轉角咖啡",
                originalPrice = 85.0,
                discountPrice = 60.0,
                category = "餐飲",
                location = "第二餐廳",
                source = "離線範例資料",
                validUntil = "2026-12-31",
                updatedAt = now
            ),
            DiscountItem(
                title = "校門口影印店 滿百送影印券",
                merchantName = "快印社",
                originalPrice = 100.0,
                discountPrice = 80.0,
                category = "文具影印",
                location = "校門口商圈",
                source = "離線範例資料",
                validUntil = "2026-12-31",
                updatedAt = now
            ),
            DiscountItem(
                title = "大學生運動中心 游泳單人票",
                merchantName = "體育館",
                originalPrice = 150.0,
                discountPrice = 80.0,
                category = "運動娛樂",
                location = "第一餐廳",
                source = "離線範例資料",
                validUntil = "2026-12-31",
                updatedAt = now
            ),
            DiscountItem(
                title = "校園二手書展 原文教科書",
                merchantName = "學生會特約書攤",
                originalPrice = 600.0,
                discountPrice = 350.0,
                category = "教科書",
                location = "學生會特約店家",
                source = "離線範例資料",
                validUntil = "2026-12-31",
                updatedAt = now
            ),
            DiscountItem(
                title = "周邊飲料店 憑學生證折10元",
                merchantName = "青茶所 校門店",
                originalPrice = 65.0,
                discountPrice = 55.0,
                category = "餐飲",
                location = "校門口商圈",
                source = "離線範例資料",
                validUntil = "2026-12-31",
                updatedAt = now
            )
        )
    }
}
