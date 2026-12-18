package com.example.cloudtown.p62c0a1b.spatial

import android.util.Log
import com.example.cloudtown.p62c0a1b.state.DayPhase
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
internal const val ISLAND_SCALE = 0.76f
internal val ISLAND_BASE_POS = Vector3(0f, -0.032f, 0.02f)
internal const val ISLAND_TILT_X = 22f
internal const val CLOUD_SCALE = 0.56f
internal val CLOUD_BASE_POS = Vector3(0f, 0.312f, 0.04f)
internal val CELESTIAL_BASE_POS = Vector3(0.31f, 0.34f, 0.04f)
internal val FLOWERBED_LOCAL_POS = Vector3(-0.22f, 0.014f, 0.11f)
internal val ARM_L_ORIGIN = Vector3(-0.036f, 0.072f, 0.005f)
internal val ARM_R_ORIGIN = Vector3(0.036f, 0.072f, 0.005f)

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
    val armLeft: Entity?,
    val armRight: Entity?,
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
    var curX: Float = homeX,
    var curZ: Float = homeZ,
    var curYaw: Float = 0f,
    var curPitch: Float = 0f,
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
    var islandBaseEntity: Entity? = null

    var cloudRoot: Entity? = null
    var cloudBodyEntity: Entity? = null
    var cloudGlowEntity: Entity? = null
    var cloudShadowEntity: Entity? = null
    var faceSmile: Entity? = null
    var faceRain: Entity? = null
    var faceSleepy: Entity? = null
    var faceHappy: Entity? = null

    var wishBubbleRoot: Entity? = null
    var wishIconMap: Map<WeatherType, Entity> = emptyMap()
    var wishHeartIcon: Entity? = null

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
    var flowerbedDryEntity: Entity? = null
    var flowerbedBloomEntity: Entity? = null
    var chimneySmokeEntity: Entity? = null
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
    val allOwnedEntities: MutableList<Entity> = mutableListOf()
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

internal fun findChildNamed(root: Entity, targetName: String): Entity? {
    if (root.getName() == targetName) return root
    root.getChildren().forEach { child ->
        val found = findChildNamed(child, targetName)
        if (found != null) return found
    }
    return null
}

internal fun celestialArcPosition(timeOfDay: Float, focusProgress: Float, isFocusRunning: Boolean): Vector3 {
    val t = if (isFocusRunning) (0.38f + focusProgress.coerceIn(0f, 1f) * 0.42f) else timeOfDay.coerceIn(0f, 1f)
    val arcX = 0.25f + t * 0.12f
    val arcY = if (t < 0.80f) {
        val dayFrac = (t / 0.80f).coerceIn(0f, 1f)
        0.310f + sin(dayFrac * Math.PI.toFloat()) * 0.045f
    } else {
        0.335f
    }
    return Vector3(arcX, arcY, 0.04f)
}

