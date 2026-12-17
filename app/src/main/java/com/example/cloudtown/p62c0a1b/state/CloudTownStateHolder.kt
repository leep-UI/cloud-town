package com.example.cloudtown.p62c0a1b.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 《云朵小镇》单一共享状态容器：
 * 统一驱动 3D 沙盘、居民行为、三条因果链、三座悬浮窗、四轨氛围音、专注计时与云端明信片。
 */
class CloudTownStateHolder {

    private val _uiState = MutableStateFlow(CloudTownUiState())
    val uiState: StateFlow<CloudTownUiState> = _uiState.asStateFlow()

    fun selectWeather(weather: WeatherType) {
        _uiState.update { state ->
            applyWeatherTransition(
                state = state,
                weather = weather,
                forceCloudBounce = false,
                customPrefix = null,
            )
        }
    }

    fun onTapCloud() {
        _uiState.update { state ->
            val order = WeatherType.entries
            val nextIdx = (order.indexOf(state.currentWeather) + 1) % order.size
            val nextWeather = order[nextIdx]
            applyWeatherTransition(
                state = state,
                weather = nextWeather,
                forceCloudBounce = true,
                customPrefix = "轻拍云朵，天象变为「${nextWeather.displayName}」！",
            )
        }
    }

    fun onTapObject(target: TownInteractable) {
        if (target == TownInteractable.CLOUD) {
            onTapCloud()
            return
        }
        if (target == TownInteractable.CELESTIAL) {
            _uiState.update { state ->
                val nextWeather = if (state.currentWeather == WeatherType.NIGHT) {
                    WeatherType.SUNNY
                } else {
                    WeatherType.NIGHT
                }
                val prefix = if (nextWeather == WeatherType.NIGHT) {
                    "轻触天际太阳，夜幕与星月温柔降临。"
                } else {
                    "轻触夜空弯月，晨光重新照亮小镇广场。"
                }
                applyWeatherTransition(
                    state = state,
                    weather = nextWeather,
                    forceCloudBounce = false,
                    customPrefix = prefix,
                )
            }
            return
        }
        _uiState.update { state ->
            when (target) {
                TownInteractable.TREE -> state.copy(
                    treeBounceTick = state.treeBounceTick + 1,
                    feedbackMessage = "轻触了小镇大树",
                    residentNote = when (state.currentWeather) {
                        WeatherType.RAIN -> "大树沙沙作响：甘甜的雨水顺着树叶落进花圃！"
                        WeatherType.SNOW -> "大树顶着厚厚的雪帽：像一团软绵绵的棉花糖！"
                        else -> "大树留言：居民们常在树荫和面包屋前乘凉聊天。"
                    },
                )

                TownInteractable.HOUSE -> state.copy(
                    houseBounceTick = state.houseBounceTick + 1,
                    feedbackMessage = "轻触了奶油小屋与面包屋",
                    residentNote = when (state.currentWeather) {
                        WeatherType.RAIN -> "面包屋暖灯早早亮起，躲在屋檐下的居民正闻着面包香。"
                        WeatherType.NIGHT -> "夜色温柔，面包屋与小屋窗户一扇扇亮起暖黄光。"
                        WeatherType.SUNNY -> "晒着太阳的小屋门前，居民们三三两两走向中央广场。"
                        else -> "小屋居民：欢迎随时俯瞰云朵小镇，这里永远温暖安静。"
                    },
                )

                TownInteractable.WINDMILL -> state.copy(
                    windmillBoostTick = state.windmillBoostTick + 1,
                    feedbackMessage = "拨动了山坡风车（风叶加速欢转）",
                    residentNote = if (state.currentWeather == WeatherType.WIND) {
                        "风车呼啦飞转：整座山坡都充满了清新的风声与风铃声！"
                    } else {
                        "风车转了两圈：帮我推了一下扇叶，要是刮起清风会更欢快！"
                    },
                )

                TownInteractable.STREETLAMP -> state.copy(
                    lampTwinkleTick = state.lampTwinkleTick + 1,
                    feedbackMessage = "轻触了小镇路灯（暖灯轻闪）",
                    residentNote = if (state.currentWeather == WeatherType.NIGHT || state.currentWeather == WeatherType.SNOW) {
                        "路灯守夜人：居民正聚在暖黄灯光旁安心休憩。"
                    } else {
                        "路灯留言：先为你闪烁一下温暖的微光，入夜后我会准时亮起！"
                    },
                )

                TownInteractable.CLOUD, TownInteractable.CELESTIAL -> state
            }
        }
    }

