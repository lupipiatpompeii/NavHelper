package com.pompeii.navhelper

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import java.io.ByteArrayOutputStream

object MusicManager {
    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var appContext: Context? = null

    // 30 分钟无导航消息自动退出定时器 (30 * 60 * 1000 ms)
    private val timeoutHandler = Handler(Looper.getMainLooper())
    private const val TIMEOUT_MS = 30 * 60 * 1000L
    private val autoExitRunnable = Runnable {
        appContext?.let { exitApp(it) }
    }

    fun getMediaSession(): MediaSession? = mediaSession

    val songUriList = mutableListOf<Uri>()
    val songNameList = mutableStateOf<List<String>>(emptyList())
    var currentIndex = 0

    var savedFolderUri: Uri? = null
    val isPlayingState = mutableStateOf(false)
    val currentSongName = mutableStateOf("未选择音乐")

    private var isSilentMode = false
    private var lastDistance = ""
    private var lastAction = ""
    private var lastIconBitmap: Bitmap? = null

    fun init(context: Context) {
        appContext = context.applicationContext

        if (exoPlayer == null) {
            exoPlayer = ExoPlayer.Builder(context).build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
                // 监听 ExoPlayer 播放状态，当单曲播放结束时自动切歌
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            if (!isSilentMode && songUriList.isNotEmpty()) {
                                playNext()
                            }
                        }
                    }
                })
            }
        }

        if (mediaSession == null && exoPlayer != null) {
            mediaSession = MediaSession.Builder(context, exoPlayer!!).build()
        }

        val prefs = context.getSharedPreferences("nav_helper_prefs", Context.MODE_PRIVATE)
        // 1. 恢复上一次记录的歌曲索引
        currentIndex = prefs.getInt("last_song_index", 0)

        val uriString = prefs.getString("folder_uri", null)
        if (uriString != null) {
            savedFolderUri = uriString.toUri()
            loadSongsFromFolder(context, savedFolderUri!!)
        }

        switchToSilentMode()
        resetTimeoutTimer()
    }

    // 收到导航消息时重置 30 分钟倒计时
    fun resetTimeoutTimer() {
        timeoutHandler.removeCallbacks(autoExitRunnable)
        timeoutHandler.postDelayed(autoExitRunnable, TIMEOUT_MS)
    }

    fun saveFolderUri(context: Context, uri: Uri) {
        appContext = context.applicationContext
        savedFolderUri = uri
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        val prefs = context.getSharedPreferences("nav_helper_prefs", Context.MODE_PRIVATE)
        prefs.edit {
            putString("folder_uri", uri.toString())
        }

        loadSongsFromFolder(context, uri)
    }

    private fun loadSongsFromFolder(context: Context, treeUri: Uri) {
        songUriList.clear()
        val names = mutableListOf<String>()

        val rootFolder = DocumentFile.fromTreeUri(context, treeUri)
        rootFolder?.listFiles()?.forEach { file ->
            if (file.isFile && isAudioFile(file.name)) {
                songUriList.add(file.uri)
                names.add(file.name ?: "未知歌曲")
            }
        }

        songNameList.value = names
        if (names.isNotEmpty()) {
            // 确保索引越界防错
            if (currentIndex >= names.size || currentIndex < 0) {
                currentIndex = 0
            }
            if (!isPlayingState.value) {
                currentSongName.value = names[currentIndex]
            }
        } else {
            currentIndex = 0
            currentSongName.value = "未选择音乐"
        }
    }

    private fun isAudioFile(fileName: String?): Boolean {
        if (fileName == null) return false
        val lower = fileName.lowercase()
        return lower.endsWith(".mp3") || lower.endsWith(".flac") ||
                lower.endsWith(".wav") || lower.endsWith(".m4a") ||
                lower.endsWith(".aac")
    }

    fun togglePlay(context: Context) {
        appContext = context.applicationContext
        if (isPlayingState.value) {
            switchToSilentMode()
        } else {
            playMusic(context)
        }
    }

    fun playMusic(context: Context) {
        if (songUriList.isEmpty()) return
        appContext = context.applicationContext

        // 索引合法性校验
        if (currentIndex >= songUriList.size || currentIndex < 0) {
            currentIndex = 0
        }

        // 2. 播放 MP3 时，更新并保存当前索引
        saveSongIndex(context, currentIndex)

        isSilentMode = false
        isPlayingState.value = true

        val player = exoPlayer ?: return
        player.repeatMode = Player.REPEAT_MODE_OFF

        // 绑定音乐媒体资源并播放
        val rawMediaItem = MediaItem.fromUri(songUriList[currentIndex])
        player.setMediaItem(rawMediaItem)
        player.prepare()
        player.play()

        currentSongName.value = songNameList.value.getOrNull(currentIndex) ?: "未知歌曲"
        updateNavMetadata(lastDistance, lastAction, lastIconBitmap)
    }

    // 保存播放索引的私有辅助函数
    private fun saveSongIndex(context: Context, index: Int) {
        val prefs = context.getSharedPreferences("nav_helper_prefs", Context.MODE_PRIVATE)
        prefs.edit {
            putInt("last_song_index", index)
        }
    }

    private fun switchToSilentMode() {
        val ctx = appContext ?: return
        isSilentMode = true
        isPlayingState.value = false

        val player = exoPlayer ?: return
        try {
            val silentUri = "android.resource://${ctx.packageName}/${R.raw.silent}".toUri()
            player.repeatMode = Player.REPEAT_MODE_ALL
            player.setMediaItem(MediaItem.fromUri(silentUri))
            player.prepare()
            player.play()
        } catch (_: Exception) { }

        // 静音模式下，UI 显示的歌曲名保持为最后播放/选中的那首歌
        if (songNameList.value.isNotEmpty() && currentIndex in songNameList.value.indices) {
            currentSongName.value = songNameList.value[currentIndex]
        }

        updateNavMetadata(lastDistance, lastAction, lastIconBitmap)
    }

    fun playNext() {
        if (songUriList.isEmpty()) return
        currentIndex = (currentIndex + 1) % songUriList.size
        appContext?.let { playMusic(it) }
    }

    fun playPrevious() {
        if (songUriList.isEmpty()) return
        currentIndex = if (currentIndex - 1 < 0) songUriList.size - 1 else currentIndex - 1
        appContext?.let { playMusic(it) }
    }

    private fun bitmapToByteArray(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    }

    // 导航元数据更新逻辑 - 完全未作任何修改（完全保留原样）
    fun updateNavMetadata(distance: String, action: String, iconBitmap: Bitmap?) {
        resetTimeoutTimer()

        lastDistance = distance
        lastAction = action
        lastIconBitmap = iconBitmap

        val player = exoPlayer ?: return

        // 统一修改：默认文案替换为“宏伟伴你出行”
        val distanceText = distance.ifEmpty { "宏伟伴你出行" }
        val actionText = action.ifEmpty { "等待谷歌地图" }

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(distanceText)
            .setArtist(actionText)
            .setAlbumTitle("宏伟制造") // 专辑名称固定为“宏伟制造”

        if (iconBitmap != null) {
            val artworkData = bitmapToByteArray(iconBitmap)
            metadataBuilder.setArtworkData(artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }

        val newMetadata = metadataBuilder.build()

        // 把 MediaMetadata 注入到正在播放的 MediaItem 并替换当前项，以强行广播给车载系统
        val currentItem = player.currentMediaItem
        if (currentItem != null) {
            val updatedItem = currentItem.buildUpon()
                .setMediaMetadata(newMetadata)
                .build()
            player.replaceMediaItem(player.currentMediaItemIndex, updatedItem)
        } else {
            player.playlistMetadata = newMetadata
        }
    }

    fun exitApp(context: Context) {
        timeoutHandler.removeCallbacks(autoExitRunnable)

        try {
            exoPlayer?.stop()
            exoPlayer?.release()
            exoPlayer = null

            mediaSession?.release()
            mediaSession = null
        } catch (_: Exception) { }

        if (context is Activity) {
            context.finishAndRemoveTask()
        }

        android.os.Process.killProcess(android.os.Process.myPid())
    }
}