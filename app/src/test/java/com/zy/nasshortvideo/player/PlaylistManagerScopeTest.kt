package com.zy.nasshortvideo.player

import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.smb.NasFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放列表范围切换的单元测试。
 *
 * 重点验证崩溃相关的不变量：**任何时刻可见列表都不能变成空**，
 * 因为播放页 Pager 的 pageCount 依赖它，读到 0 会越界闪退。
 *
 * 注意：这里不触网，只验证内存中的过滤/去重/提交逻辑。
 * 由于 switchScope 对未扫描目录会走网络，这里用 addFiles 预先填充数据，
 * 使其命中"已有数据，无需扫描"的分支。
 */
class PlaylistManagerScopeTest {

    private fun cfg(recursive: Boolean = true) = NasConfig(
        host = "127.0.0.1",
        share = "test",
        path = "m1/m2",
        sourceType = "smb",
        recursive = recursive
    )

    private fun file(dir: String, name: String) = NasFile(
        name = name,
        path = if (dir.isEmpty()) name else "$dir/$name",
        size = 1L,
        isImage = false,
        dir = dir
    )

    @Test
    fun `初始范围等于配置的 path`() {
        val pm = PlaylistManager(cfg())
        assertEquals("m1/m2", pm.currentScope)
    }

    @Test
    fun `同目录文件全部进入可见列表`() {
        val pm = PlaylistManager(cfg())
        pm.addFiles(
            listOf(
                file("m1/m2", "a.mp4"),
                file("m1/m2", "b.mp4"),
                file("m1/m3", "c.mp4")
            )
        )
        assertEquals(2, pm.size)
        assertTrue(pm.files.value.all { it.dir == "m1/m2" })
    }

    @Test
    fun `递归开启时上级范围包含子目录文件`() {
        val pm = PlaylistManager(cfg(recursive = true))
        pm.addFiles(
            listOf(
                file("m1/m2", "a.mp4"),
                file("m1/m3", "c.mp4")
            )
        )
        // 当前 scope 是 m1/m2，只应看到 1 个
        assertEquals(1, pm.size)

        // 切到 m1（上级），递归应看到 2 个
        pm.switchScopeFromCacheForTest("m1")
        assertEquals(2, pm.size)
    }

    @Test
    fun `切换范围不会让可见列表变空`() {
        val pm = PlaylistManager(cfg())
        pm.addFiles(listOf(file("m1/m2", "a.mp4")))

        // 切到一个没有任何文件的目录：必须有防护，不能把列表置空
        pm.switchScopeFromCacheForTest("m1/m3")

        assertTrue(
            "可见列表被置空会导致 Pager 越界闪退",
            pm.files.value.isNotEmpty()
        )
        // 范围应回滚到原来的 m1/m2
        assertEquals("m1/m2", pm.currentScope)
    }

    @Test
    fun `重复追加同一文件不会翻倍`() {
        val pm = PlaylistManager(cfg())
        val f = file("m1/m2", "a.mp4")
        pm.addFiles(listOf(f))
        pm.addFiles(listOf(f))
        pm.addFiles(listOf(f))
        assertEquals(1, pm.size)
    }

    @Test
    fun `根目录包含所有子目录文件`() {
        val pm = PlaylistManager(cfg(recursive = true))
        pm.addFiles(
            listOf(
                file("m1/m2", "a.mp4"),
                file("m1/m3", "c.mp4"),
                file("m1/m2/deep", "d.mp4")
            )
        )
        // 共享根的计数应当是全部文件，不能是 0
        assertEquals(3, pm.countInScope(""))
    }
}
