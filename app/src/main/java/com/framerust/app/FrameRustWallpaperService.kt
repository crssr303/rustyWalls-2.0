package com.framerust.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import java.net.URL
import kotlin.concurrent.thread

class FrameRustWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = FullFeaturedMediaEngine()

    inner class FullFeaturedMediaEngine : Engine() {
        private var exoPlayer: ExoPlayer? = null
        private var currentUri: String = ""
        private var currentRotation: Int = 0
        private var currentFlipH: Boolean = false
        private var currentFlipV: Boolean = false

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            loadWallpaper(holder)
        }

        private fun isImageFile(uriStr: String): Boolean {
            if (uriStr.isEmpty()) return false
            val lower = uriStr.lowercase().substringBefore("?")
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp")) return true
            if (uriStr.startsWith("content://")) {
                val mime = contentResolver.getType(Uri.parse(uriStr)) ?: ""
                return mime.startsWith("image/")
            }
            return false
        }

        private fun loadWallpaper(holder: SurfaceHolder) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            val savedUri = RustBridge.getVideoUri().ifEmpty {
                prefs.getString("video_uri", "") ?: ""
            }
            val rotation = prefs.getInt("rotation", 0)
            val flipH = prefs.getBoolean("flip_h", false)
            val flipV = prefs.getBoolean("flip_v", false)
            if (savedUri.isEmpty()) return

            currentUri = savedUri
            currentRotation = rotation
            currentFlipH = flipH
            currentFlipV = flipV
            releasePlayer()

            if (isImageFile(savedUri)) {
                drawStaticImage(holder, savedUri, rotation, flipH, flipV)
            } else {
                startExoPlayer(holder, savedUri, rotation, flipH, flipV)
            }
        }

        private fun drawStaticImage(
            holder: SurfaceHolder,
            uriStr: String,
            rotation: Int,
            flipH: Boolean,
            flipV: Boolean
        ) {
            thread {
                try {
                    val stream = if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
                        URL(uriStr).openStream()
                    } else {
                        contentResolver.openInputStream(Uri.parse(uriStr))
                    }
                    stream?.use { input ->
                        val rawBitmap = BitmapFactory.decodeStream(input) ?: return@thread
                        val transform = Matrix().apply {
                            postRotate(rotation.toFloat())
                            postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
                        }
                        val bitmap = Bitmap.createBitmap(
                            rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, transform, true
                        )

                        val canvas = holder.lockCanvas() ?: return@thread
                        val scale = maxOf(
                            canvas.width.toFloat() / bitmap.width,
                            canvas.height.toFloat() / bitmap.height
                        )
                        val dx = (canvas.width - bitmap.width * scale) / 2f
                        val dy = (canvas.height - bitmap.height * scale) / 2f
                        val drawMatrix = Matrix().apply {
                            postScale(scale, scale)
                            postTranslate(dx, dy)
                        }
                        canvas.drawColor(Color.BLACK)
                        canvas.drawBitmap(bitmap, drawMatrix, Paint(Paint.FILTER_BITMAP_FLAG))
                        holder.unlockCanvasAndPost(canvas)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        @OptIn(UnstableApi::class)
        private fun startExoPlayer(
            holder: SurfaceHolder,
            uriStr: String,
            rotation: Int,
            flipH: Boolean,
            flipV: Boolean
        ) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            try {
                val trackSelector = DefaultTrackSelector(applicationContext).apply {
                    parameters = buildUponParameters()
                        .setMaxVideoSize(1080, 2400)
                        .build()
                }

                val effect = ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees((360 - rotation) % 360f)
                    .setScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
                    .build()

                exoPlayer = ExoPlayer.Builder(applicationContext)
                    .setTrackSelector(trackSelector)
                    .build()
                    .apply {
                        setVideoSurface(holder.surface)
                        setVideoEffects(listOf(effect))
                        videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                        repeatMode = Player.REPEAT_MODE_ONE

                        val muted = prefs.getBoolean("is_muted", true)
                        volume = if (muted) 0f else 1f

                        val speed = prefs.getFloat("speed", 1.0f)
                        setPlaybackSpeed(speed)

                        setMediaItem(MediaItem.fromUri(Uri.parse(uriStr)))
                        prepare()
                        playWhenReady = true
                    }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            val latestUri = prefs.getString("video_uri", "") ?: ""
            val latestRot = prefs.getInt("rotation", 0)
            val latestFlipH = prefs.getBoolean("flip_h", false)
            val latestFlipV = prefs.getBoolean("flip_v", false)
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

            if (visible) {
                if ((latestUri != currentUri || latestRot != currentRotation ||
                        latestFlipH != currentFlipH || latestFlipV != currentFlipV) &&
                    surfaceHolder.surface.isValid
                ) {
                    loadWallpaper(surfaceHolder)
                } else if (!isImageFile(currentUri)) {
                    if (powerManager.isPowerSaveMode) {
                        exoPlayer?.pause()
                        return
                    }
                    val muted = prefs.getBoolean("is_muted", true)
                    exoPlayer?.volume = if (muted) 0f else 1f
                    val speed = prefs.getFloat("speed", 1.0f)
                    exoPlayer?.setPlaybackSpeed(speed)
                    exoPlayer?.play()
                }
            } else {
                exoPlayer?.pause()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        private fun releasePlayer() {
            exoPlayer?.stop()
            exoPlayer?.release()
            exoPlayer = null
        }
    }
}
