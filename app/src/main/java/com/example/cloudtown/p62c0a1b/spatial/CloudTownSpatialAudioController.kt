package com.example.cloudtown.p62c0a1b.spatial

import android.content.Context
import android.util.Log
import com.example.cloudtown.p62c0a1b.audio.CloudTownAudioManager
import com.example.cloudtown.p62c0a1b.state.AudioTrack
import com.example.cloudtown.p62c0a1b.state.AudioTrackVolumes
import com.example.cloudtown.p62c0a1b.state.WeatherType
import com.pico.spatial.core.ecs.AmbientAudioComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.audio.AmbisonicsType
import com.pico.spatial.core.ecs.audio.AmbientOrientationMode
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.audio.AudioResourceConfig
import com.pico.spatial.core.ecs.audio.Directivity
import com.pico.spatial.core.ecs.audio.DistanceAttenuationMode
import com.pico.spatial.core.ecs.resource.AudioResource

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG_SPATIAL_AUDIO = "CloudTownSpatialAudio"

/**
 * 原生 PICO Spatial SDK 6.2.8 ECS 3D 空间声场控制器：
 * - 雨声 (`amb_rain.wav`): 绑定在 `cloudRoot` 的 `ObjectAudioComponent`（INVERSE_SQUARED），雨云下方最清晰
 * - 风声 (`amb_wind.wav`): 绑定在 `windmillRoot` 的 `ObjectAudioComponent`（INVERSE_SQUARED），贴近风车扩散
 * - 虫鸣/屋内暖意 (`amb_crickets.wav`): 绑定在 `cottagesRoot` 的 `ObjectAudioComponent`（INVERSE_SQUARED），凑近听细节
 * - 轻音乐 (`amb_music.wav`): 绑定在 `islandRoot` 的 `AmbientAudioComponent`（POSITION_AND_ORIENTATION）
 * - 若设备/模拟器 ECS AudioResource 运行时不可用，记录真实阻断日志并透明回退至 CloudTownAudioManager。
 */
class CloudTownSpatialAudioController(context: Context) {

    private val fallbackAudio = CloudTownAudioManager(context.applicationContext)

    private var rainResource: AudioResource? = null
    private var windResource: AudioResource? = null
    private var cricketsResource: AudioResource? = null
    private var musicResource: AudioResource? = null
    private var tapSfxResource: AudioResource? = null
    private var wishSfxResource: AudioResource? = null
    private var focusSfxResource: AudioResource? = null

    private var rainPlayer: AudioPlayerController? = null
    private var windPlayer: AudioPlayerController? = null
    private var cricketsPlayer: AudioPlayerController? = null
    private var musicPlayer: AudioPlayerController? = null

    private var cloudEntityRef: Entity? = null
    private var windmillEntityRef: Entity? = null
    private var cottagesEntityRef: Entity? = null

    private val fadeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var fadeJob: Job? = null
    private val currentTrackGains = FloatArray(AudioTrack.entries.size) { 0f }

    var ecsAudioReady: Boolean = false
        private set
    var statusSummary: String = "3D声场初始化中"
        private set

    fun bindEntities(
        cloudRoot: Entity?,
        windmillRoot: Entity?,
        cottagesRoot: Entity?,
        islandRoot: Entity?,
    ): String {
        if (cloudRoot == null || windmillRoot == null || cottagesRoot == null || islandRoot == null) {
            statusSummary = "等待 3D 实体就绪"
            return statusSummary
        }
        cloudEntityRef = cloudRoot
        windmillEntityRef = windmillRoot
        cottagesEntityRef = cottagesRoot

        val result = runCatching {
            val loopCfg = AudioResourceConfig(
                "",
                AmbisonicsType.NONE,
                false,
                true,
            )
            val sfxCfg = AudioResourceConfig(
                "",
                AmbisonicsType.NONE,
                false,
                false,
            )

            rainResource = AudioResource.load("rain_loop", "asset://audio/amb_rain.wav", LoadType.FROM_ASSETS, loopCfg)
            windResource = AudioResource.load("wind_loop", "asset://audio/amb_wind.wav", LoadType.FROM_ASSETS, loopCfg)
            cricketsResource = AudioResource.load("crickets_loop", "asset://audio/amb_crickets.wav", LoadType.FROM_ASSETS, loopCfg)
            musicResource = AudioResource.load("music_loop", "asset://audio/amb_music.wav", LoadType.FROM_ASSETS, loopCfg)

            tapSfxResource = AudioResource.load("cloud_tap", "asset://audio/cloud_tap.wav", LoadType.FROM_ASSETS, sfxCfg)
            wishSfxResource = AudioResource.load("wish_done", "asset://audio/wish_complete.wav", LoadType.FROM_ASSETS, sfxCfg)
            focusSfxResource = AudioResource.load("focus_done", "asset://audio/focus_complete.wav", LoadType.FROM_ASSETS, sfxCfg)

            cloudRoot.components.set(
                ObjectAudioComponent(
                    1.0f,
                    Directivity(0.25f, 0.90f),
                    DistanceAttenuationMode.INVERSE_SQUARED,
                    0.75f,
                    0.22f,
                )
            )
            windmillRoot.components.set(
                ObjectAudioComponent(
                    1.0f,
                    Directivity(0.15f, 0.70f),
                    DistanceAttenuationMode.INVERSE_SQUARED,
                    0.80f,
                    0.20f,
                )
            )
            cottagesRoot.components.set(
                ObjectAudioComponent(
                    1.0f,
                    Directivity(0.10f, 0.55f),
                    DistanceAttenuationMode.INVERSE_SQUARED,
                    0.85f,
                    0.28f,
                )
            )
            islandRoot.components.set(
                AmbientAudioComponent(
                    0.85f,
                    AmbientOrientationMode.POSITION_AND_ORIENTATION,
                )
            )

            rainPlayer = rainResource?.let { res ->
                cloudRoot.prepareAudio(res).also { it.setLoop(true) }
            }
            windPlayer = windResource?.let { res ->
                windmillRoot.prepareAudio(res).also { it.setLoop(true) }
            }
            cricketsPlayer = cricketsResource?.let { res ->
                cottagesRoot.prepareAudio(res).also { it.setLoop(true) }
            }
            musicPlayer = musicResource?.let { res ->
                islandRoot.prepareAudio(res).also { it.setLoop(true) }
            }

            ecsAudioReady = (rainPlayer != null && windPlayer != null && cricketsPlayer != null && musicPlayer != null)
            Log.i(
                TAG_SPATIAL_AUDIO,
                "ECS ObjectAudio/AmbientAudio bound: ecsAudioReady=$ecsAudioReady " +
                    "rain=${rainPlayer != null} wind=${windPlayer != null} " +
                    "crickets=${cricketsPlayer != null} music=${musicPlayer != null}",
            )
        }.onFailure { err ->
            ecsAudioReady = false
            Log.w(TAG_SPATIAL_AUDIO, "ECS spatial audio bind failed, using 2D/4-track fallback: ${err.message}", err)
        }

        statusSummary = if (result.isSuccess && ecsAudioReady) {
            "ECS 3D 空间声场已就绪（云/风车/小屋独立定位）"
        } else {
            "ECS 音频受限，已切 4 轨混音（${result.exceptionOrNull()?.javaClass?.simpleName ?: "不可用"}）"
        }
        return statusSummary
    }

