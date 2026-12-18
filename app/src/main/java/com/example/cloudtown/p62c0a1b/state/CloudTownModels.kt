package com.example.cloudtown.p62c0a1b.state

enum class WeatherType(
    val displayName: String,
    val ambienceAsset: String,
    val shortEffect: String,
) {
    SUNNY("晴天", "audio/amb_sunny.wav", "暖阳柔和 · 花朵绽放"),
    RAIN("下雨", "audio/amb_rain.wav", "细雨滴落 · 池塘泛波"),
    SNOW("下雪", "audio/amb_snow.wav", "雪花飘落 · 屋顶泛白"),
    WIND("刮风", "audio/amb_wind.wav", "微风拂过 · 风车飞转"),
    NIGHT("夜晚", "audio/amb_night.wav", "星月点亮 · 暖灯守候"),
}

/**
 * 四段色温昼夜时段：晨曦粉紫 → 正午暖白 → 黄昏琥珀 → 静夜深蓝。
 */
enum class DayPhase(
    val displayName: String,
) {
    DAWN("晨曦"),
    NOON("正午"),
    DUSK("黄昏"),
    NIGHT("静夜");

    companion object {
        fun fromTimeOfDay(timeOfDay: Float): DayPhase {
            val t = timeOfDay.coerceIn(0f, 1f)
            return when {
                t < 0.24f -> DAWN
                t < 0.58f -> NOON
                t < 0.80f -> DUSK
                else -> NIGHT
            }
        }
    }
}

enum class TownDecoration(
    val displayName: String,
    val unlockNote: String,
) {
    FLOWERBED("花坛", "大树旁新添了小花坛"),
    RAINBOW_BRIDGE("彩虹桥", "池塘小桥升起了彩虹"),
    WINDCHIME("风铃", "风车旁挂起了清脆风铃"),
    SNOWMAN("雪人", "草地上堆起红围巾雪人"),
    STAR_LIGHTS("星星灯", "小屋上空亮起星星灯串"),
}

enum class TownWish(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val hint: String,
    val requiredWeather: WeatherType,
    val stampName: String,
    val decoration: TownDecoration,
) {
    WISH_1_TREE_THIRST(
        stepNumber = 1,
        title = "大树口渴了",
        description = "大树和干枯花圃正盼着一场温柔细雨。",
        hint = "点云朵或选「下雨」",
        requiredWeather = WeatherType.RAIN,
        stampName = "雨露印章",
        decoration = TownDecoration.FLOWERBED,
    ),
    WISH_2_DRY_QUILT(
        stepNumber = 2,
        title = "居民想晒被子",
        description = "雨停之后水洼散开，居民盼着温暖阳光。",
        hint = "点云朵或选「晴天」看彩虹",
        requiredWeather = WeatherType.SUNNY,
        stampName = "暖阳印章",
        decoration = TownDecoration.RAINBOW_BRIDGE,
    ),
    WISH_3_WINDMILL_SPIN(
        stepNumber = 3,
        title = "风车想转动",
        description = "山坡上的小风车好想呼啦啦地转起来！",
        hint = "点风车或选「刮风」",
        requiredWeather = WeatherType.WIND,
        stampName = "清风印章",
        decoration = TownDecoration.WINDCHIME,
    ),
    WISH_4_KIDS_SNOW(
        stepNumber = 4,
        title = "孩子想看雪",
        description = "小镇的孩子们趴在窗边，好想看看白屋顶。",
        hint = "选「下雪」铺上白雪绒毯",
        requiredWeather = WeatherType.SNOW,
        stampName = "初雪印章",
        decoration = TownDecoration.SNOWMAN,
    ),
    WISH_5_NIGHT_LIGHTS(
        stepNumber = 5,
        title = "夜里需要灯光",
        description = "点太阳或月亮球入夜，点亮路灯和暖窗守候好梦。",
        hint = "点太阳/月亮球或选「夜晚」",
        requiredWeather = WeatherType.NIGHT,
        stampName = "星夜印章",
        decoration = TownDecoration.STAR_LIGHTS,
    ),
}

enum class TownInteractable {
    CLOUD,
    TREE,
    HOUSE,
    WINDMILL,
    STREETLAMP,
    CELESTIAL,
}

enum class FocusPreset(
    val label: String,
    val durationSeconds: Int,
) {
    DEMO_1M("1分", 60),
    MIN_15("15分", 900),
    MIN_25("25分", 1500),
    MIN_45("45分", 2700),
}

enum class AudioTrack(val displayName: String) {
    RAIN("雨声"),
    WIND("风声"),
    CRICKETS("虫鸣"),
    MUSIC("轻音"),
}

