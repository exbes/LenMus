package com.lenmus.player.data

import com.lenmus.player.tr

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.lenmus.player.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** User-chosen document. No audio or absolute storage paths are copied. */
internal class LibraryBackup(private val context: Context, private val db: LenMusDatabase) {
    private val songs = db.libraryDao()
    private val lists = db.playlistDao()
    private val smart = db.smartPlaylistDao()
    private fun key(t: Track) = "${t.folderPath}/${t.fileName}|${t.sizeBytes}"

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val root = JSONObject().put("lenmus", 1)
        db.withTransaction {
            val files = songs.getAll().associateBy { it.id }
            root.put("favorites", JSONArray(files.values.filter { it.favorite }.map(::key)))
            val normal = JSONArray()
            for (p in lists.observePlaylists().first()) {
                val order = lists.getEntries(p.id).sortedBy { it.position }.mapNotNull { files[it.trackId]?.let(::key) }
                normal.put(JSONObject().put("name", p.name).put("songs", JSONArray(order)))
            }
            root.put("playlists", normal)
            val rules = JSONArray()
            for ((p, entries) in smart.observeWithRules().first()) {
                val spec = JSONArray()
                entries.sortedBy { it.position }.forEach { spec.put(JSONArray(listOf(it.field, it.op, it.value))) }
                rules.put(JSONObject().put("name", p.name).put("all", p.matchAll).put("sort", p.sortBy)
                    .put("limit", p.limit).put("rules", spec))
            }
            root.put("smart", rules)
        }
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(root.toString()) }
        tr("Копия сохранена")
    }

    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        val data = requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { reader ->
            val block = CharArray(8192)
            buildString {
                while (true) {
                    val count = reader.read(block)
                    if (count < 0) break
                    require(length + count <= 16_000_000)
                    append(block, 0, count)
                }
            }
        }
        val root = JSONObject(data)
        require(root.getInt("lenmus") == 1)
        db.withTransaction {
            val files = songs.getAll().groupBy(::key)
            val missing = hashSetOf<String>()
            fun ids(a: JSONArray) = (0 until a.length()).mapNotNull {
                val k = a.getString(it)
                val match = files[k]?.singleOrNull()
                if (match == null) missing.add(k)
                match?.id
            }.distinct()
            val favorites = ids(root.getJSONArray("favorites"))
            favorites.forEach { songs.setFavorite(it, true) }
            val normal = root.getJSONArray("playlists")
            val existing = lists.observePlaylists().first().associateBy { it.name }
            var added = 0
            for (i in 0 until normal.length()) {
                val p = normal.getJSONObject(i)
                val name = p.getString("name").take(200)
                val order = ids(p.getJSONArray("songs"))
                val old = existing[name]
                if (old != null && lists.getEntries(old.id).sortedBy { it.position }.map { it.trackId } == order) continue
                val id = lists.insertPlaylist(Playlist(name = if (old == null) name else tr("$name · копия", "$name · copy")))
                lists.insertEntries(order.mapIndexed { pos, song -> PlaylistTrack(id, song, pos) })
                added++
            }
            val smartNames = smart.observeWithRules().first().map { it.playlist.name }.toSet()
            val auto = root.getJSONArray("smart")
            for (i in 0 until auto.length()) {
                val p = auto.getJSONObject(i)
                val name = p.getString("name").take(200)
                if (name in smartNames) continue
                val id = smart.insertSmartPlaylist(SmartPlaylist(name = name, matchAll = p.getBoolean("all"),
                    sortBy = p.getString("sort"), limit = p.getInt("limit").coerceAtLeast(0)))
                val a = p.getJSONArray("rules")
                smart.insertRules((0 until a.length()).map { pos ->
                    val rule = a.getJSONArray(pos)
                    SmartRule(playlistId = id, field = rule.getString(0), op = rule.getString(1),
                        value = rule.getString(2), position = pos)
                })
                added++
            }
            tr("Добавлено плейлистов: $added · любимых песен в копии: ${favorites.size} · не найдено: ${missing.size}", "New playlists: $added · favorites: ${favorites.size} · missing: ${missing.size}")
        }
    }
}
