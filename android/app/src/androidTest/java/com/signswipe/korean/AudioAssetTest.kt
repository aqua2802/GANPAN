package com.signswipe.korean

import android.media.MediaPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.signswipe.korean.data.content.AssetContentRepository
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Every bundled MP3 can be opened directly by MediaPlayer (stored uncompressed), so playback never falls back to TTS (FR-CB-02). */
@RunWith(AndroidJUnit4::class)
class AudioAssetTest {
    @Test fun everyAudioFileOpensAndPrepares() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val content = AssetContentRepository(ctx.assets).load()
        val failed = mutableListOf<String>()
        for (c in content.cards) for (path in listOf(c.audioWord, c.audioExample)) {
            val ok = runCatching {
                ctx.assets.openFd("${c.assetRoot}/$path").use { fd ->
                    MediaPlayer().apply { setDataSource(fd.fileDescriptor, fd.startOffset, fd.length); prepare(); release() }
                }
            }.isSuccess
            if (!ok) failed += "${c.id}/$path"
        }
        assertTrue("cannot play: $failed", failed.isEmpty())
    }
}
