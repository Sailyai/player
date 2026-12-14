package com.zy.nasshortvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding

/** 面板主题色（与播放页保持一致） */
private val PanelAccent = Color(0xFF6C5CE7)
private val PanelBg = Color(0xFF1C1C1E)
private val PanelRowBg = Color(0xFF252527)
private val PanelTextPrimary = Color.White
private val PanelTextSecondary = Color(0xFF8E8E93)

/**
 * 目录树的一行：既有可点击切换的目录节点，也有不可切换的说明行。
 */
private sealed interface DirTreeRow {
    /** 可点击切换的目录 */
    data class Dir(
        val path: String,
        val label: String,
        val depth: Int,
        val count: Int,
        val isCurrent: Boolean,
        /** 该目录是当前视频所在目录的上级链路，还是同级兄弟 */
        val isOnChain: Boolean
    ) : DirTreeRow

    /** 分组小标题 */
    data class Header(val text: String) : DirTreeRow
}

/**
 * 目录结构面板。
 *
 * 展示方式：树形缩进。层级靠左侧缩进 + 竖线表达，兄弟目录与上级链路都列出来，
 * 一眼能看出谁是谁的子目录。缩进按深度递增但做节流——前 3 层每层 12dp，
 * 之后每层 6dp，所以即使目录很深也不会把文件名挤到看不见
 * （用户目录一般 3 层、极限 5 层，实际几乎不会触发节流分支）。
 *
 * @param videoPath 当前视频的完整路径，仅用于顶部展示
 * @param currentDir 当前视频所在目录
 * @param playScope 当前播放范围（可能与 currentDir 不同）
 * @param childDirsOf 查询某目录的直接子目录名
 * @param countInScope 查询某目录范围内媒体数量
 * @param countDirect 查询某目录直属媒体数量
 * @param onSelect 选定某目录作为新的播放范围
 */
