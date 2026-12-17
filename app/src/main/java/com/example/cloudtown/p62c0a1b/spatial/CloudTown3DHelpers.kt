package com.example.cloudtown.p62c0a1b.spatial

import android.util.Log
import com.example.cloudtown.p62c0a1b.state.TownDecoration
import com.example.cloudtown.p62c0a1b.state.TownInteractable
import com.example.cloudtown.p62c0a1b.state.WeatherType
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal const val TAG_SCENE = "CloudTown3D"
internal const val ISLAND_SCALE = 0.59f
internal val ISLAND_BASE_POS = Vector3(0f, 0.018f, -0.12f)
internal const val ISLAND_TILT_X = 23f
internal const val CLOUD_SCALE = 0.50f
internal val CLOUD_BASE_POS = Vector3(0f, 0.268f, -0.08f)
internal val CELESTIAL_BASE_POS = Vector3(0.375f, 0.285f, -0.14f)

internal enum class ResidentRole {
    PLAZA_WALK,
    PAIR_CHAT,
    POND_ORBIT,
    TREE_REST,
}

internal data class ParticleInstance(
    val entity: Entity,
    val seed: Float,
    val baseX: Float,
    val baseZ: Float,
    val speed: Float,
)

internal data class ResidentActor(
    val entity: Entity,
    val role: ResidentRole,
    val isPlazaCore: Boolean,
    val homeX: Float,
    val homeZ: Float,
    val walkEndX: Float,
    val walkEndZ: Float,
    val partnerX: Float,
    val partnerZ: Float,
    val shelterX: Float,
    val shelterZ: Float,
    val nightX: Float,
    val nightZ: Float,
    val snowX: Float,
    val snowZ: Float,
    val lookUpX: Float,
    val lookUpZ: Float,
    val phase: Float,
    val walkRadius: Float,
    var curX: Float = homeX,
    var curZ: Float = homeZ,
    var curYaw: Float = 0f,
)

internal data class FireflyInstance(
    val entity: Entity,
    val baseX: Float,
    val baseY: Float,
    val baseZ: Float,
    val phase: Float,
)

internal data class WishLanternInstance(
    val entity: Entity,
    val baseX: Float,
    val baseZ: Float,
    val phase: Float,
)

internal class CloudTownSceneRefs {
    var keyLightEntity: Entity? = null
    var fillLightEntity: Entity? = null
    var rimLightEntity: Entity? = null
    var townPointLightEntity: Entity? = null
    var bakeryLightEntity: Entity? = null
    var lampLeftLightEntity: Entity? = null
    var lampRightLightEntity: Entity? = null
    var islandRoot: Entity? = null

    var cloudRoot: Entity? = null
    var cloudBodyEntity: Entity? = null
    var faceSmile: Entity? = null
    var faceRain: Entity? = null
    var faceSleepy: Entity? = null
    var faceHappy: Entity? = null

    var celestialRoot: Entity? = null
    var sunOrbEntity: Entity? = null
    var moonOrbEntity: Entity? = null

    var treeRoot: Entity? = null
    var cottagesRoot: Entity? = null
    var windmillRoot: Entity? = null
    var windmillBladesEntity: Entity? = null
    var lampsRoot: Entity? = null

    var pondEntity: Entity? = null
    var pondRipplesEntity: Entity? = null
    var puddlesEntity: Entity? = null
    var flowersEntity: Entity? = null
    var bakeryWindowLit: Entity? = null
    var cottageWindowsLit: Entity? = null
    var lampGlows: List<Entity> = emptyList()
    var snowCaps: List<Entity> = emptyList()
    var rainbowEntity: Entity? = null

    var rainParticles: List<ParticleInstance> = emptyList()
    var snowParticles: List<ParticleInstance> = emptyList()
    var windParticles: List<ParticleInstance> = emptyList()
    var residents: List<ResidentActor> = emptyList()
    var fireflies: List<FireflyInstance> = emptyList()
    var wishLanterns: List<WishLanternInstance> = emptyList()
    var decorationMap: Map<TownDecoration, Entity> = emptyMap()
    val allOwnedEntities = mutableListOf<Entity>()
}

