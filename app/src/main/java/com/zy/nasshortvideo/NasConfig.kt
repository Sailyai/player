package com.zy.nasshortvideo

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * NAS 连接配置
 */
data class NasConfig(
    val host: String = "",          // NAS IP 或主机名
    val port: Int = 445,            // SMB 端口
    val share: String = "",         // 共享名，如 "media"
    val path: String = "",          // 目录路径，如 "videos"（相对于共享根）
    val username: String = "guest", // 用户名
    val password: String = "",      // 密码
    val domain: String = "",        // 域，一般留空
    val randomMode: Boolean = false, // true=随机播放 false=顺序播放
    val sourceType: String = "smb", // "smb"=SMB远程 "local"=本机文件夹
    val localTreeUri: String = "",  // 本机文件夹的 SAF tree Uri
    val localDisplayPath: String = "", // 本机文件夹显示名
    val showImages: Boolean = false, // 是否显示图片
    val showVideos: Boolean = true,  // 是否显示视频（关掉+开图片=只检索图片）
    val recursive: Boolean = false,  // true=包含子文件夹中的文件
    val defaultMuted: Boolean = false // 默认静音开关
) {
    val isComplete: Boolean
        get() = if (sourceType == "local") localTreeUri.isNotBlank()
        else host.isNotBlank() && share.isNotBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("host", host)
        put("port", port)
        put("share", share)
        put("path", path)
        put("username", username)
        // 密码落盘前加密（内存中的 NasConfig.password 始终是明文）
        put("password", SecretCipher.encrypt(password))
        put("domain", domain)
        put("randomMode", randomMode)
        put("sourceType", sourceType)
        put("localTreeUri", localTreeUri)
        put("localDisplayPath", localDisplayPath)
        put("showImages", showImages)
        put("showVideos", showVideos)
        put("recursive", recursive)
        put("defaultMuted", defaultMuted)
    }

    fun getDisplayName(): String {
        return if (sourceType == "local") {
            if (localDisplayPath.isNotBlank()) "本地: $localDisplayPath"
            else "本地文件夹"
        } else {
            val hostPart = if (host.isNotBlank()) host else "(未填写)"
            val sharePart = if (share.isNotBlank()) share else ""
            "SMB: $hostPart${if(sharePart.isNotBlank()) "/$sharePart" else ""}"
        }
    }

    companion object {
        fun fromJson(json: JSONObject): NasConfig = NasConfig(
            host = json.optString("host", ""),
            port = json.optInt("port", 445),
            share = json.optString("share", ""),
            path = json.optString("path", ""),
            username = json.optString("username", "guest"),
            // 兼容旧版明文；密文损坏（换机/密钥失效）时取空，让用户重新输入
            password = SecretCipher.decryptOrNull(json.optString("password", "")) ?: "",
            domain = json.optString("domain", ""),
            randomMode = json.optBoolean("randomMode", false),
            sourceType = json.optString("sourceType", "smb"),
            localTreeUri = json.optString("localTreeUri", ""),
            localDisplayPath = json.optString("localDisplayPath", ""),
            showImages = json.optBoolean("showImages", false),
            showVideos = json.optBoolean("showVideos", true),
            recursive = json.optBoolean("recursive", false),
            defaultMuted = json.optBoolean("defaultMuted", false)
        )
    }
}

object ConfigStore {
    private const val PREFS = "nas_config"
    private const val K_HOST = "host"
    private const val K_PORT = "port"
    private const val K_SHARE = "share"
    private const val K_PATH = "path"
    private const val K_USER = "username"
    private const val K_PASS = "password"
    private const val K_DOMAIN = "domain"
    private const val K_RANDOM = "random"
    private const val K_SOURCE = "sourceType"
    private const val K_TREE_URI = "localTreeUri"
    private const val K_LOCAL_PATH = "localDisplayPath"
    private const val K_SHOW_IMAGES = "showImages"
    private const val K_SHOW_VIDEOS = "showVideos"
    private const val K_RECURSIVE = "recursive"
    private const val K_DEFAULT_MUTED = "defaultMuted"

