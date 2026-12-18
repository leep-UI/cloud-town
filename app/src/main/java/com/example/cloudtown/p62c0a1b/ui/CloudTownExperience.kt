package com.example.cloudtown.p62c0a1b.ui

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudtown.p62c0a1b.CLOUD_TOWN_ATLAS_WIN_ID
import com.example.cloudtown.p62c0a1b.CLOUD_TOWN_CAUSAL_WIN_ID
import com.example.cloudtown.p62c0a1b.CLOUD_TOWN_STAGE_ID
import com.example.cloudtown.p62c0a1b.CLOUD_TOWN_WEATHER_WIN_ID
import com.example.cloudtown.p62c0a1b.spatial.CloudTown3DViewport
import com.example.cloudtown.p62c0a1b.spatial.CloudTownHmdTracker
import com.example.cloudtown.p62c0a1b.spatial.CloudTownPlaneSensor
import com.example.cloudtown.p62c0a1b.spatial.CloudTownSpatialAudioController
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TAG_MR = "CloudTownMR"

/**
 * 《云朵小镇 · Cloud Town》原生 MR 治愈角落主编排：
 * - StageStyle.Mixed 开启真实 MR 透视背景 + PlaneTrackingManager 扫描真实桌面
 * - 3D 体积主舞台（70%-80% 宽） + 3 座可折叠/拖拽/独立摆放悬浮窗：
 *   1) 首次进入默认克制：主舞台 + 左窗「气象与氛围控制台」突出；中/右窗收起为极简入口胶囊
 *   2) 轻柔入场引导提示：拖动云朵至花圃降雨 · 拨动太阳球切换昼夜
 *   3) 窗口支持手势拖拽调节三维位置与深度，或点击「独立」弹出 PICO OS 6 独立浮窗自由摆放
 */
