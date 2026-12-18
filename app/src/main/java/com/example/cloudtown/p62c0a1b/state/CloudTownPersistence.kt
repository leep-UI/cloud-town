package com.example.cloudtown.p62c0a1b.state

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

private const val TAG_PERSIST = "CloudTownPersist"
private const val PREF_NAME = "cloud_town_mr_state"
private const val KEY_JSON = "persisted_snapshot_v1"

data class PersistedCloudTownData(
    val currentWeather: WeatherType = WeatherType.SUNNY,
    val timeOfDay: Float = 0.38f,
    val showPostRainRainbow: Boolean = false,
    val isFlowerbedBlooming: Boolean = false,
    val currentWishIndex: Int = 0,
    val unlockedStamps: Set<TownWish> = emptySet(),
    val unlockedDecorations: Set<TownDecoration> = emptySet(),
    val isCelebration: Boolean = false,
    val isAmbienceEnabled: Boolean = true,
    val audioVolumes: AudioTrackVolumes = AudioTrackVolumes(),
    val focusPreset: FocusPreset = FocusPreset.DEMO_1M,
    val focusCompletedCount: Int = 0,
    val focusLogs: List<String> = emptyList(),
    val postcards: List<CloudPostcard> = emptyList(),
    val selectedPostcardIndex: Int = 0,
    val gentleInterventionCount: Int = 0,
    val onboardingDismissed: Boolean = false,
)

interface CloudTownStorage {
    fun load(): PersistedCloudTownData?
    fun save(data: PersistedCloudTownData)
    fun clear()
}

/**
 * 基于 SharedPreferences + JSON 的真实本地持久化存储（冷重启后保留明信片、专注记录、心愿与音量配置）。
 */
class SharedPrefsCloudTownStorage(context: Context) : CloudTownStorage {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    override fun load(): PersistedCloudTownData? {
        val raw = prefs.getString(KEY_JSON, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val weather = enumByNameOrDefault(root.optString("currentWeather"), WeatherType.SUNNY)
            val timeOfDay = root.optDouble("timeOfDay", 0.38).toFloat().coerceIn(0f, 1f)
            val showRainbow = root.optBoolean("showPostRainRainbow", false)
            val flowerBloom = root.optBoolean("isFlowerbedBlooming", false)
            val wishIndex = root.optInt("currentWishIndex", 0).coerceAtLeast(0)
            val celebration = root.optBoolean("isCelebration", false)
            val ambience = root.optBoolean("isAmbienceEnabled", true)
            val focusPreset = enumByNameOrDefault(root.optString("focusPreset"), FocusPreset.DEMO_1M)
            val focusCount = root.optInt("focusCompletedCount", 0).coerceAtLeast(0)
            val gentleCount = root.optInt("gentleInterventionCount", 0).coerceAtLeast(0)
            val onboardingDismissed = root.optBoolean("onboardingDismissed", false)

            val stamps = mutableSetOf<TownWish>()
            root.optJSONArray("unlockedStamps")?.let { arr ->
                for (i in 0 until arr.length()) {
                    TownWish.entries.firstOrNull { it.name == arr.optString(i) }?.let(stamps::add)
                }
            }

            val decos = mutableSetOf<TownDecoration>()
            root.optJSONArray("unlockedDecorations")?.let { arr ->
                for (i in 0 until arr.length()) {
                    TownDecoration.entries.firstOrNull { it.name == arr.optString(i) }?.let(decos::add)
                }
            }

            val volsObj = root.optJSONObject("audioVolumes")
            val volumes = AudioTrackVolumes(
                rain = (volsObj?.optDouble("rain", 0.40) ?: 0.40).toFloat().coerceIn(0f, 1f),
                wind = (volsObj?.optDouble("wind", 0.40) ?: 0.40).toFloat().coerceIn(0f, 1f),
                crickets = (volsObj?.optDouble("crickets", 0.40) ?: 0.40).toFloat().coerceIn(0f, 1f),
                music = (volsObj?.optDouble("music", 0.40) ?: 0.40).toFloat().coerceIn(0f, 1f),
            )

            val focusLogs = mutableListOf<String>()
            root.optJSONArray("focusLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i)
                    if (item.isNotBlank()) focusLogs.add(item)
                }
            }

