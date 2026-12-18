package com.example.cloudtown.p62c0a1b.spatial

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.example.cloudtown.p62c0a1b.state.DayPhase
import com.example.cloudtown.p62c0a1b.state.WeatherType
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ParticleComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.particle.ParticleBlendingMode
import com.pico.spatial.core.ecs.particle.ParticleColorVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleEmitterShape
import com.pico.spatial.core.ecs.particle.ParticleEmitterShapeType
import com.pico.spatial.core.ecs.particle.ParticleFloatVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleVaryingPropertyType
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private const val TAG_BACKDROP = "CloudTownBackdrop"

private data class NightStarSpec(
    val pos: Vector3,
    val baseScale: Float,
    val phase: Float,
)

private data class DistantCloudSpec(
    val pos: Vector3,
    val scale: Float,
    val phase: Float,
    val speed: Float,
)

/**
 * 原生 MR 透视远景 Stage（配合 StageStyle.Mixed 使用）：
 * - 绝不放置封闭不透明天穹，真实书桌/客厅透视清晰可见
 * - 远景高处放置半透明渐变天际晕染带（随 4 段色温晨曦粉紫/正午暖白/黄昏琥珀/静夜深蓝平滑变化）
 * - 5 朵远景软云缓动视差 + 夜晚星点 + 轻柔漂浮光点微粒
 */
