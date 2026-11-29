package com.wl.pacebeat

import android.net.Uri
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wl.pacebeat.audio.AudioPreview
import com.wl.pacebeat.audio.CountdownSynth
import com.wl.pacebeat.audio.LocalAudioStore
import com.wl.pacebeat.data.CountdownConfig
import com.wl.pacebeat.data.CountdownSound
import com.wl.pacebeat.data.SoundProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class AudioFilesTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun importedAudioSurvivesSourceRemovalAndPreviewStopsAutomatically() = runBlocking {
        val source = File(context.cacheDir, "preview-test.wav")
        val pcm = CountdownSynth.music(3)
        val bytes = ByteBuffer.allocate(44 + pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(36 + pcm.size * 2).put("WAVEfmt ".toByteArray())
        bytes.putInt(16).putShort(1).putShort(1).putInt(CountdownSynth.SAMPLE_RATE)
            .putInt(CountdownSynth.SAMPLE_RATE * 2).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(pcm.size * 2)
        pcm.forEach { bytes.putShort(it) }
        source.writeBytes(bytes.array())
        val imported = LocalAudioStore.import(context, Uri.fromFile(source))
        source.delete()
        assertTrue(LocalAudioStore.file(context, imported.fileName).isFile)
        val changes = CopyOnWriteArrayList<Boolean>()
        val durations = CopyOnWriteArrayList<Int>()
        val errors = CopyOnWriteArrayList<String>()
        var preview: AudioPreview? = null
        try {
            instrumentation.runOnMainSync {
                val player = AudioPreview(context, {}, { active, duration ->
                    changes += active
                    if (active) durations += duration
                }, { errors += it })
                preview = player
                player.sound(SoundProfile.CC0_MPC, 160, 2, 0f, 1)
                // Starting a second preview must stop and release the first one before playback begins.
                player.countdown(CountdownConfig(sound = CountdownSound.FILE,
                    audioFile = imported.fileName), 0f)
            }
            // Both previews last ten seconds, independently of the stage's three-second setting.
            assertEquals(listOf(10_000, 10_000), durations.toList())
            SystemClock.sleep(3500)
            assertEquals(listOf(true, false, true), changes.toList())
            val end = SystemClock.elapsedRealtime() + 8500
            while (SystemClock.elapsedRealtime() < end && changes.size < 4) SystemClock.sleep(50)
            assertEquals(listOf(true, false, true, false), changes.toList())
            assertTrue(errors.toString(), errors.isEmpty())
        } finally {
            instrumentation.runOnMainSync { preview?.close() }
            LocalAudioStore.delete(context, imported.fileName)
            source.delete()
        }
    }

    @Test fun invalidAudioIsRejectedWithoutLeavingPartialImports() = runBlocking {
        val source = File(context.cacheDir, "invalid-preview.txt").apply { writeText("not audio") }
        val directory = File(context.filesDir, "countdown_audio")
        val before = directory.list()?.toSet() ?: emptySet<String>()
        try {
            try {
                LocalAudioStore.import(context, Uri.fromFile(source))
                fail("Invalid audio must not be accepted")
            } catch (_: IllegalArgumentException) { }
            assertEquals(before, directory.list()?.toSet() ?: emptySet<String>())
        } finally { source.delete() }
    }
}
