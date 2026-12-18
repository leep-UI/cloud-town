package com.example.cloudtown.p62c0a1b.spatial

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.example.cloudtown.p62c0a1b.state.CloudTownUiState
import com.example.cloudtown.p62c0a1b.state.TownDecoration
import com.example.cloudtown.p62c0a1b.state.TownInteractable
import com.example.cloudtown.p62c0a1b.state.WeatherType
import com.pico.spatial.core.ecs.AccessibilityComponent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.setAccessibilityActions
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val TAG_GESTURE = "CloudTownGesture"

/**
 * 《云朵小镇 · Cloud Town》原生 MR 3D 体积主舞台：
 * - 占正前方 70%–80% 视觉宽度，配合 StageStyle.Mixed 悬浮在真实房间/桌面上
 * - 原生 3D 主舞台（占正前方 70%–80% 视觉宽度）+ StageStyle.Mixed 悬浮于真实环境之上
 * - 原生 HMDTrackingProvider：实时计算头显 6DoF 位姿用于「身体凑近张望」与「破壁精准抬头回望」
 * - 10 个包含红帽/黄帽/蓝围巾三位标志性角色的黏土居民 + 3D 心愿气泡 + 首次进入云朵呼吸光晕
 */
@Composable
fun CloudTown3DViewport(
    uiState: CloudTownUiState,
    spatialAudio: CloudTownSpatialAudioController,
    hmdTracker: CloudTownHmdTracker,
    onTapInteractable: (TownInteractable) -> Unit,
    onCloudDragged: (Float, Float, Boolean) -> Unit,
    onSunOrbScrubbed: (Float) -> Unit,
    onWindmillSwiped: (Float) -> Unit,
    onHmdProximityChanged: (Float, Boolean) -> Unit,
    onSpatialAudioStatusChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val refs = remember { CloudTownSceneRefs() }
    var sceneReady by remember { mutableStateOf(false) }

    val latestState by rememberUpdatedState(uiState)
    val latestOnTap by rememberUpdatedState(onTapInteractable)
    val latestOnCloudDrag by rememberUpdatedState(onCloudDragged)
    val latestOnSunScrub by rememberUpdatedState(onSunOrbScrubbed)
    val latestOnWindmillSwipe by rememberUpdatedState(onWindmillSwiped)
    val latestOnHmdProx by rememberUpdatedState(onHmdProximityChanged)

    var cloudBounceEnergy by remember { mutableFloatStateOf(0f) }
    var treeBounceEnergy by remember { mutableFloatStateOf(0f) }
    var houseBounceEnergy by remember { mutableFloatStateOf(0f) }
    var windmillBoostEnergy by remember { mutableFloatStateOf(0f) }
    var lampTwinkleEnergy by remember { mutableFloatStateOf(0f) }
    var happyFaceFrames by remember { mutableIntStateOf(0) }
    var lookUpFrames by remember { mutableIntStateOf(0) }
    var focusLanternFrames by remember { mutableIntStateOf(0) }
    var wishHeartFrames by remember { mutableIntStateOf(0) }
    var smoothCelestialTime by remember { mutableFloatStateOf(uiState.timeOfDay) }

    // 3D 交互实时同步局部状态（由 SharedState 重置同步）
    var dragTargetKind by remember { mutableStateOf<TownInteractable?>(null) }
    var liveCloudOffsetX by remember { mutableFloatStateOf(uiState.cloudOffsetX) }
    var liveCloudOffsetZ by remember { mutableFloatStateOf(uiState.cloudOffsetZ) }
    var liveSunTime by remember { mutableFloatStateOf(uiState.timeOfDay) }
    var windmillDragEnergy by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(uiState.cloudOffsetX, uiState.cloudOffsetZ) {
        if (dragTargetKind != TownInteractable.CLOUD) {
            liveCloudOffsetX = uiState.cloudOffsetX
            liveCloudOffsetZ = uiState.cloudOffsetZ
        }
    }
    LaunchedEffect(uiState.timeOfDay) {
        if (dragTargetKind != TownInteractable.CELESTIAL) {
            liveSunTime = uiState.timeOfDay
        }
    }

    LaunchedEffect(sceneReady) {
        if (sceneReady) {
            hmdTracker.start()
            val status = spatialAudio.bindEntities(
                cloudRoot = refs.cloudRoot,
                windmillRoot = refs.windmillRoot,
                cottagesRoot = refs.cottagesRoot,
                islandRoot = refs.islandRoot,
            )
            onSpatialAudioStatusChanged(status)
        }
    }

    LaunchedEffect(uiState.cloudBounceTick) {
        if (uiState.cloudBounceTick > 0) {
            cloudBounceEnergy = 1f
            if (uiState.feedbackMessage.startsWith("轻拍云朵")) {
                happyFaceFrames = 26
            }
        }
    }
    LaunchedEffect(uiState.treeBounceTick) {
        if (uiState.treeBounceTick > 0) treeBounceEnergy = 1f
    }
    LaunchedEffect(uiState.houseBounceTick) {
        if (uiState.houseBounceTick > 0) houseBounceEnergy = 1f
    }
    LaunchedEffect(uiState.windmillBoostTick) {
        if (uiState.windmillBoostTick > 0) windmillBoostEnergy = 1.15f
    }
    LaunchedEffect(uiState.lampTwinkleTick) {
        if (uiState.lampTwinkleTick > 0) lampTwinkleEnergy = 1f
    }
    LaunchedEffect(uiState.wishCompleteTick) {
        if (uiState.wishCompleteTick > 0) {
            happyFaceFrames = 28
            wishHeartFrames = 30
        }
    }
    LaunchedEffect(uiState.residentLookUpTick) {
        if (uiState.residentLookUpTick > 0) {
            lookUpFrames = 95
        }
    }
    LaunchedEffect(uiState.focusCompleteTick) {
        if (uiState.focusCompleteTick > 0) {
            focusLanternFrames = 210
            happyFaceFrames = 30
        }
    }

    LaunchedEffect(
        sceneReady,
        uiState.currentWeather,
        uiState.dayPhase,
        uiState.timeOfDay,
        uiState.showPostRainRainbow,
        uiState.isFlowerbedBlooming,
        uiState.unlockedDecorations,
        uiState.isCelebration,
        uiState.focusRunning,
        uiState.focusRemainingSeconds,
        uiState.onboardingActive,
        focusLanternFrames > 0,
    ) {
        if (sceneReady) {
            applyWeatherToScene(
                refs = refs,
                weather = uiState.currentWeather,
                dayPhase = uiState.dayPhase,
                timeOfDay = uiState.timeOfDay,
                showPostRainRainbow = uiState.showPostRainRainbow,
                isFlowerbedBlooming = uiState.isFlowerbedBlooming,
                unlockedDecorations = uiState.unlockedDecorations,
                focusProgress = uiState.focusProgress,
                isFocusRunning = uiState.focusRunning,
                isFocusLanternsActive = focusLanternFrames > 0,
                onboardingActive = uiState.onboardingActive,
            )
        }
    }

    // 入夜因果链：街灯、面包屋与小屋窗灯逐一温情亮起
    LaunchedEffect(sceneReady, uiState.currentWeather) {
        if (sceneReady && uiState.currentWeather == WeatherType.NIGHT) {
            refs.lampGlows.forEach { it.enabled = false }
            refs.bakeryWindowLit?.enabled = false
            refs.cottageWindowsLit?.enabled = false
            refs.bakeryLightEntity?.components?.get<PointLightComponent>()?.intensity = 220f
            refs.lampLeftLightEntity?.components?.get<PointLightComponent>()?.intensity = 0f
            refs.lampRightLightEntity?.components?.get<PointLightComponent>()?.intensity = 0f
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 320f

            delay(220L)
            refs.lampGlows.getOrNull(0)?.enabled = true
            refs.lampLeftLightEntity?.components?.get<PointLightComponent>()?.intensity = 1650f
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 520f

            delay(240L)
            refs.bakeryWindowLit?.enabled = true
            refs.bakeryLightEntity?.components?.get<PointLightComponent>()?.intensity = 1650f

            delay(240L)
            refs.lampGlows.getOrNull(1)?.enabled = true
            refs.lampRightLightEntity?.components?.get<PointLightComponent>()?.intensity = 1650f
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 860f

            delay(260L)
            refs.cottageWindowsLit?.enabled = true
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 1120f
        }
    }

    // 主动画与真实 HMD 追踪、剧烈居民动作循环 (30fps)
    LaunchedEffect(sceneReady) {
        if (!sceneReady) return@LaunchedEffect
        var t = 0f
        var bladeAngle = 0f
        var hmdPollTicker = 0

        while (isActive) {
            val dt = 0.033f
            t += dt
            val state = latestState
            val w = state.currentWeather

            // 采样真实头显位姿，检测用户凑近 & 计算居民破壁仰望目标坐标
            val hmdSample = hmdTracker.sampleRelativeToIsland(refs.islandRoot)
            hmdPollTicker += 1
            if (hmdPollTicker % 4 == 0 && hmdSample.hasValidPose) {
                val leanedIn = hmdTracker.isConsideredLeanedIn(hmdSample)
                latestOnHmdProx(hmdSample.worldDistanceToIsland, leanedIn)
            }

            // 1. 云朵漂浮（周期 4s，约云高 5% 幅度）+ 挤压回弹 + 云影 + 首次进入边缘呼吸光晕（周期 1.6s）
            val driftAmpX = if (w == WeatherType.WIND) 0.044f else 0.015f
            val driftFreq = if (w == WeatherType.WIND) 1.55f else 0.55f
            val weatherCloudDrop = when (w) {
                WeatherType.RAIN -> -0.022f
                WeatherType.SUNNY -> 0.014f
                else -> 0f
            }
            val targetCloudX = CLOUD_BASE_POS.x + state.cloudOffsetX + sin(t * driftFreq) * driftAmpX
            val targetCloudY = CLOUD_BASE_POS.y + weatherCloudDrop + sin(t * 1.5708f) * 0.0065f
            val targetCloudZ = CLOUD_BASE_POS.z + state.cloudOffsetZ

            val breath = 1f + 0.025f * sin(t * 1.5708f)
            refs.cloudGlowEntity?.let { glow ->
                val showHalo = !state.hasInteractedWeather
                glow.enabled = showHalo
                if (showHalo) {
                    val pulse = 0.5f + 0.5f * sin(t * 3.927f) // ~1.6 秒周期
                    val haloAlpha = 0.20f + 0.40f * pulse    // 20%-60% 透明度
                    val glowEmissive = 0.42f + 0.65f * pulse
                    styleMeshNamed(
                        glow,
                        "CloudOnboardingHalo",
                        Color4(1.0f, 0.86f, 0.30f, haloAlpha),
                        Color4(glowEmissive, glowEmissive * 0.82f, glowEmissive * 0.24f, haloAlpha),
                        0.90f,
                    )
                    val gScale = 1.0f + 0.05f * pulse
                    glow.components.get<TransformComponent>()?.setScaleVector(Vector3(gScale, gScale, gScale))
                }
            }

            // 1.5 秒平滑弧线日月运动
            val targetCelestialT = if (state.focusRunning) {
                (0.38f + state.focusProgress.coerceIn(0f, 1f) * 0.42f)
            } else {
                state.timeOfDay.coerceIn(0f, 1f)
            }
            val tDiff = targetCelestialT - smoothCelestialTime
            val maxStep = dt * 0.36f
            smoothCelestialTime += tDiff.coerceIn(-maxStep, maxStep)
            val curArcPos = celestialArcPosition(smoothCelestialTime, 0f, false)
            val celestialScale = if (!state.hasInteractedWeather) 1.0f + 0.03f * sin(t * 3.927f) else 1.0f
            refs.celestialRoot?.components?.get<TransformComponent>()?.apply {
                setPosition(curArcPos)
                setScaleVector(Vector3(celestialScale, celestialScale, celestialScale))
            }

            val bounceWave = if (cloudBounceEnergy > 0.01f) {
                sin((1f - cloudBounceEnergy) * Math.PI.toFloat() * 2.5f) * cloudBounceEnergy
            } else {
                0f
            }
            if (cloudBounceEnergy > 0.01f) {
                cloudBounceEnergy = (cloudBounceEnergy - 0.045f).coerceAtLeast(0f)
            }
            val rainHeavyX = if (w == WeatherType.RAIN) 1.06f else 1f
            val rainHeavyY = if (w == WeatherType.RAIN) 0.93f else 1f
            val squashX = (1f + 0.16f * bounceWave) * rainHeavyX
            val squashY = (1f - 0.14f * bounceWave) * rainHeavyY
            refs.cloudRoot?.components?.get<TransformComponent>()?.apply {
                setPosition(Vector3(targetCloudX, targetCloudY, targetCloudZ))
                setScaleVector(Vector3(CLOUD_SCALE * breath * squashX, CLOUD_SCALE * breath * squashY, CLOUD_SCALE * breath))
            }

            // 云影贴合岛面随云位置投影移动
            val shadowX = (targetCloudX / ISLAND_SCALE).coerceIn(-0.40f, 0.40f)
            val shadowZ = ((targetCloudZ - ISLAND_BASE_POS.z) / ISLAND_SCALE).coerceIn(-0.34f, 0.34f)
            refs.cloudShadowEntity?.components?.get<TransformComponent>()?.setPosition(
                Vector3(shadowX, meadowHeightLocal(shadowX, shadowZ) + 0.013f, shadowZ)
            )

            val showHappy = happyFaceFrames > 0 ||
                w == WeatherType.WIND ||
                (state.isCelebration && (w == WeatherType.SUNNY || w == WeatherType.SNOW))
            if (happyFaceFrames > 0) happyFaceFrames -= 1
            refs.faceHappy?.enabled = showHappy
            refs.faceRain?.enabled = !showHappy && w == WeatherType.RAIN
            refs.faceSleepy?.enabled = !showHappy && w == WeatherType.NIGHT
            refs.faceSmile?.enabled = !showHappy && (w == WeatherType.SUNNY || w == WeatherType.SNOW)

            // 2. 小岛呼吸浮沉与风车/大树/小屋/炊烟动画
            val islandY = ISLAND_BASE_POS.y + sin(t * 0.9f) * 0.0028f
            refs.islandRoot?.components?.get<TransformComponent>()?.setPosition(
                Vector3(ISLAND_BASE_POS.x, islandY, ISLAND_BASE_POS.z)
            )

            val baseBladeSpeed = when (w) {
                WeatherType.WIND -> 180f
                WeatherType.SUNNY -> if (state.showPostRainRainbow) 92f else 54f
                else -> 32f
            }
            val boostSpeed = windmillBoostEnergy * 380f
            if (windmillBoostEnergy > 0f) windmillBoostEnergy = (windmillBoostEnergy - 0.022f).coerceAtLeast(0f)
            bladeAngle = (bladeAngle - (baseBladeSpeed + boostSpeed) * dt) % 360f
            refs.windmillBladesEntity?.components?.get<TransformComponent>()?.setQuaternion(
                Rotation3D(bladeAngle, RotationAxis3D.Z).toQuaternion()
            )

            if (treeBounceEnergy > 0.01f) {
                val b = 1f + 0.14f * sin((1f - treeBounceEnergy) * Math.PI.toFloat() * 2f) * treeBounceEnergy
                refs.treeRoot?.components?.get<TransformComponent>()?.setScaleVector(Vector3(b, b, b))
                treeBounceEnergy = (treeBounceEnergy - 0.045f).coerceAtLeast(0f)
            } else {
                val windSway = if (w == WeatherType.WIND) 7.5f + sin(t * 5.6f) * 5.5f else sin(t * 1.2f) * 0.9f
                refs.treeRoot?.components?.get<TransformComponent>()?.apply {
                    setScaleVector(Vector3(1f, 1f, 1f))
                    setQuaternion(Rotation3D(windSway, RotationAxis3D.Z).toQuaternion())
                }
            }
            val flowerWindSway = if (w == WeatherType.WIND) 6.0f + sin(t * 6.5f) * 6.0f else 0f
            refs.flowerbedBloomEntity?.components?.get<TransformComponent>()?.setQuaternion(
                Rotation3D(flowerWindSway, RotationAxis3D.Z).toQuaternion()
            )

            if (houseBounceEnergy > 0.01f) {
                val b = 1f + 0.10f * sin((1f - houseBounceEnergy) * Math.PI.toFloat() * 2f) * houseBounceEnergy
                refs.cottagesRoot?.components?.get<TransformComponent>()?.setScaleVector(Vector3(b, b, b))
                houseBounceEnergy = (houseBounceEnergy - 0.045f).coerceAtLeast(0f)
            } else {
                refs.cottagesRoot?.components?.get<TransformComponent>()?.setScaleVector(Vector3(1f, 1f, 1f))
            }

            // 面包屋温暖炊烟缓动飘升
            refs.chimneySmokeEntity?.let { sm ->
                if (sm.enabled) {
                    val sCycle = (t * 0.34f) % 1f
                    val sy = 0.245f + sCycle * 0.075f
                    val sx = -0.155f + sin(t * 1.3f + sCycle * 3f) * 0.012f
                    val ss = 0.72f + sCycle * 0.52f
                    sm.components.get<TransformComponent>()?.apply {
                        setPosition(Vector3(sx, sy, 0.018f))
                        setScaleVector(Vector3(ss, ss, ss))
                    }
                }
            }

            if (lampTwinkleEnergy > 0.01f) {
                val twinkleOn = ((lampTwinkleEnergy * 16f).toInt() % 2 == 0) || w == WeatherType.NIGHT || w == WeatherType.SNOW
                refs.lampGlows.forEach { it.enabled = twinkleOn }
                lampTwinkleEnergy = (lampTwinkleEnergy - 0.025f).coerceAtLeast(0f)
                if (lampTwinkleEnergy <= 0.01f) {
                    val steady = w == WeatherType.NIGHT || w == WeatherType.SNOW || focusLanternFrames > 0
                    refs.lampGlows.forEach { it.enabled = steady }
                }
            }

            if (w == WeatherType.RAIN) {
                val rCycle = (t * 0.9f) % 1f
                val rScale = 0.72f + rCycle * 0.45f
                refs.pondRipplesEntity?.components?.get<TransformComponent>()?.setScaleVector(Vector3(rScale, 1f, rScale))
            }

            if (state.unlockedDecorations.contains(TownDecoration.WINDCHIME)) {
                val sway = if (w == WeatherType.WIND) sin(t * 6.0f) * 11f else sin(t * 2.0f) * 3.5f
                refs.decorationMap[TownDecoration.WINDCHIME]?.components?.get<TransformComponent>()?.setQuaternion(
                    Rotation3D(sway, RotationAxis3D.Z).toQuaternion()
                )
            }

            // 3. 天气粒子（雨丝更长更密带轻微斜落）
            if (w == WeatherType.RAIN) {
                refs.rainParticles.forEach { p ->
                    val cycle = (t * p.speed + p.seed) % 1f
                    val px = p.baseX + targetCloudX * 0.92f - cycle * 0.036f
                    val py = targetCloudY - 0.045f - cycle * 0.28f
                    p.entity.components.get<TransformComponent>()?.setPosition(
                        Vector3(px, py, p.baseZ + targetCloudZ * 0.75f)
                    )
                }
            }
            if (w == WeatherType.SNOW) {
                refs.snowParticles.forEach { p ->
                    val cycle = (t * p.speed + p.seed) % 1f
                    val py = 0.28f - cycle * 0.27f
                    val swayX = sin(t * 2.2f + p.seed * 6f) * 0.020f
                    p.entity.components.get<TransformComponent>()?.apply {
                        setPosition(Vector3(p.baseX + swayX, py, p.baseZ))
                        setQuaternion(Rotation3D((t * 70f + p.seed * 180f) % 360f, RotationAxis3D.Z).toQuaternion())
                    }
                }
            }
            if (w == WeatherType.WIND) {
                refs.windParticles.forEach { p ->
                    val cycle = (t * p.speed + p.seed) % 1f
                    val px = -0.38f + cycle * 0.76f
                    val py = p.baseX + sin(t * 4.5f + p.seed * 8f) * 0.024f
                    p.entity.components.get<TransformComponent>()?.apply {
                        setPosition(Vector3(px, py, p.baseZ))
                        setQuaternion(Rotation3D((t * 210f + p.seed * 120f) % 360f, RotationAxis3D.Z).toQuaternion())
                    }
                }
            }

            // 4. 夜晚萤火虫
            if (w == WeatherType.NIGHT) {
                refs.fireflies.forEach { ff ->
                    val fx = ff.baseX + sin(t * 1.1f + ff.phase) * 0.020f
                    val fy = ff.baseY + cos(t * 1.6f + ff.phase) * 0.013f
                    val fz = ff.baseZ + sin(t * 0.9f + ff.phase * 1.3f) * 0.016f
                    val pulse = 0.72f + 0.36f * sin(t * 3.0f + ff.phase)
                    ff.entity.components.get<TransformComponent>()?.apply {
                        setPosition(Vector3(fx, fy, fz))
                        setScaleVector(Vector3(pulse, pulse, pulse))
                    }
                }
            }

            // 5. 专注完成/高光小光灯升空
            if (focusLanternFrames > 0) {
                focusLanternFrames -= 1
                val pFrac = 1f - (focusLanternFrames / 210f)
                refs.wishLanterns.forEach { lan ->
                    lan.entity.enabled = focusLanternFrames > 0
                    val lx = lan.baseX + sin(t * 1.4f + lan.phase) * 0.028f
                    val ly = 0.05f + pFrac * 0.30f + 0.016f * sin(t * 2.1f + lan.phase)
                    val lz = lan.baseZ + cos(t * 1.1f + lan.phase) * 0.020f
                    lan.entity.components.get<TransformComponent>()?.setPosition(Vector3(lx, ly, lz))
                }
            } else {
                refs.wishLanterns.forEach { if (it.entity.enabled) it.entity.enabled = false }
            }

            // 6. 10 个黏土小人强烈可读肢体动画（+80%步态弹跳、>=35%身高大跳跃、18-28度前倾后仰、双臂抱头/大幅挥手、精准朝向真实HMD坐标）
            val isLookingUp = lookUpFrames > 0
            if (lookUpFrames > 0) lookUpFrames -= 1

            val residentTotal = refs.residents.size.coerceAtLeast(1)
            val hmdLoc = hmdSample.localToIsland

            refs.residents.forEachIndexed { idx, r ->
                val lookingHero = isLookingUp && ((w != WeatherType.RAIN && (r.isPlazaCore || state.isCelebration)) || (w == WeatherType.RAIN && idx < 2))
                val leanedAttention = !lookingHero && state.isUserLeanedIn && idx < 4 && w != WeatherType.RAIN

                var targetX: Float
                var targetZ: Float
                var desiredYaw: Float
                var desiredPitch = 0f
                var desiredRoll = 0f
                var hopY = 0f
                var moveRate = 0.08f
                var armLPitch = 0f
                var armLRoll = 0f
                var armRPitch = 0f
                var armRRoll = 0f

                if (lookingHero || leanedAttention) {
                    targetX = if (lookingHero) r.lookUpX else r.curX
                    targetZ = if (lookingHero) r.lookUpZ else r.curZ
                    val dx = hmdLoc.x - r.curX
                    val dz = (hmdLoc.z - r.curZ).coerceAtLeast(0.25f)
                    desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                    desiredPitch = if (lookingHero) -25f else -20f // 强烈抬头望向真实 HMD
                    val isCenterHero = (idx == 0)
                    desiredRoll = if (isCenterHero && lookingHero) sin(t * 9.5f) * 16f else sin(t * 8.5f + r.phase) * 9f
                    val jumpWave = abs(sin(t * 5.8f + r.phase))
                    hopY = if (lookingHero) jumpWave * (if (isCenterHero) 0.036f else 0.028f) else jumpWave * 0.015f
                    moveRate = 0.14f
                    // 红帽核心小人居中大幅挥手（臂摆>=身高30%），黄帽与蓝围巾分立左右陪同
                    armRPitch = if (isCenterHero && lookingHero) -158f else -140f
                    armRRoll = if (isCenterHero && lookingHero) 30f + sin(t * 15f) * 54f else 24f + sin(t * 13f + r.phase) * 40f
                    armLPitch = if (isCenterHero && lookingHero) -150f else if (lookingHero) -132f else -25f
                    armLRoll = if (lookingHero) -28f - cos(t * 14f + r.phase) * 42f else -10f
                } else if (state.isCelebration) {
                    // 三位标志性居民居中靠前排（1 黄帽、0 红帽、2 蓝围巾），与其余居民整齐围圆面向广场中心
                    val slotOrder = intArrayOf(0, 9, 1, 2, 3, 4, 5, 6, 7, 8)
                    val slot = slotOrder[idx.coerceIn(0, slotOrder.lastIndex)]
                    val ringAngle = (Math.PI.toFloat() * 0.5f) + (slot.toFloat() / residentTotal.toFloat()) * (Math.PI.toFloat() * 2f) + sin(t * 0.6f) * 0.18f
                    val cx = 0f
                    val cz = 0.280f
                    targetX = cx + cos(ringAngle) * 0.225f
                    targetZ = cz + sin(ringAngle) * 0.145f
                    desiredYaw = Math.toDegrees(atan2((cx - targetX).toDouble(), (cz - targetZ).toDouble())).toFloat()
                    desiredPitch = -20f
                    desiredRoll = sin(t * 8.0f + r.phase) * 12f
                    hopY = abs(sin(t * 5.2f + (idx % 2) * 0.22f)) * 0.036f // 整齐圆圈同步大跳 >= 45% 身高
                    moveRate = 0.14f
                    armLPitch = -148f
                    armRPitch = -148f
                    armLRoll = -26f - sin(t * 10f) * 30f
                    armRRoll = 26f + sin(t * 10f) * 30f
                } else {
                    when (w) {
                        WeatherType.RAIN -> {
                            targetX = r.shelterX
                            targetZ = r.shelterZ
                            val dx = targetX - r.curX
                            val dz = targetZ - r.curZ
                            desiredYaw = if (dx * dx + dz * dz > 0.00015f) {
                                Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                            } else {
                                if (r.shelterX < 0f) 14f else -14f
                            }
                            desiredPitch = 28f // 明显 28° 前倾快步抱头躲到屋檐下
                            val dashing = dx * dx + dz * dz > 0.0002f
                            hopY = abs(sin(t * 11f + r.phase)) * (if (dashing) 0.018f else 0.010f)
                            desiredRoll = sin(t * 11f + r.phase) * (if (dashing) 11f else 5f)
                            moveRate = 0.24f
                            // 双臂高举过头顶抱头挡雨
                            armLPitch = -155f + sin(t * 12f + r.phase) * 8f
                            armRPitch = -155f - sin(t * 12f + r.phase) * 8f
                            armLRoll = 32f
                            armRRoll = -32f
                        }

                        WeatherType.NIGHT -> {
                            targetX = r.nightX + sin(t * 0.45f + r.phase) * 0.012f
                            targetZ = r.nightZ + cos(t * 0.40f + r.phase) * 0.010f
                            val lampX = if (r.nightX < 0f) -0.27f else 0.27f
                            val lampZ = 0.20f
                            desiredYaw = Math.toDegrees(atan2((lampX - targetX).toDouble(), (lampZ - targetZ).toDouble())).toFloat()
                            desiredPitch = -22f // 仰望路灯暖光与萤火虫
                            desiredRoll = sin(t * 1.8f + r.phase) * 5f
                            moveRate = 0.12f
                            armLPitch = -18f
                            armRPitch = -18f
                        }

                        WeatherType.SNOW -> {
                            val cx = 0.26f
                            val cz = 0.24f
                            val baseAng = Math.atan2((r.snowZ - cz).toDouble(), (r.snowX - cx).toDouble()).toFloat()
                            val sAng = baseAng + t * 0.95f
                            val rad = 0.115f + (idx % 2) * 0.042f
                            targetX = (cx + cos(sAng) * rad).coerceIn(-0.40f, 0.40f)
                            targetZ = (cz + sin(sAng) * rad * 0.85f).coerceIn(0.06f, 0.39f)
                            desiredYaw = (t * 200f + idx * 36f) % 360f // 围雪人欢跃旋转
                            hopY = abs(sin(t * 5.6f + r.phase)) * 0.034f // >= 40% 身高跳跃
                            desiredPitch = -16f
                            desiredRoll = sin(t * 5.6f + r.phase) * 12f
                            moveRate = 0.14f
                            armLPitch = -132f
                            armRPitch = -132f
                            armLRoll = -32f
                            armRRoll = 32f
                        }

                        WeatherType.WIND -> {
                            targetX = r.homeX * 0.85f + sin(t * 0.9f + r.phase) * 0.024f
                            targetZ = r.homeZ + cos(t * 0.8f + r.phase) * 0.018f
                            desiredYaw = -35f
                            desiredPitch = 18f
                            desiredRoll = 22f + sin(t * 4.8f + r.phase) * 7f // 明显顶风倾斜
                            hopY = abs(sin(t * 4.8f + r.phase)) * 0.008f
                            moveRate = 0.08f
                            armLRoll = -46f
                            armRRoll = 46f
                        }

                        WeatherType.SUNNY -> {
                            when (r.role) {
                                ResidentRole.PLAZA_WALK -> {
                                    val speedBoost = if (state.showPostRainRainbow) 1.38f else 1.15f
                                    val cyc = (t * speedBoost + r.phase * 1.4f) % 8.0f
                                    if (cyc < 2.8f) {
                                        val frac = cyc / 2.8f
                                        targetX = r.homeX + (r.walkEndX - r.homeX) * frac
                                        targetZ = r.homeZ + (r.walkEndZ - r.homeZ) * frac
                                        desiredYaw = Math.toDegrees(atan2((r.walkEndX - r.homeX).toDouble(), (r.walkEndZ - r.homeZ).toDouble())).toFloat()
                                        hopY = if (state.showPostRainRainbow) {
                                            abs(sin(t * 6.4f + r.phase)) * 0.032f // 放晴回广场大跳跃 >= 35%
                                        } else {
                                            abs(sin(t * 8.6f + r.phase)) * 0.013f
                                        }
                                        desiredPitch = if (state.showPostRainRainbow) -12f else 14f
                                        desiredRoll = sin(t * 8.6f + r.phase) * 10f
                                        if (state.showPostRainRainbow) {
                                            armLPitch = -132f
                                            armRPitch = -138f
                                            armLRoll = -22f - cos(t * 11f + r.phase) * 32f
                                            armRRoll = 24f + sin(t * 12f + r.phase) * 36f
                                        } else {
                                            armLPitch = sin(t * 8.6f + r.phase) * 42f
                                            armRPitch = -armLPitch
                                        }
                                    } else if (cyc < 4.0f) {
                                        targetX = r.walkEndX
                                        targetZ = r.walkEndZ
                                        val legYaw = Math.toDegrees(atan2((r.walkEndX - r.homeX).toDouble(), (r.walkEndZ - r.homeZ).toDouble())).toFloat()
                                        desiredYaw = legYaw + sin((cyc - 2.8f) * 3.0f) * 48f
                                        hopY = if (state.showPostRainRainbow) abs(sin(t * 6.2f + r.phase)) * 0.032f else 0f
                                        desiredPitch = if (state.showPostRainRainbow) -14f else sin(t * 3.8f + r.phase) * 12f
                                        armRPitch = -135f
                                        armRRoll = 24f + sin(t * 11f + r.phase) * 34f
                                    } else if (cyc < 6.8f) {
                                        val frac = (cyc - 4.0f) / 2.8f
                                        targetX = r.walkEndX + (r.homeX - r.walkEndX) * frac
                                        targetZ = r.walkEndZ + (r.homeZ - r.walkEndZ) * frac
                                        desiredYaw = Math.toDegrees(atan2((r.homeX - r.walkEndX).toDouble(), (r.homeZ - r.walkEndZ).toDouble())).toFloat()
                                        hopY = if (state.showPostRainRainbow) {
                                            abs(sin(t * 6.4f + r.phase)) * 0.032f
                                        } else {
                                            abs(sin(t * 8.6f + r.phase)) * 0.013f
                                        }
                                        desiredPitch = if (state.showPostRainRainbow) -12f else 14f
                                        desiredRoll = sin(t * 8.6f + r.phase) * 10f
                                        if (state.showPostRainRainbow) {
                                            armLPitch = -132f
                                            armRPitch = -138f
                                            armLRoll = -22f - cos(t * 11f + r.phase) * 32f
                                            armRRoll = 24f + sin(t * 12f + r.phase) * 36f
                                        } else {
                                            armLPitch = sin(t * 8.6f + r.phase) * 42f
                                            armRPitch = -armLPitch
                                        }
                                    } else {
                                        targetX = r.homeX
                                        targetZ = r.homeZ
                                        val legYaw = Math.toDegrees(atan2((r.homeX - r.walkEndX).toDouble(), (r.homeZ - r.walkEndZ).toDouble())).toFloat()
                                        desiredYaw = legYaw + sin((cyc - 6.8f) * 3.0f) * 48f
                                        hopY = if (state.showPostRainRainbow) abs(sin(t * 6.2f + r.phase)) * 0.032f else 0f
                                        desiredPitch = if (state.showPostRainRainbow) -14f else sin(t * 3.8f + r.phase) * 12f
                                        if (state.showPostRainRainbow) {
                                            armRPitch = -135f
                                            armRRoll = 24f + sin(t * 11f + r.phase) * 34f
                                        }
                                    }
                                    moveRate = if (state.showPostRainRainbow) 0.22f else 0.19f
                                }

                                ResidentRole.PAIR_CHAT -> {
                                    targetX = r.homeX + sin(t * 0.9f + r.phase) * 0.010f
                                    targetZ = r.homeZ + cos(t * 0.8f + r.phase) * 0.008f
                                    desiredYaw = Math.toDegrees(atan2((r.partnerX - r.homeX).toDouble(), (r.partnerZ - r.homeZ).toDouble())).toFloat()
                                    val speakActive = sin(t * 1.6f + r.phase) > -0.15f
                                    desiredPitch = if (speakActive) sin(t * 5.6f + r.phase) * 19f else 0f // 强烈点头交流
                                    desiredRoll = if (speakActive) sin(t * 6.2f + r.phase) * 11f else 0f
                                    hopY = if (speakActive) abs(sin(t * 5.0f + r.phase)) * 0.012f else 0f
                                    if (speakActive) {
                                        armRPitch = -95f
                                        armRRoll = 18f + sin(t * 10f + r.phase) * 28f
                                    }
                                    moveRate = 0.12f
                                }

                                ResidentRole.POND_ORBIT -> {
                                    val ang = t * 0.52f + r.phase
                                    targetX = cos(ang) * 0.175f
                                    targetZ = 0.02f + sin(ang) * 0.155f
                                    val vx = -sin(ang) * 0.175f
                                    val vz = cos(ang) * 0.155f
                                    desiredYaw = Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat()
                                    hopY = abs(sin(t * 7.8f + r.phase)) * 0.012f
                                    desiredPitch = 12f
                                    desiredRoll = sin(t * 7.8f + r.phase) * 9f
                                    armLPitch = sin(t * 7.8f + r.phase) * 38f
                                    armRPitch = -armLPitch
                                    moveRate = 0.16f
                                }

                                ResidentRole.TREE_REST -> {
                                    val cyc = (t * 0.85f + r.phase) % 6.0f
                                    val frac = if (cyc < 2.0f) cyc / 2.0f else if (cyc < 4.0f) 1f else if (cyc < 5.0f) 1f - (cyc - 4.0f) else 0f
                                    targetX = r.homeX + (r.walkEndX - r.homeX) * frac
                                    targetZ = r.homeZ + (r.walkEndZ - r.homeZ) * frac
                                    desiredYaw = if (cyc in 2.0f..4.0f) sin(t * 1.8f) * 42f else 28f
                                    hopY = if (cyc < 2.0f || cyc > 4.0f) abs(sin(t * 6.8f)) * 0.010f else 0f
                                    desiredRoll = sin(t * 3.0f + r.phase) * 7f
                                    moveRate = 0.12f
                                }
                            }
                        }
                    }
                }

                r.curX += (targetX - r.curX) * moveRate
                r.curZ += (targetZ - r.curZ) * moveRate
                val yawDiff = ((desiredYaw - r.curYaw + 540f) % 360f) - 180f
                r.curYaw += yawDiff * 0.16f
                r.curPitch += (desiredPitch - r.curPitch) * 0.18f

                // 跳跃挤扁/拉伸 squash & stretch
                val stretchRatio = (hopY / 0.032f).coerceIn(0f, 1f)
                val sx = 0.55f * (1f - 0.10f * stretchRatio)
                val sy = 0.55f * (1f + 0.16f * stretchRatio)
                val sz = 0.55f * (1f - 0.10f * stretchRatio)

                val groundY = meadowHeightLocal(r.curX, r.curZ)
                r.entity.components.get<TransformComponent>()?.apply {
                    setPosition(Vector3(r.curX, groundY + hopY, r.curZ))
                    setQuaternion(combineYawPitchRoll(r.curYaw, r.curPitch, desiredRoll))
                    setScaleVector(Vector3(sx, sy, sz))
                }
                r.armLeft?.components?.get<TransformComponent>()?.apply {
                    setPosition(ARM_L_ORIGIN)
                    setQuaternion(combineYawPitchRoll(0f, armLPitch, armLRoll))
                }
                r.armRight?.components?.get<TransformComponent>()?.apply {
                    setPosition(ARM_R_ORIGIN)
                    setQuaternion(combineYawPitchRoll(0f, armRPitch, armRRoll))
                }
            }

            // 7. 单个 3D 心愿气泡（对应当前心愿居民头顶上方约半个身高，2s 周期轻浮；完成瞬间切粉色爱心放大 1.3x 后 1s 内收淡）
            if (wishHeartFrames > 0) wishHeartFrames -= 1
            val bubbleRoot = refs.wishBubbleRoot
            if (bubbleRoot != null) {
                val activeWish = state.currentWish
                if (wishHeartFrames > 0) {
                    val elapsed = (30 - wishHeartFrames) / 30f
                    val popScale = (0.88f * (1.30f - elapsed * 1.15f)).coerceAtLeast(0.05f)
                    val owner = refs.residents.getOrNull(0)
                    if (owner != null) {
                        val oy = meadowHeightLocal(owner.curX, owner.curZ) + 0.145f + elapsed * 0.032f
                        bubbleRoot.enabled = true
                        bubbleRoot.components.get<TransformComponent>()?.apply {
                            setPosition(Vector3(owner.curX, oy, owner.curZ + 0.01f))
                            setQuaternion(Rotation3D(-18f, RotationAxis3D.X).toQuaternion())
                            setScaleVector(Vector3(popScale, popScale, popScale))
                        }
                        refs.wishIconMap.values.forEach { it.enabled = false }
                        refs.wishHeartIcon?.enabled = true
                    }
                } else if (!state.isCelebration && activeWish != null && refs.residents.isNotEmpty()) {
                    val ownerIdx = when (activeWish.requiredWeather) {
                        WeatherType.RAIN -> 1  // 黄草帽居民（左前花圃旁）
                        WeatherType.SUNNY -> 0 // 红帽居民（正中广场）
                        WeatherType.WIND -> 2  // 蓝围巾居民（右前风车侧）
                        WeatherType.SNOW -> 0  // 红帽居民
                        WeatherType.NIGHT -> 2 // 蓝围巾居民
                    }.coerceIn(0, refs.residents.lastIndex)
                    val owner = refs.residents[ownerIdx]
                    val bob = sin(t * 3.1416f) * 0.0052f // 周期约 2 秒、幅度约气泡高 10%
                    val by = meadowHeightLocal(owner.curX, owner.curZ) + 0.132f + bob
                    bubbleRoot.enabled = true
                    bubbleRoot.components.get<TransformComponent>()?.apply {
                        setPosition(Vector3(owner.curX, by, owner.curZ + 0.01f))
                        setQuaternion(Rotation3D(-18f, RotationAxis3D.X).toQuaternion())
                        setScaleVector(Vector3(0.88f, 0.88f, 0.88f))
                    }
                    refs.wishHeartIcon?.enabled = false
                    refs.wishIconMap.forEach { (wType, iconEnt) ->
                        iconEnt.enabled = (wType == activeWish.requiredWeather)
                    }
                } else {
                    bubbleRoot.enabled = false
                }
            }

            delay(33L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            hmdTracker.stop()
            refs.allOwnedEntities.forEach { runCatching { it.destroy() } }
            refs.allOwnedEntities.clear()
        }
    }

    val dragToMeterScale = remember(density) { 1f / (density.density * 760f).coerceAtLeast(500f) }

    Box(modifier = modifier.fillMaxSize()) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                // 1. 独立 PointerInput：3D 点击手势
                .pointerInput(Unit) {
                    detectSpatialTapGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any(),
                    ) { tap ->
                        resolveInteractableEntity(tap.targetEntity, refs)?.let { kind ->
                            Log.i(TAG_GESTURE, "SpatialTap on $kind")
                            latestOnTap(kind)
                        }
                    }
                }
                // 2. 独立 PointerInput：3D 空间手势联动（点击外兼容空间位移回调）
                .pointerInput(Unit) {
                    detectSpatialDragGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any { hit ->
                            val k = resolveInteractableEntity(hit, refs)
                            k == TownInteractable.CLOUD || k == TownInteractable.CELESTIAL || k == TownInteractable.WINDMILL
                        },
                        onDragStart = { _, dragStart ->
                            dragTargetKind = resolveInteractableEntity(dragStart.targetEntity, refs)
                            liveCloudOffsetX = latestState.cloudOffsetX
                            liveCloudOffsetZ = latestState.cloudOffsetZ
                            liveSunTime = latestState.timeOfDay
                            windmillDragEnergy = 0f
                            Log.i(TAG_GESTURE, "SpatialDragStart target=$dragTargetKind kind=${dragStart.interactionKind}")
                        },
                        onDrag = { dragVal ->
                            val delta = dragVal.dragAmount
                            val active = dragTargetKind ?: resolveInteractableEntity(dragVal.targetEntity, refs)
                            when (active) {
                                TownInteractable.CLOUD -> {
                                    liveCloudOffsetX = (liveCloudOffsetX + delta.x * dragToMeterScale).coerceIn(-0.28f, 0.28f)
                                    liveCloudOffsetZ = (liveCloudOffsetZ + delta.z * dragToMeterScale - delta.y * dragToMeterScale * 0.35f).coerceIn(-0.18f, 0.18f)
                                    val overFlower = isCloudInFlowerbedZone(liveCloudOffsetX, liveCloudOffsetZ)
                                    latestOnCloudDrag(liveCloudOffsetX, liveCloudOffsetZ, overFlower)
                                }

                                TownInteractable.CELESTIAL -> {
                                    val dTime = (delta.x * 1.3f - delta.y * 0.9f) * dragToMeterScale
                                    liveSunTime = (liveSunTime + dTime).coerceIn(0f, 1f)
                                    latestOnSunScrub(liveSunTime)
                                }

                                TownInteractable.WINDMILL -> {
                                    val swipeSpeed = hypot(delta.x, delta.y) * dragToMeterScale
                                    windmillBoostEnergy = (windmillBoostEnergy + swipeSpeed * 6.5f).coerceAtMost(2.0f)
                                    windmillDragEnergy += swipeSpeed
                                }

                                else -> Unit
                            }
                        },
                        onDragEnd = {
                            if (dragTargetKind == TownInteractable.WINDMILL && windmillDragEnergy > 0.02f) {
                                latestOnWindmillSwipe((windmillDragEnergy * 8f).coerceIn(0.4f, 1.5f))
                            }
                            Log.i(TAG_GESTURE, "SpatialDragEnd target=$dragTargetKind")
                            dragTargetKind = null
                        },
                        onDragCancel = {
                            dragTargetKind = null
                        },
                    )
                },
            initial = { content, _ ->
                val tracked = refs.allOwnedEntities

                // 统一三点布光（主光 + 环境补光 + 轮廓背光）
                val keyLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(1.1f, 1.4f, 0.9f), Rotation3D(-36f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(DirectionalLightComponent(Color4(1.0f, 0.93f, 0.82f, 1f), 2580f, true))
                }
                content.addEntity(keyLight)
                tracked.add(keyLight)
                refs.keyLightEntity = keyLight

                val fillLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-1.0f, 0.4f, 0.5f), Rotation3D(-142f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(DirectionalLightComponent(Color4(0.68f, 0.78f, 0.94f, 1f), 760f, false))
                }
                content.addEntity(fillLight)
                tracked.add(fillLight)
                refs.fillLightEntity = fillLight

                val rimLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.7f, 0.9f, -1.2f), Rotation3D(145f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(DirectionalLightComponent(Color4(1.0f, 0.94f, 0.82f, 1f), 980f, false))
                }
                content.addEntity(rimLight)
                tracked.add(rimLight)
                refs.rimLightEntity = rimLight

                val pointLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0.0f, 0.08f, -0.02f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.84f, 0.48f, 1f), 100f, 1.8f))
                }
                content.addEntity(pointLight)
                tracked.add(pointLight)
                refs.townPointLightEntity = pointLight

                val bakeryLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.14f, 0.08f, -0.18f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.76f, 0.34f, 1f), 0f, 1.3f))
                }
                content.addEntity(bakeryLight)
                tracked.add(bakeryLight)
                refs.bakeryLightEntity = bakeryLight

                val lampLeftLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.18f, 0.06f, 0.02f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.82f, 0.38f, 1f), 0f, 1.1f))
                }
                content.addEntity(lampLeftLight)
                tracked.add(lampLeftLight)
                refs.lampLeftLightEntity = lampLeftLight

                val lampRightLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0.18f, 0.06f, 0.02f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.82f, 0.38f, 1f), 0f, 1.1f))
                }
                content.addEntity(lampRightLight)
                tracked.add(lampRightLight)
                refs.lampRightLightEntity = lampRightLight

                // 岛屿厚底座微缩沙盘（占正前方 70%-80% 视觉宽度）
                val island = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(ISLAND_BASE_POS, Rotation3D(ISLAND_TILT_X, RotationAxis3D.X).toQuaternion(), Vector3(ISLAND_SCALE, ISLAND_SCALE, ISLAND_SCALE)))
                }
                content.addEntity(island)
                tracked.add(island)
                refs.islandRoot = island

                refs.islandBaseEntity = loadSceneModel("island_base.usdz", island, tracked = tracked)
                refs.flowersEntity = loadSceneModel("flowers_meadow.usdz", island, tracked = tracked)
                refs.puddlesEntity = loadSceneModel("rain_puddles.usdz", island, startEnabled = false, tracked = tracked)
                val islandSnow = loadSceneModel("island_snow_cap.usdz", island, startEnabled = false, tracked = tracked)

                // 云朵投地接触影
                refs.cloudShadowEntity = loadSceneModel("cloud_shadow.usdz", island, Vector3(0f, 0.022f, 0f), tracked = tracked)

                // 干枯 vs 绽放因果花圃（左前草坡，降雨因果核心焦点）
                refs.flowerbedDryEntity = loadSceneModel("flowerbed_dry.usdz", island, FLOWERBED_LOCAL_POS, tracked = tracked)
                refs.flowerbedBloomEntity = loadSceneModel("flowerbed_bloom.usdz", island, FLOWERBED_LOCAL_POS, startEnabled = false, tracked = tracked)

                // 广场原木双长椅
                loadSceneModel("plaza_benches.usdz", island, Vector3(-0.16f, 0.014f, 0.20f), yaw = 24f, tracked = tracked)
                loadSceneModel("plaza_benches.usdz", island, Vector3(0.16f, 0.014f, 0.20f), yaw = -24f, tracked = tracked)

                val pond = loadSceneModel("pond.usdz", island, Vector3(0.0f, 0.015f, 0.02f), tracked = tracked)
                refs.pondEntity = pond
                pond?.let { p ->
                    refs.pondRipplesEntity = loadSceneModel("pond_ripples.usdz", p, startEnabled = false, tracked = tracked)
                }
                loadSceneModel("bridge.usdz", island, Vector3(0.0f, 0.016f, 0.02f), yaw = 8f, tracked = tracked)

                // 三栋奶油大屋（含十字窗框百叶窗 + 面包屋温暖炊烟）
                val houses = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0.0f, 0.028f, -0.22f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.58f, 0.30f, 0.30f)).offsetByTranslation(Vector3(0f, 0.14f, 0f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                houses.setParent(island)
                tracked.add(houses)
                refs.cottagesRoot = houses
                loadSceneModel("cottages.usdz", houses, tracked = tracked)
                refs.bakeryWindowLit = loadSceneModel("bakery_window_lit.usdz", houses, startEnabled = false, tracked = tracked)
                refs.cottageWindowsLit = loadSceneModel("cottage_windows_lit.usdz", houses, startEnabled = false, tracked = tracked)
                refs.chimneySmokeEntity = loadSceneModel("chimney_smoke.usdz", houses, Vector3(-0.155f, 0.25f, 0.018f), startEnabled = false, tracked = tracked)
                val cottageSnow = loadSceneModel("cottage_snow_caps.usdz", houses, startEnabled = false, tracked = tracked)
                houses.components.set(
                    AccessibilityComponent(label = "小屋", value = "点击查看面包屋与小屋居民留言").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(houses, "cloudtown.house") {
                    onClick(label = "拜访小屋") {
                        latestOnTap(TownInteractable.HOUSE)
                        true
                    }
                }

                // 3 层树冠雕塑大树
                val tree = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.40f, 0.014f, -0.09f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.18f, 0.24f, 0.18f)).offsetByTranslation(Vector3(0f, 0.11f, 0f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                tree.setParent(island)
                tracked.add(tree)
                refs.treeRoot = tree
                loadSceneModel("big_tree.usdz", tree, tracked = tracked)
                val treeSnow = loadSceneModel("tree_snow_cap.usdz", tree, startEnabled = false, tracked = tracked)
                tree.components.set(
                    AccessibilityComponent(label = "大树", value = "点击听大树说话").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(tree, "cloudtown.tree") {
                    onClick(label = "轻触大树") {
                        latestOnTap(TownInteractable.TREE)
                        true
                    }
                }

                // 右后山坡风车（支持点击及轻扫加速 + 空间风声源）
                val windmill = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0.40f, 0.016f, -0.09f), Rotation3D(-14f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.22f, 0.32f, 0.22f)).offsetByTranslation(Vector3(0f, 0.15f, 0f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                windmill.setParent(island)
                tracked.add(windmill)
                refs.windmillRoot = windmill
                loadSceneModel("windmill_tower.usdz", windmill, tracked = tracked)
                refs.windmillBladesEntity = loadSceneModel("windmill_blades.usdz", windmill, Vector3(0f, 0.178f, 0.052f), tracked = tracked)
                windmill.components.set(
                    AccessibilityComponent(label = "风车", value = "点击加速旋转").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(windmill, "cloudtown.windmill") {
                    onClick(label = "点击风车") {
                        latestOnTap(TownInteractable.WINDMILL)
                        true
                    }
                }

                // 两盏前景广场路灯
                val lampsGroup = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0f, 0f, 0f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(
                        CollisionComponent(
                            listOf(
                                ShapeResource.createBox(Vector3(0.08f, 0.14f, 0.08f)).offsetByTranslation(Vector3(-0.27f, 0.07f, 0.20f)),
                                ShapeResource.createBox(Vector3(0.08f, 0.14f, 0.08f)).offsetByTranslation(Vector3(0.27f, 0.07f, 0.20f)),
                            ),
                            PhysicsMaterialResource(),
                        )
                    )
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                lampsGroup.setParent(island)
                tracked.add(lampsGroup)
                refs.lampsRoot = lampsGroup
                val builtGlows: MutableList<Entity> = mutableListOf()
                listOf(Vector3(-0.27f, 0.015f, 0.20f), Vector3(0.27f, 0.014f, 0.20f)).forEach { lp ->
                    val lampHolder = Entity().apply {
                        enabled = true
                        components.set(TransformComponent(lp, Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    }
                    lampHolder.setParent(lampsGroup)
                    tracked.add(lampHolder)
                    loadSceneModel("streetlamp.usdz", lampHolder, tracked = tracked)
                    loadSceneModel("streetlamp_glow.usdz", lampHolder, startEnabled = false, tracked = tracked)?.let { builtGlows.add(it) }
                }
                refs.lampGlows = builtGlows
                lampsGroup.components.set(
                    AccessibilityComponent(label = "路灯", value = "点击闪烁暖光").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(lampsGroup, "cloudtown.lamp") {
                    onClick(label = "点亮路灯") {
                        latestOnTap(TownInteractable.STREETLAMP)
                        true
                    }
                }

                refs.snowCaps = listOfNotNull(islandSnow, cottageSnow, treeSnow)

                // 五件解锁装饰（花坛 / 彩虹桥 / 风铃 / 雪人 / 星星灯）
                val decos: MutableMap<TownDecoration, Entity> = mutableMapOf()
                loadSceneModel("deco_flowerbed.usdz", island, Vector3(-0.37f, 0.014f, 0.05f), startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.FLOWERBED] = it
                }
                loadSceneModel("deco_rainbow_bridge.usdz", island, Vector3(0.0f, 0.014f, -0.075f), yaw = 0f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.RAINBOW_BRIDGE] = it
                }
                loadSceneModel("deco_windchime.usdz", island, Vector3(0.41f, 0.015f, 0.05f), yaw = -18f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.WINDCHIME] = it
                }
                loadSceneModel("deco_snowman.usdz", island, Vector3(0.26f, 0.012f, 0.24f), yaw = -14f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.SNOWMAN] = it
                }
                loadSceneModel("deco_star_lights.usdz", island, Vector3(0.0f, 0.032f, -0.10f), yaw = 0f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.STAR_LIGHTS] = it
                }
                refs.decorationMap = decos

                populateResidentsAndNightProps(islandParent = island, refs = refs)

                // 单个 3D 心愿气泡节点（挂载在心愿对应居民头顶上方；初始开启保证首帧即可见）
                val wishBubble = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.14f, 0.145f, 0.34f), Rotation3D(-18f, RotationAxis3D.X).toQuaternion(), Vector3(0.88f, 0.88f, 0.88f)))
                }
                wishBubble.setParent(island)
                tracked.add(wishBubble)
                refs.wishBubbleRoot = wishBubble
                loadSceneModel("wish_bubble_shell.usdz", wishBubble, tracked = tracked)
                val iconMap = mutableMapOf<WeatherType, Entity>()
                loadSceneModel("wish_icon_rain.usdz", wishBubble, startEnabled = true, tracked = tracked)?.let { iconMap[WeatherType.RAIN] = it }
                loadSceneModel("wish_icon_sunny.usdz", wishBubble, startEnabled = false, tracked = tracked)?.let { iconMap[WeatherType.SUNNY] = it }
                loadSceneModel("wish_icon_wind.usdz", wishBubble, startEnabled = false, tracked = tracked)?.let { iconMap[WeatherType.WIND] = it }
                loadSceneModel("wish_icon_snow.usdz", wishBubble, startEnabled = false, tracked = tracked)?.let { iconMap[WeatherType.SNOW] = it }
                loadSceneModel("wish_icon_night.usdz", wishBubble, startEnabled = false, tracked = tracked)?.let { iconMap[WeatherType.NIGHT] = it }
                refs.wishIconMap = iconMap
                refs.wishHeartIcon = loadSceneModel("wish_icon_heart.usdz", wishBubble, startEnabled = false, tracked = tracked)

                // 头顶可点击的立体云朵 + 首次进入边缘呼吸光晕 + 空间雨声源
                val cloud = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(CLOUD_BASE_POS, Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(CLOUD_SCALE, CLOUD_SCALE, CLOUD_SCALE)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.46f, 0.24f, 0.26f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                content.addEntity(cloud)
                tracked.add(cloud)
                refs.cloudRoot = cloud
                refs.cloudBodyEntity = loadSceneModel("cloud_body.usdz", cloud, tracked = tracked)
                refs.cloudGlowEntity = loadSceneModel("cloud_onboarding_glow.usdz", cloud, startEnabled = true, tracked = tracked)
                refs.faceSmile = loadSceneModel("cloud_face_smile.usdz", cloud, startEnabled = true, tracked = tracked)
                refs.faceRain = loadSceneModel("cloud_face_rain.usdz", cloud, startEnabled = false, tracked = tracked)
                refs.faceSleepy = loadSceneModel("cloud_face_sleepy.usdz", cloud, startEnabled = false, tracked = tracked)
                refs.faceHappy = loadSceneModel("cloud_face_happy.usdz", cloud, startEnabled = false, tracked = tracked)
                cloud.components.set(
                    AccessibilityComponent(label = "立体云朵", value = "点击云朵切换天气").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(cloud, "cloudtown.cloud") {
                    onClick(label = "轻拍云朵换天气") {
                        latestOnTap(TownInteractable.CLOUD)
                        true
                    }
                }

                // 天际可点击的日月球（1.5 秒平滑弧线昼夜切换）
                val celestial = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(CELESTIAL_BASE_POS, Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.14f, 0.14f, 0.14f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                content.addEntity(celestial)
                tracked.add(celestial)
                refs.celestialRoot = celestial
                refs.sunOrbEntity = loadSceneModel("sun_orb.usdz", celestial, startEnabled = true, tracked = tracked)
                refs.moonOrbEntity = loadSceneModel("moon.usdz", celestial, startEnabled = false, tracked = tracked)
                celestial.components.set(
                    AccessibilityComponent(label = "天际日月", value = "点击切换昼夜与色温").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(celestial, "cloudtown.celestial") {
                    onClick(label = "切换昼夜") {
                        latestOnTap(TownInteractable.CELESTIAL)
                        true
                    }
                }

                // 雨后天边彩虹（加宽加饱和完整跨岛弧形）
                runCatching {
                    Entity.loadSuspend("asset://sky_rainbow.usdz").apply {
                        enabled = false
                        components.set(TransformComponent(Vector3(0f, 0.005f, -0.18f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(0.64f, 0.64f, 0.64f)))
                        content.addEntity(this)
                        tracked.add(this)
                        refs.rainbowEntity = this
                    }
                }

                populateWeatherParticles(
                    addToScene = { content.addEntity(it) },
                    refs = refs,
                )

                sceneReady = true
            },
        )
    }
}
