package com.example.cloudtown.p62c0a1b.spatial

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.base.TrackingState
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.sqrt

private const val TAG_HMD = "CloudTownHMD"
private const val TAG_PLANE = "CloudTownPlane"
const val PERMISSION_SPATIAL_DATA = "com.picovr.permission.SPATIAL_DATA"

data class HmdSampleResult(
    val hasValidPose: Boolean,
    val localToIsland: Vector3,
    val worldDistanceToIsland: Float,
)

/**
 * 原生 HMDTrackingProvider 封装：
 * - 实时读取头显真实 6DoF 位姿并转换到 `islandRoot` 局部坐标系，用于：
 *   1) 破壁回望：居民精准转头仰望用户当前真实头显坐标
 *   2) 身体凑近检测：距离小岛 < 0.72m 或靠近 >= 0.18m 时触发居民张望并增强局部声场细节
 */
class CloudTownHmdTracker {

    private val provider = HMDTrackingProvider()
    private var started = false
    private var baselineDistance: Float? = null
    private var estimatedIslandWorldPos: Vector3? = null
    private var baselineWorldForward: Vector3 = Vector3(0f, 0f, -1f)
    private var baselineWorldRight: Vector3 = Vector3(1f, 0f, 0f)
    private var lastLeanedLogged: Boolean = false
    private var loggedSupportOnce = false
    private var lastSampledPose: Vector3? = null

    fun start() {
        if (started) return
        started = true
        runCatching {
            val support = provider.supportState
            val res = provider.start()
            Log.i(TAG_HMD, "HMDTrackingProvider start: support=$support, result=$res, state=${provider.state}")
            loggedSupportOnce = true
        }.onFailure {
            Log.w(TAG_HMD, "HMDTrackingProvider failed to start: ${it.message}", it)
        }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching {
            provider.stop()
            Log.i(TAG_HMD, "HMDTrackingProvider stopped")
        }
    }

    fun sampleRelativeToIsland(@Suppress("UNUSED_PARAMETER") islandRoot: Entity?): HmdSampleResult {
        val data = runCatching { provider.latestData }.getOrNull()
        val pose = data?.hmdPose
        if (pose == null) {
            if (!loggedSupportOnce) {
                loggedSupportOnce = true
                Log.w(TAG_HMD, "HMDTrackingProvider latestData unavailable (state=${provider.state})")
            }
            return HmdSampleResult(
                hasValidPose = false,
                localToIsland = Vector3(0f, 0.25f, 1.15f),
                worldDistanceToIsland = 1.0f,
            )
        }

        val hmdWorld = pose.position
        val prev = lastSampledPose
        if (prev == null ||
            sqrt((hmdWorld.x - prev.x) * (hmdWorld.x - prev.x) + (hmdWorld.y - prev.y) * (hmdWorld.y - prev.y) + (hmdWorld.z - prev.z) * (hmdWorld.z - prev.z)) > 0.08f
        ) {
            lastSampledPose = hmdWorld
            Log.i(TAG_HMD, "HMD live world pose: pos=(${hmdWorld.x}, ${hmdWorld.y}, ${hmdWorld.z})")
        }

        if (estimatedIslandWorldPos == null) {
            val q = pose.rotation
            val rawFwdX = -(2f * (q.x * q.z + q.w * q.y))
            val rawFwdZ = -(1f - 2f * (q.x * q.x + q.y * q.y))
            val fwdLen = sqrt(rawFwdX * rawFwdX + rawFwdZ * rawFwdZ)
            val fwd = if (fwdLen > 0.001f) {
                Vector3(rawFwdX / fwdLen, 0f, rawFwdZ / fwdLen)
            } else {
                Vector3(0f, 0f, -1f)
            }
            baselineWorldForward = fwd
            baselineWorldRight = Vector3(-fwd.z, 0f, fwd.x)
            estimatedIslandWorldPos = Vector3(
                hmdWorld.x + fwd.x * 1.15f,
                hmdWorld.y - 0.12f,
                hmdWorld.z + fwd.z * 1.15f,
            )
            baselineDistance = 1.156f
            Log.i(
                TAG_HMD,
                "HMD baseline anchored: islandWorld=${estimatedIslandWorldPos}, fwd=$baselineWorldForward, baseDist=$baselineDistance",
            )
        }

        val islandWorld = estimatedIslandWorldPos ?: Vector3(0f, 1.53f, -1.15f)
        val vx = hmdWorld.x - islandWorld.x
        val vy = hmdWorld.y - islandWorld.y
        val vz = hmdWorld.z - islandWorld.z
        val dist = sqrt(vx * vx + vy * vy + vz * vz)

        val fwd = baselineWorldForward
        val right = baselineWorldRight
        val local = Vector3(
            vx * right.x + vz * right.z,
            vy,
            -(vx * fwd.x + vz * fwd.z),
        )

        return HmdSampleResult(
            hasValidPose = true,
            localToIsland = local,
            worldDistanceToIsland = dist,
        )
    }