@Composable
fun CloudTownBackdropStage(stateHolder: CloudTownStateHolder) {
    val uiState by stateHolder.uiState.collectAsState()

    var stageLightEntity by remember { mutableStateOf<Entity?>(null) }
    var distantClouds by remember { mutableStateOf<List<Pair<Entity, DistantCloudSpec>>>(emptyList()) }
    var starEntities by remember { mutableStateOf<List<Pair<Entity, NightStarSpec>>>(emptyList()) }
    var particleEntity by remember { mutableStateOf<Entity?>(null) }

    val cloudSpecs = remember {
        listOf(
            DistantCloudSpec(Vector3(-2.4f, 2.75f, -4.8f), 0.48f, 0.2f, 0.14f),
            DistantCloudSpec(Vector3(-1.0f, 3.05f, -5.5f), 0.42f, 1.5f, 0.11f),
            DistantCloudSpec(Vector3(1.3f, 2.90f, -5.0f), 0.46f, 2.7f, 0.13f),
            DistantCloudSpec(Vector3(2.4f, 2.68f, -4.6f), 0.42f, 4.1f, 0.15f),
            DistantCloudSpec(Vector3(0.2f, 3.20f, -5.9f), 0.38f, 5.0f, 0.09f),
        )
    }

    val starSpecs = remember {
        buildList {
            for (i in 0 until 24) {
                val h1 = fract(sin(i * 19.31f + 0.71f) * 43758.54f)
                val h2 = fract(sin(i * 67.17f + 2.33f) * 24634.63f)
                val h3 = fract(sin(i * 41.89f + 5.12f) * 18421.91f)
                val angle = (h1 - 0.5f) * 2.2f
                val dist = 4.0f + h2 * 5.8f
                val x = sin(angle) * dist * 1.1f
                val z = -cos(angle) * dist
                val y = 1.1f + h3 * 3.2f
                val sc = 0.42f + fract(h1 + h3) * 0.65f
                add(NightStarSpec(Vector3(x, y, z), sc, i * 0.8f))
            }
        }
    }

    LaunchedEffect(
        uiState.currentWeather,
        uiState.dayPhase,
        uiState.isCelebration,
        stageLightEntity,
        distantClouds,
        starEntities,
        particleEntity,
    ) {
        val phase = uiState.dayPhase
        val isNight = uiState.currentWeather == WeatherType.NIGHT || phase == DayPhase.NIGHT

        val (lightCol, lightIntensity) = when {
            isNight -> Color4(0.42f, 0.55f, 0.85f, 1f) to 440f
            uiState.currentWeather == WeatherType.RAIN -> Color4(0.76f, 0.84f, 0.95f, 1f) to 820f
            phase == DayPhase.DAWN -> Color4(1.0f, 0.84f, 0.90f, 1f) to 1080f
            phase == DayPhase.DUSK -> Color4(1.0f, 0.80f, 0.54f, 1f) to 980f
            else -> Color4(1.0f, 0.96f, 0.90f, 1f) to 1180f
        }

        stageLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
            color = lightCol
            intensity = lightIntensity
        }

        val cloudTint = when {
            isNight -> Color4(0.36f, 0.46f, 0.68f, 1f)
            uiState.currentWeather == WeatherType.RAIN -> Color4(0.66f, 0.72f, 0.82f, 1f)
            phase == DayPhase.DAWN -> Color4(0.98f, 0.86f, 0.94f, 1f)
            phase == DayPhase.DUSK -> Color4(0.98f, 0.84f, 0.70f, 1f)
            else -> Color4(0.98f, 0.97f, 0.96f, 1f)
        }
        distantClouds.forEach { (ent, _) ->
            tintStageMaterial(ent, cloudTint, Color4(cloudTint.red * 0.22f, cloudTint.green * 0.22f, cloudTint.blue * 0.24f, 1f))
        }

        val showStars = isNight || uiState.isCelebration
        starEntities.forEach { (entity, _) ->
            entity.enabled = showStars
        }

        particleEntity?.components?.get<ParticleComponent>()?.mainSimulation?.apply {
            startColor = ParticleColorVaryingProperty(
                type = ParticleVaryingPropertyType.CONSTANT,
                value = when {
                    isNight -> Color4(0.96f, 0.90f, 0.60f, 0.46f)
                    phase == DayPhase.DUSK -> Color4(1.0f, 0.82f, 0.56f, 0.42f)
                    uiState.isCelebration -> Color4(1.0f, 0.88f, 0.68f, 0.44f)
                    else -> Color4(1.0f, 0.98f, 0.94f, 0.32f)
                },
            )
        }
    }

    // 远云缓慢漂浮 + 夜晚星点轻柔闪烁
    LaunchedEffect(starEntities, distantClouds, uiState.currentWeather, uiState.dayPhase, uiState.isCelebration) {
        var t = 0f
        while (isActive) {
            t += 0.05f
            distantClouds.forEach { (entity, spec) ->
                val driftX = sin(t * spec.speed + spec.phase) * 0.26f
                val driftY = cos(t * 0.4f + spec.phase) * 0.05f
                entity.components.get<TransformComponent>()?.setPosition(
                    Vector3(spec.pos.x + driftX, spec.pos.y + driftY, spec.pos.z)
                )
            }
            if (uiState.currentWeather == WeatherType.NIGHT || uiState.dayPhase == DayPhase.NIGHT || uiState.isCelebration) {
                starEntities.forEach { (entity, spec) ->
                    val pulse = spec.baseScale * (1f + 0.22f * sin(t * 1.6f + spec.phase))
                    entity.components.get<TransformComponent>()?.setScaleVector(Vector3(pulse, pulse, pulse))
                }
            }
            delay(50L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stageLightEntity?.destroy()
            distantClouds.forEach { it.first.destroy() }
            starEntities.forEach { it.first.destroy() }
            particleEntity?.destroy()
            stageLightEntity = null
            distantClouds = emptyList()
            starEntities = emptyList()
            particleEntity = null
        }
    }

    SpatialView(
        modifier = Modifier.fillMaxSize(),
        initial = { content, _ ->
            val light = Entity().apply {
                enabled = true
                components.set(
                    TransformComponent(
                        Vector3(0.5f, 2.0f, 1.0f),
                        Rotation3D(-30f, RotationAxis3D.Y).toQuaternion(),
                        Vector3(1f, 1f, 1f),
                    )
                )
                components.set(DirectionalLightComponent(Color4(1.0f, 0.96f, 0.90f, 1f), 1180f))
            }
            content.addEntity(light)
            stageLightEntity = light

            val cloneOpts = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)

            val loadedClouds = mutableListOf<Pair<Entity, DistantCloudSpec>>()
            runCatching { Entity.loadSuspend("asset://distant_cloud.usdz") }.getOrNull()?.let { proto ->
                cloudSpecs.forEachIndexed { idx, spec ->
                    val cEnt = (if (idx == 0) proto else proto.clone(cloneOpts)) ?: return@forEachIndexed
                    cEnt.enabled = true
                    cEnt.components.set(
                        TransformComponent(
                            spec.pos,
                            Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                            Vector3(spec.scale, spec.scale, spec.scale),
                        )
                    )
                    content.addEntity(cEnt)
                    loadedClouds.add(cEnt to spec)
                }
            }
            distantClouds = loadedClouds

            val loadedStars = mutableListOf<Pair<Entity, NightStarSpec>>()
            runCatching { Entity.loadSuspend("asset://star_dot.usdz") }.getOrNull()?.let { starProto ->
                starSpecs.forEachIndexed { idx, spec ->
                    val starEntity = (if (idx == 0) starProto else starProto.clone(cloneOpts)) ?: return@forEachIndexed
                    starEntity.enabled = uiState.currentWeather == WeatherType.NIGHT || uiState.isCelebration
                    starEntity.components.set(
                        TransformComponent(
                            spec.pos,
                            Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                            Vector3(spec.baseScale, spec.baseScale, spec.baseScale),
                        )
                    )
                    content.addEntity(starEntity)
                    loadedStars.add(starEntity to spec)
                }
            }
            starEntities = loadedStars

            // 缓动柔和漂浮光点微粒
            runCatching {
                val motes = Entity().apply {
                    components[TransformComponent::class.java] = TransformComponent(
                        Vector3(0f, 1.3f, -2.5f),
                        Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                        Vector3(1f, 1f, 1f),
                    )
                    components[ParticleComponent::class.java] = ParticleComponent().apply {
                        isEmitting = true
                        isLoop = true
                        emitterShape = ParticleEmitterShape(
                            type = ParticleEmitterShapeType.BOX,
                            size = Vector3(4.2f, 2.4f, 3.0f),
                        )
                        birthRateFull = ParticleFloatVaryingProperty(
                            type = ParticleVaryingPropertyType.CONSTANT,
                            value = 12f,
                            range = 12f,
                        )
                        mainSimulation.apply {
                            startColor = ParticleColorVaryingProperty(
                                type = ParticleVaryingPropertyType.CONSTANT,
                                value = Color4(1.0f, 0.98f, 0.94f, 0.34f),
                            )
                            startSize = ParticleFloatVaryingProperty(
                                ParticleVaryingPropertyType.CONSTANT,
                                0.015f,
                                0.015f,
                            )
                            startSpeed = ParticleFloatVaryingProperty(
                                ParticleVaryingPropertyType.CONSTANT,
                                0.042f,
                                0.042f,
                            )
                            lifetime = ParticleFloatVaryingProperty(
                                ParticleVaryingPropertyType.CONSTANT,
                                8f,
                                8f,
                            )
                            isMotionEnabled = true
                            acceleration = Vector3(0.002f, 0.004f, 0.001f)
                            material.blendingMode = ParticleBlendingMode.ADDITIVE
                        }
                    }
                }
                content.addEntity(motes)
                particleEntity = motes
            }.onFailure { Log.w(TAG_BACKDROP, "backdrop particles skipped: ${it.message}") }
        },
    )
}

private data class QuadStageColor(
    val base: Color4,
    val emissive: Color4,
    val light: Color4,
    val intensity: Float,
)

private fun tintStageMaterial(entity: Entity, base: Color4, emissive: Color4) {
    entity.components.get<ModelComponent>()?.materials?.forEach { mat ->
        if (mat is PhysicallyBasedMaterial) {
            mat.setBaseColor(base)
            mat.setEmissiveColor(emissive)
        }
    }
    entity.getChildren().forEach { tintStageMaterial(it, base, emissive) }
}

private fun fract(x: Float): Float = x - floor(x)
