package com.zy.nasshortvideo.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 全应用共享的界面配色。
 *
 * 设置页和播放页弹出的目录面板都用这一套，避免各写一份颜色导致
 * 日夜模式切换时两个界面对不上（此前目录面板就固定了暗色）。
 */

/** 品牌主色 */
internal val Accent = Color(0xFF6C5CE7)

/** 界面配色（日间/夜间模式） */
internal data class ConfigColors(
    val bg: Color,
    val cardBg: Color,
    val fieldBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textHint: Color,
    val border: Color,
    val uncheckedThumb: Color,
    val uncheckedTrack: Color
)

internal val DarkColors = ConfigColors(
    bg = Color(0xFF121212),
    cardBg = Color(0xFF1C1C1E),
    fieldBg = Color(0xFF232326),
    textPrimary = Color.White,
    textSecondary = Color.Gray,
    textHint = Color(0xFF666666),
    border = Color(0xFF444444),
    uncheckedThumb = Color.Gray,
    uncheckedTrack = Color(0xFF3A3A3C)
)

internal val LightColors = ConfigColors(
    bg = Color(0xFFF5F5F7),
    cardBg = Color.White,
    fieldBg = Color(0xFFF0F0F3),
    textPrimary = Color(0xFF1A1A1A),
    textSecondary = Color(0xFF6E6E73),
    textHint = Color(0xFF9A9AA0),
    border = Color(0xFFD1D1D6),
    uncheckedThumb = Color(0xFF8E8E93),
    uncheckedTrack = Color(0xFFE0E0E3)
)

internal val LocalConfigColors = staticCompositionLocalOf { DarkColors }

/** 当前选中的是否暗色模式（供不经过 CompositionLocal 的场景读取） */
internal fun isDarkTheme(context: Context): Boolean = ThemeStore.load(context)

/** 按当前主题设置取出配色 */
internal fun currentColors(context: Context): ConfigColors =
    if (ThemeStore.load(context)) DarkColors else LightColors

/** 日间/夜间模式持久化 */
internal object ThemeStore {
    private const val PREFS = "theme_prefs"
    private const val K_DARK = "is_dark"
    fun load(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_DARK, true)
    fun save(context: Context, isDark: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(K_DARK, isDark).apply()
    }
}
