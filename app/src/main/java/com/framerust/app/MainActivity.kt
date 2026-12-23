package com.framerust.app

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RustyWallsLiquidGlassUI()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RustyWallsLiquidGlassUI() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE) }

    var selectedUri by remember { mutableStateOf(prefs.getString("video_uri", "") ?: "") }
    var isMuted by remember { mutableStateOf(prefs.getBoolean("is_muted", true)) }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("speed", 1.0f)) }
    var rotation by remember { mutableIntStateOf(prefs.getInt("rotation", 0)) }
    var flipH by remember { mutableStateOf(prefs.getBoolean("flip_h", false)) }
    var flipV by remember { mutableStateOf(prefs.getBoolean("flip_v", false)) }

    var webUrlInput by remember { mutableStateOf("https://pexels.com") }
    var activeWebUrl by remember { mutableStateOf("https://pexels.com") }
    var showWebBrowser by remember { mutableStateOf(false) }

    val isImage = remember(selectedUri) {
        if (selectedUri.isEmpty()) false
        else {
            val lower = selectedUri.lowercase().substringBefore("?")
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp")) true
            else if (selectedUri.startsWith("content://")) {
                val mime = context.contentResolver.getType(Uri.parse(selectedUri)) ?: ""
                mime.startsWith("image/")
            } else false
        }
    }

    fun applyMediaSource(uriStr: String) {
        selectedUri = uriStr
        RustBridge.setVideoUri(uriStr)
        prefs.edit().putString("video_uri", uriStr).apply()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(
                it, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            applyMediaSource(it.toString())
        }
    }

    val glassBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.25f)
        )
    )

    val glassFill = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.06f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF06080F))
    ) {
        // Ambient iOS Mesh Glow Orbs
        Box(
            modifier = Modifier
                .size(280.dp)
                .offset(x = (-40).dp, y = 40.dp)
                .blur(90.dp)
                .background(Color(0xFF0A84FF).copy(alpha = 0.45f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(260.dp)
                .align(Alignment.CenterEnd)
                .offset(x = 50.dp, y = (-30).dp)
                .blur(95.dp)
                .background(Color(0xFF5E5CE6).copy(alpha = 0.40f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(240.dp)
                .align(Alignment.BottomStart)
                .offset(x = 20.dp, y = (-40).dp)
                .blur(90.dp)
                .background(Color(0xFF30D158).copy(alpha = 0.25f), CircleShape)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "rustyWalls",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0A84FF).copy(alpha = 0.25f))
                        .border(1.dp, Color(0xFF0A84FF).copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text("RUST", color = Color(0xFF64D2FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "ExoPlayer • MP4 • JPG • PNG • Web",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            // iPhone-style Lock Screen Preview Frame
            Box(
                modifier = Modifier
                    .width(210.dp)
                    .height(380.dp)
                    .shadow(24.dp, RoundedCornerShape(36.dp))
                    .clip(RoundedCornerShape(36.dp))
                    .background(glassFill)
                    .border(1.5.dp, glassBorder, RoundedCornerShape(36.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (selectedUri.isNotEmpty()) {
                    if (isImage) {
                        var remoteBitmap by remember(selectedUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
                        LaunchedEffect(selectedUri) {
                            remoteBitmap = withContext(Dispatchers.IO) {
                                try {
                                    val stream = if (selectedUri.startsWith("http")) {
                                        URL(selectedUri).openStream()
                                    } else {
                                        context.contentResolver.openInputStream(Uri.parse(selectedUri))
                                    }
                                    stream?.use { BitmapFactory.decodeStream(it) }
                                } catch (e: Exception) { null }
                            }
                        }
                        remoteBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Wallpaper Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        rotationZ = rotation.toFloat()
                                        scaleX = if (flipH) -1f else 1f
                                        scaleY = if (flipV) -1f else 1f
                                    }
                            )
                        }
                    } else {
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
                                view.rotation = rotation.toFloat()
                                view.scaleX = if (flipH) -1f else 1f
                                view.scaleY = if (flipV) -1f else 1f
                                view.setVideoURI(Uri.parse(selectedUri))
                                view.start()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "09:41",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = "Choose Media or Web Link",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(glassFill)
                        .border(1.dp, glassBorder, CircleShape)
                        .clickable { mediaPicker.launch(arrayOf("video/mp4", "image/jpeg", "image/png", "image/webp")) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Gallery Media", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0A84FF), Color(0xFF5E5CE6))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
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
                    Text("Set Wallpaper", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Card 1: 360° Direction & Invert/Flip Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(glassFill)
                    .border(1.dp, glassBorder, RoundedCornerShape(26.dp))
                    .padding(18.dp)
            ) {
                Text("Direction & Invert", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(12.dp))

                // All 4 Directions (0°, 90°, 180°, 270°)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        val active = rotation == deg
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.10f)
                                )
                                .border(
                                    1.dp,
                                    if (active) Color(0xFF64D2FF) else Color.White.copy(alpha = 0.2f),
                                    CircleShape
                                )
                                .clickable {
                                    rotation = deg
                                    prefs.edit().putInt("rotation", deg).apply()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${deg}°", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Horizontal & Vertical Invert Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (flipH) Color(0xFF5E5CE6) else Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable {
                                flipH = !flipH
                                prefs.edit().putBoolean("flip_h", flipH).apply()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Invert Left↔Right", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (flipV) Color(0xFF5E5CE6) else Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable {
                                flipV = !flipV
                                prefs.edit().putBoolean("flip_v", flipV).apply()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Invert Up↕Down", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }

                if (!isImage) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = Color.White.copy(alpha = 0.12f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mute Video Audio", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Switch(
                            checked = isMuted,
                            onCheckedChange = {
                                isMuted = it
                                RustBridge.setMuted(it)
                                prefs.edit().putBoolean("is_muted", it).apply()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF30D158))
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Playback Speed: ${String.format("%.2f", speed)}x",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp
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
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Card 2: Wallpaper Website Browser & Direct URL Link
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(glassFill)
                    .border(1.dp, glassBorder, RoundedCornerShape(26.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Web Wallpaper Link", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)}
          