internal fun meadowHeightLocal(x: Float, z: Float): Float {
    val rFrac = (hypot(x, z) / 0.54f).coerceIn(0f, 1f)
    val dome = 0.018f * (1f - rFrac * rFrac)
    val backRise = 0.028f * (((-z) - 0.06f) / 0.24f).coerceIn(0f, 1f)
    return dome + backRise
}

internal fun combineYawPitchRoll(yawDeg: Float, pitchDeg: Float, rollDeg: Float): Quat {
    val qYaw = Rotation3D(yawDeg, RotationAxis3D.Y).toQuaternion()
    val qPitch = Rotation3D(pitchDeg, RotationAxis3D.X).toQuaternion()
    val qRoll = Rotation3D(rollDeg, RotationAxis3D.Z).toQuaternion()
    return qYaw.times(qPitch).times(qRoll)
}

internal suspend fun loadSceneModel(
    asset: String,
    parent: Entity,
    pos: Vector3 = Vector3(0f, 0f, 0f),
    yaw: Float = 0f,
    startEnabled: Boolean = true,
    tracked: MutableList<Entity>,
): Entity? {
    return runCatching {
        Entity.loadSuspend("asset://$asset").apply {
            enabled = startEnabled
            components.set(
                TransformComponent(
                    pos,
                    Rotation3D(yaw, RotationAxis3D.Y).toQuaternion(),
                    Vector3(1f, 1f, 1f),
                )
            )
            setParent(parent)
            tracked.add(this)
        }
    }.onFailure {
        Log.w(TAG_SCENE, "Failed loading $asset: ${it.message}")
    }.getOrNull()
}

internal suspend fun populateWeatherParticles(
    addToScene: (Entity) -> Unit,
    refs: CloudTownSceneRefs,
) {
    val cloneOpts = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)

    val rList = mutableListOf<ParticleInstance>()
    runCatching { Entity.loadSuspend("asset://rain_drop.usdz") }.getOrNull()?.let { proto ->
        (0 until 32).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneOpts)) ?: return@forEach
            inst.enabled = false
            val col = i % 8
            val row = i / 8
            val bx = -0.185f + col * 0.052f + ((row % 2) * 0.014f)
            val bz = -0.08f + row * 0.072f
            inst.components.set(
                TransformComponent(
                    Vector3(bx, 0.14f, bz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(0.85f, 0.85f, 0.85f),
                )
            )
            addToScene(inst)
            refs.allOwnedEntities.add(inst)
            rList.add(ParticleInstance(inst, (i * 0.13f) % 1f, bx, bz, 1.45f + (i % 4) * 0.18f))
        }
    }
    refs.rainParticles = rList

    val sList = mutableListOf<ParticleInstance>()
    runCatching { Entity.loadSuspend("asset://snow_flake.usdz") }.getOrNull()?.let { proto ->
        (0 until 26).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneOpts)) ?: return@forEach
            inst.enabled = false
            val col = i % 7
            val row = i / 7
            val bx = -0.22f + col * 0.072f + ((row % 2) * 0.020f)
            val bz = -0.12f + row * 0.060f
            inst.components.set(
                TransformComponent(
                    Vector3(bx, 0.20f, bz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(0.82f, 0.82f, 0.82f),
                )
            )
            addToScene(inst)
            refs.allOwnedEntities.add(inst)
            sList.add(ParticleInstance(inst, (i * 0.17f) % 1f, bx, bz, 0.36f + (i % 3) * 0.08f))
        }
    }
    refs.snowParticles = sList

    val wList = mutableListOf<ParticleInstance>()
    runCatching { Entity.loadSuspend("asset://wind_leaf.usdz") }.getOrNull()?.let { proto ->
        (0 until 24).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneOpts)) ?: return@forEach
            inst.enabled = false
            val by = 0.00f + (i % 6) * 0.042f
            val bz = -0.12f + (i / 6) * 0.060f
            inst.components.set(
                TransformComponent(
                    Vector3(0f, by, bz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(0.85f, 0.85f, 0.85f),
                )
            )
            addToScene(inst)
            refs.allOwnedEntities.add(inst)
            wList.add(ParticleInstance(inst, (i * 0.16f) % 1f, by, bz, 0.76f + (i % 4) * 0.14f))
        }
    }
    refs.windParticles = wList
}

