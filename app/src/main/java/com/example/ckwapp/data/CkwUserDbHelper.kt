package com.example.ckwapp.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * ============================================================================
 * 青柚校园 · 用户账号数据库工具类
 *
 * 数据库名：qingyou_user_db
 * 版本号：1
 *
 * - tb_user   用户账号表
 *
 * 使用方式：CkwUserDbHelper.getInstance(context).xxx()
 * ============================================================================
 */
class CkwUserDbHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "qingyou_user_db"
        private const val DATABASE_VERSION = 1

        const val TABLE_USER = "tb_user"

        const val COL_USER_ID = "id"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD = "password"
        const val COL_EMAIL = "email"
        const val COL_CREATED_AT = "created_at"

        @Volatile
        private var instance: CkwUserDbHelper? = null

        fun getInstance(context: Context): CkwUserDbHelper {
            return instance ?: synchronized(this) {
                instance ?: CkwUserDbHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_USER (
                $COL_USER_ID       INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_USERNAME      TEXT    NOT NULL UNIQUE,
                $COL_PASSWORD      TEXT    NOT NULL,
                $COL_EMAIL         TEXT,
                $COL_CREATED_AT    TEXT    NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USER")
        onCreate(db)
    }

    // ================================================================
    //                      用户注册
    // ================================================================

    /**
     * 注册新用户
     * @return 新插入行的 id，用户名已存在返回 -1
     */
    fun registerUser(
        username: String,
        password: String,
        email: String? = null,
        createdAt: String
    ): Long {
        // 检查用户名是否已存在
        if (isUsernameExists(username)) return -1

        val values = ContentValues().apply {
            put(COL_USERNAME, username)
            put(COL_PASSWORD, password)
            if (email != null) put(COL_EMAIL, email)
            put(COL_CREATED_AT, createdAt)
        }
        return writableDatabase.insert(TABLE_USER, null, values)
    }

    // ================================================================
    //                      用户登录
    // ================================================================

    /**
     * 验证登录
     * @return 登录成功返回 [UserRecord]，失败返回 null
     */
    fun loginUser(username: String, password: String): UserRecord? {
        val cursor: Cursor = readableDatabase.query(
            TABLE_USER,
            null,
            "$COL_USERNAME = ? AND $COL_PASSWORD = ?",
            arrayOf(username, password),
            null, null, null
        )
        return cursor.use {
            if (it.moveToFirst()) cursorToUser(it) else null
        }
    }

    // ================================================================
    //                      辅助查询
    // ================================================================

    /** 检查用户名是否已存在 */
    fun isUsernameExists(username: String): Boolean {
        val cursor: Cursor = readableDatabase.query(
            TABLE_USER,
            arrayOf(COL_USER_ID),
            "$COL_USERNAME = ?",
            arrayOf(username),
            null, null, null
        )
        return cursor.use { it.moveToFirst() }
    }

    /** 根据ID查询用户 */
    fun queryUserById(id: Long): UserRecord? {
        val cursor: Cursor = readableDatabase.query(
            TABLE_USER,
            null,
            "$COL_USER_ID = ?",
            arrayOf(id.toString()),
            null, null, null
        )
        return cursor.use {
            if (it.moveToFirst()) cursorToUser(it) else null
        }
    }

    /** 获取用户总数 */
    fun getUserCount(): Int {
        val cursor: Cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_USER", null
        )
        return cursor.use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    // ================================================================
    //                      内部工具
    // ================================================================

    @SuppressLint("Range")
    private fun cursorToUser(cursor: Cursor): UserRecord {
        return UserRecord(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USER_ID)),
            username = cursor.getString(cursor.getColumnIndexOrThrow(COL_USERNAME)),
            password = cursor.getString(cursor.getColumnIndexOrThrow(COL_PASSWORD)),
            email = cursor.getString(cursor.getColumnIndexOrThrow(COL_EMAIL)),
            createdAt = cursor.getString(cursor.getColumnIndexOrThrow(COL_CREATED_AT))
        )
    }

    // ================================================================
    //                      数据模型
    // ================================================================

    data class UserRecord(
        val id: Long,
        val username: String,
        val password: String,
        val email: String? = null,
        val createdAt: String
    )
}