data class AudioTrackVolumes(
    val rain: Float = 0.40f,
    val wind: Float = 0.40f,
    val crickets: Float = 0.40f,
    val music: Float = 0.40f,
) {
    fun volumeOf(track: AudioTrack): Float = when (track) {
        AudioTrack.RAIN -> rain
        AudioTrack.WIND -> wind
        AudioTrack.CRICKETS -> crickets
        AudioTrack.MUSIC -> music
    }

    fun withTrack(track: AudioTrack, value: Float): AudioTrackVolumes {
        val clamped = value.coerceIn(0f, 1f)
        return when (track) {
            AudioTrack.RAIN -> copy(rain = clamped)
            AudioTrack.WIND -> copy(wind = clamped)
            AudioTrack.CRICKETS -> copy(crickets = clamped)
            AudioTrack.MUSIC -> copy(music = clamped)
        }
    }
}

data class CloudPostcard(
    val id: Int,
    val title: String,
    val weather: WeatherType,
    val weatherBadge: String,
    val message: String,
    val reasonLabel: String,
)

data class CloudTownUiState(
    val currentWeather: WeatherType = WeatherType.SUNNY,
    val previousWeather: WeatherType? = null,
    val timeOfDay: Float = 0.38f,
    val showPostRainRainbow: Boolean = false,
    val isFlowerbedBlooming: Boolean = false,
    val cloudOffsetX: Float = 0f,
    val cloudOffsetZ: Float = 0f,
    val isCloudOverFlowerbed: Boolean = false,
    val currentWishIndex: Int = 0,
    val unlockedStamps: Set<TownWish> = emptySet(),
    val unlockedDecorations: Set<TownDecoration> = emptySet(),
    val isCelebration: Boolean = false,
    val isAmbienceEnabled: Boolean = true,
    // 默认开屏克制：首次进入突出主舞台与气象控制侧窗，另外两窗收起为极简入口，回望/按需再展开
    val showWeatherWindow: Boolean = true,
    val showCausalWindow: Boolean = false,
    val showAtlasWindow: Boolean = false,
    val onboardingActive: Boolean = true,
    val hasInteractedWeather: Boolean = false,
    val gentleInterventionCount: Int = 0,
    val isUserLeanedIn: Boolean = false,
    val hmdDistanceMeters: Float = 1.0f,
    val mrTableDetected: Boolean = false,
    val mrPlaneStatus: String = "MR 透视模式待就绪",
    val spatialAudioEngineStatus: String = "3D声场待启动",
    val feedbackMessage: String = "点云朵或选天气为花圃降雨 · 点太阳/月亮球切昼夜 · 凑近听空间声场",
    val residentNote: String = "广场居民在暖阳与原木长椅旁散步聊天，静候你的温柔照拂。",
    val residentMoodTag: String = "惬意漫步",
    val causalHeadline: String = "晴朗正午 · 广场生机",
    val causalSteps: List<String> = listOf("暖阳铺洒", "长椅休憩", "居民广场漫步", "微风推风车"),
    val postcards: List<CloudPostcard> = emptyList(),
    val selectedPostcardIndex: Int = 0,
    val postcardPopupTick: Int = 0,
    val atlasHighlightTick: Int = 0,
    val residentLookUpTick: Int = 0,
    val focusPreset: FocusPreset = FocusPreset.DEMO_1M,
    val focusRunning: Boolean = false,
    val focusRemainingSeconds: Int = FocusPreset.DEMO_1M.durationSeconds,
    val focusCompletedCount: Int = 0,
    val focusLogs: List<String> = emptyList(),
    val focusCompleteTick: Int = 0,
    val audioVolumes: AudioTrackVolumes = AudioTrackVolumes(),
    val cloudBounceTick: Int = 0,
    val treeBounceTick: Int = 0,
    val houseBounceTick: Int = 0,
    val windmillBoostTick: Int = 0,
    val lampTwinkleTick: Int = 0,
    val wishCompleteTick: Int = 0,
) {
    val dayPhase: DayPhase
        get() = DayPhase.fromTimeOfDay(timeOfDay)

    val currentWish: TownWish?
        get() = TownWish.entries.getOrNull(currentWishIndex)

    val completedWishCount: Int
        get() = unlockedStamps.size

    val currentPostcard: CloudPostcard?
        get() = postcards.getOrNull(selectedPostcardIndex) ?: postcards.lastOrNull()

    val focusProgress: Float
        get() {
            val total = focusPreset.durationSeconds.coerceAtLeast(1)
            return ((total - focusRemainingSeconds).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}
