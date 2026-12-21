package com.framerust.app

object RustBridge {
    init {
        System.loadLibrary("frame_rust_core")
    }
    external fun setVideoUri(uri: String)
    external fun getVideoUri(): String
    external fun setMuted(muted: Boolean)
    external fun isMuted(): Boolean
    external fun setSpeed(speed: Float)
    external fun getSpeed(): Float
}
