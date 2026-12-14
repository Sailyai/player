package com.zy.nasshortvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 目录树的一个节点。层级关系完全通过树结构表达，不靠平铺列表。
 */
private data class DirNode(
    val path: String,
    val label: String,
    val depth: Int,
    val count: Int,
    val isCurrentScope: Boolean,
    val isVideoDir: Boolean,
    /** 是否为当前视频所在的祖先链路（用不同图标强调"你在这一支上"） */
    val onActiveChain: Boolean,
    val hasChildren: Boolean
)

/**
 * 目录结构面板（底部上滑）。
 *
 * 采用树形缩进表达层级：从共享根出发，逐层展开当前视频所在的那一支，
 * 每一层同时列出该层的兄弟目录，所以能一眼看出"谁是谁的子目录"，
 * 也能横向跳到相邻文件夹。
 *
 * 弹窗从屏幕底部升起、紧贴底边；配色跟随设置页的日间/夜间模式，
 * 不写死暗色。
 */
@Composable
fun DirTreeSheet(
    videoName: String,
    videoPath: String,
    currentDir: String,
    playScope: String,
    recursive: Boolean,
    showTree: Boolean,
    treeVersion: Int,
    childDirsOf: (String) -> List<String>,
    countInScope: (String) -> Int,
    countDirect: (String) -> Int,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalConfigColors.current

    // 底部弹窗：铺满全屏，内部内容靠底对齐，这样面板紧贴屏幕下沿
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(indication = null, interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource()) {
                onDismiss()
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.72f)
                .background(
                    colors.bg,
                    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                )
                // 吃掉点击事件，避免点面板内部触发外部关闭
                .clickable(indication = null, interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource()) { }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 14.dp)
                .padding(top = 10.dp, bottom = 12.dp)
        ) {
            // 顶部拖拽指示条
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(3.dp)
                    .background(colors.border, RoundedCornerShape(2.dp))
                    .align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(10.dp))

            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "播放范围",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "关闭",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // 当前视频位置
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.fieldBg, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("当前文件", color = colors.textHint, fontSize = 10.sp)
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Description,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        videoPath.ifBlank { videoName },
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val nodes = androidx.compose.runtime.remember(
                currentDir, playScope, recursive, showTree, treeVersion
            ) {
                buildDirTree(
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
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (node in nodes) {
                    DirTreeRow(node = node, colors = colors, onSelect = onSelect)
                }
            }
        }
    }
}

/**
 * 单行目录节点。
 * 缩进 + 左侧竖线共同表达层级；当前播放范围高亮，当前视频所在目录用打开态图标区分。
 */
@Composable
private fun DirTreeRow(
    node: DirNode,
    colors: ConfigColors,
    onSelect: (String) -> Unit
) {
    val indent = indentFor(node.depth)
    // 空目录不可选：切过去播放列表会变空
    val selectable = !node.isCurrentScope && node.count > 0
    val rowBg = when {
        node.isCurrentScope -> Accent.copy(alpha = 0.22f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg, RoundedCornerShape(7.dp))
            .clickable(enabled = selectable) { onSelect(node.path) }
            .padding(
                start = indent + 6.dp,
                end = 8.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 层级竖线：非根节点画一条细线，强化父子关系
        if (node.depth > 0) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(13.dp)
                    .background(colors.border)
            )
            Spacer(Modifier.width(6.dp))
        }

        Icon(
            if (node.isVideoDir || node.isCurrentScope) Icons.Filled.FolderOpen
            else Icons.Filled.Folder,
            contentDescription = null,
            tint = when {
                node.isCurrentScope -> Accent
                node.onActiveChain -> colors.textSecondary
                node.count == 0 -> colors.textHint
                else -> colors.textSecondary
            },
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(6.dp))

        Text(
            node.label,
            color = when {
                node.isCurrentScope -> colors.textPrimary
                node.count == 0 -> colors.textHint
                else -> colors.textPrimary
            },
            fontSize = 12.5.sp,
            fontWeight = if (node.isCurrentScope) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (node.isCurrentScope) {
            Text(
                "当前",
                color = Accent,
                fontSize = 9.sp,
                modifier = Modifier
                    .background(Accent.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
            Spacer(Modifier.width(5.dp))
        }

        Text(
            if (node.count == 0) "无" else "${node.count}",
            color = when {
                node.isCurrentScope -> Accent
                node.count == 0 -> colors.textHint
                else -> colors.textSecondary
            },
            fontSize = 10.5.sp
        )
    }
}

/**
 * 缩进节流：前 3 层每层 12dp（层级清晰），之后每层 6dp（深层不挤掉内容）。
 * 用户目录一般 3 层、极限 5 层，实际几乎不会触发节流分支。
 */
private fun indentFor(depth: Int): androidx.compose.ui.unit.Dp = when {
    depth <= 0 -> 0.dp
    depth <= 3 -> (depth * 12).dp
    else -> (36 + (depth - 3) * 6).dp
}

/**
 * 构建树形目录节点列表（深度优先、父在子前）。
 *
 * 生成策略：
 * 1. 从共享根开始，沿"当前视频所在目录"这一支逐层向下；
 * 2. 每一层先输出该目录自身，再输出它的全部子目录（兄弟目录并列，缩进 +1）；
 * 3. 只对"当前视频所在那一支"继续向下展开，其余分支只列一层——
 *    既保留完整层级关系，又不会把整棵树铺开导致列表爆炸。
 *
 * 这样视觉上就是方案 A 的树：根 → 2024 → 春天/夏天 → ...
 */
private fun buildDirTree(
    currentDir: String,
    playScope: String,
    recursive: Boolean,
    showTree: Boolean,
    childDirsOf: (String) -> List<String>,
    countInScope: (String) -> Int,
    countDirect: (String) -> Int
): List<DirNode> {
    val out = ArrayList<DirNode>()
    val countOf = { dir: String -> if (recursive) countInScope(dir) else countDirect(dir) }

    // 当前视频所在目录的祖先链路（含自身），如 ["2024", "2024/夏天"]
    val parts = if (currentDir.isEmpty()) emptyList() else currentDir.split('/')
    val chain = parts.indices.map { parts.take(it + 1).joinToString("/") }.toSet()

    var added = 0

    /** 递归展开某目录；deep=true 时继续展开其"当前支"子目录 */
    fun emit(dir: String, depth: Int, deep: Boolean) {
        // 防护：目录树过大时截断，避免极端情况下列表过长
        if (added > 400) return
        val children = childDirsOf(dir)
        out.add(
            DirNode(
                path = dir,
                label = if (dir.isEmpty()) "共享根目录" else dir.substringAfterLast('/'),
                depth = depth,
                count = countOf(dir),
                isCurrentScope = playScope == dir,
                isVideoDir = currentDir == dir,
                onActiveChain = dir.isEmpty() || dir in chain,
                hasChildren = children.isNotEmpty()
            )
        )
        added++

        for (child in children) {
            val childPath = if (dir.isEmpty()) child else "$dir/$child"
            val childOnChain = childPath in chain
            // 只有"当前支"才继续往下一层展开，其余只列一层
            val childDeep = deep && childOnChain
            emit(childPath, depth + 1, childDeep)
        }
    }

    // 扫描未出结果时只列当前支，避免展示残缺的树
    emit("", 0, showTree || chain.isNotEmpty())

    return out
}