    fun selectFocusPreset(preset: FocusPreset) {
        _uiState.update { state ->
            state.copy(
                focusPreset = preset,
                focusRunning = false,
                focusRemainingSeconds = preset.durationSeconds,
                feedbackMessage = "已选择「${preset.label}」专注陪伴模式，点击开始计时即可缓沉夕阳。",
            )
        }
    }

    fun toggleFocusTimer() {
        _uiState.update { state ->
            if (state.focusRunning) {
                state.copy(
                    focusRunning = false,
                    feedbackMessage = "已暂停专注计时，可随时继续或更换时长。",
                )
            } else {
                val startSec = if (state.focusRemainingSeconds <= 0) {
                    state.focusPreset.durationSeconds
                } else {
                    state.focusRemainingSeconds
                }
                state.copy(
                    focusRunning = true,
                    focusRemainingSeconds = startSec,
                    feedbackMessage = "专注陪伴开始（${state.focusPreset.label}）：天际暖阳会陪你缓缓西沉。",
                )
            }
        }
    }

    fun tickFocusSecond() {
        _uiState.update { state ->
            if (!state.focusRunning) return@update state
            val nextRemaining = (state.focusRemainingSeconds - 1).coerceAtLeast(0)
            if (nextRemaining > 0) {
                return@update state.copy(focusRemainingSeconds = nextRemaining)
            }
            val nextCompleted = state.focusCompletedCount + 1
            val postcard = CloudPostcard(
                id = state.postcards.size + 1,
                title = "专注寄语 #${nextCompleted}",
                weather = state.currentWeather,
                weatherBadge = "${state.currentWeather.displayName} · 专注完成",
                message = "你静静陪着小镇走完这段时光，广场居民放飞小光灯并抬头向你挥手致意。",
                reasonLabel = "完成${state.focusPreset.label}专注",
            )
            val nextPostcards = state.postcards + postcard
            state.copy(
                focusRunning = false,
                focusRemainingSeconds = state.focusPreset.durationSeconds,
                focusCompletedCount = nextCompleted,
                focusCompleteTick = state.focusCompleteTick + 1,
                residentLookUpTick = state.residentLookUpTick + 1,
                postcardPopupTick = state.postcardPopupTick + 1,
                postcards = nextPostcards,
                selectedPostcardIndex = nextPostcards.lastIndex,
                causalHeadline = "专注完成 · 暖灯回望",
                causalSteps = listOf("夕阳缓沉天际", "路灯暖黄点亮", "居民放飞光灯", "寄出云端明信片"),
                feedbackMessage = "专注完成！居民放飞小光灯并向你挥手，右侧「云端明信片」已送达。",
                residentNote = "广场居民停下脚步抬头朝向你挥手：辛苦了，愿这座小镇一直治愈你。",
            )
        }
    }

    fun cycleTrackVolume(track: AudioTrack) {
        _uiState.update { state ->
            val current = state.audioVolumes.volumeOf(track)
            val next = when {
                current < 0.05f -> 0.35f
                current < 0.50f -> 0.70f
                current < 0.85f -> 1.00f
                else -> 0.00f
            }
            val pct = (next * 100f).toInt()
            state.copy(
                audioVolumes = state.audioVolumes.withTrack(track, next),
                feedbackMessage = "已将「${track.displayName}」音轨调节为 ${pct}%",
            )
        }
    }

    fun selectPostcard(index: Int) {
        _uiState.update { state ->
            if (state.postcards.isEmpty()) return@update state
            val safe = index.coerceIn(0, state.postcards.lastIndex)
            state.copy(selectedPostcardIndex = safe)
        }
    }

