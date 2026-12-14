package com.zy.nasshortvideo.smb

import com.zy.nasshortvideo.NasConfig

/**
 * 全局 SMB 客户端缓存（按 config 缓存）
 *
 * 目的：tryAutoPlay 阶段已经建立的 SMB 连接（TCP + 认证 + 共享挂载），
 * 在整个 App 生命周期内复用，避免进入播放页时再重走一次完整握手。
 *
 * 用法：
 * - tryAutoPlay：smbHolder.getOrCreate(config) → 拿到的 client 不断开
 * - 切到播放页：smbHolder.current() 拿到同一个 client 注入 PlaylistManager
 * - 配置变更：getOrCreate(newCfg) 会自动检测 config 变化、关闭旧 client、建新 client
 * - 强制关闭（用户改完设置想重连）：smbHolder.invalidate()
 */
object SmbClientHolder {
    @Volatile private var current: SmbClient? = null
    @Volatile private var currentConfig: NasConfig? = null

    @Synchronized
    fun getOrCreate(config: NasConfig): SmbClient {
        val existing = current
        if (existing != null && currentConfig == config) {
            // config 未变，复用现有连接（连接已断时 SmbClient 内部会自动重连）
            return existing
        }
        // config 变了，关旧建新
        existing?.close()
        val client = SmbClient(config)
        current = client
        currentConfig = config
        return client
    }

    @Synchronized
    fun current(): SmbClient? = current

    @Synchronized
    fun invalidate() {
        current?.close()
        current = null
        currentConfig = null
    }
}