internal suspend fun populateResidentsAndNightProps(
    islandParent: Entity,
    refs: CloudTownSceneRefs,
) {
    // 10 个黏土绘本风居民（缩至 ~0.078 约小屋 1/3 高：6 人广场短路径自主走动停顿转身、2 人成对点头挥手、1 人绕池塘、1 人树下停留）
    val protoA = runCatching { Entity.loadSuspend("asset://villager_a.usdz") }.getOrNull()
    val protoB = runCatching { Entity.loadSuspend("asset://villager_b.usdz") }.getOrNull()
    val cloakPalette = listOf(
        Color4(0.84f, 0.26f, 0.26f, 1f), // 柔莓红
        Color4(0.94f, 0.70f, 0.16f, 1f), // 暖向日葵黄
        Color4(0.20f, 0.52f, 0.84f, 1f), // 天青蓝
        Color4(0.24f, 0.64f, 0.34f, 1f), // 森林嫩绿
    )

    data class Spec(
        val role: ResidentRole,
        val plazaCore: Boolean,
        val hx: Float, val hz: Float,
        val ex: Float, val ez: Float,
        val px: Float, val pz: Float,
        val sx: Float, val sz: Float,
        val nx: Float, val nz: Float,
        val wx: Float, val wz: Float,
        val lx: Float, val lz: Float,
        val radius: Float,
    )

    val specs = listOf(
        // 0..5: 6 plaza walkers walking visible 0.16..0.22 legs across foreground sandstone plaza, pausing & turning
        Spec(ResidentRole.PLAZA_WALK, true,  -0.25f,  0.25f, -0.07f,  0.34f, 0f, 0f, -0.20f, -0.11f, -0.23f,  0.23f, -0.22f,  0.26f, -0.22f,  0.27f, 0.024f),
        Spec(ResidentRole.PLAZA_WALK, true,  -0.08f,  0.35f, -0.24f,  0.28f, 0f, 0f, -0.15f, -0.10f, -0.17f,  0.26f, -0.13f,  0.33f, -0.12f,  0.32f, 0.024f),
        Spec(ResidentRole.PLAZA_WALK, true,   0.04f,  0.36f, -0.14f,  0.23f, 0f, 0f, -0.02f, -0.16f, -0.08f,  0.25f, -0.03f,  0.32f, -0.03f,  0.33f, 0.022f),
        Spec(ResidentRole.PLAZA_WALK, true,   0.20f,  0.34f,  0.03f,  0.22f, 0f, 0f,  0.05f, -0.16f,  0.09f,  0.25f,  0.11f,  0.32f,  0.08f,  0.32f, 0.024f),
        Spec(ResidentRole.PLAZA_WALK, true,  -0.19f,  0.21f,  0.01f,  0.26f, 0f, 0f,  0.17f, -0.10f, -0.15f,  0.20f, -0.16f,  0.23f, -0.16f,  0.24f, 0.022f),
        Spec(ResidentRole.PLAZA_WALK, true,   0.02f,  0.24f,  0.18f,  0.31f, 0f, 0f, -0.23f, -0.10f,  0.16f,  0.21f,  0.10f,  0.25f,  0.13f,  0.25f, 0.022f),
        // 6..7: 2 pair-chatting residents (facing each other, nodding & waving)
        Spec(ResidentRole.PAIR_CHAT,  false,  0.17f,  0.26f,  0.17f,  0.26f, 0.25f, 0.27f,  0.21f, -0.12f,  0.20f,  0.24f,  0.18f,  0.27f,  0.19f,  0.26f, 0.016f),
        Spec(ResidentRole.PAIR_CHAT,  false,  0.25f,  0.27f,  0.25f,  0.27f, 0.17f, 0.26f,  0.25f, -0.10f,  0.26f,  0.22f,  0.25f,  0.26f,  0.25f,  0.25f, 0.016f),
        // 8: 1 pond-orbiting resident (strolling around midground pond)
        Spec(ResidentRole.POND_ORBIT, false,  0.17f,  0.02f,  0.17f,  0.02f, 0f, 0f,  0.14f, -0.13f,  0.15f,  0.17f,  0.16f,  0.14f,  0.14f,  0.18f, 0.020f),
        // 9: 1 tree-lingering resident under back-left Big Tree
        Spec(ResidentRole.TREE_REST,  false, -0.34f,  0.01f, -0.30f,  0.04f, 0f, 0f, -0.36f, -0.04f, -0.28f,  0.16f, -0.31f,  0.11f, -0.28f,  0.16f, 0.020f),
    )

    val cloneIndependent = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = false)
    val builtResidents = mutableListOf<ResidentActor>()
    specs.forEachIndexed { idx, sp ->
        val src = if (idx % 2 == 0) protoA else protoB
        if (src != null) {
            val inst = (if (idx < 2) src else src.clone(cloneIndependent)) ?: return@forEachIndexed
            inst.enabled = true
            val hy = meadowHeightLocal(sp.hx, sp.hz)
            inst.components.set(
                TransformComponent(
                    Vector3(sp.hx, hy, sp.hz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(0.54f, 0.54f, 0.54f),
                )
            )
            inst.setParent(islandParent)
            tintMeshNamed(inst, "ResidentCloak", cloakPalette[idx % cloakPalette.size])
            refs.allOwnedEntities.add(inst)
            builtResidents.add(
                ResidentActor(
                    entity = inst,
                    role = sp.role,
                    isPlazaCore = sp.plazaCore,
                    homeX = sp.hx,
                    homeZ = sp.hz,
                    walkEndX = sp.ex,
                    walkEndZ = sp.ez,
                    partnerX = sp.px,
                    partnerZ = sp.pz,
                    shelterX = sp.sx,
                    shelterZ = sp.sz,
                    nightX = sp.nx,
                    nightZ = sp.nz,
                    snowX = sp.wx,
                    snowZ = sp.wz,
                    lookUpX = sp.lx,
                    lookUpZ = sp.lz,
                    phase = idx * 0.92f,
                    walkRadius = sp.radius,
                    curX = sp.hx,
                    curZ = sp.hz,
                )
            )
        }
    }
    refs.residents = builtResidents

    val cloneShared = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)
    // 14 只夜晚萤火虫（环绕前景广场、池塘与草地发光游走）
    val ffList = mutableListOf<FireflyInstance>()
    runCatching { Entity.loadSuspend("asset://firefly_dot.usdz") }.getOrNull()?.let { proto ->
        (0 until 14).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneShared)) ?: return@forEach
            inst.enabled = false
            val ang = (i / 14f) * (Math.PI.toFloat() * 2f)
            val rad = 0.09f + (i % 3) * 0.11f
            val fx = cos(ang) * rad
            val fz = 0.12f + sin(ang) * rad * 0.75f
            val fy = meadowHeightLocal(fx, fz) + 0.055f + (i % 4) * 0.024f
            inst.components.set(
                TransformComponent(
                    Vector3(fx, fy, fz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(1f, 1f, 1f),
                )
            )
            inst.setParent(islandParent)
            refs.allOwnedEntities.add(inst)
            ffList.add(FireflyInstance(inst, fx, fy, fz, i * 0.85f))
        }
    }
    refs.fireflies = ffList

    // 6 盏专注完成/高光小光灯
    val lanList = mutableListOf<WishLanternInstance>()
    runCatching { Entity.loadSuspend("asset://wish_lantern.usdz") }.getOrNull()?.let { proto ->
        (0 until 6).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneShared)) ?: return@forEach
            inst.enabled = false
            val ang = (i / 6f) * (Math.PI.toFloat() * 2f)
            val lx = cos(ang) * 0.12f
            val lz = 0.04f + sin(ang) * 0.09f
            inst.components.set(
                TransformComponent(
                    Vector3(lx, 0.08f, lz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(1f, 1f, 1f),
                )
            )
            inst.setParent(islandParent)
            refs.allOwnedEntities.add(inst)
            lanList.add(WishLanternInstance(inst, lx, lz, i * 1.1f))
        }
    }
    refs.wishLanterns = lanList
}