internal fun isCloudInFlowerbedZone(offsetX: Float, offsetZ: Float): Boolean {
    // 干枯花圃在岛上 (-0.22, 0.11)，乘以 ISLAND_SCALE=0.94 约位于云局部 X ≈ -0.207
    return offsetX in -0.34f..-0.08f && offsetZ in -0.18f..0.20f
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
        (0 until 56).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneOpts)) ?: return@forEach
            inst.enabled = false
            val col = i % 14
            val row = i / 14
            val bx = -0.26f + col * 0.040f + ((row % 2) * 0.014f)
            val bz = -0.14f + row * 0.085f
            inst.components.set(
                TransformComponent(
                    Vector3(bx, 0.14f, bz),
                    Rotation3D(-9f, RotationAxis3D.Z).toQuaternion(),
                    Vector3(1.0f, 1.0f, 1.0f),
                )
            )
            addToScene(inst)
            refs.allOwnedEntities.add(inst)
            rList.add(ParticleInstance(inst, (i * 0.11f) % 1f, bx, bz, 1.55f + (i % 4) * 0.22f))
        }
    }
    refs.rainParticles = rList

    val sList = mutableListOf<ParticleInstance>()
    runCatching { Entity.loadSuspend("asset://snow_flake.usdz") }.getOrNull()?.let { proto ->
        (0 until 44).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneOpts)) ?: return@forEach
            inst.enabled = false
            val col = i % 11
            val row = i / 11
            val bx = -0.32f + col * 0.064f + ((row % 2) * 0.022f)
            val bz = -0.18f + row * 0.10f
            inst.components.set(
                TransformComponent(
                    Vector3(bx, 0.22f, bz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(1.0f, 1.0f, 1.0f),
                )
            )
            addToScene(inst)
            refs.allOwnedEntities.add(inst)
            sList.add(ParticleInstance(inst, (i * 0.15f) % 1f, bx, bz, 0.38f + (i % 3) * 0.09f))
        }
    }
    refs.snowParticles = sList

    val wList = mutableListOf<ParticleInstance>()
    runCatching { Entity.loadSuspend("asset://wind_leaf.usdz") }.getOrNull()?.let { proto ->
        (0 until 42).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneOpts)) ?: return@forEach
            inst.enabled = false
            val by = -0.02f + (i % 7) * 0.048f
            val bz = -0.18f + (i / 7) * 0.070f
            inst.components.set(
                TransformComponent(
                    Vector3(0f, by, bz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(1.0f, 1.0f, 1.0f),
                )
            )
            addToScene(inst)
            refs.allOwnedEntities.add(inst)
            wList.add(ParticleInstance(inst, (i * 0.14f) % 1f, by, bz, 0.92f + (i % 4) * 0.16f))
        }
    }
    refs.windParticles = wList
}

