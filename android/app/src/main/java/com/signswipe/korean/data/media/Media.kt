package com.signswipe.korean.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.util.Log
import android.util.LruCache
import com.signswipe.korean.domain.model.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Decodes sign photos from assets and keeps the last few in memory (NFR-02: the next card is decoded ahead). */
class ImageLoader(private val context: Context) {
    private val cache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cached(card: Card): Bitmap? = cache.get(key(card))

    suspend fun load(card: Card): Bitmap? = cached(card) ?: withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(key(card)).use { BitmapFactory.decodeStream(it) }
        }.onFailure { Log.w(TAG, "image missing for ${card.id}", it) }.getOrNull()?.also { cache.put(key(card), it) }
    }

    private fun key(card: Card) = "${card.assetRoot}/${card.image.path}"

    companion object { private const val TAG = "ImageLoader" }
}

enum class AudioKind { WORD, EXAMPLE }

/** Plays the pre-generated Typecast MP3s (D-17); falls back to the device's Korean TTS when a file is missing (FR-CB-02). */
class AudioPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    /** auto-play is skipped when the phone is on silent or vibrate (FR-CB-03) */
    fun isSilent(): Boolean {
        val am = context.getSystemService(AudioManager::class.java) ?: return false
        return am.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    fun play(card: Card, kind: AudioKind) {
        stop()
        val path = "${card.assetRoot}/${if (kind == AudioKind.WORD) card.audioWord else card.audioExample}"
        val ok = runCatching {
            context.assets.openFd(path).use { fd ->
                player = MediaPlayer().apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    setOnCompletionListener { it.release(); if (player === it) player = null }
                    prepare()
                    start()
                }
            }
        }.isSuccess
        if (!ok) speak(if (kind == AudioKind.WORD) card.ko else card.exampleKo)
    }

    private fun speak(text: String) {
        val engine = tts
        if (engine != null && ttsReady) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sign")
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS && tts?.setLanguage(Locale.KOREAN).let { it != null && it >= 0 }
            if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sign")
        }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }
}
