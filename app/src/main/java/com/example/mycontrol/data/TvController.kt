package com.example.mycontrol.data

interface TvController {
    val isConnected: Boolean
    suspend fun connect(tv: SavedTv): Result<Unit>
    suspend fun sendKey(keyCode: Int): Result<Unit>
    suspend fun sendText(text: String): Result<Unit>
    fun disconnect()
    fun release()
}