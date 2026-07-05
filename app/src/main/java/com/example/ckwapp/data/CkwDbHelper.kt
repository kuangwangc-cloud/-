package com.example.ckwapp.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * ============================================================================
 * 青柚校园 - 本地SQLite数据库工具类
 *
 * 数据库名：qingyou_db
 * 版本号：1
 *
 * - tb_checkin   打卡记录表
 * - tb_collection 收藏表
 *
 * 使用方式：CkwDbHelper.getInstance(context).xxx()
 * ============================================================================
 */
class CkwDbHelper private constructor(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    // ==================== 单例 ====================
    companion object {
        private const val DATABASE_NAME = "qingyou_db"
        private const val DATABASE_VERSION = 2

        // ===== 表名 =====
        const val TABLE_CHECKIN = "tb_checkin"
        const val TABLE_COLLECTION = "tb_collection"

        // ===== tb_checkin 字段名 =====
        const val COL_CHECKIN_ID = "id"
        const val COL_CHECKIN_TYPE = "type"
        const val COL_CHECKIN_TIME = "time"
        const val COL_CHECKIN_REMARK = "remark"
        const val COL_CHECKIN_IMAGE_PATH = "image_path"
        const val COL_CHECKIN_IS_COMPLETE = "is_complete"
        const val COL_CHECKIN_USERNAME = "username"

        // ===== tb_collection 字段名 =====
        const val COL_COLLECTION_ID = "id"
        const val COL_COLLECTION_NEWS_ID = "news_id"
        const val COL_COLLECTION_TITLE = "title"
        const val COL_COLLECTION_COVER_URL = "cover_url"
        const val COL_COLLECTION_CONTENT = "content"
        const val COL_COLLECTION_COLLECT_TIME = "collect_time"

        @Volatile
        private var instance: CkwDbHelper? = null

        /**
         * 获取数据库单例（线程安全）
         * @param context 推荐使用 ApplicationContext 避免内存泄漏
         */
        fun getInstance(context: Context): CkwDbHelper {
            return instance ?: synchronized(this) {
                instance ?: CkwDbHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    // ==================== 建表 ====================

    override fun onCreate(db: SQLiteDatabase) {
        // 打卡记录表（含 username 字段，关联用户）
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CHECKIN (
                $COL_CHECKIN_ID         INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CHECKIN_TYPE       TEXT    NOT NULL,
                $COL_CHECKIN_TIME       TEXT    NOT NULL,
                $COL_CHECKIN_REMARK     TEXT,
                $COL_CHECKIN_IMAGE_PATH TEXT,
                $COL_CHECKIN_IS_COMPLETE INTEGER DEFAULT 0,
                $COL_CHECKIN_USERNAME   TEXT    NOT NULL
            )
            """.trimIndent()
        )

        // 收藏表
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_COLLECTION (
                $COL_COLLECTION_ID          INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_COLLECTION_NEWS_ID     TEXT    NOT NULL,
                $COL_COLLECTION_TITLE       TEXT    NOT NULL,
                $COL_COLLECTION_COVER_URL   TEXT,
                $COL_COLLECTION_CONTENT     TEXT,
                $COL_COLLECTION_COLLECT_TIME TEXT   NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 → v2：新增 username 字段（ALTER TABLE 迁移，保留旧数据）
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE $TABLE_CHECKIN ADD COLUMN $COL_CHECKIN_USERNAME TEXT NOT NULL DEFAULT ''")
            } catch (e: Exception) {
                // 字段已存在则忽略
            }
        }
    }

    // ================================================================
    //                         tb_checkin  CRUD
    // ================================================================

    /**
     * 插入打卡记录
     * @param username 当前登录用户名（每条记录绑定到用户）
     * @return 新插入行的 id，失败返回 -1
     */
    fun insertCheckin(
        type: String,
        time: String,
        remark: String? = null,
        imagePath: String? = null,
        isComplete: Int = 0,
        username: String
    ): Long {
        val values = ContentValues().apply {
            put(COL_CHECKIN_TYPE, type)
            put(COL_CHECKIN_TIME, time)
            put(COL_CHECKIN_REMARK, remark)
            put(COL_CHECKIN_IMAGE_PATH, imagePath)
            put(COL_CHECKIN_IS_COMPLETE, isComplete)
            put(COL_CHECKIN_USERNAME, username)
        }
        return writableDatabase.insert(TABLE_CHECKIN, null, values)
    }

    /** 查询全部打卡记录（按时间倒序）。兼容旧数据，不传 username 则查全部。 */
    @Deprecated("请使用 queryAllCheckins(username) 按用户查询", ReplaceWith("queryAllCheckins(username)"))
    fun queryAllCheckins(): List<CheckinRecord> {
        val list = mutableListOf<CheckinRecord>()
        val cursor: Cursor = readableDatabase.query(
            TABLE_CHECKIN, null, null, null, null, null,
            "$COL_CHECKIN_TIME DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToCheckin(it))
            }
        }
        return list
    }

    /** 查询指定用户的所有打卡记录（按时间倒序） */
    fun queryAllCheckins(username: String): List<CheckinRecord> {
        val list = mutableListOf<CheckinRecord>()
        val cursor: Cursor = readableDatabase.query(
            TABLE_CHECKIN, null,
            "$COL_CHECKIN_USERNAME = ?",
            arrayOf(username),
            null, null,
            "$COL_CHECKIN_TIME DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToCheckin(it))
            }
        }
        return list
    }

    /** 根据 id 查询单条打卡记录，未找到返回 null */
    fun queryCheckinById(id: Long): CheckinRecord? {
        val cursor: Cursor = readableDatabase.query(
            TABLE_CHECKIN,
            null,
            "$COL_CHECKIN_ID = ?",
            arrayOf(id.toString()),
            null, null, null
        )
        return cursor.use {
            if (it.moveToFirst()) cursorToCheckin(it) else null
        }
    }

    /**
     * 更新打卡记录
     * @return 受影响的行数
     */
    fun updateCheckin(
        id: Long,
        type: String? = null,
        time: String? = null,
        remark: String? = null,
        imagePath: String? = null,
        isComplete: Int? = null
    ): Int {
        val values = ContentValues()
        type?.let { values.put(COL_CHECKIN_TYPE, it) }
        time?.let { values.put(COL_CHECKIN_TIME, it) }
        remark?.let { values.put(COL_CHECKIN_REMARK, it) }
        imagePath?.let { values.put(COL_CHECKIN_IMAGE_PATH, it) }
        isComplete?.let { values.put(COL_CHECKIN_IS_COMPLETE, it) }
        return writableDatabase.update(
            TABLE_CHECKIN, values,
            "$COL_CHECKIN_ID = ?", arrayOf(id.toString())
        )
    }

    /** 删除打卡记录 */
    fun deleteCheckin(id: Long): Int {
        return writableDatabase.delete(
            TABLE_CHECKIN,
            "$COL_CHECKIN_ID = ?",
            arrayOf(id.toString())
        )
    }

    /** 将 Cursor 转为 CheckinRecord */
    private fun cursorToCheckin(cursor: Cursor): CheckinRecord {
        return CheckinRecord(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CHECKIN_ID)),
            type = cursor.getString(cursor.getColumnIndexOrThrow(COL_CHECKIN_TYPE)),
            time = cursor.getString(cursor.getColumnIndexOrThrow(COL_CHECKIN_TIME)),
            remark = cursor.getString(cursor.getColumnIndexOrThrow(COL_CHECKIN_REMARK)),
            imagePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_CHECKIN_IMAGE_PATH)),
            isComplete = cursor.getInt(cursor.getColumnIndexOrThrow(COL_CHECKIN_IS_COMPLETE)),
            username = cursor.getString(cursor.getColumnIndexOrThrow(COL_CHECKIN_USERNAME))
        )
    }

    // ================================================================
    //                      tb_collection  CRUD
    // ================================================================

    /**
     * 插入收藏记录
     * @return 新插入行的 id，失败返回 -1
     */
    fun insertCollection(
        newsId: String,
        title: String,
        coverUrl: String? = null,
        content: String? = null,
        collectTime: String
    ): Long {
        val values = ContentValues().apply {
            put(COL_COLLECTION_NEWS_ID, newsId)
            put(COL_COLLECTION_TITLE, title)
            put(COL_COLLECTION_COVER_URL, coverUrl)
            put(COL_COLLECTION_CONTENT, content)
            put(COL_COLLECTION_COLLECT_TIME, collectTime)
        }
        return writableDatabase.insert(TABLE_COLLECTION, null, values)
    }

    /** 查询全部收藏记录（按收藏时间倒序） */
    fun queryAllCollections(): List<CollectionRecord> {
        val list = mutableListOf<CollectionRecord>()
        val cursor: Cursor = readableDatabase.query(
            TABLE_COLLECTION, null, null, null, null, null,
            "$COL_COLLECTION_COLLECT_TIME DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToCollection(it))
            }
        }
        return list
    }

    /** 根据 id 查询单条收藏记录，未找到返回 null */
    fun queryCollectionById(id: Long): CollectionRecord? {
        val cursor: Cursor = readableDatabase.query(
            TABLE_COLLECTION,
            null,
            "$COL_COLLECTION_ID = ?",
            arrayOf(id.toString()),
            null, null, null
        )
        return cursor.use {
            if (it.moveToFirst()) cursorToCollection(it) else null
        }
    }

    /**
     * 更新收藏记录
     * @return 受影响的行数
     */
    fun updateCollection(
        id: Long,
        title: String? = null,
        coverUrl: String? = null,
        content: String? = null
    ): Int {
        val values = ContentValues()
        title?.let { values.put(COL_COLLECTION_TITLE, it) }
        coverUrl?.let { values.put(COL_COLLECTION_COVER_URL, it) }
        content?.let { values.put(COL_COLLECTION_CONTENT, it) }
        return writableDatabase.update(
            TABLE_COLLECTION, values,
            "$COL_COLLECTION_ID = ?", arrayOf(id.toString())
        )
    }

    /** 删除收藏记录 */
    fun deleteCollection(id: Long): Int {
        return writableDatabase.delete(
            TABLE_COLLECTION,
            "$COL_COLLECTION_ID = ?",
            arrayOf(id.toString())
        )
    }

    /** 将 Cursor 转为 CollectionRecord */
    @SuppressLint("Range")
    private fun cursorToCollection(cursor: Cursor): CollectionRecord {
        return CollectionRecord(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_COLLECTION_ID)),
            newsId = cursor.getString(cursor.getColumnIndexOrThrow(COL_COLLECTION_NEWS_ID)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(COL_COLLECTION_TITLE)),
            coverUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_COLLECTION_COVER_URL)),
            content = cursor.getString(cursor.getColumnIndexOrThrow(COL_COLLECTION_CONTENT)),
            collectTime = cursor.getString(cursor.getColumnIndexOrThrow(COL_COLLECTION_COLLECT_TIME))
        )
    }

    // ================================================================
    //                         数据类
    // ================================================================

    /** 打卡记录 */
    data class CheckinRecord(
        val id: Long,
        val type: String,
        val time: String,
        val remark: String? = null,
        val imagePath: String? = null,
        val isComplete: Int = 0,
        val username: String = ""
    )

    /** 收藏记录 */
    data class CollectionRecord(
        val id: Long,
        val newsId: String,
        val title: String,
        val coverUrl: String? = null,
        val content: String? = null,
        val collectTime: String
    )
}