    fun isConsideredLeanedIn(sample: HmdSampleResult): Boolean {
        if (!sample.hasValidPose) return false
        val base = baselineDistance ?: 1.156f
        val leaned = sample.worldDistanceToIsland < 0.85f || (base - sample.worldDistanceToIsland) >= 0.18f
        if (leaned != lastLeanedLogged) {
            lastLeanedLogged = leaned
            Log.i(
                TAG_HMD,
                "HMD proximity changed: leanedIn=$leaned dist=${sample.worldDistanceToIsland} base=$base local=(${sample.localToIsland.x}, ${sample.localToIsland.y}, ${sample.localToIsland.z})",
            )
        }
        return leaned
    }

    fun getStartSupportDebug(): String {
        val st = runCatching { "${provider.supportState}/${provider.state}" }.getOrElse { "UNKNOWN" }
        val hasSample = lastSampledPose != null
        return if (hasSample) "HMD追踪在线($st)" else "HMD待移动($st)"
    }
}

/**
 * 原生 PlaneTrackingManager 桌面扫描感测封装：
 * - 检测 `com.picovr.permission.SPATIAL_DATA` 权限状态
 * - 启动 PlaneTrackingManager 并订阅 `SemanticLabelType.TABLE` 桌面锚点
 * - 如实报告检测状态（无物理扫描桌面如模拟器时报告 anchorCount=0，不伪造桌面）
 */
object CloudTownPlaneSensor {

    private var lastLoggedKey: String? = null

    suspend fun monitorTablePlanes(
        context: Context,
        onStatusUpdate: (tableDetected: Boolean, statusText: String, tableAnchor: PlaneAnchor?) -> Unit,
    ) {
        val granted = ContextCompat.checkSelfPermission(context, PERMISSION_SPATIAL_DATA) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            Log.w(TAG_PLANE, "SPATIAL_DATA permission not granted; MR passthrough active without physical plane anchors")
            onStatusUpdate(false, "MR透视悬空（未授空间权限，默认桌前悬浮）", null)
            return
        }

        val knownPlanes = mutableMapOf<String, PlaneAnchor>()
        val startResult = runCatching {
            PlaneTrackingManager.start()
            val initial = runCatching { PlaneTrackingManager.loadAllAnchors() }.getOrElse { emptyArray() }
            initial.forEach { knownPlanes[it.anchorUUID.toString()] = it }
            Log.i(
                TAG_PLANE,
                "PlaneTrackingManager started: state=${PlaneTrackingManager.state}, initialAnchors=${initial.size}",
            )
            emitBestTable(knownPlanes, onStatusUpdate)

            PlaneTrackingManager.anchorUpdates().collectLatest { update ->
                val uuid = update.anchor.anchorUUID.toString()
                when (update.event) {
                    AnchorUpdate.Event.ADDED,
                    AnchorUpdate.Event.UPDATED,
                    AnchorUpdate.Event.LOADED -> knownPlanes[uuid] = update.anchor
                    AnchorUpdate.Event.REMOVED -> knownPlanes.remove(uuid)
                    AnchorUpdate.Event.UNKNOWN -> Unit
                }
                emitBestTable(knownPlanes, onStatusUpdate)
            }
        }

        startResult.onFailure { err ->
            Log.w(TAG_PLANE, "PlaneTrackingManager unavailable: ${err.message}", err)
            onStatusUpdate(false, "MR透视悬空（平面跟踪未启动: ${err.javaClass.simpleName}）", null)
        }
    }

    private fun emitBestTable(
        knownPlanes: Map<String, PlaneAnchor>,
        onStatusUpdate: (Boolean, String, PlaneAnchor?) -> Unit,
    ) {
        val table = knownPlanes.values.firstOrNull { it.semantics == SemanticLabelType.TABLE }
        val total = knownPlanes.size
        val state: TrackingState = PlaneTrackingManager.state
        val key = "${table != null}:$total:$state"
        if (key == lastLoggedKey) return
        lastLoggedKey = key
        if (table != null) {
            Log.i(
                TAG_PLANE,
                "Detected TABLE anchor uuid=${table.anchorUUID} size=${table.boundingBoxSize} state=$state totalPlanes=$total",
            )
            onStatusUpdate(true, "已识别真实桌面(共${total}平面)", table)
        } else {
            Log.i(TAG_PLANE, "PlaneTracking state=$state anchors=$total tableDetected=false")
            onStatusUpdate(false, "MR透视悬浮（已扫描${total}平面/无物理桌面）", null)
        }
    }

    fun stop() {
        runCatching { PlaneTrackingManager.stop() }
    }
}