@Composable
fun CloudTownExperience(stateHolder: CloudTownStateHolder) {
    val uiState by stateHolder.uiState.collectAsState()
    val palette = rememberCloudTownPalette(
        weather = uiState.currentWeather,
        dayPhase = uiState.dayPhase,
        isCelebration = uiState.isCelebration,
    )
    val context = LocalContext.current
    val density = LocalDensity.current
    val spatialNavigator = LocalSpatialNavigator.current
    val spatialAudio = remember(context) { CloudTownSpatialAudioController(context.applicationContext) }
    val hmdTracker = remember { CloudTownHmdTracker() }

    // 环绕浮窗可手势拖拽的三维偏移（CenterLeft/CenterRight 向内收缩，1220x1080 下 1920x1080 零裁切同框）
    var leftWinOffset by remember { mutableStateOf(DpOffset3D(64.dp, 0.dp, 34.dp)) }
    var rightWinOffset by remember { mutableStateOf(DpOffset3D((-64).dp, 0.dp, 34.dp)) }
    var causalWinOffset by remember { mutableStateOf(DpOffset3D(0.dp, 0.dp, 34.dp)) }

    // 1. 打开原生 MR 透视 Mixed Stage
    LaunchedEffect(Unit) {
        val result = runCatching {
            spatialNavigator.openStage(CLOUD_TOWN_STAGE_ID, StageStyle.Mixed)
        }
        Log.i(TAG_MR, "openStage(Mixed) result=$result")
    }

    // 2. 启动 MR 桌面平面检测感测
    LaunchedEffect(context) {
        CloudTownPlaneSensor.monitorTablePlanes(context.applicationContext) { detected, status, _ ->
            stateHolder.onMrPlaneStatusChanged(detected, status)
        }
    }

    // 3. 同步 3D 空间声场与 4 轨混音（含用户凑近细节增益）
    LaunchedEffect(
        uiState.currentWeather,
        uiState.isAmbienceEnabled,
        uiState.audioVolumes,
        uiState.isUserLeanedIn,
        uiState.spatialAudioEngineStatus,
    ) {
        spatialAudio.syncAudio(
            weather = uiState.currentWeather,
            enabled = uiState.isAmbienceEnabled,
            volumes = uiState.audioVolumes,
            isLeanedIn = uiState.isUserLeanedIn,
        )
    }

    LaunchedEffect(uiState.cloudBounceTick) {
        if (uiState.cloudBounceTick > 0) spatialAudio.playCloudTap()
    }
    LaunchedEffect(uiState.wishCompleteTick) {
        if (uiState.wishCompleteTick > 0) spatialAudio.playWishComplete()
    }
    LaunchedEffect(uiState.focusCompleteTick) {
        if (uiState.focusCompleteTick > 0) spatialAudio.playFocusComplete()
    }

    // 真实 1 秒专注计时驱动太阳缓沉与完成触发
    LaunchedEffect(uiState.focusRunning) {
        while (uiState.focusRunning && isActive) {
            delay(1000L)
            stateHolder.tickFocusSecond()
        }
    }

    DisposableEffect(spatialAudio) {
        onDispose {
            CloudTownPlaneSensor.stop()
            spatialAudio.release()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 中央 3D 体积主舞台（70%–80% 正前方视觉占比）
        CloudTown3DViewport(
            uiState = uiState,
            spatialAudio = spatialAudio,
            hmdTracker = hmdTracker,
            onTapInteractable = stateHolder::onTapObject,
            onCloudDragged = stateHolder::onCloudDragged,
            onSunOrbScrubbed = stateHolder::onSunOrbScrubbed,
            onWindmillSwiped = stateHolder::onWindmillSwiped,
            onHmdProximityChanged = stateHolder::onHmdProximityChanged,
            onSpatialAudioStatusChanged = stateHolder::onSpatialAudioStatusChanged,
            modifier = Modifier.fillMaxSize(),
        )
    }

    // 首次进入轻柔一句话引导条（置于前平面 z=1.0f 顶部 y=0.14f，绝不被 3D 云朵遮挡）
    if (uiState.onboardingActive) {
        Augment(
            anchor = NormalizedPoint3D(0.5f, 0.14f, 1.0f),
            alignment = AugmentContentAlignment.TopCenter,
            offset = DpOffset3D(0.dp, 0.dp, 40.dp),
            cornerRadius = 16.dp,
            enableMaterialBackground = false,
            focusable = true,
        ) {
            PicoTheme {
                CloudTownGlassPanel(
                    palette = palette,
                    cornerRadius = 16.dp,
                    highlighted = true,
                    modifier = Modifier.height(44.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "拖动云朵至花圃降雨 · 拨动太阳球切昼夜 · 凑近听空间声场",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.bodyMedium,
                            color = palette.titleColor,
                        )
                        MiniWindowActionChip(
                            label = "知道了",
                            semantic = "关闭引导提示",
                            palette = palette,
                            onClick = stateHolder::dismissOnboarding,
                        )
                    }
                }
            }
        }
    }

    // 窗口一：左前「气象与氛围控制台」（默认突出，支持收起成极小胶囊、手势拖拽或弹出独立浮窗）
    Augment(
        anchor = NormalizedPoint3D.LeftFront,
        alignment = AugmentContentAlignment.CenterLeft,
        offset = leftWinOffset,
        rotation3D = Rotation3D(18f, RotationAxis3D.Y),
        cornerRadius = 20.dp,
        enableMaterialBackground = false,
        focusable = true,
    ) {
        PicoTheme {
            if (uiState.showWeatherWindow) {
                Box(
                    modifier = Modifier.pointerInput(density) {
                        detectSpatialDragGesture(context = context) { dragVal ->
                            val dragDelta = dragVal.dragAmount
                            val dpScale = 1f / density.density
                            leftWinOffset = DpOffset3D(
                                x = (leftWinOffset.x.value + dragDelta.x * dpScale).dp,
                                y = (leftWinOffset.y.value - dragDelta.y * dpScale).dp,
                                z = (leftWinOffset.z.value + dragDelta.z * dpScale).dp,
                            )
                        }
                    },
                ) {
                    WeatherControlWindow(
                        uiState = uiState,
                        palette = palette,
                        onSelectWeather = stateHolder::selectWeather,
                        onToggleAmbience = stateHolder::setAmbienceEnabled,
                        onSetTrackVolume = stateHolder::setTrackVolume,
                        onSelectFocusPreset = stateHolder::selectFocusPreset,
                        onToggleFocusTimer = stateHolder::toggleFocusTimer,
                        onCollapse = {
                            Log.i("CloudTownUI", "setWeatherWindowVisible(false)")
                            stateHolder.setWeatherWindowVisible(false)
                        },
                        onDetach = {
                            spatialNavigator.openWindowContainer(CLOUD_TOWN_WEATHER_WIN_ID, "weather", null)
                        },
                    )
                }
            } else {
                CollapsedEntryPill(
                    label = "气象台 · ${uiState.currentWeather.displayName}",
                    semantic = "展开气象控制台",
                    palette = palette,
                    onClick = {
                        Log.i("CloudTownUI", "setWeatherWindowVisible(true)")
                        stateHolder.setWeatherWindowVisible(true)
                    },
                )
            }
        }
    }

    // 窗口二：下方前缘「因果观测台」（首次克制收起为极简胶囊，z=1.0f 前平面确保完整可见）
    Augment(
        anchor = NormalizedPoint3D(0.5f, 0.81f, 1.0f),
        alignment = AugmentContentAlignment.BottomCenter,
        offset = causalWinOffset,
        rotation3D = Rotation3D(-4f, RotationAxis3D.X),
        cornerRadius = 20.dp,
        enableMaterialBackground = false,
        focusable = true,
    ) {
        PicoTheme {
            if (uiState.showCausalWindow) {
                Box(
                    modifier = Modifier.pointerInput(density) {
                        detectSpatialDragGesture(context = context) { dragVal ->
                            val dragDelta = dragVal.dragAmount
                            val dpScale = 1f / density.density
                            causalWinOffset = DpOffset3D(
                                x = (causalWinOffset.x.value + dragDelta.x * dpScale).dp,
                                y = (causalWinOffset.y.value - dragDelta.y * dpScale).dp,
                                z = (causalWinOffset.z.value + dragDelta.z * dpScale).dp,
                            )
                        }
                    },
                ) {
                    WishCenterWindow(
                        uiState = uiState,
                        palette = palette,
                        onToggleWeatherWindow = stateHolder::setWeatherWindowVisible,
                        onToggleAtlasWindow = stateHolder::setAtlasWindowVisible,
                        onCollapse = {
                            Log.i("CloudTownUI", "setCausalWindowVisible(false)")
                            stateHolder.setCausalWindowVisible(false)
                        },
                        onDetach = {
                            spatialNavigator.openWindowContainer(CLOUD_TOWN_CAUSAL_WIN_ID, "causal", null)
                        },
                        modifier = Modifier
                            .width(548.dp)
                            .height(172.dp),
                    )
                }
            } else {
                CollapsedEntryPill(
                    label = "因果观测台 · ${uiState.causalHeadline} · ${uiState.completedWishCount}/5 ▸",
                    semantic = "展开因果观测台",
                    palette = palette,
                    onClick = {
                        Log.i("CloudTownUI", "setCausalWindowVisible(true)")
                        stateHolder.setCausalWindowVisible(true)
                    },
                )
            }
        }
    }

    // 窗口三：右前「云端手账 / 愿望信箱」（首次克制收起，回望/明信片弹出时自动亮起展开）
    Augment(
        anchor = NormalizedPoint3D.RightFront,
        alignment = AugmentContentAlignment.CenterRight,
        offset = rightWinOffset,
        rotation3D = Rotation3D(-18f, RotationAxis3D.Y),
        cornerRadius = 20.dp,
        enableMaterialBackground = false,
        focusable = true,
    ) {
        PicoTheme {
            if (uiState.showAtlasWindow) {
                Box(
                    modifier = Modifier.pointerInput(density) {
                        detectSpatialDragGesture(context = context) { dragVal ->
                            val dragDelta = dragVal.dragAmount
                            val dpScale = 1f / density.density
                            rightWinOffset = DpOffset3D(
                                x = (rightWinOffset.x.value + dragDelta.x * dpScale).dp,
                                y = (rightWinOffset.y.value - dragDelta.y * dpScale).dp,
                                z = (rightWinOffset.z.value + dragDelta.z * dpScale).dp,
                            )
                        }
                    },
                ) {
                    SeasonAtlasWindow(
                        uiState = uiState,
                        palette = palette,
                        onSelectPostcard = stateHolder::selectPostcard,
                        onRestart = stateHolder::restartTown,
                        onCollapse = {
                            Log.i("CloudTownUI", "setAtlasWindowVisible(false)")
                            stateHolder.setAtlasWindowVisible(false)
                        },
                        onDetach = {
                            spatialNavigator.openWindowContainer(CLOUD_TOWN_ATLAS_WIN_ID, "atlas", null)
                        },
                    )
                }
            } else {
                CollapsedEntryPill(
                    label = "云端手账 · ${uiState.postcards.size}封 ▸",
                    semantic = "展开云端手账",
                    palette = palette,
                    onClick = {
                        Log.i("CloudTownUI", "setAtlasWindowVisible(true)")
                        stateHolder.setAtlasWindowVisible(true)
                    },
                )
            }
        }
    }
}

@Composable
private fun CollapsedEntryPill(
    label: String,
    semantic: String,
    palette: CloudTownPalette,
    onClick: () -> Unit,
) {
    CloudTownGlassPanel(
        palette = palette,
        cornerRadius = 16.dp,
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = semantic },
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                style = PicoTheme.typography.labelLarge,
                color = palette.titleColor,
                maxLines = 1,
            )
        }
    }
}