    fun setAmbienceEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                isAmbienceEnabled = enabled,
                feedbackMessage = if (enabled) "已开启四轨环境音" else "已静音环境音（可随时再开启）",
            )
        }
    }

    fun setWeatherWindowVisible(visible: Boolean) {
        _uiState.update { state ->
            state.copy(
                showWeatherWindow = visible,
                feedbackMessage = if (visible) "已打开「气象与氛围控制台」" else "已收起「气象与氛围控制台」",
            )
        }
    }

    fun setAtlasWindowVisible(visible: Boolean) {
        _uiState.update { state ->
            state.copy(
                showAtlasWindow = visible,
                feedbackMessage = if (visible) "已打开「云端手账」悬浮窗" else "已收起「云端手账」悬浮窗",
            )
        }
    }

    fun restartTown() {
        _uiState.value = CloudTownUiState(
            feedbackMessage = "已重置《云朵小镇》，新的一轮治愈因果观察开始啦！",
            residentNote = "广场居民重新回到晴朗的早晨，大树正安静等着第一场雨。",
        )
    }

    private fun applyWeatherTransition(
        state: CloudTownUiState,
        weather: WeatherType,
        forceCloudBounce: Boolean,
        customPrefix: String?,
    ): CloudTownUiState {
        val prev = state.currentWeather
        val rainbowTriggered = prev == WeatherType.RAIN && weather == WeatherType.SUNNY
        val nextRainbow = if (state.isCelebration) {
            rainbowTriggered || (state.showPostRainRainbow && weather == WeatherType.SUNNY)
        } else {
            rainbowTriggered
        }
        val nextBounce = if (forceCloudBounce || weather == WeatherType.RAIN) {
            state.cloudBounceTick + 1
        } else {
            state.cloudBounceTick
        }
        val (headline, steps) = buildCausalChain(
            weather = weather,
            rainbowTriggered = nextRainbow,
            celebrationJustReached = false,
        )
        val baseNote = buildWeatherNote(weather, nextRainbow)
        val activeWish = state.currentWish

        if (activeWish == null || state.isCelebration) {
            val msg = customPrefix ?: "小镇处于庆典中，已切换为「${weather.displayName}」并同步居民动态。"
            return state.copy(
                currentWeather = weather,
                previousWeather = prev,
                showPostRainRainbow = nextRainbow,
                cloudBounceTick = nextBounce,
                causalHeadline = headline,
                causalSteps = steps,
                feedbackMessage = msg,
                residentNote = baseNote,
            )
        }

        return if (weather == activeWish.requiredWeather) {
            val nextStamps = state.unlockedStamps + activeWish
            val nextDecorations = state.unlockedDecorations + activeWish.decoration
            val nextIndex = state.currentWishIndex + 1
            val reachedCelebration = nextIndex >= TownWish.entries.size

            val postcard = buildWishPostcard(
                id = state.postcards.size + 1,
                wish = activeWish,
                reachedCelebration = reachedCelebration,
                rainbowTriggered = nextRainbow,
            )
            val nextPostcards = state.postcards + postcard
            val finalCausal = if (reachedCelebration) {
                buildCausalChain(weather, nextRainbow, celebrationJustReached = true)
            } else {
                headline to steps
            }

            val rainbowSuffix = if (nextRainbow) " 天空还架起了雨后彩虹！" else ""
            val message = if (reachedCelebration) {
                "五枚印章集齐！解锁「${activeWish.decoration.displayName}」，居民围圈共舞并抬头向你挥手！"
            } else {
                "心愿达成！「${activeWish.stampName}」点亮，新增${activeWish.decoration.displayName}，居民抬头致意。$rainbowSuffix"
            }

            state.copy(
                currentWeather = weather,
                previousWeather = prev,
                showPostRainRainbow = nextRainbow,
                currentWishIndex = nextIndex,
                unlockedStamps = nextStamps,
                unlockedDecorations = nextDecorations,
                isCelebration = reachedCelebration,
                cloudBounceTick = nextBounce,
                wishCompleteTick = state.wishCompleteTick + 1,
                residentLookUpTick = state.residentLookUpTick + 1,
                postcardPopupTick = state.postcardPopupTick + 1,
                postcards = nextPostcards,
                selectedPostcardIndex = nextPostcards.lastIndex,
                causalHeadline = finalCausal.first,
                causalSteps = finalCausal.second,
                feedbackMessage = if (customPrefix != null) "$customPrefix $message" else message,
                residentNote = baseNote,
            )
        } else {
            val gentleHint = if (customPrefix != null) {
                "$customPrefix 当前${activeWish.title}，好像更需要「${activeWish.requiredWeather.displayName}」哦~"
            } else {
                "现在${activeWish.title}，好像更需要「${activeWish.requiredWeather.displayName}」哦，再试试看~"
            }
            state.copy(
                currentWeather = weather,
                previousWeather = prev,
                showPostRainRainbow = nextRainbow,
                cloudBounceTick = nextBounce,
                causalHeadline = headline,
                causalSteps = steps,
                feedbackMessage = gentleHint,
                residentNote = baseNote,
            )
        }
    }

    private fun buildCausalChain(
        weather: WeatherType,
        rainbowTriggered: Boolean,
        celebrationJustReached: Boolean,
    ): Pair<String, List<String>> {
        if (celebrationJustReached) {
            return "小镇庆典 · 温暖回望" to listOf("五印章集齐", "居民围圈共舞", "抬头向你挥手", "寄出庆典明信片")
        }
        if (weather == WeatherType.SUNNY && rainbowTriggered) {
            return "雨歇放晴 · 彩虹因果链" to listOf("云雾水洼散开", "居民回广场", "风车活力转", "雨后彩虹架起")
        }
        return when (weather) {
            WeatherType.SUNNY -> "晴朗暖阳 · 广场生机" to listOf("暖阳铺洒", "花丛舒展", "居民广场漫步", "微风推风车")
            WeatherType.RAIN -> "落雨因果链 · 温暖避雨" to listOf("云朵降雨", "花圃绽放", "居民躲避屋檐", "面包屋点灯")
            WeatherType.SNOW -> "初雪因果链 · 暖冬陪伴" to listOf("雪花落满屋顶", "草坪覆上白毯", "路灯暖光守候", "居民广场戏雪")
            WeatherType.WIND -> "清风因果链 · 风车轻歌" to listOf("清风拂过小岛", "花叶横向飞扬", "风车加速欢转", "居民仰望风车")
            WeatherType.NIGHT -> "入夜因果链 · 温柔守候" to listOf("色温转深蓝", "街灯窗灯逐亮", "萤火虫浮现", "居民灯旁休憩")
        }
    }

    private fun buildWishPostcard(
        id: Int,
        wish: TownWish,
        reachedCelebration: Boolean,
        rainbowTriggered: Boolean,
    ): CloudPostcard {
        if (reachedCelebration) {
            return CloudPostcard(
                id = id,
                title = "小镇庆典明信片",
                weather = wish.requiredWeather,
                weatherBadge = "庆典 · 5/5",
                message = "星灯和月光把广场照得暖融融，大家都停下舞步抬头朝向你挥手：谢谢你的每一次温柔照拂。",
                reasonLabel = "集齐五枚天气印章",
            )
        }
        val (title, text) = when (wish) {
            TownWish.WISH_1_TREE_THIRST ->
                "第一场雨的来信" to "大树喝饱了水，花圃悄悄绽放，躲在面包屋屋檐下的居民正透过暖窗抬头向你道谢。"
            TownWish.WISH_2_DRY_QUILT ->
                (if (rainbowTriggered) "雨后彩虹来信" else "暖阳晒被来信") to
                    "水洼慢慢散开，大家重新回到中央广场，风车迎风轻转，天边还留着一道温柔彩虹。"
            TownWish.WISH_3_WINDMILL_SPIN ->
                "山坡清风的来信" to "叶片在空中轻轻打旋，风铃叮当响起，风车转出的清风让人心里也跟着松快下来。"
            TownWish.WISH_4_KIDS_SNOW ->
                "初雪屋顶的来信" to "整座小岛盖上了柔软白雪，孩子们围着红围巾雪人欢呼，还不忘仰起头朝你招手。"
            TownWish.WISH_5_NIGHT_LIGHTS ->
                "星夜守候的来信" to "街灯与窗灯依次亮起，萤火虫落在池塘边，小镇祝你今晚也能安心好梦。"
        }
        return CloudPostcard(
            id = id,
            title = title,
            weather = wish.requiredWeather,
            weatherBadge = "${wish.requiredWeather.displayName} · ${wish.stampName}",
            message = text,
            reasonLabel = "达成「${wish.title}」",
        )
    }

    private fun buildWeatherNote(weather: WeatherType, rainbowTriggered: Boolean): String {
        if (rainbowTriggered) {
            return "雨雾和水洼慢慢散开，居民回到广场，风车欢快转动，天边挂起雨后彩虹。"
        }
        return when (weather) {
            WeatherType.SUNNY -> "暖阳铺洒在广场上，居民们三三两两散步聊天，花丛轻轻舒展。"
            WeatherType.RAIN -> "云朵落雨滋润花圃，居民低头快步躲到屋檐下，面包屋早早亮起暖灯。"
            WeatherType.SNOW -> "厚厚白雪铺满屋顶与草坪，路灯暖黄点亮，居民们在广场开心戏雪。"
            WeatherType.WIND -> "树叶随清风横向飘飞，风车加速旋转，居民们站定仰望风车叶片。"
            WeatherType.NIGHT -> "夜色变成静谧深蓝，街灯窗灯依次亮起，萤火虫浮现，居民在灯旁安静休憩。"
        }
    }
}
