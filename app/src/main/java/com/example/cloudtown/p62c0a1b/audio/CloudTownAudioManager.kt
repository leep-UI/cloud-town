package com.example.cloudtown.p62c0a1b.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import com.example.cloudtown.p62c0a1b.state.AudioTrack
import com.example.cloudtown.p62c0a1b.state.AudioTrackVolumes
import com.example.cloudtown.p62c0a1b.state.WeatherType

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG_AUDIO = "CloudTownAudio"

/**
 * 《云朵小镇》四轨程序化混音与即时提示音管理器：
 * - 四轨独立循环播放器：雨声(amb_rain.wav)、风声(amb_wind.wav)、虫鸣(amb_crickets.wav)、轻音乐(amb_music.wav)
 * - SoundPool 负责点击云朵(cloud_tap.wav)、完成心愿(wish_complete.wav)与专注完成颂钵(focus_complete.wav)
 */
class CloudTownAudioManager(private val context: Context) {

    private class LoopTrackPlayer(
        val track: AudioTrack,
        val assetPath: String,
    ) {
        var player: MediaPlayer? = null
        var isPrepared: Boolean = false
        var lastGain: Float = -1f
    }

    private val tracks = listOf(
        LoopTrackPlayer(AudioTrack.RAIN, "audio/amb_rain.wav"),
        LoopTrackPlayer(AudioTrack.WIND, "audio/amb_wind.wav"),
        LoopTrackPlayer(AudioTrack.CRICKETS, "audio/amb_crickets.wav"),
        LoopTrackPlayer(AudioTrack.MUSIC, "audio/amb_music.wav"),
    )

    private val soundPool: SoundPool
    private val cloudTapSoundId: Int
    private val wishCompleteSoundId: Int
    private val focusCompleteSoundId: Int
    private val fadeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var fadeJob: Job? = null
    private val currentGains = FloatArray(AudioTrack.entries.size) { 0f }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(attrs)
            .build()

