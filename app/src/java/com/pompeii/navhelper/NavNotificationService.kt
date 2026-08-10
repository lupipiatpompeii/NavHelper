package com.pompeii.navhelper

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.graphics.createBitmap

// 全局状态管理（供手机 App 界面展示）
object NavState {
    val distanceText = mutableStateOf("宏伟伴你出行")
    val actionText = mutableStateOf("等待谷歌地图")
    val navIconBitmap = mutableStateOf<Bitmap?>(null)

    // 重置恢复默认状态
    fun resetToDefault() {
        distanceText.value = "宏伟伴你出行"
        actionText.value = "等待谷歌地图"
        navIconBitmap.value = null

        // 导航结束时，刷新车机蓝牙屏显示，恢复显示歌曲名
        MusicManager.updateNavMetadata(
            distance = "宏伟伴你出行",
            action = MusicManager.currentSongName.value,
            iconBitmap = null
        )
    }
}

class NavNotificationService : NotificationListenerService() {

    companion object {
        // 核心修复函数：强行让系统重新绑定服务
        @JvmStatic
        fun rebindService(context: Context) {
            val componentName = ComponentName(context, NavNotificationService::class.java)

            try {
                requestRebind(componentName)
            } catch (_: Exception) {}

            try {
                val pm = context.packageManager
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            } catch (_: Exception) {}
        }
    }

    /**
     * 当通知监听服务连接成功时自动调用：主动扫描当前通知栏中已存在的谷歌地图通知
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val activeNotifications = activeNotifications ?: return
            for (sbn in activeNotifications) {
                if (sbn.packageName == "com.google.android.apps.maps" || sbn.packageName.contains("map")) {
                    parseAndSendNotification(sbn)
                    break
                }
            }
        } catch (_: Exception) {}
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName

        // 匹配谷歌地图或常见导航应用
        if (packageName == "com.google.android.apps.maps" || packageName.contains("map")) {
            parseAndSendNotification(sbn)
        }
    }

    /**
     * 提取通知内容并发送给手机 App 和车机
     */
    private fun parseAndSendNotification(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return

        // 1. 使用 NotificationCompat 提取导航标题与内容
        val title = NotificationCompat.getContentTitle(notification)?.toString() ?: ""
        val text = NotificationCompat.getContentText(notification)?.toString() ?: ""

        if (title.isEmpty() && text.isEmpty()) return

        // 解析并赋值给 NavState 提供给 APP 界面显示
        val rawContent = text.ifEmpty { title }
        val delimiter = when {
            rawContent.contains("·") -> "·"
            rawContent.contains("•") -> "•"
            else -> null
        }

        if (delimiter != null) {
            val parts = rawContent.split(delimiter)
            if (parts.size >= 2) {
                NavState.distanceText.value = parts[0].trim()
                NavState.actionText.value = parts[1].trim()
            } else {
                NavState.distanceText.value = "宏伟伴你出行"
                NavState.actionText.value = rawContent.trim()
            }
        } else {
            NavState.distanceText.value = "宏伟伴你出行"
            NavState.actionText.value = rawContent.trim()
        }

        // 2. 提取原始导航图标 Icon
        val rawIcon: Icon? = notification.getLargeIcon() ?: notification.smallIcon

        // 3. 手机 App 保持原始图标渲染（透明底 + 原始颜色）
        NavState.navIconBitmap.value = processIconForPhone(this, rawIcon)

        // 4. 车机专用渲染（纯黑底 + 强行高亮纯白）
        val carBitmap = processIconForCar(this, rawIcon)

        // 5. 将车机专属处理后的图片发送给 MusicManager 刷新元数据
        MusicManager.updateNavMetadata(
            distance = NavState.distanceText.value,
            action = NavState.actionText.value,
            iconBitmap = carBitmap
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName

        // 导航关闭时恢复默认提示
        if (packageName == "com.google.android.apps.maps" || packageName.contains("map")) {
            NavState.resetToDefault()
        }
    }

    /**
     * 手机 App 专用：直接把图标转为透明背景、不施加任何颜色的原始 Bitmap
     */
    private fun processIconForPhone(context: Context, icon: Icon?): Bitmap? {
        if (icon == null) return null
        return try {
            val drawable = icon.loadDrawable(context) ?: return null
            val targetSize = 128
            val bitmap = createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, targetSize, targetSize)
            drawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 车载屏幕专用：纯黑底 + 强行将箭头染高亮纯白色 (Color.WHITE)
     */
    private fun processIconForCar(context: Context, icon: Icon?): Bitmap? {
        if (icon == null) return null

        try {
            val drawable = icon.loadDrawable(context) ?: return null
            val targetSize = 128

            val resultBitmap = createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(resultBitmap)

            // 车机专用：垫纯黑底色
            canvas.drawColor(Color.BLACK)

            // 车机专用：箭头着色为高亮纯白色
            val paint = Paint().apply {
                isAntiAlias = true
                colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            }

            val tempBitmap = createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val tempCanvas = Canvas(tempBitmap)
            drawable.setBounds(0, 0, targetSize, targetSize)
            drawable.draw(tempCanvas)

            canvas.drawBitmap(tempBitmap, 0f, 0f, paint)
            tempBitmap.recycle()

            return resultBitmap
        } catch (_: Exception) {
            return null
        }
    }
}