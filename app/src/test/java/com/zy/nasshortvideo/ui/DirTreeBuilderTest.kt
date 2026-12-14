package com.zy.nasshortvideo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 目录树构建逻辑的单元测试。
 *
 * 这些测试直接验证"从 m1/m2 切到 m3"这类场景下树的结构是否正确，
 * 以及是否会出现无限递归 / 节点爆炸。
 */
class DirTreeBuilderTest {

    /**
     * 模拟目录结构：
     *   (根)
     *   ├─ m1
     *   │   ├─ m2
     *   │   └─ m3
     */
    private val tree: (String) -> List<String> = { dir ->
        when (dir) {
            "" -> listOf("m1")
            "m1" -> listOf("m2", "m3")
            else -> emptyList()
        }
    }

    private val directCount: (String) -> Int = { dir ->
        when (dir) {
            "m1/m2" -> 3
            "m1/m3" -> 5
            else -> 0
        }
    }

    @Test
    fun `当前在 m1m2 时 树应展开 m1 及其下 m2 m3`() {
        val nodes = DirTreeBuilder.build(
            currentDir = "m1/m2",
            playScope = "m1/m2",
            recursive = true,
            childDirsOf = tree,
            countInScope = directCount,
            countDirect = directCount
        )

        val paths = nodes.map { it.path }
        assertEquals(listOf("", "m1", "m1/m2", "m1/m3"), paths)

        // 深度正确：根 0，m1 是 1，m2/m3 是 2
        assertEquals(0, nodes.first { it.path == "" }.depth)
        assertEquals(1, nodes.first { it.path == "m1" }.depth)
        assertEquals(2, nodes.first { it.path == "m1/m2" }.depth)
        assertEquals(2, nodes.first { it.path == "m1/m3" }.depth)

        // 当前范围标记
        assertTrue(nodes.first { it.path == "m1/m2" }.isCurrentScope)
        assertTrue(nodes.first { it.path == "m1/m2" }.isVideoDir)
    }

    @Test
    fun `切到 m1m3 后 m3 才是当前范围`() {
        val nodes = DirTreeBuilder.build(
            currentDir = "m1/m3",
            playScope = "m1/m3",
            recursive = true,
            childDirsOf = tree,
            countInScope = directCount,
            countDirect = directCount
        )

        val m3 = nodes.first { it.path == "m1/m3" }
        assertTrue(m3.isCurrentScope)
        assertTrue(m3.isVideoDir)
        assertEquals(5, m3.count)

        // m2 不再是当前范围
        assertTrue(!nodes.first { it.path == "m1/m2" }.isCurrentScope)
    }

    @Test
    fun `兄弟目录只展开一层 不会无限递归`() {
        // 构造一个很深的目录：d1/d2/d3/.../d100
        val deepChild: (String) -> List<String> = { dir ->
            val depth = if (dir.isEmpty()) 0 else dir.count { it == '/' } + 1
            if (depth >= 100) emptyList() else {
                val name = "d${depth + 1}"
                listOf(name)
            }
        }

        val nodes = DirTreeBuilder.build(
            currentDir = "d1",          // 当前只在第一层
            playScope = "d1",
            recursive = true,
            childDirsOf = deepChild,
            countInScope = { 1 },
            countDirect = { 1 }
        )

        // 只应展开到 d1/d2（因为只有 d1 在 chain 上）
        val paths = nodes.map { it.path }
        assertEquals(listOf("", "d1", "d1/d2"), paths)
    }

    @Test
    fun `节点数量有上限 防止列表爆炸`() {
        // 每层 50 个目录，且当前在很深的位置，模拟极端情况
        val wideChild: (String) -> List<String> = { dir ->
            (1..50).map { "x$it$dir".replace("/", "_") }
        }

        val nodes = DirTreeBuilder.build(
            currentDir = "",
            playScope = "",
            recursive = true,
            childDirsOf = wideChild,
            countInScope = { 1 },
            countDirect = { 1 }
        )

        assertTrue("节点数应受上限保护，实际=${nodes.size}", nodes.size <= 520)
    }

    @Test
    fun `共享根目录的计数不应为 0 只要下面有文件`() {
        // 模拟 inScope 修正后的行为：根包含所有子目录的文件
        val counts = mapOf("" to 8, "m1" to 8, "m1/m2" to 3, "m1/m3" to 5)
        val nodes = DirTreeBuilder.build(
            currentDir = "",
            playScope = "",
            recursive = true,
            childDirsOf = tree,
            countInScope = { counts[it] ?: 0 },
            countDirect = { counts[it] ?: 0 }
        )

        val root = nodes.first { it.path == "" }
        assertEquals(8, root.count)
    }
}
