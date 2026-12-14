package com.zy.nasshortvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 目录树的一个节点。层级关系通过缩进 + 结构本身表达。
 * 定义在 DirTreeBuilder 内以便单元测试直接验证构建逻辑。
 */
private typealias DirNode = DirTreeBuilder.Node

/**
 * 目录结构面板（底部上滑）。
 *
 * 树形结构：从共享根出发，沿"当前视频所在目录"这一支逐层向下，
 * 每一层列出该层的全部兄弟目录，缩进一级，因此父子关系一眼可见。
 * 非当前支的目录只列一层，不向下展开，避免整棵树铺开。
 *
 * 配色完全取自 LocalConfigColors（与设置页同一套），不写死暗色。
 */
@Composable
fun DirTreeSheet(
    videoName: String,
    videoPath: String,
    currentDir: String,
    playScope: String,
    recursive: Boolean,
    treeVersion: Int,
    childDirsOf: (String) -> List<String>,
    countInScope: (String) -> Int,
    countDirect: (String) -> Int,
    filesInDir: (String) -> List<com.zy.nasshortvideo.smb.NasFile>,
    currentFilePath: String,
    onSelect: (String) -> Unit,
    onPlayFile: (com.zy.nasshortvideo.smb.NasFile) -> Unit,
    onDismiss: () -> Unit
) {
    // 必须显式包裹主题：播放页本身没有提供 LocalConfigColors，
    // 否则这里会拿到 staticCompositionLocalOf 的默认值（恒为暗色），
    // 导致设置页切成日间后目录面板仍是暗的。
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDark = isDarkTheme(context)
    val colors = if (isDark) DarkColors else LightColors

    // 面板视图：目录树 / 当前目录的文件列表
    var showFiles by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDark) Color(0x99000000) else Color(0x66000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .background(colors.bg, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 12.dp)
        ) {
            // 拖拽指示条
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .background(colors.border, RoundedCornerShape(2.dp))
                    .align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "播放范围",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "关闭",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 当前视频位置
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.fieldBg, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text("当前文件", color = colors.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    videoPath.ifBlank { videoName },
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            // 视图切换：目录树 / 文件列表
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetTab("目录", !showFiles, colors) { showFiles = false }
                SheetTab("文件", showFiles, colors) { showFiles = true }
            }

            Spacer(Modifier.height(8.dp))

            if (showFiles) {
                // ===== 文件列表：像文件管理器一样列出当前目录下的文件，点击即播放 =====
                val fileList = remember(currentDir, treeVersion) { filesInDir(currentDir) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (fileList.isEmpty()) {
                        Text(
                            "此文件夹下没有媒体文件",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 16.dp, horizontal = 4.dp)
                        )
                    }
                    for (f in fileList) {
                        FileRow(
                            name = f.name,
                            isPlaying = f.path == currentFilePath,
                            colors = colors,
                            onClick = { onPlayFile(f) }
                        )
                    }
                }
            } else {
                val dirs = remember(currentDir, playScope, recursive, treeVersion) {
                    buildDirTree(
                        currentDir = currentDir,
                        playScope = playScope,
                        recursive = recursive,
                        childDirsOf = childDirsOf,
                        countInScope = countInScope,
                        countDirect = countDirect
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (node in dirs) {
                        DirTreeRow(node, colors, onSelect)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    showFiles -> "点击文件名直接跳转播放该文件"
                    recursive -> "数字为该目录（含子目录）的媒体数，点击切换播放范围"
                    else -> "未开启「包含子文件夹」，只统计直属文件；灰色「无」的目录切换后没有文件"
                },
                color = colors.textHint,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

/** 视图切换标签 */
@Composable
private fun SheetTab(
    text: String,
    active: Boolean,
    colors: ConfigColors,
    onClick: () -> Unit
) {
    Text(
        text,
        color = if (active) colors.textPrimary else colors.textSecondary,
        fontSize = 14.sp,
        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
        modifier = Modifier
            .background(
                if (active) Accent.copy(alpha = 0.18f) else Color.Transparent,
                RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

/** 文件行：点击直接播放该文件 */
@Composable
private fun FileRow(
    name: String,
    isPlaying: Boolean,
    colors: ConfigColors,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isPlaying) Accent.copy(alpha = 0.18f) else Color.Transparent,
                RoundedCornerShape(8.dp)
            )
            .clickable(enabled = !isPlaying) { onClick() }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = if (isPlaying) Accent else colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            name,
            color = colors.textPrimary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isPlaying) {
            Text(
                "播放中",
                color = Accent,
                fontSize = 11.sp,
                modifier = Modifier
                    .background(Accent.copy(alpha = 0.16f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}

/** 单行目录：缩进 + 图标 + 名称 + 数量 */
@Composable
private fun DirTreeRow(
    node: DirNode,
    colors: ConfigColors,
    onSelect: (String) -> Unit
) {
    val indent = indentFor(node.depth)
    // 空目录不可切换：切过去播放列表会变空
    val selectable = !node.isCurrentScope && node.count > 0
    val empty = node.count == 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (node.isCurrentScope) Accent.copy(alpha = 0.18f) else Color.Transparent,
                RoundedCornerShape(8.dp)
            )
            .clickable(enabled = selectable) { onSelect(node.path) }
            .padding(start = indent + 6.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 层级引导线：非根节点一条竖线，配合缩进表达父子关系
        if (node.depth > 0) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(colors.border)
            )
            Spacer(Modifier.width(7.dp))
        }

        // 图标规则统一：当前播放范围 = 打开态，其余一律闭合态。
        // 不再用"是否含子目录/是否当前视频目录"等条件混用，避免看起来随机。
        Icon(
            if (node.isCurrentScope) Icons.Filled.FolderOpen else Icons.Filled.Folder,
            contentDescription = null,
            tint = when {
                node.isCurrentScope -> Accent
                empty -> colors.textHint
                else -> colors.textSecondary
            },
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(8.dp))

        Text(
            node.label,
            color = when {
                node.isCurrentScope -> colors.textPrimary
                empty -> colors.textHint
                else -> colors.textPrimary
            },
            fontSize = 15.sp,
            fontWeight = if (node.isCurrentScope) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (node.isVideoDir) {
            Text(
                "此文件",
                color = Accent,
                fontSize = 11.sp,
                modifier = Modifier
                    .background(Accent.copy(alpha = 0.16f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
            Spacer(Modifier.width(6.dp))
        }

        Text(
            if (empty) "无" else "${node.count} 个",
            color = when {
                node.isCurrentScope -> Accent
                empty -> colors.textHint
                else -> colors.textSecondary
            },
            fontSize = 12.sp
        )
    }
}

/**
 * 缩进节流：前 3 层每层 14dp（层级清晰），之后每层 7dp。
 * 用户目录一般 3 层、极限 5 层，实际不会触发节流分支。
 */
private fun indentFor(depth: Int): androidx.compose.ui.unit.Dp = when {
    depth <= 0 -> 0.dp
    depth <= 3 -> (depth * 14).dp
    else -> (42 + (depth - 3) * 7).dp
}

/**
 * 构建树形目录节点列表（父节点在前，子节点紧随其后并缩进一级）。
 *
 * 关键：只对"当前视频所在目录"这一支向下展开。非当前支的目录列出自身后立即返回，
 * 不再递归——否则会遍历整棵目录树，深层嵌套时导致栈溢出、大目录时直接卡死主线程。
 */
private fun buildDirTree(
    currentDir: String,
    playScope: String,
    recursive: Boolean,
    childDirsOf: (String) -> List<String>,
    countInScope: (String) -> Int,
    countDirect: (String) -> Int
): List<DirNode> = DirTreeBuilder.build(
    currentDir, playScope, recursive, childDirsOf, countInScope, countDirect
)

/**
 * 目录树构建逻辑（纯函数，抽出来以便单元测试）。
 * 不依赖 Android 框架，可在 JVM 上直接验证。
 */
internal object DirTreeBuilder {

    data class Node(
        val path: String,
        val label: String,
        val depth: Int,
        val count: Int,
        val isCurrentScope: Boolean,
        val isVideoDir: Boolean
    )

    fun build(
        currentDir: String,
        playScope: String,
        recursive: Boolean,
        childDirsOf: (String) -> List<String>,
        countInScope: (String) -> Int,
        countDirect: (String) -> Int
    ): List<Node> {
        val out = ArrayList<Node>()
        val countOf = { dir: String -> if (recursive) countInScope(dir) else countDirect(dir) }

        fun node(dir: String, depth: Int) = Node(
            path = dir,
            label = if (dir.isEmpty()) "共享根目录" else dir.substringAfterLast('/'),
            depth = depth,
            count = countOf(dir),
            isCurrentScope = playScope == dir,
            isVideoDir = currentDir == dir
        )

        val parts = if (currentDir.isEmpty()) emptyList() else currentDir.split('/')
        val chain = parts.indices.map { parts.take(it + 1).joinToString("/") }.toSet()

        out.add(node("", 0))

        fun expand(dir: String, depth: Int) {
            for (child in childDirsOf(dir)) {
                val childPath = if (dir.isEmpty()) child else "$dir/$child"
                out.add(node(childPath, depth))
                if (childPath in chain) expand(childPath, depth + 1)
                if (out.size > 500) return
            }
        }

        expand("", 1)
        return out
    }
}