    fun syncAudio(
        weather: WeatherType,
        enabled: Boolean,
        volumes: AudioTrackVolumes,
        isLeanedIn: Boolean,
    ) {
        if (!ecsAudioReady) {
            fallbackAudio.syncAudio(weather, enabled, volumes)
            return
        }

        val detailBoost = if (isLeanedIn) 1.22f else 1.0f
        val targetGains = if (!enabled) {
            floatArrayOf(0f, 0f, 0f, 0f)
        } else {
            floatArrayOf(
                (volumes.volumeOf(AudioTrack.RAIN) * weight(weather, AudioTrack.RAIN) * detailBoost).coerceIn(0f, 1f),
                (volumes.volumeOf(AudioTrack.WIND) * weight(weather, AudioTrack.WIND) * detailBoost).coerceIn(0f, 1f),
                (volumes.volumeOf(AudioTrack.CRICKETS) * weight(weather, AudioTrack.CRICKETS) * detailBoost).coerceIn(0f, 1f),
                (volumes.volumeOf(AudioTrack.MUSIC) * weight(weather, AudioTrack.MUSIC)).coerceIn(0f, 1f),
            )
        }

        val players = arrayOf(rainPlayer, windPlayer, cricketsPlayer, musicPlayer)
        fadeJob?.cancel()
        val startGains = currentTrackGains.copyOf()
        fadeJob = fadeScope.launch {
            val steps = 20
            val stepMs = 50L // 共计约 1.0 秒平滑淡入淡出
            for (s in 1..steps) {
                if (!isActive) break
                val frac = s / steps.toFloat()
                for (i in 0..3) {
                    val ctrl = players[i] ?: continue
                    val gain = (startGains[i] + (targetGains[i] - startGains[i]) * frac).coerceIn(0f, 1f)
                    currentTrackGains[i] = gain
                    runCatching {
                        if (gain > 0.01f && !ctrl.isPlaying()) ctrl.play()
                        ctrl.setVolume(gain)
                        if (s == steps && gain <= 0.01f && ctrl.isPlaying()) ctrl.pause()
                    }.onFailure { err ->
                        Log.w(TAG_SPATIAL_AUDIO, "AudioPlayerController fade failed: ${err.message}")
                    }
                }
                if (s < steps) delay(stepMs)
            }
        }
    }

    fun playCloudTap() {
        val playedEcs = tapSfxResource?.let { res ->
            runCatching { cloudEntityRef?.playAudio(res) != null }.getOrDefault(false)
        } ?: false
        if (!playedEcs) fallbackAudio.playCloudTap()
    }

    fun playWishComplete() {
        val playedEcs = wishSfxResource?.let { res ->
            runCatching { cottagesEntityRef?.playAudio(res) != null }.getOrDefault(false)
        } ?: false
        if (!playedEcs) fallbackAudio.playWishComplete()
    }

    fun playFocusComplete() {
        val playedEcs = focusSfxResource?.let { res ->
            runCatching { windmillEntityRef?.playAudio(res) != null }.getOrDefault(false)
        } ?: false
        if (!playedEcs) fallbackAudio.playFocusComplete()
    }

    fun release() {
        fadeJob?.cancel()
        fadeScope.cancel()
        listOf(rainPlayer, windPlayer, cricketsPlayer, musicPlayer).forEach {
            runCatching { it?.stop() }
            runCatching { it?.close() }
        }
        listOf(
            rainResource, windResource, cricketsResource, musicResource,
            tapSfxResource, wishSfxResource, focusSfxResource,
        ).forEach { runCatching { it?.close() } }
        rainPlayer = null
        windPlayer = null
        cricketsPlayer = null
        musicPlayer = null
        fallbackAudio.release()
    }

    private fun weight(weather: WeatherType, track: AudioTrack): Float = when (weather) {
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
