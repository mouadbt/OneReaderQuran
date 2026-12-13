package io.github.mouadbt.onereaderquran

import android.content.Context

object BuildConfigInfo {
    @Suppress("DEPRECATION")
    fun versionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: ""
}
