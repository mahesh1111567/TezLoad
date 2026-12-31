package com.tezload.app.downloader

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class DownloadDatabase(context: Context) : SQLiteOpenHelper(
    context,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_DOWNLOADS (
                id TEXT PRIMARY KEY,
                url TEXT NOT NULL,
                final_url TEXT NOT NULL,
                file_name TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                category TEXT NOT NULL,
                save_path_display TEXT NOT NULL,
                content_uri TEXT,
                total_bytes INTEGER NOT NULL,
                downloaded_bytes INTEGER NOT NULL,
                thread_count INTEGER NOT NULL,
                supports_range INTEGER NOT NULL,
                status TEXT NOT NULL,
                referer TEXT,
                cookie TEXT,
                user_agent TEXT,
                segments_json TEXT NOT NULL,
                error_message TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_DOWNLOADS")
        onCreate(db)
    }

    @Synchronized
    fun upsert(task: DownloadTask) {
        val values = ContentValues().apply {
            put("id", task.id)
            put("url", task.url)
            put("final_url", task.finalUrl)
            put("file_name", task.fileName)
            put("mime_type", task.mimeType)
            put("category", task.category.name)
            put("save_path_display", task.savePathDisplay)
            put("content_uri", task.contentUri)
            put("total_bytes", task.totalBytes)
            put("downloaded_bytes", task.downloadedBytes)
            put("thread_count", task.threadCount)
            put("supports_range", if (task.supportsRange) 1 else 0)
            put("status", task.status.name)
            put("referer", task.referer)
            put("cookie", task.cookie)
            put("user_agent", task.userAgent)
            put("segments_json", segmentsToJson(task.segments))
            put("error_message", task.errorMessage)
            put("created_at", task.createdAt)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_DOWNLOADS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    fun delete(id: String) {
        writableDatabase.delete(TABLE_DOWNLOADS, "id = ?", arrayOf(id))
    }

    @Synchronized
    fun loadAll(): List<DownloadTask> {
        val list = ArrayList<DownloadTask>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_DOWNLOADS ORDER BY created_at DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val rawStatus = runCatching {
                    DownloadStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status")))
                }.getOrDefault(DownloadStatus.PAUSED)

                // Any active state from a previous process launch resumes safely as PAUSED
                val restoredStatus = when (rawStatus) {
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.CONNECTING,
                    DownloadStatus.MERGING,
                    DownloadStatus.QUEUED -> DownloadStatus.PAUSED
                    else -> rawStatus
                }

                val category = runCatching {
                    DownloadCategory.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("category")))
                }.getOrDefault(DownloadCategory.OTHERS)

                val segmentsJson = cursor.getString(cursor.getColumnIndexOrThrow("segments_json"))

                list.add(
                    DownloadTask(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        url = cursor.getString(cursor.getColumnIndexOrThrow("url")),
                        finalUrl = cursor.getString(cursor.getColumnIndexOrThrow("final_url")),
                        fileName = cursor.getString(cursor.getColumnIndexOrThrow("file_name")),
                        mimeType = cursor.getString(cursor.getColumnIndexOrThrow("mime_type")),
                        category = category,
                        savePathDisplay = cursor.getString(cursor.getColumnIndexOrThrow("save_path_display")),
                        contentUri = cursor.getString(cursor.getColumnIndexOrThrow("content_uri")),
                        totalBytes = cursor.getLong(cursor.getColumnIndexOrThrow("total_bytes")),
                        downloadedBytes = cursor.getLong(cursor.getColumnIndexOrThrow("downloaded_bytes")),
                        threadCount = cursor.getInt(cursor.getColumnIndexOrThrow("thread_count")),
                        supportsRange = cursor.getInt(cursor.getColumnIndexOrThrow("supports_range")) == 1,
                        status = restoredStatus,
                        referer = cursor.getString(cursor.getColumnIndexOrThrow("referer")),
                        cookie = cursor.getString(cursor.getColumnIndexOrThrow("cookie")),
                        userAgent = cursor.getString(cursor.getColumnIndexOrThrow("user_agent")),
                        segments = jsonToSegments(segmentsJson),
                        errorMessage = cursor.getString(cursor.getColumnIndexOrThrow("error_message")),
                        createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    private fun segmentsToJson(segments: List<SegmentState>): String {
        val arr = JSONArray()
        segments.forEach { seg ->
            arr.put(JSONObject().apply {
                put("i", seg.index)
                put("s", seg.startByte)
                put("e", seg.endByte)
                put("d", seg.downloadedBytes)
                put("c", seg.completed)
            })
        }
        return arr.toString()
    }

    private fun jsonToSegments(raw: String): List<SegmentState> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    SegmentState(
                        index = obj.getInt("i"),
                        startByte = obj.getLong("s"),
                        endByte = obj.getLong("e"),
                        downloadedBytes = obj.getLong("d"),
                        completed = obj.getBoolean("c")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    companion object {
        private const val DB_NAME = "tezload_downloads.db"
        private const val DB_VERSION = 1
        private const val TABLE_DOWNLOADS = "downloads"
    }
}
