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

/**
 * 干净沉浸背景 Stage（StageStyle.Full）：
 * - 柔和天穹球（绝无卧室或杂物背景），随天气变化平滑改变天色
 * - 少量缓慢漂浮的轻柔微粒
 * - 夜晚时点亮多景深星点与弯月，支持转头视差
 */
@Composable
fun CloudTownBackdropStage(stateHolder: CloudTownStateHolder) {
    val uiState by stateHolder.uiState.collectAsState()

    var skyDomeEntity by remember { mutableStateOf<Entity?>(null) }
    var stageLightEntity by remember { mutableStateOf<Entity?>(null) }
    var starEntities by remember { mutableStateOf<List<Pair<Entity, NightStarSpec>>>(emptyList()) }
    var particleEntity by remember { mutableStateOf<Entity?>(null) }

    val starSpecs = remember {
        buildList {
            for (i in 0 until 26) {
                val h1 = fract(sin(i * 19.31f + 0.71f) * 43758.54f)
                val h2 = fract(sin(i * 67.17f + 2.33f) * 24634.63f)
                val h3 = fract(sin(i * 41.89f + 5.12f) * 18421.91f)
                val angle = (h1 - 0.5f) * 2.4f
                val dist = 4.2f + h2 * 7.5f
                val x = sin(angle) * dist * 1.1f
                val z = -cos(angle) * dist
                val y = 1.4f + h3 * 4.4f
                val sc = 0.42f + fract(h1 + h3) * 0.65f
                add(NightStarSpec(Vector3(x, y, z), sc, i * 0.8f))
            }
        }
    }

    // 根据天气更新干净背景色、夜空月亮与星点可见性
    LaunchedEffect(
        uiState.currentWeather,
        uiState.isCelebration,
        skyDomeEntity,
        stageLightEntity,
        starEntities,
        particleEntity,
    ) {
        val (baseCol, emisCol, lightCol, lightIntensity) = when (uiState.currentWeather) {
            WeatherType.SUNNY -> QuadColor(
                Color4(0.84f, 0.93f, 1.0f, 1f),
                Color4(0.42f, 0.54f, 0.66f, 1f),
                Color4(1.0f, 0.96f, 0.88f, 1f),
                1200f,
            )
            WeatherType.RAIN -> QuadColor(
                Color4(0.56f, 0.65f, 0.76f, 1f),
                Color4(0.22f, 0.28f, 0.36f, 1f),
                Color4(0.76f, 0.84f, 0.95f, 1f),
                850f,
            )
            WeatherType.SNOW -> QuadColor(
                Color4(0.78f, 0.86f, 0.96f, 1f),
                Color4(0.36f, 0.44f, 0.54f, 1f),
                Color4(0.90f, 0.95f, 1.0f, 1f),
                1050f,
            )
            WeatherType.WIND -> QuadColor(
                Color4(0.76f, 0.90f, 0.94f, 1f),
                Color4(0.34f, 0.48f, 0.54f, 1f),
                Color4(0.94f, 0.98f, 0.96f, 1f),
                1100f,
            )
            WeatherType.NIGHT -> QuadColor(
                Color4(0.08f, 0.13f, 0.26f, 1f),
                Color4(0.04f, 0.07f, 0.16f, 1f),
                Color4(0.42f, 0.55f, 0.85f, 1f),
                420f,
            )
        }

        skyDomeEntity?.let { dome ->
            tintStageMaterial(dome, baseCol, emisCol)
        }
        stageLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
            color = lightCol
            intensity = lightIntensity
        }

        val isNight = uiState.currentWeather == WeatherType.NIGHT
        val showStars = isNight || uiState.isCelebration
        starEntities.forEach { (entity, _) ->
            entity.enabled = showStars
        }

        particleEntity?.components?.get<ParticleComponent>()?.mainSimulation?.apply {
            startColor = ParticleColorVaryingProperty(
                type = ParticleVaryingPropertyType.CONSTANT,
                value = when {
                    isNight -> Color4(0.95f, 0.90f, 0.62f, 0.45f)
                    uiState.isCelebration -> Color4(1.0f, 0.88f, 0.68f, 0.42f)
                    else -> Color4(1.0f, 1.0f, 1.0f, 0.34f)
                },
            )
        }
    }

    // 夜晚星点轻柔闪烁动画
    LaunchedEffect(starEntities, uiState.currentWeather, uiState.isCelebration) {
        var t = 0f
        while (isActive) {
            t += 0.05f
            if (uiState.currentWeather == WeatherType.NIGHT || uiState.isCelebration) {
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
            skyDomeEntity?.destroy()
            stageLightEntity?.destroy()
            starEntities.forEach { it.first.destroy() }
            particleEntity?.destroy()
            skyDomeEntity = null
            stageLightEntity = null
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
                components.set(DirectionalLightComponent(Color4(1.0f, 0.96f, 0.88f, 1f), 1200f))
            }
            content.addEntity(light)
            stageLightEntity = light

            runCatching {
                Entity.loadSuspend("asset://backdrop_dome.usdz").apply {
                    components.set(
                        TransformComponent(
                            Vector3(0f, 0f, 0f),
                            Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                            Vector3(1f, 1f, 1f),
                        )
                    )
                    content.addEntity(this)
                    skyDomeEntity = this
                }
            }.onFailure { Log.w(TAG_BACKDROP, "backdrop_dome load failed: ${it.message}") }

            val loadedStars = mutableListOf<Pair<Entity, NightStarSpec>>()
            val cloneOpts = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)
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

            // 少量柔和漂浮微粒（不喧宾夺主）
            runCatching {
                val motes = Entity().apply {
                    components[TransformComponent::class.java] = TransformComponent(
                        Vector3(0f, 1.3f, -2.6f),
                        Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                        Vector3(1f, 1f, 1f),
                    )
                    components[ParticleComponent::class.java] = ParticleComponent().apply {
                        isEmitting = true
                        isLoop = true
                        emitterShape = ParticleEmitterShape(
                            type = ParticleEmitterShapeType.BOX,
                            size = Vector3(4.6f, 2.6f, 3.2f),
                        )
                        birthRateFull = ParticleFloatVaryingProperty(
                            type = ParticleVaryingPropertyType.CONSTANT,
                            value = 10f,
                            range = 10f,
                        )
                        mainSimulation.apply {
                            startColor = ParticleColorVaryingProperty(
                                type = ParticleVaryingPropertyType.CONSTANT,
                                value = Color4(1.0f, 1.0f, 1.0f, 0.34f),
                            )
                            startSize = ParticleFloatVaryingProperty(
                                ParticleVaryingPropertyType.CONSTANT,
                                0.014f,
                                0.014f,
                            )
                            startSpeed = ParticleFloatVaryingProperty(
                                ParticleVaryingPropertyType.CONSTANT,
                                0.045f,
                                0.045f,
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

private data class QuadColor(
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