internal fun applyWeatherToScene(
    refs: CloudTownSceneRefs,
    weather: WeatherType,
    showPostRainRainbow: Boolean,
    unlockedDecorations: Set<TownDecoration>,
    focusProgress: Float,
    isFocusRunning: Boolean,
    isFocusLanternsActive: Boolean,
) {
    // 1. 统一三点布光 + 专注夕阳暖光渐变
    val sunset = if (isFocusRunning) focusProgress.coerceIn(0f, 1f) else 0f
    when (weather) {
        WeatherType.SUNNY -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.91f - sunset * 0.18f, 0.76f - sunset * 0.34f, 1f)
                intensity = 2600f - sunset * 550f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.68f, 0.78f, 0.94f, 1f)
                intensity = 760f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.94f, 0.82f, 1f)
                intensity = 980f
            }
        }
        WeatherType.RAIN -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.70f, 0.79f, 0.92f, 1f)
                intensity = 1520f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.54f, 0.66f, 0.82f, 1f)
                intensity = 680f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.76f, 0.86f, 0.98f, 1f)
                intensity = 720f
            }
        }
        WeatherType.SNOW -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.90f, 0.94f, 0.99f, 1f)
                intensity = 2050f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.72f, 0.82f, 0.96f, 1f)
                intensity = 780f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.88f, 0.94f, 1.0f, 1f)
                intensity = 900f
            }
        }
        WeatherType.WIND -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.94f, 0.96f, 0.88f, 1f)
                intensity = 2300f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.64f, 0.84f, 0.90f, 1f)
                intensity = 740f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.92f, 0.98f, 0.92f, 1f)
                intensity = 920f
            }
        }
        WeatherType.NIGHT -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.46f, 0.60f, 0.92f, 1f)
                intensity = 1080f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.32f, 0.42f, 0.68f, 1f)
                intensity = 620f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.60f, 0.76f, 1.0f, 1f)
                intensity = 820f
            }
        }
    }

    // 2. 天际日月可见性与位置（下雨隐藏太阳，专注时太阳缓沉）
    val isNight = (weather == WeatherType.NIGHT)
    refs.sunOrbEntity?.enabled = (!isNight && weather != WeatherType.RAIN)
    refs.moonOrbEntity?.enabled = isNight
    val celX = CELESTIAL_BASE_POS.x + sunset * 0.045f
    val celY = CELESTIAL_BASE_POS.y - sunset * 0.135f
    refs.celestialRoot?.components?.get<TransformComponent>()?.setPosition(
        Vector3(celX, celY, CELESTIAL_BASE_POS.z)
    )

    // 夜晚降低居民脸部对比，保持柔和自然
    val faceTone = if (isNight) Color4(0.76f, 0.67f, 0.62f, 1f) else Color4(0.95f, 0.84f, 0.74f, 1f)
    refs.residents.forEach { r ->
        tintMeshNamed(r.entity, "ResidentHead", faceTone)
    }

    // 3. 云朵颜色与微缩地貌响应
    refs.cloudBodyEntity?.let { body ->
        val cloudColor = when (weather) {
            WeatherType.RAIN -> Color4(0.58f, 0.65f, 0.76f, 1f)
            WeatherType.NIGHT -> Color4(0.72f, 0.80f, 0.94f, 1f)
            WeatherType.SNOW -> Color4(0.95f, 0.97f, 1.0f, 1f)
            else -> Color4(0.99f, 0.98f, 0.96f, 1f)
        }
        val cloudEmissive = when (weather) {
            WeatherType.RAIN -> Color4(0.05f, 0.07f, 0.10f, 1f)
            WeatherType.NIGHT -> Color4(0.14f, 0.18f, 0.28f, 1f)
            else -> Color4(0.14f, 0.15f, 0.18f, 1f)
        }
        tintSubtree(body, cloudColor, cloudEmissive)
    }

    refs.treeRoot?.let { tr ->
        val leafTint = when (weather) {
            WeatherType.RAIN -> Color4(0.30f, 0.76f, 0.38f, 1f)
            WeatherType.NIGHT -> Color4(0.28f, 0.50f, 0.34f, 1f)
            WeatherType.SNOW -> Color4(0.36f, 0.62f, 0.44f, 1f)
            else -> Color4(0.44f, 0.68f, 0.40f, 1f)
        }
        tintMeshNamed(tr, "TreeCanopy", leafTint)
    }

    // 下雨花圃绽放，晴天舒展
    val flowerScale = when (weather) {
        WeatherType.RAIN -> 1.32f
        WeatherType.SUNNY -> 1.18f
        WeatherType.WIND -> 1.05f
        WeatherType.SNOW -> 0.55f
        WeatherType.NIGHT -> 0.88f
    }
    refs.flowersEntity?.components?.get<TransformComponent>()?.setScaleVector(Vector3(flowerScale, flowerScale, flowerScale))

    val pondScale = if (weather == WeatherType.RAIN) 1.08f else 1.0f
    refs.pondEntity?.components?.get<TransformComponent>()?.setScaleVector(Vector3(pondScale, pondScale, pondScale))
    refs.pondRipplesEntity?.enabled = (weather == WeatherType.RAIN)
    refs.puddlesEntity?.enabled = (weather == WeatherType.RAIN)

    val isSnow = (weather == WeatherType.SNOW)
    refs.snowCaps.forEach { it.enabled = isSnow }

    // 4. 灯光因果链：雨天提前亮面包屋灯；夜晚交由协程逐一亮起；雪天/专注完成全亮
    if (weather != WeatherType.NIGHT) {
        val bakeryOn = (weather == WeatherType.RAIN || weather == WeatherType.SNOW || isFocusLanternsActive)
        val allLampsOn = (weather == WeatherType.SNOW || isFocusLanternsActive)
        refs.bakeryWindowLit?.enabled = bakeryOn
        refs.cottageWindowsLit?.enabled = allLampsOn
        refs.lampGlows.forEach { it.enabled = allLampsOn }
        refs.bakeryLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (bakeryOn) 960f else 0f
        }
        refs.lampLeftLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (allLampsOn) 720f else 0f
        }
        refs.lampRightLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (allLampsOn) 720f else 0f
        }
        refs.townPointLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (allLampsOn) 620f else if (bakeryOn) 240f else 90f
        }
    }

    refs.fireflies.forEach { it.entity.enabled = isNight }
    refs.rainbowEntity?.enabled = showPostRainRainbow && weather == WeatherType.SUNNY

    refs.decorationMap.forEach { (deco, entity) ->
        entity.enabled = unlockedDecorations.contains(deco)
    }

    refs.rainParticles.forEach { it.entity.enabled = (weather == WeatherType.RAIN) }
    refs.snowParticles.forEach { it.entity.enabled = (weather == WeatherType.SNOW) }
    refs.windParticles.forEach { it.entity.enabled = (weather == WeatherType.WIND) }
}

