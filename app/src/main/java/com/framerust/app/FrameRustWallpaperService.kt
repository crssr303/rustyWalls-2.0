package com.framerust.app

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class FrameRustWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var mediaPlayer: MediaPlayer? = null
        private var currentUri: String = ""

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            initPlayer(holder)
        }

        private fun initPlayer(holder: SurfaceHolder) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            val savedUri = RustBridge.getVideoUri().ifEmpty {
                prefs.getString("video_uri", "") ?: ""
            }
            if (savedUri.isEmpty()) return

            currentUri = savedUri
            releasePlayer()

            try {
                mediaPlayer = MediaPlayer().apply {
                    setSurface(holder.surface)
                    setDataSource(applicationContext, Uri.parse(savedUri))
                    isLooping = true
                    setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    val muted = prefs.getBoolean("is_muted", true)
                    setVolume(if (muted) 0f else 1f, if (muted) 0f else 1f)
                    setOnPreparedListener { mp ->
                        val speed = prefs.getFloat("speed", 1.0f)
                        mp.playbackParams = mp.playbackParams.setSpeed(speed)
                        mp.start()
                    }
                    prepareAsync()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            val prefs = getSharedPreferences("framerust_prefs", Context.MODE_PRIVATE)
            val latestUri = prefs.getString("video_uri", "") ?: ""

            if (visible) {
                if (latestUri != currentUri && surfaceHolder.surface.isValid) {
                    initPlayer(surfaceHolder)
                } else {
                    val muted = prefs.getBoolean("is_muted", true)
                    mediaPlayer?.setVolume(if (muted) 0f else 1f, if (muted) 0f else 1f)
                    if (mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                }
            } else {
                if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        private fun releasePlayer() {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }
}
