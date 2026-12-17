package com.example.cloudtown.p62c0a1b.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.cloudtown.p62c0a1b.CLOUD_TOWN_STAGE_ID
import com.example.cloudtown.p62c0a1b.audio.CloudTownAudioManager
import com.example.cloudtown.p62c0a1b.spatial.CloudTown3DViewport
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * 《云朵小镇 · Cloud Town》桌前上帝视角微缩沙盘主编排：
 * - 上方开放空间：黏土绘本风 3D 主舞台 + 10 个生命居民 + 天际日月 + 立体云朵
 * - 左窗：「气象与氛围控制台」（天气切换、四轨环境音混音、专注计时）
 * - 中窗：「因果观测台」（心愿进度 + 实时因果连锁时间流卡片）
 * - 右窗：「云端手账」（五枚印章、完整无省略装饰列表、云端明信片与重新开始）
 */
@Composable
fun CloudTownExperience(stateHolder: CloudTownStateHolder) {
    val uiState by stateHolder.uiState.collectAsState()
    val palette = rememberCloudTownPalette(
        weather = uiState.currentWeather,
        isCelebration = uiState.isCelebration,
    )
    val context = LocalContext.current
    val spatialNavigator = LocalSpatialNavigator.current
    val audioManager = remember(context) { CloudTownAudioManager(context.applicationContext) }

    LaunchedEffect(Unit) {
        runCatching {
            spatialNavigator.openStage(CLOUD_TOWN_STAGE_ID, StageStyle.Full)
        }
    }

    LaunchedEffect(uiState.currentWeather, uiState.isAmbienceEnabled, uiState.audioVolumes) {
        audioManager.syncAudio(
            weather = uiState.currentWeather,
            enabled = uiState.isAmbienceEnabled,
            volumes = uiState.audioVolumes,
        )
    }

    LaunchedEffect(uiState.cloudBounceTick) {
        if (uiState.cloudBounceTick > 0) audioManager.playCloudTap()
    }

    LaunchedEffect(uiState.wishCompleteTick) {
        if (uiState.wishCompleteTick > 0) audioManager.playWishComplete()
    }

    LaunchedEffect(uiState.focusCompleteTick) {
        if (uiState.focusCompleteTick > 0) audioManager.playFocusComplete()
    }

    // 真实 1 秒专注计时驱动太阳缓沉与完成触发
    LaunchedEffect(uiState.focusRunning) {
        while (uiState.focusRunning && isActive) {
            delay(1000L)
            stateHolder.tickFocusSecond()
        }
    }

    DisposableEffect(audioManager) {
        onDispose { audioManager.release() }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 上方：桌前 3D 微缩景观主舞台
        CloudTown3DViewport(
            uiState = uiState,
            onTapInteractable = stateHolder::onTapObject,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.84f),
        )

        // 中窗：「因果观测台」
        WishCenterWindow(
            uiState = uiState,
            palette = palette,
            onToggleWeatherWindow = stateHolder::setWeatherWindowVisible,
            onToggleAtlasWindow = stateHolder::setAtlasWindowVisible,
            modifier = Modifier
                .width(520.dp)
                .height(154.dp),
        )
    }

    // 左窗：「气象与氛围控制台」
    if (uiState.showWeatherWindow) {
        Augment(
            anchor = NormalizedPoint3D.LeftFront,
            alignment = AugmentContentAlignment.CenterRight,
            offset = DpOffset3D((-110).dp, 18.dp, 64.dp),
            rotation3D = Rotation3D(18f, RotationAxis3D.Y),
            cornerRadius = 18.dp,
            enableMaterialBackground = false,
            focusable = true,
        ) {
            PicoTheme {
                WeatherControlWindow(
                    uiState = uiState,
                    palette = palette,
                    onSelectWeather = stateHolder::selectWeather,
                    onToggleAmbience = stateHolder::setAmbienceEnabled,
                    onCycleTrackVolume = stateHolder::cycleTrackVolume,
                    onSelectFocusPreset = stateHolder::selectFocusPreset,
                    onToggleFocusTimer = stateHolder::toggleFocusTimer,
                )
            }
        }
    }

    // 右窗：「云端手账」
    if (uiState.showAtlasWindow) {
        Augment(
            anchor = NormalizedPoint3D.RightFront,
            alignment = AugmentContentAlignment.CenterLeft,
            offset = DpOffset3D(110.dp, 18.dp, 64.dp),
            rotation3D = Rotation3D(-18f, RotationAxis3D.Y),
            cornerRadius = 18.dp,
            enableMaterialBackground = false,
            focusable = true,
        ) {
            PicoTheme {
                SeasonAtlasWindow(
                    uiState = uiState,
                    palette = palette,
                    onSelectPostcard = stateHolder::selectPostcard,
                    onRestart = stateHolder::restartTown,
                )
            }
        }
    }
}
