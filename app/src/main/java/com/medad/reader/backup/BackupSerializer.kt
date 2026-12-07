package com.medad.reader.backup

import com.medad.reader.data.AppSettings
import com.medad.reader.data.SortOrder
import com.medad.reader.data.ThemeMode
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Versioned JSON backup format.
 *
 * ```
 * { "format": "medad-backup", "version": 1, "createdAt": <ms>,
 *   "settings": { theme, keepScreenOn, invertByDefault, gridView, sort, textSize },
 *   "documents": [ { uri, name, format, sizeBytes, ..., bookmarks[], notes[], highlights[] } ] }
 * ```
 * Original document files are never part of a backup.
 */
object BackupSerializer {
    const val FORMAT = "medad-backup"
    const val CURRENT_VERSION = 1

    fun toJson(data: BackupData): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", CURRENT_VERSION)
        root.put("createdAt", data.createdAt)
        root.put(
            "settings",
            JSONObject()
                .put("theme", data.settings.theme.name)
                .put("keepScreenOn", data.settings.keepScreenOn)
                .put("invertByDefault", data.settings.invertByDefault)
                .put("gridView", data.settings.gridView)
                .put("sort", data.settings.sort.name)
                .put("textSize", data.settings.textSize),
        )
        val docs = JSONArray()
        for (d in data.documents) {
            val o = JSONObject()
                .put("uri", d.uri).put("name", d.name).put("format", d.format).put("sizeBytes", d.sizeBytes)
                .put("importedAt", d.importedAt).put("lastOpenedAt", d.lastOpenedAt)
                .put("isFavorite", d.isFavorite).put("isPinned", d.isPinned)
                .put("lastPosition", d.lastPosition).put("totalPositions", d.totalPositions)
                .put("invertMode", d.invertMode).put("autoScrollSeconds", d.autoScrollSeconds)
            o.put("bookmarks", JSONArray().also { arr ->
                d.bookmarks.forEach { arr.put(JSONObject().put("position", it.position).put("createdAt", it.createdAt)) }
            })
            o.put("notes", JSONArray().also { arr ->
                d.notes.forEach {
                    arr.put(
                        JSONObject().put("position", it.position).put("text", it.text)
                            .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt),
                    )
                }
            })
            o.put("highlights", JSONArray().also { arr ->
                d.highlights.forEach {
                    arr.put(
                        JSONObject().put("position", it.position).put("colorIndex", it.colorIndex)
                            .put("snippet", it.snippet).put("createdAt", it.createdAt),
                    )
                }
            })
            docs.put(o)
        }
        root.put("documents", docs)
        return root.toString(2)
    }

    /** @throws BackupException if the text is not a valid, compatible MEDAD backup. */
    fun fromJson(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupException(BackupException.Reason.NOT_JSON, e.message)
        }
        if (root.optString("format") != FORMAT) throw BackupException(BackupException.Reason.WRONG_FORMAT)
        val version = root.optInt("version", -1)
        if (version < 1 || version > CURRENT_VERSION) {
            throw BackupException(BackupException.Reason.UNSUPPORTED_VERSION, "version=$version")
        }
        try {
            val s = root.getJSONObject("settings")
            val defaults = AppSettings()
            val settings = AppSettings(
                theme = ThemeMode.values().firstOrNull { it.name == s.optString("theme") } ?: defaults.theme,
                keepScreenOn = s.optBoolean("keepScreenOn", defaults.keepScreenOn),
                invertByDefault = s.optBoolean("invertByDefault", defaults.invertByDefault),
                gridView = s.optBoolean("gridView", defaults.gridView),
                sort = SortOrder.values().firstOrNull { it.name == s.optString("sort") } ?: defaults.sort,
                textSize = s.optInt("textSize", defaults.textSize)
                    .coerceIn(AppSettings.MIN_TEXT_SIZE, AppSettings.MAX_TEXT_SIZE),
            )
            val arr = root.getJSONArray("documents")
            val docs = ArrayList<BackupDocument>(arr.length())
            for (i in 0 until arr.length()) docs.add(parseDocument(arr.getJSONObject(i)))
            return BackupData(version, root.optLong("createdAt", 0L), settings, docs)
        } catch (e: JSONException) {
            throw BackupException(BackupException.Reason.CORRUPT, e.message)
        }
    }

    private fun parseDocument(o: JSONObject): BackupDocument {
        val bookmarks = o.optJSONArray("bookmarks").mapObjects { BackupBookmark(it.getInt("position"), it.optLong("createdAt")) }
        val notes = o.optJSONArray("notes").mapObjects {
            BackupNote(it.getInt("position"), it.getString("text"), it.optLong("createdAt"), it.optLong("updatedAt"))
        }
        val highlights = o.optJSONArray("highlights").mapObjects {
            BackupHighlight(it.getInt("position"), it.getInt("colorIndex"), it.optString("snippet"), it.optLong("createdAt"))
        }
        return BackupDocument(
            uri = o.getString("uri"),
            name = o.getString("name"),
            format = o.getString("format"),
            sizeBytes = o.optLong("sizeBytes"),
            importedAt = o.optLong("importedAt"),
            lastOpenedAt = o.optLong("lastOpenedAt"),
            isFavorite = o.optBoolean("isFavorite"),
            isPinned = o.optBoolean("isPinned"),
            lastPosition = o.optInt("lastPosition"),
            totalPositions = o.optInt("totalPositions"),
            invertMode = o.optInt("invertMode", -1),
            autoScrollSeconds = o.optInt("autoScrollSeconds", 60),
            bookmarks = bookmarks,
            notes = notes,
            highlights = highlights,
        )
    }

    private fun <T> JSONArray?.mapObjects(block: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val out = ArrayList<T>(length())
        for (i in 0 until length()) out.add(block(getJSONObject(i)))
        return out
    }
}
