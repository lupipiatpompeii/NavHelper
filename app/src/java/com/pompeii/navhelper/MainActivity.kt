package com.pompeii.navhelper

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        MusicManager.init(this)
        NavNotificationService.rebindService(this)

        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NavAssistantScreen()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NavNotificationService.rebindService(this)
    }
}

@Composable
fun NavAssistantScreen() {
    val context = LocalContext.current
    val showSongListDialog = remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            MusicManager.saveFolderUri(context, uri)
            Toast.makeText(context, "文件夹选择成功！", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // 第 1 行：软件名字
            Text(
                text = "导航助手",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 16.dp)
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {

                // 第 2 行：导航图标
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val bitmap = NavState.navIconBitmap.value
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "导航方向箭头",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.title),
                            contentDescription = "默认图片",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // 第 3 行：距离
                Text(
                    text = NavState.distanceText.value,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 第 4 行：动作
                Text(
                    text = NavState.actionText.value,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 第 5 行：文件夹与歌曲选择
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (MusicManager.savedFolderUri != null) {
                                showSongListDialog.value = true
                            } else {
                                Toast.makeText(context, "请先选择音乐文件夹", Toast.LENGTH_SHORT).show()
                            }
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "选择音乐 / 当前播放",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = MusicManager.currentSongName.value,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedButton(
                            onClick = { folderPickerLauncher.launch(null) }
                        ) {
                            Text("浏览")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // 第 6 行：“播放音乐/停止播放” & “设置通知权限”
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (MusicManager.savedFolderUri == null) {
                                Toast.makeText(context, "请先选择音乐文件夹", Toast.LENGTH_SHORT).show()
                            } else {
                                MusicManager.togglePlay(context)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (MusicManager.isPlayingState.value) "停止播放" else "播放音乐")
                    }

                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "请在设置中手动开启通知读取权限", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("设置通知权限")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 第 7 行：上一首 & 下一首 控制按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { MusicManager.playPrevious() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("上一首")
                    }

                    OutlinedButton(
                        onClick = { MusicManager.playNext() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("下一首")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 第 8 行：退出应用按钮
                Button(
                    onClick = { MusicManager.exitApp(context) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("退出应用")
                }
            }

            // 第 9 行：版权与版本信息 (更新为 V1.3.0)
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
            ) {
                Text(
                    text = "宏伟制作",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.outline,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "V1.3.0",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                )
            }
        }
    }

    // 歌曲选择弹框
    if (showSongListDialog.value) {
        AlertDialog(
            onDismissRequest = { showSongListDialog.value = false },
            title = { Text("选择要播放的歌曲") },
            text = {
                val songs = MusicManager.songNameList.value
                if (songs.isEmpty()) {
                    Text("当前文件夹下未找到音频文件")
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        itemsIndexed(songs) { index, songName ->
                            Text(
                                text = songName,
                                fontSize = 14.sp,
                                color = if (songName == MusicManager.currentSongName.value)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (songName == MusicManager.currentSongName.value)
                                    FontWeight.Bold
                                else
                                    FontWeight.Normal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        MusicManager.currentIndex = index
                                        MusicManager.playMusic(context)
                                        showSongListDialog.value = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSongListDialog.value = false }) {
                    Text("取消")
                }
            }
        )
    }
}