internal suspend fun populateResidentsAndNightProps(
    islandParent: Entity,
    refs: CloudTownSceneRefs,
) {
    // 0: 红帽绒球居民，1: 黄宽檐草帽居民，2: 蓝围巾居民（前排中央三位标志性角色）+ 3..9: 日常居民
    val heroProtos = listOf(
        runCatching { Entity.loadSuspend("asset://villager_red_hat.usdz") }.getOrNull(),
        runCatching { Entity.loadSuspend("asset://villager_yellow_hat.usdz") }.getOrNull(),
        runCatching { Entity.loadSuspend("asset://villager_blue_scarf.usdz") }.getOrNull(),
    )
    val crowdProtos = listOf(
        runCatching { Entity.loadSuspend("asset://villager_a.usdz") }.getOrNull(),
        runCatching { Entity.loadSuspend("asset://villager_b.usdz") }.getOrNull(),
        runCatching { Entity.loadSuspend("asset://villager_c.usdz") }.getOrNull(),
        runCatching { Entity.loadSuspend("asset://villager_d.usdz") }.getOrNull(),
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
    )

    val specs = listOf(
        // 前排中央三位标志性居民（0 红帽居中，1 黄草帽居左，2 蓝围巾居右）
        Spec(ResidentRole.PLAZA_WALK, true,   0.00f,  0.35f, -0.05f,  0.31f, 0f, 0f, -0.05f, -0.11f, -0.22f,  0.22f,  0.17f,  0.29f,  0.00f,  0.37f),
        Spec(ResidentRole.PLAZA_WALK, true,  -0.14f,  0.33f, -0.23f,  0.27f, 0f, 0f, -0.22f, -0.10f, -0.31f,  0.18f,  0.14f,  0.21f, -0.13f,  0.34f),
        Spec(ResidentRole.PLAZA_WALK, true,   0.14f,  0.33f,  0.22f,  0.27f, 0f, 0f,  0.08f, -0.11f,  0.22f,  0.18f,  0.25f,  0.34f,  0.13f,  0.34f),
        // 其余广场漫步与交互居民（后排）
        Spec(ResidentRole.PLAZA_WALK, true,  -0.25f,  0.23f, -0.08f,  0.22f, 0f, 0f, -0.15f, -0.10f, -0.33f,  0.26f,  0.34f,  0.31f, -0.19f,  0.24f),
        Spec(ResidentRole.PLAZA_WALK, true,  -0.05f,  0.23f,  0.09f,  0.25f, 0f, 0f,  0.02f, -0.11f, -0.24f,  0.12f,  0.37f,  0.22f, -0.07f,  0.23f),
        Spec(ResidentRole.PLAZA_WALK, true,   0.06f,  0.24f, -0.04f,  0.21f, 0f, 0f, -0.27f, -0.09f,  0.28f,  0.12f,  0.33f,  0.13f,  0.08f,  0.23f),
        Spec(ResidentRole.PAIR_CHAT,  false,  0.19f,  0.22f,  0.19f,  0.22f, 0.27f, 0.23f,  0.14f, -0.10f,  0.34f,  0.16f,  0.23f,  0.12f,  0.19f,  0.24f),
        Spec(ResidentRole.PAIR_CHAT,  false,  0.27f,  0.23f,  0.27f,  0.23f, 0.19f, 0.22f,  0.20f, -0.09f,  0.21f,  0.27f,  0.15f,  0.15f,  0.27f,  0.23f),
        Spec(ResidentRole.POND_ORBIT, false,  0.17f,  0.02f,  0.17f,  0.02f, 0f, 0f,  0.26f, -0.10f,  0.32f,  0.26f,  0.20f,  0.33f, -0.27f,  0.22f),
        Spec(ResidentRole.TREE_REST,  false, -0.34f,  0.01f, -0.28f,  0.05f, 0f, 0f, -0.31f, -0.08f, -0.16f,  0.15f,  0.30f,  0.34f,  0.00f,  0.21f),
    )

    val cloneIndependent = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = false)
    val usedCrowdFirst = BooleanArray(crowdProtos.size)
    val builtResidents = mutableListOf<ResidentActor>()

    specs.forEachIndexed { idx, sp ->
        val inst = if (idx < heroProtos.size) {
            heroProtos[idx]
        } else {
            val cIdx = (idx - heroProtos.size) % crowdProtos.size
            val src = crowdProtos[cIdx]
            if (src != null && !usedCrowdFirst[cIdx]) {
                usedCrowdFirst[cIdx] = true
                src
            } else {
                src?.clone(cloneIndependent)
            }
        } ?: return@forEachIndexed
        inst.enabled = true
        val hy = meadowHeightLocal(sp.hx, sp.hz)
        inst.components.set(
            TransformComponent(
                Vector3(sp.hx, hy, sp.hz),
                Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                Vector3(0.55f, 0.55f, 0.55f),
            )
        )
        inst.setParent(islandParent)
        val armL = findChildNamed(inst, "ResidentArmL")
        val armR = findChildNamed(inst, "ResidentArmR")
        refs.allOwnedEntities.add(inst)
        builtResidents.add(
            ResidentActor(
                entity = inst,
                armLeft = armL,
                armRight = armR,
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
                curX = sp.hx,
                curZ = sp.hz,
            )
        )
    }
    refs.residents = builtResidents

    val cloneShared = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)
    val ffList = mutableListOf<FireflyInstance>()
    runCatching { Entity.loadSuspend("asset://firefly_dot.usdz") }.getOrNull()?.let { proto ->
        (0 until 28).forEach { i ->
            val inst = (if (i == 0) proto else proto.clone(cloneShared)) ?: return@forEach
            inst.enabled = false
            val ang = (i / 28f) * (Math.PI.toFloat() * 2f)
            val rad = 0.08f + (i % 4) * 0.095f
            val fx = cos(ang) * rad
            val fz = 0.10f + sin(ang) * rad * 0.80f
            val fy = meadowHeightLocal(fx, fz) + 0.048f + (i % 5) * 0.024f
            inst.components.set(
                TransformComponent(
                    Vector3(fx, fy, fz),
                    Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                    Vector3(1.1f, 1.1f, 1.1f),
                )
            )
            inst.setParent(islandParent)
            refs.allOwnedEntities.add(inst)
            ffList.add(FireflyInstance(inst, fx, fy, fz, i * 0.72f))
        }
    }
    refs.fireflies = ffList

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
    dayPhase: DayPhase,
    timeOfDay: Float,
    showPostRainRainbow: Boolean,
    isFlowerbedBlooming: Boolean,
    unlockedDecorations: Set<TownDecoration>,
    focusProgress: Float,
    isFocusRunning: Boolean,
    isFocusLanternsActive: Boolean,
    onboardingActive: Boolean,
) {
    // 1. 统一三点布光 + 4 段色温（晨曦粉紫 / 正午暖白 / 黄昏琥珀 / 静夜深蓝）
    val isNight = (weather == WeatherType.NIGHT || dayPhase == DayPhase.NIGHT)
    when {
        isNight -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.22f, 0.34f, 0.78f, 1f)
                intensity = 420f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.12f, 0.20f, 0.50f, 1f)
                intensity = 220f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.32f, 0.50f, 0.96f, 1f)
                intensity = 380f
            }
        }
        weather == WeatherType.RAIN -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.62f, 0.74f, 0.90f, 1f)
                intensity = 1350f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.46f, 0.60f, 0.78f, 1f)
                intensity = 580f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.70f, 0.84f, 0.98f, 1f)
                intensity = 680f
            }
        }
        weather == WeatherType.SNOW -> {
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
        dayPhase == DayPhase.DAWN -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.82f, 0.90f, 1f) // 晨曦粉紫暖光
                intensity = 2250f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.78f, 0.72f, 0.92f, 1f)
                intensity = 760f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.86f, 0.92f, 1f)
                intensity = 940f
            }
        }
        dayPhase == DayPhase.DUSK -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.72f, 0.44f, 1f) // 黄昏琥珀
                intensity = 2100f
            }
            refs.fillLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(0.74f, 0.60f, 0.56f, 1f)
                intensity = 720f
            }
            refs.rimLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.78f, 0.46f, 1f)
                intensity = 980f
            }
        }
        weather == WeatherType.WIND -> {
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
        else -> {
            refs.keyLightEntity?.components?.get<DirectionalLightComponent>()?.apply {
                color = Color4(1.0f, 0.93f, 0.82f, 1f) // 正午暖白
                intensity = 2580f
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
    }

    // 2. 天际日月弧线与显隐（下雨/下雪均隐藏太阳；弧线位移由 30fps 主循环平滑驱动 ~1.5s）
    refs.sunOrbEntity?.enabled = (!isNight && weather != WeatherType.RAIN && weather != WeatherType.SNOW)
    refs.moonOrbEntity?.enabled = isNight
    if (refs.celestialRoot?.components?.get<TransformComponent>() == null) {
        refs.celestialRoot?.components?.set(
            TransformComponent(
                celestialArcPosition(timeOfDay, focusProgress, isFocusRunning),
                Rotation3D(0f, RotationAxis3D.Y).toQuaternion(),
                Vector3(1f, 1f, 1f),
            )
        )
    }

    val sunTone = when (dayPhase) {
        DayPhase.DAWN -> Color4(1.0f, 0.76f, 0.84f, 1f)
        DayPhase.DUSK -> Color4(1.0f, 0.58f, 0.22f, 1f)
        else -> Color4(1.0f, 0.82f, 0.24f, 1f)
    }
    val pulseGlow = if (onboardingActive) 1.05f else 0.88f
    refs.sunOrbEntity?.let {
        styleMeshNamed(it, "SunCore", sunTone, Color4(sunTone.red * pulseGlow, sunTone.green * 0.65f, sunTone.blue * 0.22f, 1f), 0.95f)
    }

    // 3. 居民肤色（提升温暖度并降低苍白感，夜晚适度收敛）
    val faceTone = if (isNight) Color4(0.74f, 0.58f, 0.48f, 1f) else Color4(0.92f, 0.73f, 0.58f, 1f)
    refs.residents.forEach { r ->
        tintMeshNamed(r.entity, "ResidentHead", faceTone)
    }

    // 4. 云朵着色、岛面昼夜深蓝/雨天湿润反光、池塘结冰与分层树冠响应
    refs.cloudBodyEntity?.let { body ->
        val cloudColor = when {
            weather == WeatherType.RAIN -> Color4(0.38f, 0.46f, 0.60f, 1f)
            isNight -> Color4(0.56f, 0.68f, 0.92f, 1f)
            dayPhase == DayPhase.DUSK -> Color4(0.98f, 0.84f, 0.76f, 1f)
            weather == WeatherType.SNOW -> Color4(0.96f, 0.98f, 1.0f, 1f)
            else -> Color4(1.0f, 0.99f, 0.98f, 1f)
        }
        val cloudEmissive = when {
            weather == WeatherType.RAIN -> Color4(0.02f, 0.04f, 0.08f, 1f)
            isNight -> Color4(0.08f, 0.14f, 0.28f, 1f)
            else -> Color4(0.22f, 0.23f, 0.26f, 1f)
        }
        tintSubtree(body, cloudColor, cloudEmissive)
    }

    refs.islandBaseEntity?.let { base ->
        val grassBase = when {
            isNight -> Color4(0.32f, 0.42f, 0.72f, 1f)
            weather == WeatherType.RAIN -> Color4(0.76f, 0.86f, 0.90f, 1f)
            else -> Color4(1.0f, 1.0f, 1.0f, 1f)
        }
        val grassEmissive = when {
            isNight -> Color4(0.01f, 0.03f, 0.08f, 1f)
            weather == WeatherType.RAIN -> Color4(0.02f, 0.05f, 0.06f, 1f)
            else -> Color4(0.03f, 0.04f, 0.02f, 1f)
        }
        val grassRoughness = if (weather == WeatherType.RAIN) 0.20f else 0.90f
        styleMeshNamed(base, "IslandGrass", grassBase, grassEmissive, grassRoughness)

        val earthBase = if (isNight) Color4(0.38f, 0.44f, 0.68f, 1f) else Color4(1.0f, 1.0f, 1.0f, 1f)
        styleMeshNamed(base, "IslandSoil", earthBase, Color4(0.01f, 0.01f, 0.02f, 1f), 0.94f)
        styleMeshNamed(base, "IslandTerra", earthBase, Color4(0.02f, 0.02f, 0.02f, 1f), 0.92f)
    }

    refs.pondEntity?.let { pnd ->
        val waterBase = when {
            weather == WeatherType.SNOW -> Color4(0.76f, 0.92f, 1.0f, 1f)
            isNight -> Color4(0.14f, 0.28f, 0.58f, 1f)
            weather == WeatherType.RAIN -> Color4(0.24f, 0.66f, 0.92f, 1f)
            else -> Color4(0.20f, 0.62f, 0.84f, 1f)
        }
        val waterEmissive = when {
            weather == WeatherType.SNOW -> Color4(0.34f, 0.48f, 0.64f, 1f)
            isNight -> Color4(0.03f, 0.08f, 0.18f, 1f)
            else -> Color4(0.06f, 0.18f, 0.26f, 1f)
        }
        val waterRoughness = when (weather) {
            WeatherType.RAIN -> 0.08f
            WeatherType.SNOW -> 0.10f
            else -> 0.18f
        }
        styleMeshNamed(pnd, "PondWater", waterBase, waterEmissive, waterRoughness)
    }

    refs.treeRoot?.let { tr ->
        val (lowTint, midTint, topTint) = when {
            weather == WeatherType.RAIN -> Triple(Color4(0.10f, 0.42f, 0.16f, 1f), Color4(0.20f, 0.72f, 0.28f, 1f), Color4(0.42f, 0.88f, 0.36f, 1f))
            isNight -> Triple(Color4(0.08f, 0.18f, 0.32f, 1f), Color4(0.16f, 0.32f, 0.48f, 1f), Color4(0.28f, 0.48f, 0.62f, 1f))
            weather == WeatherType.SNOW -> Triple(Color4(0.18f, 0.36f, 0.28f, 1f), Color4(0.30f, 0.56f, 0.44f, 1f), Color4(0.48f, 0.74f, 0.58f, 1f))
            dayPhase == DayPhase.DUSK -> Triple(Color4(0.22f, 0.36f, 0.16f, 1f), Color4(0.46f, 0.58f, 0.26f, 1f), Color4(0.72f, 0.74f, 0.32f, 1f))
            else -> Triple(Color4(0.14f, 0.38f, 0.18f, 1f), Color4(0.26f, 0.60f, 0.24f, 1f), Color4(0.48f, 0.80f, 0.30f, 1f))
        }
        tintMeshNamed(tr, "TreeCanopyLow", lowTint)
        tintMeshNamed(tr, "TreeCanopy", midTint)
        tintMeshNamed(tr, "TreeCanopyTop", topTint)
    }

    // 5. 因果花圃（干枯 vs 降雨后放大绽放）与池塘/水洼/雪毯切换
    val bloomNow = isFlowerbedBlooming || weather == WeatherType.RAIN
    refs.flowerbedDryEntity?.enabled = !bloomNow
    refs.flowerbedBloomEntity?.enabled = bloomNow
    val bloomScale = if (weather == WeatherType.RAIN) 1.22f else 1.06f
    refs.flowerbedBloomEntity?.components?.get<TransformComponent>()?.setScaleVector(Vector3(bloomScale, bloomScale, bloomScale))

    val flowerScaleY = when (weather) {
        WeatherType.RAIN -> 1.35f
        WeatherType.SUNNY -> 1.18f
        WeatherType.WIND -> 1.05f
        WeatherType.SNOW -> 0.55f
        WeatherType.NIGHT -> 0.88f
    }
    refs.flowersEntity?.components?.get<TransformComponent>()?.setScaleVector(Vector3(1.0f, flowerScaleY, 1.0f))

    val pondScale = if (weather == WeatherType.RAIN) 1.08f else 1.0f
    refs.pondEntity?.components?.get<TransformComponent>()?.setScaleVector(Vector3(pondScale, pondScale, pondScale))
    refs.pondRipplesEntity?.enabled = (weather == WeatherType.RAIN)
    refs.puddlesEntity?.enabled = (weather == WeatherType.RAIN)

    val isSnow = (weather == WeatherType.SNOW)
    refs.snowCaps.forEach { it.enabled = isSnow }

    // 面包屋温暖炊烟
    refs.chimneySmokeEntity?.enabled = (weather == WeatherType.RAIN || weather == WeatherType.SNOW || isNight || dayPhase == DayPhase.DUSK || isFocusRunning)

    // 6. 灯光因果链：雨天提前亮面包屋灯；黄昏提前微亮路灯；夜晚交由协程逐一亮起
    if (!isNight) {
        val bakeryOn = (weather == WeatherType.RAIN || weather == WeatherType.SNOW || dayPhase == DayPhase.DUSK || isFocusLanternsActive)
        val allLampsOn = (weather == WeatherType.SNOW || dayPhase == DayPhase.DUSK || isFocusLanternsActive)
        refs.bakeryWindowLit?.enabled = bakeryOn
        refs.cottageWindowsLit?.enabled = allLampsOn
        refs.lampGlows.forEach { it.enabled = allLampsOn }
        refs.bakeryLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (bakeryOn) 980f else 0f
        }
        refs.lampLeftLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (allLampsOn) 760f else 0f
        }
        refs.lampRightLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (allLampsOn) 760f else 0f
        }
        refs.townPointLightEntity?.components?.get<PointLightComponent>()?.apply {
            intensity = if (allLampsOn) 680f else if (bakeryOn) 260f else 100f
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

internal fun styleMeshNamed(
    entity: Entity,
    targetName: String,
    base: Color4,
    emissive: Color4,
    roughness: Float,
) {
    if (entity.getName() == targetName) {
        entity.components.get<ModelComponent>()?.materials?.forEach { mat ->
            if (mat is PhysicallyBasedMaterial) {
                mat.setBaseColor(base)
                mat.setEmissiveColor(emissive)
                mat.setRoughness(roughness)
            }
        }
    }
    entity.getChildren().forEach { styleMeshNamed(it, targetName, base, emissive, roughness) }
}