internal fun resolveInteractableEntity(
    hit: Entity?,
    refs: CloudTownSceneRefs,
): TownInteractable? {
    var cursor = hit
    while (cursor != null) {
        when (cursor) {
            refs.cloudRoot -> return TownInteractable.CLOUD
            refs.celestialRoot -> return TownInteractable.CELESTIAL
            refs.treeRoot -> return TownInteractable.TREE
            refs.cottagesRoot -> return TownInteractable.HOUSE
            refs.windmillRoot -> return TownInteractable.WINDMILL
            refs.lampsRoot -> return TownInteractable.STREETLAMP
        }
        cursor = cursor.getParent()
    }
    return null
}

private fun tintSubtree(entity: Entity, base: Color4, emissive: Color4) {
    entity.components.get<ModelComponent>()?.materials?.forEach { mat ->
        if (mat is PhysicallyBasedMaterial) {
            mat.setBaseColor(base)
            mat.setEmissiveColor(emissive)
        }
    }
    entity.getChildren().forEach { tintSubtree(it, base, emissive) }
}

internal fun tintMeshNamed(entity: Entity, targetName: String, base: Color4) {
    if (entity.getName() == targetName) {
        entity.components.get<ModelComponent>()?.materials?.forEach { mat ->
            if (mat is PhysicallyBasedMaterial) {
                mat.setBaseColor(base)
            }
        }
    }
    entity.getChildren().forEach { tintMeshNamed(it, targetName, base) }
}
