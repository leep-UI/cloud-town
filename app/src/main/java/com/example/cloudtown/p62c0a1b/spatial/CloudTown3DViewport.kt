package com.example.cloudtown.p62c0a1b.spatial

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * 《云朵小镇 · Cloud Town》桌前上帝视角微缩 3D 主舞台：
 * - 厚底座黏土绘本微缩景观盘 + 可点击表情云朵 + 可点击日月球
 * - 10 个大轮廓生命居民（晴天散步、雨天避雨、雪天戏雪、入夜灯旁休憩、庆典围圈跳舞、高光抬头朝向用户挥手）
 * - 三条可见因果链（落雨花开避雨面包屋亮灯 / 雨歇雾散水洼消风车转彩虹 / 入夜深蓝逐一点灯萤火虫）
 * - 6 类 3D 实体可点击交互 + Spatial Accessibility 契约绑定
 */
@Composable
fun CloudTown3DViewport(
    uiState: CloudTownUiState,
    onTapInteractable: (TownInteractable) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val refs = remember { CloudTownSceneRefs() }
    var sceneReady by remember { mutableStateOf(false) }

    var cloudBounceEnergy by remember { mutableFloatStateOf(0f) }
    var treeBounceEnergy by remember { mutableFloatStateOf(0f) }
    var houseBounceEnergy by remember { mutableFloatStateOf(0f) }
    var windmillBoostEnergy by remember { mutableFloatStateOf(0f) }
    var lampTwinkleEnergy by remember { mutableFloatStateOf(0f) }
    var happyFaceFrames by remember { mutableIntStateOf(0) }
    var lookUpFrames by remember { mutableIntStateOf(0) }
    var focusLanternFrames by remember { mutableIntStateOf(0) }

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
        if (uiState.windmillBoostTick > 0) windmillBoostEnergy = 1f
    }
    LaunchedEffect(uiState.lampTwinkleTick) {
        if (uiState.lampTwinkleTick > 0) lampTwinkleEnergy = 1f
    }
    LaunchedEffect(uiState.wishCompleteTick) {
        if (uiState.wishCompleteTick > 0) {
            happyFaceFrames = 26
        }
    }
    LaunchedEffect(uiState.residentLookUpTick) {
        if (uiState.residentLookUpTick > 0) {
            lookUpFrames = 150
        }
    }
    LaunchedEffect(uiState.focusCompleteTick) {
        if (uiState.focusCompleteTick > 0) {
            focusLanternFrames = 210
            happyFaceFrames = 26
        }
    }

    LaunchedEffect(
        sceneReady,
        uiState.currentWeather,
        uiState.showPostRainRainbow,
        uiState.unlockedDecorations,
        uiState.isCelebration,
        uiState.focusRunning,
        uiState.focusRemainingSeconds,
        focusLanternFrames > 0,
    ) {
        if (sceneReady) {
            applyWeatherToScene(
                refs = refs,
                weather = uiState.currentWeather,
                showPostRainRainbow = uiState.showPostRainRainbow,
                unlockedDecorations = uiState.unlockedDecorations,
                focusProgress = uiState.focusProgress,
                isFocusRunning = uiState.focusRunning,
                isFocusLanternsActive = focusLanternFrames > 0,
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
            refs.lampLeftLightEntity?.components?.get<PointLightComponent>()?.intensity = 960f
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 620f

            delay(240L)
            refs.bakeryWindowLit?.enabled = true
            refs.bakeryLightEntity?.components?.get<PointLightComponent>()?.intensity = 1050f

            delay(240L)
            refs.lampGlows.getOrNull(1)?.enabled = true
            refs.lampRightLightEntity?.components?.get<PointLightComponent>()?.intensity = 960f
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 980f

            delay(260L)
            refs.cottageWindowsLit?.enabled = true
            refs.townPointLightEntity?.components?.get<PointLightComponent>()?.intensity = 1350f
        }
    }

    // 主动画与居民生命循环 (30fps)
    LaunchedEffect(
        sceneReady,
        uiState.currentWeather,
        uiState.isCelebration,
        uiState.unlockedDecorations,
        uiState.showPostRainRainbow,
    ) {
        if (sceneReady) {
            var t = 0f
            var bladeAngle = 0f
            while (isActive) {
                val dt = 0.033f
                t += dt
                val w = uiState.currentWeather

                // 1. 云朵漂浮与挤压回弹
                val driftAmpX = if (w == WeatherType.WIND) 0.048f else 0.018f
                val driftFreq = if (w == WeatherType.WIND) 1.55f else 0.55f
                val cloudX = CLOUD_BASE_POS.x + sin(t * driftFreq) * driftAmpX
                val cloudY = CLOUD_BASE_POS.y + cos(t * 1.1f) * 0.005f

                val breath = 1f + 0.030f * sin(t * 1.8f)
                val bounceWave = if (cloudBounceEnergy > 0.01f) {
                    sin((1f - cloudBounceEnergy) * Math.PI.toFloat() * 2.5f) * cloudBounceEnergy
                } else {
                    0f
                }
                if (cloudBounceEnergy > 0.01f) {
                    cloudBounceEnergy = (cloudBounceEnergy - 0.045f).coerceAtLeast(0f)
                }
                val squashX = 1f + 0.16f * bounceWave
                val squashY = 1f - 0.14f * bounceWave
                refs.cloudRoot?.components?.get<TransformComponent>()?.apply {
                    setPosition(Vector3(cloudX, cloudY, CLOUD_BASE_POS.z))
                    setScaleVector(Vector3(CLOUD_SCALE * breath * squashX, CLOUD_SCALE * breath * squashY, CLOUD_SCALE * breath))
                }

                val showHappy = happyFaceFrames > 0 ||
                    w == WeatherType.WIND ||
                    (uiState.isCelebration && (w == WeatherType.SUNNY || w == WeatherType.SNOW))
                if (happyFaceFrames > 0) happyFaceFrames -= 1
                refs.faceHappy?.enabled = showHappy
                refs.faceRain?.enabled = !showHappy && w == WeatherType.RAIN
                refs.faceSleepy?.enabled = !showHappy && w == WeatherType.NIGHT
                refs.faceSmile?.enabled = !showHappy && (w == WeatherType.SUNNY || w == WeatherType.SNOW)

                // 2. 小岛呼吸浮沉与风车/大树/小屋互动
                val islandY = ISLAND_BASE_POS.y + sin(t * 0.9f) * 0.0025f
                refs.islandRoot?.components?.get<TransformComponent>()?.setPosition(Vector3(ISLAND_BASE_POS.x, islandY, ISLAND_BASE_POS.z))

                val baseBladeSpeed = when (w) {
                    WeatherType.WIND -> 285f
                    WeatherType.SUNNY -> if (uiState.showPostRainRainbow) 96f else 48f
                    else -> 26f
                }
                val boostSpeed = windmillBoostEnergy * 340f
                if (windmillBoostEnergy > 0f) windmillBoostEnergy = (windmillBoostEnergy - 0.025f).coerceAtLeast(0f)
                bladeAngle = (bladeAngle - (baseBladeSpeed + boostSpeed) * dt) % 360f
                refs.windmillBladesEntity?.components?.get<TransformComponent>()?.setQuaternion(
                    Rotation3D(bladeAngle, RotationAxis3D.Z).toQuaternion()
                )

                if (treeBounceEnergy > 0.01f) {
                    val b = 1f + 0.14f * sin((1f - treeBounceEnergy) * Math.PI.toFloat() * 2f) * treeBounceEnergy
                    refs.treeRoot?.components?.get<TransformComponent>()?.setScaleVector(Vector3(b, b, b))
                    treeBounceEnergy = (treeBounceEnergy - 0.045f).coerceAtLeast(0f)
                } else {
                    val windSway = if (w == WeatherType.WIND) sin(t * 4.5f) * 4.5f else sin(t * 1.2f) * 0.8f
                    refs.treeRoot?.components?.get<TransformComponent>()?.apply {
                        setScaleVector(Vector3(1f, 1f, 1f))
                        setQuaternion(Rotation3D(windSway, RotationAxis3D.Z).toQuaternion())
                    }
                }

                if (houseBounceEnergy > 0.01f) {
                    val b = 1f + 0.10f * sin((1f - houseBounceEnergy) * Math.PI.toFloat() * 2f) * houseBounceEnergy
                    refs.cottagesRoot?.components?.get<TransformComponent>()?.setScaleVector(Vector3(b, b, b))
                    houseBounceEnergy = (houseBounceEnergy - 0.045f).coerceAtLeast(0f)
                } else {
                    refs.cottagesRoot?.components?.get<TransformComponent>()?.setScaleVector(Vector3(1f, 1f, 1f))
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

                if (uiState.unlockedDecorations.contains(TownDecoration.WINDCHIME)) {
                    val sway = if (w == WeatherType.WIND) sin(t * 6.0f) * 10f else sin(t * 2.0f) * 3f
                    refs.decorationMap[TownDecoration.WINDCHIME]?.components?.get<TransformComponent>()?.setQuaternion(
                        Rotation3D(sway, RotationAxis3D.Z).toQuaternion()
                    )
                }

                // 3. 天气粒子
                if (w == WeatherType.RAIN) {
                    refs.rainParticles.forEach { p ->
                        val cycle = (t * p.speed + p.seed) % 1f
                        val py = 0.200f - cycle * 0.195f
                        p.entity.components.get<TransformComponent>()?.setPosition(Vector3(p.baseX + cloudX * 0.5f, py, p.baseZ))
                    }
                }
                if (w == WeatherType.SNOW) {
                    refs.snowParticles.forEach { p ->
                        val cycle = (t * p.speed + p.seed) % 1f
                        val py = 0.255f - cycle * 0.250f
                        val swayX = sin(t * 2.2f + p.seed * 6f) * 0.018f
                        p.entity.components.get<TransformComponent>()?.apply {
                            setPosition(Vector3(p.baseX + swayX, py, p.baseZ))
                            setQuaternion(Rotation3D((t * 70f + p.seed * 180f) % 360f, RotationAxis3D.Z).toQuaternion())
                        }
                    }
                }
                if (w == WeatherType.WIND) {
                    refs.windParticles.forEach { p ->
                        val cycle = (t * p.speed + p.seed) % 1f
                        val px = -0.35f + cycle * 0.70f
                        val py = p.baseX + sin(t * 4.5f + p.seed * 8f) * 0.022f
                        p.entity.components.get<TransformComponent>()?.apply {
                            setPosition(Vector3(px, py, p.baseZ))
                            setQuaternion(Rotation3D((t * 210f + p.seed * 120f) % 360f, RotationAxis3D.Z).toQuaternion())
                        }
                    }
                }

                // 4. 夜晚萤火虫微光
                if (w == WeatherType.NIGHT) {
                    refs.fireflies.forEach { ff ->
                        val fx = ff.baseX + sin(t * 1.1f + ff.phase) * 0.018f
                        val fy = ff.baseY + cos(t * 1.6f + ff.phase) * 0.012f
                        val fz = ff.baseZ + sin(t * 0.9f + ff.phase * 1.3f) * 0.015f
                        val pulse = 0.68f + 0.36f * sin(t * 3.0f + ff.phase)
                        ff.entity.components.get<TransformComponent>()?.apply {
                            setPosition(Vector3(fx, fy, fz))
                            setScaleVector(Vector3(pulse, pulse, pulse))
                        }
                    }
                }

                // 5. 专注完成/高光飘浮小光灯
                if (focusLanternFrames > 0) {
                    focusLanternFrames -= 1
                    val pFrac = 1f - (focusLanternFrames / 210f)
                    refs.wishLanterns.forEach { lan ->
                        lan.entity.enabled = focusLanternFrames > 0
                        val lx = lan.baseX + sin(t * 1.4f + lan.phase) * 0.025f
                        val ly = 0.05f + pFrac * 0.28f + 0.015f * sin(t * 2.1f + lan.phase)
                        val lz = lan.baseZ + cos(t * 1.1f + lan.phase) * 0.018f
                        lan.entity.components.get<TransformComponent>()?.setPosition(Vector3(lx, ly, lz))
                    }
                } else {
                    refs.wishLanterns.forEach { if (it.entity.enabled) it.entity.enabled = false }
                }

                // 6. 10 个黏土居民生命表现（位置、朝向、跳跃/抬头挥手/围圈舞）
                val isLookingUp = lookUpFrames > 0
                if (lookUpFrames > 0) lookUpFrames -= 1

                val residentTotal = refs.residents.size.coerceAtLeast(1)
                refs.residents.forEachIndexed { idx, r ->
                    val lookingHero = isLookingUp && (r.isPlazaCore || uiState.isCelebration)
                    var targetX: Float
                    var targetZ: Float
                    var desiredYaw: Float
                    var desiredPitch = 0f
                    var desiredRoll = 0f
                    var hopY = 0f
                    var moveRate = 0.055f

                    if (lookingHero) {
                        targetX = r.lookUpX
                        targetZ = r.lookUpZ
                        desiredYaw = 0f // 面向用户前方
                        desiredPitch = -22f // 抬头望向用户
                        desiredRoll = sin(t * 9.5f + r.phase) * 14f // 挥手摇摆
                        hopY = kotlin.math.abs(sin(t * 5.2f + r.phase)) * 0.015f
                        moveRate = 0.10f
                    } else if (uiState.isCelebration) {
                        val ringAngle = (idx.toFloat() / residentTotal.toFloat()) * (Math.PI.toFloat() * 2f) + t * 0.55f
                        val cx = 0f
                        val cz = 0.275f
                        targetX = cx + cos(ringAngle) * 0.19f
                        targetZ = cz + sin(ringAngle) * 0.115f
                        desiredYaw = Math.toDegrees(atan2((cx - targetX).toDouble(), (cz - targetZ).toDouble())).toFloat()
                        desiredPitch = -5f
                        desiredRoll = sin(t * 7.2f + r.phase) * 8f
                        hopY = kotlin.math.abs(sin(t * 5.8f + r.phase)) * 0.011f
                        moveRate = 0.095f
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
                                    18f
                                }
                                desiredPitch = 16f // 低头快步躲雨
                                hopY = if (dx * dx + dz * dz > 0.0002f) kotlin.math.abs(sin(t * 10f + r.phase)) * 0.008f else 0f
                                moveRate = 0.135f
                            }
                            WeatherType.NIGHT -> {
                                val cyc = (t * 0.6f + r.phase) % 6f
                                targetX = r.nightX + sin(t * 0.45f + r.phase) * 0.016f
                                targetZ = r.nightZ + cos(t * 0.40f + r.phase) * 0.012f
                                desiredYaw = (if (targetX < 0f) 42f else -42f) + if (cyc > 3.5f) sin(t * 1.4f) * 18f else 0f
                                desiredRoll = sin(t * 1.4f + r.phase) * 2.5f
                                moveRate = 0.06f
                            }
                            WeatherType.SNOW -> {
                                val sAng = t * 0.72f + r.phase
                                targetX = r.snowX + sin(sAng) * 0.036f
                                targetZ = r.snowZ + cos(sAng * 0.85f) * 0.024f
                                desiredYaw = Math.toDegrees(atan2(cos(sAng).toDouble(), (-sin(sAng * 0.85f)).toDouble())).toFloat()
                                hopY = kotlin.math.abs(sin(t * 4.8f + r.phase)) * 0.010f
                                desiredRoll = sin(t * 4.8f + r.phase) * 6f
                                moveRate = 0.08f
                            }
                            WeatherType.WIND -> {
                                targetX = r.homeX * 0.85f + sin(t * 0.8f + r.phase) * 0.022f
                                targetZ = r.homeZ + cos(t * 0.7f + r.phase) * 0.015f
                                desiredYaw = -35f
                                desiredRoll = 7f + sin(t * 4.2f + r.phase) * 3.5f
                                moveRate = 0.065f
                            }
                            WeatherType.SUNNY -> {
                                when (r.role) {
                                    ResidentRole.PLAZA_WALK -> {
                                        val speedBoost = if (uiState.showPostRainRainbow) 1.25f else 1.0f
                                        val cyc = (t * speedBoost + r.phase * 1.4f) % 8.0f
                                        if (cyc < 2.8f) {
                                            val frac = cyc / 2.8f
                                            targetX = r.homeX + (r.walkEndX - r.homeX) * frac
                                            targetZ = r.homeZ + (r.walkEndZ - r.homeZ) * frac
                                            desiredYaw = Math.toDegrees(atan2((r.walkEndX - r.homeX).toDouble(), (r.walkEndZ - r.homeZ).toDouble())).toFloat()
                                            hopY = kotlin.math.abs(sin(t * 7.2f + r.phase)) * 0.0065f
                                            desiredRoll = sin(t * 7.2f + r.phase) * 4f
                                        } else if (cyc < 4.0f) {
                                            targetX = r.walkEndX
                                            targetZ = r.walkEndZ
                                            val legYaw = Math.toDegrees(atan2((r.walkEndX - r.homeX).toDouble(), (r.walkEndZ - r.homeZ).toDouble())).toFloat()
                                            desiredYaw = legYaw + sin((cyc - 2.8f) * 3.0f) * 42f
                                            desiredPitch = sin(t * 3.2f + r.phase) * 6f
                                        } else if (cyc < 6.8f) {
                                            val frac = (cyc - 4.0f) / 2.8f
                                            targetX = r.walkEndX + (r.homeX - r.walkEndX) * frac
                                            targetZ = r.walkEndZ + (r.homeZ - r.walkEndZ) * frac
                                            desiredYaw = Math.toDegrees(atan2((r.homeX - r.walkEndX).toDouble(), (r.homeZ - r.walkEndZ).toDouble())).toFloat()
                                            hopY = kotlin.math.abs(sin(t * 7.2f + r.phase)) * 0.0065f
                                            desiredRoll = sin(t * 7.2f + r.phase) * 4f
                                        } else {
                                            targetX = r.homeX
                                            targetZ = r.homeZ
                                            val legYaw = Math.toDegrees(atan2((r.homeX - r.walkEndX).toDouble(), (r.homeZ - r.walkEndZ).toDouble())).toFloat()
                                            desiredYaw = legYaw + sin((cyc - 6.8f) * 3.0f) * 42f
                                            desiredPitch = sin(t * 3.2f + r.phase) * 6f
                                        }
                                        moveRate = 0.16f
                                    }
                                    ResidentRole.PAIR_CHAT -> {
                                        targetX = r.homeX + sin(t * 0.9f + r.phase) * 0.008f
                                        targetZ = r.homeZ + cos(t * 0.8f + r.phase) * 0.006f
                                        desiredYaw = Math.toDegrees(atan2((r.partnerX - r.homeX).toDouble(), (r.partnerZ - r.homeZ).toDouble())).toFloat()
                                        val speakActive = sin(t * 1.4f + r.phase) > -0.1f
                                        desiredPitch = if (speakActive) sin(t * 5.2f + r.phase) * 11f else 0f
                                        desiredRoll = if (speakActive) sin(t * 6.0f + r.phase) * 9f else 0f
                                        hopY = if (speakActive) kotlin.math.abs(sin(t * 4.5f + r.phase)) * 0.005f else 0f
                                        moveRate = 0.10f
                                    }
                                    ResidentRole.POND_ORBIT -> {
                                        val ang = t * 0.42f + r.phase
                                        targetX = cos(ang) * 0.175f
                                        targetZ = 0.02f + sin(ang) * 0.155f
                                        val vx = -sin(ang) * 0.175f
                                        val vz = cos(ang) * 0.155f
                                        desiredYaw = Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat()
                                        hopY = kotlin.math.abs(sin(t * 6.4f + r.phase)) * 0.006f
                                        desiredRoll = sin(t * 6.4f + r.phase) * 4f
                                        moveRate = 0.14f
                                    }
                                    ResidentRole.TREE_REST -> {
                                        val cyc = (t * 0.8f + r.phase) % 6.0f
                                        val frac = if (cyc < 2.0f) cyc / 2.0f else if (cyc < 4.0f) 1f else if (cyc < 5.0f) 1f - (cyc - 4.0f) else 0f
                                        targetX = r.homeX + (r.walkEndX - r.homeX) * frac
                                        targetZ = r.homeZ + (r.walkEndZ - r.homeZ) * frac
                                        desiredYaw = if (cyc in 2.0f..4.0f) sin(t * 1.6f) * 35f else 28f
                                        hopY = if (cyc < 2.0f || cyc > 4.0f) kotlin.math.abs(sin(t * 5.6f)) * 0.0045f else 0f
                                        moveRate = 0.10f
                                    }
                                }
                            }
                        }
                    }

                    r.curX += (targetX - r.curX) * moveRate
                    r.curZ += (targetZ - r.curZ) * moveRate
                    val yawDiff = ((desiredYaw - r.curYaw + 540f) % 360f) - 180f
                    r.curYaw += yawDiff * 0.14f

                    val groundY = meadowHeightLocal(r.curX, r.curZ)
                    r.entity.components.get<TransformComponent>()?.apply {
                        setPosition(Vector3(r.curX, groundY + hopY, r.curZ))
                        setQuaternion(combineYawPitchRoll(r.curYaw, desiredPitch, desiredRoll))
                    }
                }

                delay(33L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            refs.allOwnedEntities.forEach { runCatching { it.destroy() } }
            refs.allOwnedEntities.clear()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectSpatialTapGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any(),
                    ) { tap ->
                        resolveInteractableEntity(tap.targetEntity, refs)?.let(onTapInteractable)
                    }
                },
            initial = { content, _ ->
                val tracked = refs.allOwnedEntities

                // 统一三点布光（主光 + 环境补光 + 轮廓背光）
                val keyLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(1.1f, 1.4f, 0.9f), Rotation3D(-36f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(DirectionalLightComponent(Color4(1.0f, 0.91f, 0.76f, 1f), 2600f, true))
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
                    components.set(PointLightComponent(Color4(1.0f, 0.84f, 0.48f, 1f), 90f, 1.8f))
                }
                content.addEntity(pointLight)
                tracked.add(pointLight)
                refs.townPointLightEntity = pointLight

                val bakeryLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.12f, 0.08f, -0.18f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.76f, 0.34f, 1f), 0f, 1.2f))
                }
                content.addEntity(bakeryLight)
                tracked.add(bakeryLight)
                refs.bakeryLightEntity = bakeryLight

                val lampLeftLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(-0.16f, 0.06f, 0.00f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.82f, 0.38f, 1f), 0f, 1.0f))
                }
                content.addEntity(lampLeftLight)
                tracked.add(lampLeftLight)
                refs.lampLeftLightEntity = lampLeftLight

                val lampRightLight = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0.16f, 0.06f, 0.00f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(PointLightComponent(Color4(1.0f, 0.82f, 0.38f, 1f), 0f, 1.0f))
                }
                content.addEntity(lampRightLight)
                tracked.add(lampRightLight)
                refs.lampRightLightEntity = lampRightLight

                // 岛屿厚底座微缩沙盘
                val island = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(ISLAND_BASE_POS, Rotation3D(ISLAND_TILT_X, RotationAxis3D.X).toQuaternion(), Vector3(ISLAND_SCALE, ISLAND_SCALE, ISLAND_SCALE)))
                }
                content.addEntity(island)
                tracked.add(island)
                refs.islandRoot = island

                loadSceneModel("island_base.usdz", island, tracked = tracked)
                refs.flowersEntity = loadSceneModel("flowers_meadow.usdz", island, tracked = tracked)
                refs.puddlesEntity = loadSceneModel("rain_puddles.usdz", island, startEnabled = false, tracked = tracked)
                val islandSnow = loadSceneModel("island_snow_cap.usdz", island, startEnabled = false, tracked = tracked)

                val pond = loadSceneModel("pond.usdz", island, Vector3(0.0f, 0.015f, 0.02f), tracked = tracked)
                refs.pondEntity = pond
                pond?.let { p ->
                    refs.pondRipplesEntity = loadSceneModel("pond_ripples.usdz", p, startEnabled = false, tracked = tracked)
                }
                loadSceneModel("bridge.usdz", island, Vector3(0.0f, 0.016f, 0.02f), yaw = 8f, tracked = tracked)

                // 三栋放大约 25% 且高度错落的奶油大屋（后景中央，居民约屋高 1/3）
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
                val cottageSnow = loadSceneModel("cottage_snow_caps.usdz", houses, startEnabled = false, tracked = tracked)
                houses.components.set(
                    AccessibilityComponent(label = "小屋", value = "点击查看面包屋与小屋居民留言").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(houses, "cloudtown.house") {
                    onClick(label = "拜访小屋") {
                        onTapInteractable(TownInteractable.HOUSE)
                        true
                    }
                }

                // 雕塑大树（约为居民 2.5 倍高，左后草坪与小屋清楚分离）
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
                        onTapInteractable(TownInteractable.TREE)
                        true
                    }
                }

                // 右后瘦高风车（与右屋及天际日月球留出清楚间隔）
                val windmill = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(Vector3(0.40f, 0.016f, -0.09f), Rotation3D(-14f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.20f, 0.30f, 0.20f)).offsetByTranslation(Vector3(0f, 0.15f, 0f))), PhysicsMaterialResource()))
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
                    onClick(label = "拨动风车") {
                        onTapInteractable(TownInteractable.WINDMILL)
                        true
                    }
                }

                // 两盏前景广场低矮精致路灯（约居民 1.4 倍，让开树与风铃）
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
                        onTapInteractable(TownInteractable.STREETLAMP)
                        true
                    }
                }

                refs.snowCaps = listOfNotNull(islandSnow, cottageSnow, treeSnow)

                // 五件解锁装饰（右路灯与风铃清楚错开，互不遮挡前景居民与中景桥梁）
                val decos: MutableMap<TownDecoration, Entity> = mutableMapOf()
                loadSceneModel("deco_flowerbed.usdz", island, Vector3(-0.38f, 0.014f, 0.11f), startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.FLOWERBED] = it
                }
                loadSceneModel("deco_rainbow_bridge.usdz", island, Vector3(0.0f, 0.014f, -0.075f), yaw = 0f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.RAINBOW_BRIDGE] = it
                }
                loadSceneModel("deco_windchime.usdz", island, Vector3(0.41f, 0.015f, 0.05f), yaw = -18f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.WINDCHIME] = it
                }
                loadSceneModel("deco_snowman.usdz", island, Vector3(0.34f, 0.012f, 0.24f), yaw = -14f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.SNOWMAN] = it
                }
                loadSceneModel("deco_star_lights.usdz", island, Vector3(0.0f, 0.032f, -0.10f), yaw = 0f, startEnabled = false, tracked = tracked)?.let {
                    decos[TownDecoration.STAR_LIGHTS] = it
                }
                refs.decorationMap = decos

                // 10 个生命居民 + 萤火虫 + 许愿光灯
                populateResidentsAndNightProps(islandParent = island, refs = refs)

                // 头顶可点击立体云朵
                val cloud = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(CLOUD_BASE_POS, Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(CLOUD_SCALE, CLOUD_SCALE, CLOUD_SCALE)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.42f, 0.22f, 0.24f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                content.addEntity(cloud)
                tracked.add(cloud)
                refs.cloudRoot = cloud
                refs.cloudBodyEntity = loadSceneModel("cloud_body.usdz", cloud, tracked = tracked)
                refs.faceSmile = loadSceneModel("cloud_face_smile.usdz", cloud, startEnabled = true, tracked = tracked)
                refs.faceRain = loadSceneModel("cloud_face_rain.usdz", cloud, startEnabled = false, tracked = tracked)
                refs.faceSleepy = loadSceneModel("cloud_face_sleepy.usdz", cloud, startEnabled = false, tracked = tracked)
                refs.faceHappy = loadSceneModel("cloud_face_happy.usdz", cloud, startEnabled = false, tracked = tracked)
                cloud.components.set(
                    AccessibilityComponent(label = "立体云朵", value = "点击切换天气并触发回弹与音效").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(cloud, "cloudtown.cloud") {
                    onClick(label = "轻拍云朵换天气") {
                        onTapInteractable(TownInteractable.CLOUD)
                        true
                    }
                }

                // 右上方天际可点击日月球（点击切换昼夜）
                val celestial = Entity().apply {
                    enabled = true
                    components.set(TransformComponent(CELESTIAL_BASE_POS, Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(1f, 1f, 1f)))
                    components.set(CollisionComponent(listOf(ShapeResource.createBox(Vector3(0.12f, 0.12f, 0.12f))), PhysicsMaterialResource()))
                    components.set(InteractableComponent())
                    components.set(HoverEffectComponent())
                }
                content.addEntity(celestial)
                tracked.add(celestial)
                refs.celestialRoot = celestial
                refs.sunOrbEntity = loadSceneModel("sun_orb.usdz", celestial, startEnabled = true, tracked = tracked)
                refs.moonOrbEntity = loadSceneModel("moon.usdz", celestial, startEnabled = false, tracked = tracked)
                celestial.components.set(
                    AccessibilityComponent(label = "天际日月", value = "点击切换昼夜天象").apply { isAccessibilityElement = true }
                )
                content.setAccessibilityActions(celestial, "cloudtown.celestial") {
                    onClick(label = "切换昼夜") {
                        onTapInteractable(TownInteractable.CELESTIAL)
                        true
                    }
                }

                // 雨后天边彩虹
                runCatching {
                    Entity.loadSuspend("asset://sky_rainbow.usdz").apply {
                        enabled = false
                        components.set(TransformComponent(Vector3(0f, 0.082f, -0.25f), Rotation3D(0f, RotationAxis3D.Y).toQuaternion(), Vector3(0.58f, 0.58f, 0.58f)))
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