@Composable
fun DirTreeDialog(
    videoName: String,
    videoPath: String,
    currentDir: String,
    playScope: String,
    recursive: Boolean,
    showTree: Boolean,
    /** 目录树版本号：扫描增量到达时递增，用于让缓存失效重算 */
    treeVersion: Int,
    childDirsOf: (String) -> List<String>,
    countInScope: (String) -> Int,
    countDirect: (String) -> Int,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PanelBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(14.dp)
                ) {
                    // 标题
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "播放范围",
                            color = PanelTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        TextButton(onClick = onDismiss) {
                            Text("关闭", color = PanelTextSecondary, fontSize = 13.sp)
                        }
                    }

                    // 当前视频完整路径
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelRowBg, RoundedCornerShape(10.dp))
                            .padding(horizontal = 11.dp, vertical = 9.dp)
                    ) {
                        Text(
                            "当前文件",
                            color = PanelTextSecondary,
                            fontSize = 10.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Description,
                                contentDescription = null,
                                tint = PanelAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                videoPath.ifBlank { videoName },
                                color = Color(0xFFCECBF6),
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // 用 remember 缓存目录树结构：PlayerScreen 的重组频率很高
                    // （播放进度每 500ms 刷新），不缓存会导致每次重组都全量遍历目录。
                    // 依赖的那些参数任一变化（切目录、扫描增量、递归开关）才重算。
                    val rows = androidx.compose.runtime.remember(
                        currentDir,
                        playScope,
                        recursive,
                        showTree,
                        treeVersion,
                        countInScope(currentDir),
                        countInScope(playScope)
                    ) {
                        buildDirRows(
                            currentDir = currentDir,
                            playScope = playScope,
                            recursive = recursive,
                            showTree = showTree,
                            childDirsOf = childDirsOf,
                            countInScope = countInScope,
                            countDirect = countDirect
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (row in rows) {
                            when (row) {
                                is DirTreeRow.Header -> {
                                    Text(
                                        row.text,
                                        color = PanelTextSecondary,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(
                                            start = 2.dp,
                                            top = if (row.text.isEmpty()) 0.dp else 6.dp,
                                            bottom = 2.dp
                                        )
                                    )
                                }

                                is DirTreeRow.Dir -> DirRow(row, onSelect)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 单行目录：缩进 + 图标 + 名称 + 数量，当前项高亮 */
@Composable
private fun DirRow(row: DirTreeRow.Dir, onSelect: (String) -> Unit) {
    val indent = indentFor(row.depth)
    val bg = when {
        row.isCurrent -> PanelAccent.copy(alpha = 0.25f)
        else -> PanelRowBg
    }
    // 空目录（0 个媒体）不可选：切过去会让播放列表变空导致播放页无法工作
    val selectable = !row.isCurrent && row.count > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(8.dp))
            .clickable(enabled = selectable) { onSelect(row.path) }
            .padding(start = indent + 9.dp, end = 11.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 层级竖线：深度 > 0 时加一条细竖线强化父子关系
        if (row.depth > 0) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(Color(0xFF3A3A3C))
            )
            Spacer(Modifier.width(7.dp))
        }
        Icon(
            if (row.isCurrent) Icons.Filled.FolderOpen else Icons.Filled.Folder,
            contentDescription = null,
            tint = if (row.isCurrent) PanelAccent else if (row.isOnChain) Color(0xFF8E8E93) else Color(0xFF5F5E5A),
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            row.label,
            color = when {
                row.isCurrent -> PanelTextPrimary
                row.count == 0 -> PanelTextPrimary.copy(alpha = 0.38f)  // 空目录置灰
                else -> PanelTextPrimary.copy(alpha = 0.92f)
            },
            fontSize = 13.sp,
            fontWeight = if (row.isCurrent) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (row.isCurrent) {
            Text(
                "当前",
                color = PanelAccent,
                fontSize = 9.sp,
                modifier = Modifier
                    .background(PanelAccent.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            if (row.count == 0) "无媒体" else "${row.count} 个",
            color = when {
                row.isCurrent -> PanelAccent
                row.count == 0 -> PanelTextPrimary.copy(alpha = 0.3f)
                else -> PanelTextSecondary
            },
            fontSize = 11.sp
        )
    }
}

/**
 * 缩进节流：前 3 层每层 12dp（保证层级可读），之后每层 6dp（防止深层把内容挤没）。
 */
private fun indentFor(depth: Int): androidx.compose.ui.unit.Dp = when {
    depth <= 0 -> 0.dp
    depth <= 3 -> (depth * 12).dp
    else -> (36 + (depth - 3) * 6).dp
}

/**
 * 构建目录树的行列表。
 *
 * 结构设计：
 * 1. 先列「向上」——从当前目录逐级回到共享根，这是最常用的操作；
 * 2. 再列「子文件夹」——当前目录下的直接子目录；
 * 3. 若扫描已完成（showTree=true），额外展开当前目录的兄弟目录，方便横向跳转。
 *
 * 扫描未完成时（showTree=false）只展示链路 + 已知子目录，避免出现残缺的树。
 */
private fun buildDirRows(
    currentDir: String,
    playScope: String,
    recursive: Boolean,
    showTree: Boolean,
    childDirsOf: (String) -> List<String>,
    countInScope: (String) -> Int,
    countDirect: (String) -> Int
): List<DirTreeRow> {
    val rows = ArrayList<DirTreeRow>()

    // 目录路径拆段：如 "2024/夏天" -> ["2024", "2024/夏天"]
    val parts = if (currentDir.isEmpty()) emptyList() else currentDir.split('/')
    val chain = parts.indices.map { parts.take(it + 1).joinToString("/") }

    // ===== 当前目录本身 =====
    rows.add(
        DirTreeRow.Dir(
            path = currentDir,
            label = if (currentDir.isEmpty()) "共享根目录" else parts.last(),
            depth = 0,
            count = if (recursive) countInScope(currentDir) else countDirect(currentDir),
            isCurrent = playScope == currentDir,
            isOnChain = true
        )
    )

    // ===== 子文件夹（当前目录的直接子目录，缩进一级） =====
    val children = childDirsOf(currentDir)
    if (children.isNotEmpty()) {
        for (child in children) {
            val childPath = if (currentDir.isEmpty()) child else "$currentDir/$child"
            rows.add(
                DirTreeRow.Dir(
                    path = childPath,
                    label = child,
                    depth = 1,
                    count = if (recursive) countInScope(childPath) else countDirect(childPath),
                    isCurrent = playScope == childPath,
                    isOnChain = false
                )
            )
        }
    }

    // ===== 上级目录（逐级往上，深度递减，形成向左收拢的树形） =====
    if (chain.isNotEmpty()) {
        rows.add(DirTreeRow.Header("上级"))
        // 从最上级往下写，缩进与实际层级一致，视觉上是自根向下的树
        for (i in chain.indices.reversed()) {
            val path = chain[i]
            val label = if (path.isEmpty()) "共享根目录" else path.substringAfterLast('/')
            rows.add(
                DirTreeRow.Dir(
                    path = path,
                    label = label,
                    depth = i,
                    count = if (recursive) countInScope(path) else countDirect(path),
                    isCurrent = playScope == path,
                    isOnChain = true
                )
            )
        }
        // 共享根
        rows.add(
            DirTreeRow.Dir(
                path = "",
                label = "共享根目录",
                depth = 0,
                count = if (recursive) countInScope("") else countDirect(""),
                isCurrent = playScope.isEmpty(),
                isOnChain = true
            )
        )
    }

    // ===== 兄弟目录（横向跳转；仅在扫描已完成时展示，避免结构残缺） =====
    if (showTree && chain.isNotEmpty()) {
        val parentDir = currentDir.substringBeforeLast('/', "")
        val siblings = childDirsOf(parentDir).filter { it != currentDir.substringAfterLast('/') }
        if (siblings.isNotEmpty()) {
            rows.add(DirTreeRow.Header("同级"))
            for (sib in siblings) {
                val sibPath = if (parentDir.isEmpty()) sib else "$parentDir/$sib"
                rows.add(
                    DirTreeRow.Dir(
                        path = sibPath,
                        label = sib,
                        depth = chain.size,
                        count = if (recursive) countInScope(sibPath) else countDirect(sibPath),
                        isCurrent = playScope == sibPath,
                        isOnChain = false
                    )
                )
            }
        }
    }

    return rows
}
