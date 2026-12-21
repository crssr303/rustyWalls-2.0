package com.framerust.app

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FrameRustIOSApp()
        }
    }
}

@Composable
fun FrameRustIOSApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE) }

    var selectedUri by remember { mutableStateOf(prefs.getString("video_uri", "") ?: "") }
    var isMuted by remember { mutableStateOf(prefs.getBoolean("is_muted", true)) }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("speed", 1.0f)) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(
                it, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val uriStr = it.toString()
            selectedUri = uriStr
            RustBridge.setVideoUri(uriStr)
            prefs.edit().putString("video_uri", uriStr).apply()
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF0B0E17), Color(0xFF151C2C), Color(0xFF0A0D14))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "FrameRust",
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Text(
            text = "Rust Live Wallpaper Engine",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(22.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (selectedUri.isNotEmpty()) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(selectedUri))
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                mp.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                                start()
                            }
                        }
                    },
                    update = { view ->
                        view.setVideoURI(Uri.parse(selectedUri))
                        view.start()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "Tap 'Choose MP4' to preview",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mute Audio", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Switch(
                    checked = isMuted,
                    onCheckedChange = {
                        isMuted = it
                        RustBridge.setMuted(it)
                        prefs.edit().putBoolean("is_muted", it).apply()
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759))
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Playback Speed: ${String.format("%.2f", speed)}x",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp
            )
            Slider(
                value = speed,
                onValueChange = {
                    speed = it
                    RustBridge.setSpeed(it)
                    prefs.edit().putFloat("speed", it).apply()
                },
                valueRange = 0.5f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFF0A84FF)
                )
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { videoPicker.launch(arrayOf("video/mp4")) },
                contentAlignment = Alignment.Center
            ) {
                Text("Choose MP4", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A84FF))
                    .clickable {
                        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                            putExtra(
                                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                ComponentName(context, FrameRustWallpaperService::class.java)
                            )
                        }
                        context.startActivity(intent)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("Set Wallpaper", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
    }
}
