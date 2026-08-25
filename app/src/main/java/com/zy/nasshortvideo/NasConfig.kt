package com.zy.nasshortvideo

import android.content.Context
import android.content.SharedPreferences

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
    val showImages: Boolean = false // 是否显示图片
) {
    val isComplete: Boolean
        get() = if (sourceType == "local") localTreeUri.isNotBlank()
        else host.isNotBlank() && share.isNotBlank()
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

    fun load(context: Context): NasConfig {
        val sp: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return NasConfig(
            host = sp.getString(K_HOST, "") ?: "",
            port = sp.getInt(K_PORT, 445),
            share = sp.getString(K_SHARE, "") ?: "",
            path = sp.getString(K_PATH, "") ?: "",
            username = sp.getString(K_USER, "guest") ?: "guest",
            password = sp.getString(K_PASS, "") ?: "",
            domain = sp.getString(K_DOMAIN, "") ?: "",
            randomMode = sp.getBoolean(K_RANDOM, false),
            sourceType = sp.getString(K_SOURCE, "smb") ?: "smb",
            localTreeUri = sp.getString(K_TREE_URI, "") ?: "",
            localDisplayPath = sp.getString(K_LOCAL_PATH, "") ?: "",
            showImages = sp.getBoolean(K_SHOW_IMAGES, false)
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
            .putString(K_PASS, c.password)
            .putString(K_DOMAIN, c.domain.trim())
            .putBoolean(K_RANDOM, c.randomMode)
            .putString(K_SOURCE, c.sourceType)
            .putString(K_TREE_URI, c.localTreeUri)
            .putString(K_LOCAL_PATH, c.localDisplayPath)
            .putBoolean(K_SHOW_IMAGES, c.showImages)
            .apply()
    }
}
