// 最近打开记录：SharedPreferences + org.json，足够用，不引入数据库
package com.pockettab.app.data

import android.content.Context
import org.json.JSONArray

data class RecentItem(val name: String, val uri: String, val time: Long)

class RecentFilesStore(context: Context) {

    private val prefs = context.getSharedPreferences("pockettab", Context.MODE_PRIVATE)

    fun load(): List<RecentItem> {
        val raw = prefs.getString("recent_files", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                RecentItem(
                    name = o.optString("name", "曲谱"),
                    uri = o.optString("uri", ""),
                    time = o.optLong("time", 0L),
                )
            }.filter { it.uri.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** 新增一条记录：按 uri 去重、按时间倒序、最多保留 10 条 */
    fun addRecent(item: RecentItem): List<RecentItem> {
        val merged = (listOf(item) + load()).distinctBy { it.uri }.sortedByDescending { it.time }.take(10)
        save(merged)
        return merged
    }

    fun removeRecent(item: RecentItem): List<RecentItem> {
        val merged = load().filter { it.uri != item.uri }
        save(merged)
        return merged
    }

    private fun save(list: List<RecentItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                org.json.JSONObject()
                    .put("name", it.name)
                    .put("uri", it.uri)
                    .put("time", it.time)
            )
        }
        prefs.edit().putString("recent_files", arr.toString()).apply()
    }
}
