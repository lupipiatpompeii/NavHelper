package com.pompeii.navhelper

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class CustomMediaSessionService : MediaSessionService() {

    override fun onCreate() {
        super.onCreate()
        startForegroundServiceWithNotification()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return MusicManager.getMediaSession()
    }

    private fun startForegroundServiceWithNotification() {
        val channelId = "nav_helper_media_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "车载导航音乐播放",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("导航助手正在运行")
            .setContentText("连接车机蓝牙，实时同步导航信息")
            .setSmallIcon(R.drawable.title)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        // 提升为系统级前台服务，让车载蓝牙能够无阻碍抓取 MediaSession
        startForeground(1001, notification)
    }

    override fun onDestroy() {
        MusicManager.getMediaSession()?.player?.release()
        super.onDestroy()
    }
}