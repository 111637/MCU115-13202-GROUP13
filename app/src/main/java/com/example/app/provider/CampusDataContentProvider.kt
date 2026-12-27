package com.example.app.provider

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.net.Uri
import com.example.app.database.DatabaseHelper

/**
 * Externally queryable ContentProvider for Expenses, Deals, and PageDwellLogs (read-only for dwell logs).
 * Users table (containing password hashes) is intentionally NOT exposed.
 * Write operations are guarded by signature-level writePermission in AndroidManifest.xml.
 */
class CampusDataContentProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.example.app.provider"
        val EXPENSES_URI: Uri = Uri.parse("content://$AUTHORITY/expenses")
        val DEALS_URI: Uri = Uri.parse("content://$AUTHORITY/deals")
        val PAGE_DWELLS_URI: Uri = Uri.parse("content://$AUTHORITY/page_dwells")
        val CONTENT_URI: Uri = EXPENSES_URI

        private const val CODE_EXPENSES = 1
        private const val CODE_EXPENSE_ID = 2
        private const val CODE_DEALS = 3
        private const val CODE_DEAL_ID = 4
        private const val CODE_PAGE_DWELLS = 5

        private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "expenses", CODE_EXPENSES)
            addURI(AUTHORITY, "expenses/#", CODE_EXPENSE_ID)
            addURI(AUTHORITY, "deals", CODE_DEALS)
            addURI(AUTHORITY, "deals/#", CODE_DEAL_ID)
            addURI(AUTHORITY, "page_dwells", CODE_PAGE_DWELLS)
        }
    }

    private lateinit var dbHelper: DatabaseHelper

    override fun onCreate(): Boolean {
        context?.let {
            dbHelper = DatabaseHelper.getInstance(it)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val db = dbHelper.readableDatabase
        val cursor = when (uriMatcher.match(uri)) {
            CODE_EXPENSES -> db.query(
                DatabaseHelper.TABLE_EXPENSES,
                projection,
                selection,
                selectionArgs,
                null,
                null,
                sortOrder ?: "expense_id DESC"
            )

            CODE_EXPENSE_ID -> db.query(
                DatabaseHelper.TABLE_EXPENSES,
                projection,
                "expense_id = ?",
                arrayOf(ContentUris.parseId(uri).toString()),
                null,
                null,
                sortOrder
            )

            CODE_DEALS -> db.query(
                DatabaseHelper.TABLE_DEALS,
                projection,
                selection,
                selectionArgs,
                null,
                null,
                sortOrder ?: "deal_id ASC"
            )

            CODE_DEAL_ID -> db.query(
                DatabaseHelper.TABLE_DEALS,
                projection,
                "deal_id = ?",
                arrayOf(ContentUris.parseId(uri).toString()),
                null,
                null,
                sortOrder
            )

            CODE_PAGE_DWELLS -> db.query(
                DatabaseHelper.TABLE_PAGE_DWELL_LOGS,
                projection,
                selection,
                selectionArgs,
                null,
                null,
                sortOrder ?: "dwell_id DESC"
            )

            else -> null
        }
        cursor?.setNotificationUri(context?.contentResolver, uri)
        return cursor
    }

    override fun getType(uri: Uri): String? {
        return when (uriMatcher.match(uri)) {
            CODE_EXPENSES -> "vnd.android.cursor.dir/vnd.$AUTHORITY.expenses"
            CODE_EXPENSE_ID -> "vnd.android.cursor.item/vnd.$AUTHORITY.expenses"
            CODE_DEALS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.deals"
            CODE_DEAL_ID -> "vnd.android.cursor.item/vnd.$AUTHORITY.deals"
            CODE_PAGE_DWELLS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.page_dwells"
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        val db = dbHelper.writableDatabase
        val resultUri = when (uriMatcher.match(uri)) {
            CODE_EXPENSES -> {
                val id = db.insert(DatabaseHelper.TABLE_EXPENSES, null, values)
                if (id != -1L) ContentUris.withAppendedId(EXPENSES_URI, id) else null
            }

            CODE_DEALS -> {
                val id = db.insert(DatabaseHelper.TABLE_DEALS, null, values)
                if (id != -1L) ContentUris.withAppendedId(DEALS_URI, id) else null
            }

            else -> null
        }
        if (resultUri != null) {
            context?.contentResolver?.notifyChange(uri, null)
        }
        return resultUri
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val db = dbHelper.writableDatabase
        val rows = when (uriMatcher.match(uri)) {
            CODE_EXPENSES -> db.delete(DatabaseHelper.TABLE_EXPENSES, selection, selectionArgs)
            CODE_EXPENSE_ID -> db.delete(
                DatabaseHelper.TABLE_EXPENSES,
                "expense_id = ?",
                arrayOf(ContentUris.parseId(uri).toString())
            )

            CODE_DEALS -> db.delete(DatabaseHelper.TABLE_DEALS, selection, selectionArgs)
            CODE_DEAL_ID -> db.delete(
                DatabaseHelper.TABLE_DEALS,
                "deal_id = ?",
                arrayOf(ContentUris.parseId(uri).toString())
            )

            else -> 0
        }
        if (rows > 0) {
            context?.contentResolver?.notifyChange(uri, null)
        }
        return rows
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int {
        val db = dbHelper.writableDatabase
        val rows = when (uriMatcher.match(uri)) {
            CODE_EXPENSES -> db.update(DatabaseHelper.TABLE_EXPENSES, values, selection, selectionArgs)
            CODE_EXPENSE_ID -> db.update(
                DatabaseHelper.TABLE_EXPENSES,
                values,
                "expense_id = ?",
                arrayOf(ContentUris.parseId(uri).toString())
            )

            CODE_DEALS -> db.update(DatabaseHelper.TABLE_DEALS, values, selection, selectionArgs)
            CODE_DEAL_ID -> db.update(
                DatabaseHelper.TABLE_DEALS,
                values,
                "deal_id = ?",
                arrayOf(ContentUris.parseId(uri).toString())
            )

            else -> 0
        }
        if (rows > 0) {
            context?.contentResolver?.notifyChange(uri, null)
        }
        return rows
    }
}
