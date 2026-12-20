package com.example.mycontrol.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class TvType { GOOGLE, SAMSUNG }

data class SavedTv(
    val name: String,
    val ip: String,
    val type: TvType = TvType.GOOGLE,
    val token: String? = null
)

class TvStorage(context: Context) {

    private val prefs = context.getSharedPreferences("mycontrol", Context.MODE_PRIVATE)

    init {
        migrateOldIp()
    }

    private fun migrateOldIp() {
        val oldIp = prefs.getString("tv_ip", null) ?: return
        if (!prefs.contains("tvs")) {
            write(listOf(SavedTv("Minha TV", oldIp)))
            setActive("Minha TV")
        }
        prefs.edit().remove("tv_ip").apply()
    }

    fun getAll(): List<SavedTv> {
        val json = prefs.getString("tvs", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                SavedTv(
                    name = item.getString("name"),
                    ip = item.getString("ip"),
                    type = runCatching { TvType.valueOf(item.optString("type", "GOOGLE")) }
                        .getOrDefault(TvType.GOOGLE),
                    token = item.optString("token", "").ifBlank { null }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun getActive(): SavedTv? {
        val all = getAll()
        val name = prefs.getString("active", null)
        return all.firstOrNull { it.name == name } ?: all.firstOrNull()
    }

    fun save(tv: SavedTv) {
        write(getAll().filterNot { it.name == tv.name } + tv)
        setActive(tv.name)
    }

    fun setActive(name: String) {
        prefs.edit().putString("active", name).apply()
    }

    fun updateIp(name: String, ip: String) {
        write(getAll().map { if (it.name == name) it.copy(ip = ip) else it })
    }

    fun updateToken(name: String, token: String) {
        write(getAll().map { if (it.name == name) it.copy(token = token) else it })
    }

    fun remove(name: String) {
        write(getAll().filterNot { it.name == name })
    }

    private fun write(list: List<SavedTv>) {
        val array = JSONArray()
        list.forEach { tv ->
            val item = JSONObject()
                .put("name", tv.name)
                .put("ip", tv.ip)
                .put("type", tv.type.name)
            tv.token?.let { item.put("token", it) }
            array.put(item)
        }
        prefs.edit().putString("tvs", array.toString()).apply()
    }
}