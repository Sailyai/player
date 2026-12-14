package com.zy.nasshortvideo

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 崩溃日志落盘。
 *
 * 目的：目录切换偶发闪退，没有 adb 环境时拿不到堆栈。
 * 这里注册默认未捕获异常处理器，把完整堆栈写入
 * files/crash/ 目录，用户可直接把文件内容贴出来定位。
 *
 * 注意：必须先调用上一个默认 handler，保证系统原有的崩溃流程不被破坏。
 */
object CrashLogger {

    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(appContext, thread, throwable) }
            // 交回系统默认处理，避免应用卡在异常状态
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun write(context: Context, thread: Thread, throwable: Throwable) {
        val dir = File(context.filesDir, "crash").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "crash_$stamp.txt")

        val sw = StringWriter()
        PrintWriter(sw).use { pw ->
            pw.println("time: ${Date()}")
            pw.println("thread: ${thread.name}")
            pw.println("device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            runCatching {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                pw.println("app: ${pi.versionName} (${pi.longVersionCode})")
            }
            pw.println("----- stacktrace -----")
            throwable.printStackTrace(pw)
        }
        file.writeText(sw.toString())

        // 只保留最近 10 份，避免占满存储
        dir.listFiles()?.sortedByDescending { it.name }?.drop(10)?.forEach {
            runCatching { it.delete() }
        }
    }

    /** 已落盘的崩溃日志文件，按时间倒序 */
    fun list(context: Context): List<File> =
        File(context.filesDir, "crash").listFiles()?.sortedByDescending { it.name } ?: emptyList()
}