        cloudTapSoundId = loadSfx("audio/cloud_tap.wav")
        wishCompleteSoundId = loadSfx("audio/wish_complete.wav")
        focusCompleteSoundId = loadSfx("audio/focus_complete.wav")
        Log.i(
            TAG_AUDIO,
            "Initialized 4-track CloudTownAudioManager: cloudTap=$cloudTapSoundId wish=$wishCompleteSoundId focus=$focusCompleteSoundId",
        )
    }

    private fun loadSfx(assetPath: String): Int {
        return try {
            context.assets.openFd(assetPath).use { afd ->
                soundPool.load(afd, 1)
            }
        } catch (e: Exception) {
            Log.e(TAG_AUDIO, "Failed to load SFX $assetPath", e)
            0
        }
    }

    fun syncAudio(
        weather: WeatherType,
        enabled: Boolean,
        volumes: AudioTrackVolumes,
    ) {
        val targetGains = if (!enabled) {
            FloatArray(tracks.size) { 0f }
        } else {
            FloatArray(tracks.size) { idx ->
                val track = tracks[idx].track
                (volumes.volumeOf(track).coerceIn(0f, 1f) * weatherWeightForTrack(weather, track)).coerceIn(0f, 1f)
            }
        }
        fadeJob?.cancel()
        val startGains = currentGains.copyOf()
        fadeJob = fadeScope.launch {
            val steps = 20
            val stepMs = 50L
            for (s in 1..steps) {
                if (!isActive) break
                val frac = s / steps.toFloat()
                tracks.forEachIndexed { i, loop ->
                    val gain = (startGains[i] + (targetGains[i] - startGains[i]) * frac).coerceIn(0f, 1f)
                    currentGains[i] = gain
                    updateTrackPlayback(loop, gain)
                }
                if (s < steps) delay(stepMs)
            }
        }
    }

    private fun weatherWeightForTrack(weather: WeatherType, track: AudioTrack): Float {
        return when (weather) {
            WeatherType.SUNNY -> when (track) {
                AudioTrack.RAIN -> 0.12f
                AudioTrack.WIND -> 0.35f
                AudioTrack.CRICKETS -> 0.22f
                AudioTrack.MUSIC -> 0.85f
            }
            WeatherType.RAIN -> when (track) {
                AudioTrack.RAIN -> 1.00f
                AudioTrack.WIND -> 0.36f
                AudioTrack.CRICKETS -> 0.10f
                AudioTrack.MUSIC -> 0.50f
            }
            WeatherType.SNOW -> when (track) {
                AudioTrack.RAIN -> 0.10f
                AudioTrack.WIND -> 0.45f
                AudioTrack.CRICKETS -> 0.10f
                AudioTrack.MUSIC -> 0.88f
            }
            WeatherType.WIND -> when (track) {
                AudioTrack.RAIN -> 0.12f
                AudioTrack.WIND -> 1.00f
                AudioTrack.CRICKETS -> 0.15f
                AudioTrack.MUSIC -> 0.55f
            }
            WeatherType.NIGHT -> when (track) {
                AudioTrack.RAIN -> 0.10f
                AudioTrack.WIND -> 0.25f
                AudioTrack.CRICKETS -> 0.95f
                AudioTrack.MUSIC -> 0.72f
            }
        }
    }

    private fun updateTrackPlayback(loop: LoopTrackPlayer, gain: Float) {
        if (gain <= 0.01f) {
            pauseTrack(loop)
            return
        }
        val existing = loop.player
        if (existing != null && loop.isPrepared) {
            runCatching {
                existing.setVolume(gain, gain)
                if (!existing.isPlaying) {
                    existing.start()
                    Log.i(TAG_AUDIO, "Resumed track ${loop.track.displayName} gain=$gain")
                } else if (kotlin.math.abs(loop.lastGain - gain) > 0.05f) {
                    Log.i(TAG_AUDIO, "Adjusted track ${loop.track.displayName} gain=$gain")
                }
                loop.lastGain = gain
            }
            return
        }

        releaseTrack(loop)
        try {
            val afd = context.assets.openFd(loop.assetPath)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                isLooping = true
                setVolume(gain, gain)
                prepare()
                start()
            }
            afd.close()
            loop.player = player
            loop.isPrepared = true
            loop.lastGain = gain
            Log.i(TAG_AUDIO, "Started track ${loop.track.displayName} (${loop.assetPath}) gain=$gain")
        } catch (e: Exception) {
            Log.e(TAG_AUDIO, "Failed starting track ${loop.assetPath}", e)
            releaseTrack(loop)
        }
    }

    fun playCloudTap() {
        if (cloudTapSoundId != 0) {
            soundPool.play(cloudTapSoundId, 0.85f, 0.85f, 1, 0, 1.0f)
            Log.i(TAG_AUDIO, "Played cloud_tap.wav")
        }
    }

    fun playWishComplete() {
        if (wishCompleteSoundId != 0) {
            soundPool.play(wishCompleteSoundId, 0.90f, 0.90f, 2, 0, 1.0f)
            Log.i(TAG_AUDIO, "Played wish_complete.wav")
        }
    }

    fun playFocusComplete() {
        if (focusCompleteSoundId != 0) {
            soundPool.play(focusCompleteSoundId, 0.92f, 0.92f, 3, 0, 1.0f)
            Log.i(TAG_AUDIO, "Played focus_complete.wav")
        }
    }

    private fun pauseTrack(loop: LoopTrackPlayer) {
        val player = loop.player ?: return
        runCatching {
            if (loop.isPrepared && player.isPlaying) {
                player.pause()
            }
        }
    }

    private fun releaseTrack(loop: LoopTrackPlayer) {
        val player = loop.player
        loop.player = null
        loop.isPrepared = false
        loop.lastGain = -1f
        if (player != null) {
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
    }

    fun release() {
        fadeJob?.cancel()
        fadeScope.cancel()
        tracks.forEach { releaseTrack(it) }
        runCatching { soundPool.release() }
    }
}
