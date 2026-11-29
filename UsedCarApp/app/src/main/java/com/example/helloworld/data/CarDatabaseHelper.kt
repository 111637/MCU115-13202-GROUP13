package com.example.helloworld.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class CarDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "used_cars.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_CARS = "cars"
        private const val COLUMN_BRAND = "brand" // Primary Key
        private const val COLUMN_MODEL = "model"
        private const val COLUMN_YEAR = "year"
        private const val COLUMN_PRICE = "price"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = ("CREATE TABLE $TABLE_CARS (" +
                "$COLUMN_BRAND TEXT PRIMARY KEY, " +
                "$COLUMN_MODEL TEXT, " +
                "$COLUMN_YEAR INTEGER, " +
                "$COLUMN_PRICE INTEGER)")
        db.execSQL(createTableQuery)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CARS")
        onCreate(db)
    }

    // 新增 (Add)
    fun insertCar(car: Car): Boolean {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_BRAND, car.brand)
            put(COLUMN_MODEL, car.model)
            put(COLUMN_YEAR, car.year)
            put(COLUMN_PRICE, car.price)
        }
        val result = db.insertWithOnConflict(TABLE_CARS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
        return result != -1L
    }

    // 修改 (Update)
    fun updateCar(car: Car): Int {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_MODEL, car.model)
            put(COLUMN_YEAR, car.year)
            put(COLUMN_PRICE, car.price)
        }
        return db.update(TABLE_CARS, values, "$COLUMN_BRAND = ?", arrayOf(car.brand))
    }

    // 刪除 (Delete)
    fun deleteCar(brand: String): Int {
        val db = this.writableDatabase
        return db.delete(TABLE_CARS, "$COLUMN_BRAND = ?", arrayOf(brand))
    }

    // 查詢全部 (Get All)
    fun getAllCars(): List<Car> {
        val carList = mutableListOf<Car>()
        val db = this.readableDatabase
        val cursor = db.rawQuery("SELECT * FROM $TABLE_CARS ORDER BY $COLUMN_BRAND ASC", null)
        
        if (cursor.moveToFirst()) {
            do {
                val brand = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BRAND))
                val model = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MODEL))
                val year = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_YEAR))
                val price = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_PRICE))
                carList.add(Car(brand, model, year, price))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return carList
    }

    // 依廠牌或車型查詢 (Query / Search)
    fun searchCars(query: String): List<Car> {
        val carList = mutableListOf<Car>()
        val db = this.readableDatabase
        val selection = "$COLUMN_BRAND LIKE ? OR $COLUMN_MODEL LIKE ?"
        val selectionArgs = arrayOf("%$query%", "%$query%")
        val cursor = db.query(TABLE_CARS, null, selection, selectionArgs, null, null, "$COLUMN_BRAND ASC")

        if (cursor.moveToFirst()) {
            do {
                val brand = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BRAND))
                val model = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MODEL))
                val year = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_YEAR))
                val price = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_PRICE))
                carList.add(Car(brand, model, year, price))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return carList
    }
}
