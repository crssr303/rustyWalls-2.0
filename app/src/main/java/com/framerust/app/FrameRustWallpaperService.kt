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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector

class FrameRustWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OptimizedMediaEngine()

    inner class OptimizedMediaEngine : Engine() {
        private var exoPlayer: ExoPlayer? = null
        private var currentUri: String = ""
        private var currentRotation: Int = 0

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            loadWallpaper(holder)
        }

        private fun isImageFile(uriStr: String): Boolean {
            if (uriStr.isEmpty()) return false
            val mime = contentResolver.getType(Uri.parse(uriStr)) ?: ""
            return mime.startsWith("image/") ||
                uriStr.lowercase().endsWith(".jpg") ||
                uriStr.lowercase().endsWith(".jpeg") ||
                uriStr.lowercase().endsWith(".png") ||
                uriStr.lowercase().endsWith(".webp")
        }

        private fun loadWallpaper(holder: SurfaceHolder) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            val savedUri = RustBridge.getVideoUri().ifEmpty {
                prefs.getString("video_uri", "") ?: ""
            }
            val rotation = prefs.getInt("rotation", 0)
            if (savedUri.isEmpty()) return

            currentUri = savedUri
            currentRotation = rotation
            releasePlayer()

            if (isImageFile(savedUri)) {
                drawStaticImage(holder, savedUri, rotation)
            } else {
                startExoPlayer(holder, savedUri)
            }
        }

        private fun drawStaticImage(holder: SurfaceHolder, uriStr: String, rotation: Int) {
            try {
                contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                    val rawBitmap = BitmapFactory.decodeStream(stream) ?: return
                    val bitmap = if (rotation != 0) {
                        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                        Bitmap.createBitmap(
                            rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
                        )
                    } else rawBitmap

                    val canvas = holder.lockCanvas() ?: return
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

        @OptIn(UnstableApi::class)
        private fun startExoPlayer(holder: SurfaceHolder, uriStr: String) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            try {
                // Cap decoding resolution to 1080x2400 to prevent 4K overheating & frame drops
                val trackSelector = DefaultTrackSelector(applicationContext).apply {
                    parameters = buildUponParameters()
                        .setMaxVideoSize(1080, 2400)
                        .build()
                }

                exoPlayer = ExoPlayer.Builder(applicationContext)
                    .setTrackSelector(trackSelector)
                    .build()
                    .apply {
                        setVideoSurface(holder.surface)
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
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

            if (visible) {
                if ((latestUri != currentUri || latestRot != currentRotation) && surfaceHolder.surface.isValid) {
                    loadWallpaper(surfaceHolder)
                } else if (!isImageFile(currentUri)) {
                    // Auto-pause if Battery Saver mode is turned on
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
                // Immediately pauses when screen turns off or inside apps -> 0% battery drain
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
