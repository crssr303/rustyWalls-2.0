package com.framerust.app

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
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
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RustyWallsLiquidGlassUI() }
    }
}

fun applyTextureTransform(view: TextureView, rot: Int, flipH: Boolean, flipV: Boolean) {
    val w = view.width.toFloat()
    val h = view.height.toFloat()
    if (w == 0f || h == 0f) return
    val matrix = Matrix()
    val cx = w / 2f
    val cy = h / 2f
    matrix.postRotate(rot.toFloat(), cx, cy)
    if (rot == 90 || rot == 270) {
        val scale = maxOf(w / h, h / w)
        matrix.postScale(scale, scale, cx, cy)
    }
    matrix.postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f, cx, cy)
    view.setTransform(matrix)
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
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
        val lower = selectedUri.lowercase().substringBefore("?")
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) true
        else if (selectedUri.startsWith("content://")) {
            (context.contentResolver.getType(Uri.parse(selectedUri)) ?: "").startsWith("image/")
        } else false
    }

    fun applyMediaSource(uriStr: String) {
        selectedUri = uriStr
        RustBridge.setVideoUri(uriStr)
        prefs.edit().putString("video_uri", uriStr).apply()
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            applyMediaSource(it.toString())
        }
    }

    val glassBorder = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.25f))
    )
    val glassFill = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f))
    )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF06080F))) {
        Box(modifier = Modifier.size(280.dp).offset(x = (-40).dp, y = 40.dp).blur(90.dp).background(Color(0xFF0A84FF).copy(alpha = 0.45f), CircleShape))
        Box(modifier = Modifier.size(260.dp).align(Alignment.CenterEnd).offset(x = 50.dp, y = (-30).dp).blur(95.dp).background(Color(0xFF5E5CE6).copy(alpha = 0.40f), CircleShape))
        Box(modifier = Modifier.size(240.dp).align(Alignment.BottomStart).offset(x = 20.dp, y = (-40).dp).blur(90.dp).background(Color(0xFF30D158).copy(alpha = 0.25f), CircleShape))

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("rustyWalls", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
                Box(
                    modifier = Modifier.clip(CircleShape).background(Color(0xFF0A84FF).copy(alpha = 0.25f))
                        .border(1.dp, Color(0xFF0A84FF).copy(alpha = 0.6f), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text("RUST", color = Color(0xFF64D2FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("ExoPlayer • MP4 • JPG • PNG • Web", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
            Spacer(modifier = Modifier.height(18.dp))

            // iPhone Lock Screen Preview Frame
            Box(
                modifier = Modifier.width(210.dp).height(380.dp).shadow(24.dp, RoundedCornerShape(36.dp))
                    .clip(RoundedCornerShape(36.dp)).background(glassFill).border(1.5.dp, glassBorder, RoundedCornerShape(36.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (selectedUri.isNotEmpty()) {
                    if (isImage) {
                        var remoteBitmap by remember(selectedUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
                        LaunchedEffect(selectedUri) {
                            remoteBitmap = withContext(Dispatchers.IO) {
                                try {
                                    val stream = if (selectedUri.startsWith("http")) URL(selectedUri).openStream()
                                    else context.contentResolver.openInputStream(Uri.parse(selectedUri))
                                    stream?.use { BitmapFactory.decodeStream(it) }
                                } catch (e: Exception) { null }
                            }
                        }
                        remoteBitmap?.let { bmp ->
                            val rotScale = if (rotation == 90 || rotation == 270) 1.8f else 1f
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    rotationZ = rotation.toFloat()
                                    scaleX = (if (flipH) -1f else 1f) * rotScale
                                    scaleY = (if (flipV) -1f else 1f) * rotScale
                                }
                            )
                        }
                    } else {
                        val previewPlayer = remember {
                            ExoPlayer.Builder(context).build().apply {
                                repeatMode = Player.REPEAT_MODE_ONE
                            }
                        }
                        DisposableEffect(Unit) {
                            onDispose { previewPlayer.release() }
                        }
                        LaunchedEffect(selectedUri, isMuted, speed) {
                            previewPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(selectedUri)))
                            previewPlayer.volume = if (isMuted) 0f else 1f
                            previewPlayer.setPlaybackSpeed(speed)
                            previewPlayer.prepare()
                            previewPlayer.playWhenReady = true
                        }
                        AndroidView(
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                            previewPlayer.setVideoSurface(Surface(st))
                                            applyTextureTransform(this@apply, rotation, flipH, flipV)
                                        }
                                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                            applyTextureTransform(this@apply, rotation, flipH, flipV)
                                        }
                                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                                    }
                                }
                            },
                            update = { view ->
                                applyTextureTransform(view, rotation, flipH, flipV)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = "09:41",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                    )
                } else {
                    Text("Choose Media or Web Link", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(18.dp))

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.weight(1f).height(52.dp).clip(CircleShape).background(glassFill)
                        .border(1.dp, glassBorder, CircleShape)
                        .clickable { mediaPicker.launch(arrayOf("video/mp4", "image/jpeg", "image/png", "image/webp")) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Gallery Media", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier.weight(1f).height(52.dp).clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Color(0xFF0A84FF), Color(0xFF5E5CE6))))
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        .clickable {
                            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, FrameRustWallpaperService::class.java))
                            }
                            context.startActivity(intent)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Set Wallpaper", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Direction & Invert Card
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(glassFill)
                    .border(1.dp, glassBorder, RoundedCornerShape(26.dp)).padding(18.dp)
            ) {
                Text("Direction & Invert", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        val active = rotation == deg
                        Box(
                            modifier = Modifier.weight(1f).height(38.dp).clip(CircleShape)
                                .background(if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.10f))
                                .border(1.dp, if (active) Color(0xFF64D2FF) else Color.White.copy(alpha = 0.2f), CircleShape)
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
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
                        modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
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
                    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = Color.White.copy(alpha = 0.12f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                    Text("Playback Speed: ${String.format("%.2f", speed)}x", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Slider(
                        value = speed,
                        onValueChange = {
                            speed = it
                            RustBridge.setSpeed(it)
                            prefs.edit().putFloat("speed", it).apply()
                        },
                        valueRange = 0.5f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF0A84FF))
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Web Wallpaper Browser & Direct Link Card
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(glassFill)
                    .border(1.dp, glassBorder, RoundedCornerShape(26.dp)).padding(18.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Web Wallpaper Link", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Box(
                        modifier = Modifier.clip(CircleShape).background(Color(0xFF0A84FF).copy(alpha = 0.25f))
                            .border(1.dp, Color(0xFF0A84FF), CircleShape)
                            .clickable { showWebBrowser = !showWebBrowser }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(if (showWebBrowser) "Hide Browser" else "Open Website", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = webUrlInput,
                    onValueChange = { webUrlInput = it },
                    singleLine = true,
                    placeholder = { Text("Paste website or direct .mp4/.jpg link", color = Color.White.copy(alpha = 0.4f), fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF0A84FF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).height(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                activeWebUrl = if (webUrlInput.startsWith("http")) webUrlInput else "https://$webUrlInput"
                                showWebBrowser = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Browse Site", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier.weight(1f).height(42.dp).clip(CircleShape).background(Color(0xFF30D158).copy(alpha = 0.8f))
                            .clickable {
                                val fixed = if (webUrlInput.startsWith("http")) webUrlInput else "https://$webUrlInput"
                                applyMediaSource(fixed)
                                Toast.makeText(context, "Loaded Web Media!", Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Use Direct Link", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (showWebBrowser) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Scroll any direction inside the site & tap a .mp4, .jpg, or .png link!", color = Color(0xFF64D2FF), fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.setSupportZoom(true)
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    setOnTouchListener { v, event ->
                                        when (event.action) {
                                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                                v.parent?.requestDisallowInterceptTouchEvent(false)
                                        }
                                        false
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                            val url = request?.url?.toString() ?: return false
                                            webUrlInput = url
                                            val clean = url.lowercase().substringBefore("?")
                                            if (clean.endsWith(".mp4") || clean.endsWith(".jpg") || clean.endsWith(".jpeg") || clean.endsWith(".png") || clean.endsWith(".webp")) {
                                                applyMediaSource(url)
                                                Toast.makeText(ctx, "Wallpaper Selected from Web!", Toast.LENGTH_SHORT).show()
                                                return true
                                            }
                                            return false
                                        }
                                    }
                                    loadUrl(activeWebUrl)
                                }
                            },
                            update = { view -> if (view.url != activeWebUrl) view.loadUrl(activeWebUrl) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