    fun load(context: Context): NasConfig {
        val sp: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return NasConfig(
            host = sp.getString(K_HOST, "") ?: "",
            port = sp.getInt(K_PORT, 445),
            share = sp.getString(K_SHARE, "") ?: "",
            path = sp.getString(K_PATH, "") ?: "",
            username = sp.getString(K_USER, "guest") ?: "guest",
            // 存量明文自动兼容；密文无法解密（换机 / 密钥被清除）时回退空串
            password = SecretCipher.decryptOrNull(sp.getString(K_PASS, "") ?: "") ?: "",
            domain = sp.getString(K_DOMAIN, "") ?: "",
            randomMode = sp.getBoolean(K_RANDOM, false),
            sourceType = sp.getString(K_SOURCE, "smb") ?: "smb",
            localTreeUri = sp.getString(K_TREE_URI, "") ?: "",
            localDisplayPath = sp.getString(K_LOCAL_PATH, "") ?: "",
            showImages = sp.getBoolean(K_SHOW_IMAGES, false),
            showVideos = sp.getBoolean(K_SHOW_VIDEOS, true),
            recursive = sp.getBoolean(K_RECURSIVE, false),
            defaultMuted = sp.getBoolean(K_DEFAULT_MUTED, false)
        )
    }

    fun save(context: Context, c: NasConfig) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(K_HOST, c.host.trim())
            .putInt(K_PORT, c.port)
            .putString(K_SHARE, c.share.trim())
            .putString(K_PATH, c.path.trim().trimStart('/'))
            .putString(K_USER, c.username.trim())
            // 密码加密后落盘（KeyStore AES-GCM），避免明文存在 SharedPreferences 里
            .putString(K_PASS, SecretCipher.encrypt(c.password))
            .putString(K_DOMAIN, c.domain.trim())
            .putBoolean(K_RANDOM, c.randomMode)
            .putString(K_SOURCE, c.sourceType)
            .putString(K_TREE_URI, c.localTreeUri)
            .putString(K_LOCAL_PATH, c.localDisplayPath)
            .putBoolean(K_SHOW_IMAGES, c.showImages)
            .putBoolean(K_SHOW_VIDEOS, c.showVideos)
            .putBoolean(K_RECURSIVE, c.recursive)
            .putBoolean(K_DEFAULT_MUTED, c.defaultMuted)
            .apply()
    }
}

// 已保存的配置条目（带ID和名称）
data class SavedConfigEntry(
    val id: String,
    val name: String,
    val config: NasConfig
)

object SavedConfigsStore {
    private const val PREFS = "saved_smb_configs"
    private const val K_LIST = "configs_list"

    fun loadAll(context: Context): List<SavedConfigEntry> {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val jsonStr = sp.getString(K_LIST, null) ?: return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SavedConfigEntry(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    config = NasConfig.fromJson(obj.getJSONObject("config"))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, name: String, config: NasConfig): SavedConfigEntry {
        val list = loadAll(context).toMutableList()
        val entry = SavedConfigEntry(id = UUID.randomUUID().toString(), name = name, config = config)
        list.add(entry)
        writeList(context, list)
        return entry
    }

    fun update(context: Context, id: String, name: String, config: NasConfig): Boolean {
        val list = loadAll(context).toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return false
        list[idx] = SavedConfigEntry(id = id, name = name, config = config)
        writeList(context, list)
        return true
    }

    fun delete(context: Context, id: String): Boolean {
        val list = loadAll(context).toMutableList()
        val removed = list.removeAll { it.id == id }
        if (removed) writeList(context, list)
        return removed
    }

    private fun writeList(context: Context, list: List<SavedConfigEntry>) {
        val arr = JSONArray()
        for (entry in list) {
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("name", entry.name)
                put("config", entry.config.toJson())
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(K_LIST, arr.toString())
            .apply()
    }
}