            val postcards = mutableListOf<CloudPostcard>()
            root.optJSONArray("postcards")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    postcards.add(
                        CloudPostcard(
                            id = o.optInt("id", i + 1),
                            title = o.optString("title", "云端来信"),
                            weather = enumByNameOrDefault(o.optString("weather"), WeatherType.SUNNY),
                            weatherBadge = o.optString("weatherBadge", "晴天"),
                            message = o.optString("message", ""),
                            reasonLabel = o.optString("reasonLabel", "小镇回忆"),
                        )
                    )
                }
            }
            val selectedCard = root.optInt("selectedPostcardIndex", 0)
                .coerceIn(0, (postcards.lastIndex).coerceAtLeast(0))

            Log.i(
                TAG_PERSIST,
                "Loaded persisted snapshot: postcards=${postcards.size}, focusCount=$focusCount, wishIndex=$wishIndex, weather=$weather",
            )
            PersistedCloudTownData(
                currentWeather = weather,
                timeOfDay = timeOfDay,
                showPostRainRainbow = showRainbow,
                isFlowerbedBlooming = flowerBloom,
                currentWishIndex = wishIndex,
                unlockedStamps = stamps,
                unlockedDecorations = decos,
                isCelebration = celebration,
                isAmbienceEnabled = ambience,
                audioVolumes = volumes,
                focusPreset = focusPreset,
                focusCompletedCount = focusCount,
                focusLogs = focusLogs,
                postcards = postcards,
                selectedPostcardIndex = selectedCard,
                gentleInterventionCount = gentleCount,
                onboardingDismissed = onboardingDismissed,
            )
        }.onFailure {
            Log.e(TAG_PERSIST, "Failed loading persisted JSON, falling back to defaults", it)
        }.getOrNull()
    }

    override fun save(data: PersistedCloudTownData) {
        runCatching {
            val root = JSONObject().apply {
                put("currentWeather", data.currentWeather.name)
                put("timeOfDay", data.timeOfDay.toDouble())
                put("showPostRainRainbow", data.showPostRainRainbow)
                put("isFlowerbedBlooming", data.isFlowerbedBlooming)
                put("currentWishIndex", data.currentWishIndex)
                put("isCelebration", data.isCelebration)
                put("isAmbienceEnabled", data.isAmbienceEnabled)
                put("focusPreset", data.focusPreset.name)
                put("focusCompletedCount", data.focusCompletedCount)
                put("selectedPostcardIndex", data.selectedPostcardIndex)
                put("gentleInterventionCount", data.gentleInterventionCount)
                put("onboardingDismissed", data.onboardingDismissed)

                put("unlockedStamps", JSONArray().apply {
                    data.unlockedStamps.forEach { put(it.name) }
                })
                put("unlockedDecorations", JSONArray().apply {
                    data.unlockedDecorations.forEach { put(it.name) }
                })
                put("audioVolumes", JSONObject().apply {
                    put("rain", data.audioVolumes.rain.toDouble())
                    put("wind", data.audioVolumes.wind.toDouble())
                    put("crickets", data.audioVolumes.crickets.toDouble())
                    put("music", data.audioVolumes.music.toDouble())
                })
                put("focusLogs", JSONArray().apply {
                    data.focusLogs.takeLast(12).forEach { put(it) }
                })
                put("postcards", JSONArray().apply {
                    data.postcards.forEach { card ->
                        put(JSONObject().apply {
                            put("id", card.id)
                            put("title", card.title)
                            put("weather", card.weather.name)
                            put("weatherBadge", card.weatherBadge)
                            put("message", card.message)
                            put("reasonLabel", card.reasonLabel)
                        })
                    }
                })
            }
            prefs.edit().putString(KEY_JSON, root.toString()).commit()
            Log.i(
                TAG_PERSIST,
                "Saved snapshot: postcards=${data.postcards.size}, focus=${data.focusCompletedCount}, wish=${data.currentWishIndex}",
            )
        }.onFailure {
            Log.e(TAG_PERSIST, "Failed saving persisted snapshot", it)
        }
    }

    override fun clear() {
        prefs.edit().remove(KEY_JSON).commit()
        Log.i(TAG_PERSIST, "Cleared persisted CloudTown state")
    }

    private fun <T : Enum<T>> enumByNameOrDefault(name: String, default: T): T {
        val values = default.declaringJavaClass.enumConstants ?: return default
        return values.firstOrNull { it.name == name } ?: default
    }
}

/**
 * 内存存储实现（供单元测试验证冷重启读取与重置逻辑）。
 */
class InMemoryCloudTownStorage(
    var snapshot: PersistedCloudTownData? = null,
) : CloudTownStorage {
    override fun load(): PersistedCloudTownData? = snapshot
    override fun save(data: PersistedCloudTownData) {
        snapshot = data
    }
    override fun clear() {
        snapshot = null
    }
}
