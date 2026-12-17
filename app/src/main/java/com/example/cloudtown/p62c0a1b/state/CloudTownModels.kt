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
        description = "大树叶子有点蔫，想喝一场温柔的细雨。",
        hint = "切到「下雨」或轻拍云朵降雨",
        requiredWeather = WeatherType.RAIN,
        stampName = "雨露印章",
        decoration = TownDecoration.FLOWERBED,
    ),
    WISH_2_DRY_QUILT(
        stepNumber = 2,
        title = "居民想晒被子",
        description = "雨停之后空气清新，居民们正盼着温暖阳光。",
        hint = "切到「晴天」看雨雾散开与彩虹",
        requiredWeather = WeatherType.SUNNY,
        stampName = "暖阳印章",
        decoration = TownDecoration.RAINBOW_BRIDGE,
    ),
    WISH_3_WINDMILL_SPIN(
        stepNumber = 3,
        title = "风车想转动",
        description = "山坡上的小风车好想呼啦啦地转起来！",
        hint = "选择「刮风」呼唤清风推动风车",
        requiredWeather = WeatherType.WIND,
        stampName = "清风印章",
        decoration = TownDecoration.WINDCHIME,
    ),
    WISH_4_KIDS_SNOW(
        stepNumber = 4,
        title = "孩子想看雪",
        description = "小镇的孩子们趴在窗边，好想看看飘雪的白屋顶。",
        hint = "选择「下雪」，为小镇铺上白雪绒毯",
        requiredWeather = WeatherType.SNOW,
        stampName = "初雪印章",
        decoration = TownDecoration.SNOWMAN,
    ),
    WISH_5_NIGHT_LIGHTS(
        stepNumber = 5,
        title = "夜里需要灯光",
        description = "夜晚快到了，点亮路灯和小屋窗户守护好梦吧。",
        hint = "切到「夜晚」或点天际太阳切昼夜",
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
    val rain: Float = 0.70f,
    val wind: Float = 0.70f,
    val crickets: Float = 0.70f,
    val music: Float = 0.70f,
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
    val showPostRainRainbow: Boolean = false,
    val currentWishIndex: Int = 0,
    val unlockedStamps: Set<TownWish> = emptySet(),
    val unlockedDecorations: Set<TownDecoration> = emptySet(),
    val isCelebration: Boolean = false,
    val isAmbienceEnabled: Boolean = true,
    val showWeatherWindow: Boolean = true,
    val showAtlasWindow: Boolean = true,
    val feedbackMessage: String = "轻触云朵、日月或建筑，观察小镇的生命因果变化。",
    val residentNote: String = "广场居民正迎着暖阳散步聊天，微风轻轻吹过风车。",
    val causalHeadline: String = "晴朗暖阳 · 广场生机",
    val causalSteps: List<String> = listOf("暖阳铺洒", "花丛舒展", "居民广场漫步", "微风推风车"),
    val postcards: List<CloudPostcard> = emptyList(),
    val selectedPostcardIndex: Int = 0,
    val postcardPopupTick: Int = 0,
    val residentLookUpTick: Int = 0,
    val focusPreset: FocusPreset = FocusPreset.DEMO_1M,
    val focusRunning: Boolean = false,
    val focusRemainingSeconds: Int = FocusPreset.DEMO_1M.durationSeconds,
    val focusCompletedCount: Int = 0,
    val focusCompleteTick: Int = 0,
    val audioVolumes: AudioTrackVolumes = AudioTrackVolumes(),
    val cloudBounceTick: Int = 0,
    val treeBounceTick: Int = 0,
    val houseBounceTick: Int = 0,
    val windmillBoostTick: Int = 0,
    val lampTwinkleTick: Int = 0,
    val wishCompleteTick: Int = 0,
) {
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
