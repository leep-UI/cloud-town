package com.example.cloudtown.p62c0a1b.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 《云朵小镇》单一共享状态容器：
 * 统一驱动 3D 体积主舞台、4 段色温、居民强烈肢体动画、三条可见因果链、
 * 三座可折叠/独立悬浮窗、ECS 3D 空间声场、专注计时、HMD 破壁回望与本地持久化。
 */
class CloudTownStateHolder(
    private val storage: CloudTownStorage? = null,
) {

    private val _uiState = MutableStateFlow(restoreInitialState())
    val uiState: StateFlow<CloudTownUiState> = _uiState.asStateFlow()

    private fun restoreInitialState(): CloudTownUiState {
        val saved = storage?.load() ?: return CloudTownUiState()
        val activeWish = TownWish.entries.getOrNull(saved.currentWishIndex)
        val note = when {
            saved.isCelebration -> "小镇正处于庆典记忆中，可继续切换天象或一键重置。"
            activeWish != null -> "欢迎回到云朵小镇（已保留 ${saved.postcards.size} 张明信片与进度）。"
            else -> "欢迎回到云朵小镇，住民们正安静等你照拂。"
        }
        val (headline, steps) = buildCausalChain(
            weather = saved.currentWeather,
            dayPhase = DayPhase.fromTimeOfDay(saved.timeOfDay),
            rainbowTriggered = saved.showPostRainRainbow,
            celebrationJustReached = saved.isCelebration,
            overFlowerbed = false,
        )
        return CloudTownUiState(
            currentWeather = saved.currentWeather,
            timeOfDay = saved.timeOfDay,
            showPostRainRainbow = saved.showPostRainRainbow,
            isFlowerbedBlooming = saved.isFlowerbedBlooming,
            currentWishIndex = saved.currentWishIndex,
            unlockedStamps = saved.unlockedStamps,
            unlockedDecorations = saved.unlockedDecorations,
            isCelebration = saved.isCelebration,
            isAmbienceEnabled = saved.isAmbienceEnabled,
            audioVolumes = saved.audioVolumes,
            focusPreset = saved.focusPreset,
            focusRemainingSeconds = saved.focusPreset.durationSeconds,
            focusCompletedCount = saved.focusCompletedCount,
            focusLogs = saved.focusLogs,
            postcards = saved.postcards,
            selectedPostcardIndex = saved.selectedPostcardIndex,
            gentleInterventionCount = saved.gentleInterventionCount,
            onboardingActive = !saved.onboardingDismissed,
            causalHeadline = headline,
            causalSteps = steps,
            residentNote = note,
        )
    }

    private fun persistState(state: CloudTownUiState) {
        storage?.save(
            PersistedCloudTownData(
                currentWeather = state.currentWeather,
                timeOfDay = state.timeOfDay,
                showPostRainRainbow = state.showPostRainRainbow,
                isFlowerbedBlooming = state.isFlowerbedBlooming,
                currentWishIndex = state.currentWishIndex,
                unlockedStamps = state.unlockedStamps,
                unlockedDecorations = state.unlockedDecorations,
                isCelebration = state.isCelebration,
                isAmbienceEnabled = state.isAmbienceEnabled,
                audioVolumes = state.audioVolumes,
                focusPreset = state.focusPreset,
                focusCompletedCount = state.focusCompletedCount,
                focusLogs = state.focusLogs,
                postcards = state.postcards,
                selectedPostcardIndex = state.selectedPostcardIndex,
                gentleInterventionCount = state.gentleInterventionCount,
                onboardingDismissed = !state.onboardingActive,
            )
        )
    }

    fun selectWeather(weather: WeatherType) {
        _uiState.update { state ->
            val targetTime = when (weather) {
                WeatherType.NIGHT -> 0.90f
                WeatherType.SUNNY -> if (state.timeOfDay >= 0.80f) 0.38f else state.timeOfDay
                else -> if (state.timeOfDay >= 0.80f) 0.42f else state.timeOfDay
            }
            applyWeatherTransition(
                state = state.copy(
                    timeOfDay = targetTime,
                    onboardingActive = false,
                    hasInteractedWeather = true,
                ),
                weather = weather,
                forceCloudBounce = false,
                customPrefix = null,
                countAsIntervention = true,
            ).also(::persistState)
        }
    }

    fun onTapCloud() {
        _uiState.update { state ->
            val order = WeatherType.entries
            val nextIdx = (order.indexOf(state.currentWeather) + 1) % order.size
            val nextWeather = order[nextIdx]
            val targetTime = when (nextWeather) {
                WeatherType.NIGHT -> 0.90f
                else -> if (state.timeOfDay >= 0.80f) 0.40f else state.timeOfDay
            }
            applyWeatherTransition(
                state = state.copy(
                    timeOfDay = targetTime,
                    onboardingActive = false,
                    hasInteractedWeather = true,
                ),
                weather = nextWeather,
                forceCloudBounce = true,
                customPrefix = "轻拍云朵，天象变为「${nextWeather.displayName}」！",
                countAsIntervention = true,
            ).also(::persistState)
        }
    }

    /**
     * 3D 云朵位置变化触发花圃与晴朗反馈（兼容单元测试与状态推进）。
     */
    fun onCloudDragged(offsetX: Float, offsetZ: Float, overFlowerbed: Boolean) {
        _uiState.update { state ->
            val clampedX = offsetX.coerceIn(-0.28f, 0.28f)
            val clampedZ = offsetZ.coerceIn(-0.18f, 0.18f)
            val movedState = state.copy(
                cloudOffsetX = clampedX,
                cloudOffsetZ = clampedZ,
                isCloudOverFlowerbed = overFlowerbed,
                onboardingActive = false,
                hasInteractedWeather = true,
            )
            when {
                overFlowerbed && state.currentWeather != WeatherType.RAIN -> {
                    val safeTime = if (movedState.timeOfDay >= 0.80f) 0.44f else movedState.timeOfDay
                    applyWeatherTransition(
                        state = movedState.copy(timeOfDay = safeTime, isFlowerbedBlooming = true),
                        weather = WeatherType.RAIN,
                        forceCloudBounce = true,
                        customPrefix = "云朵移至花圃上方，局部细雨润开花朵！",
                        countAsIntervention = true,
                        overFlowerbedRain = true,
                    ).also(::persistState)
                }

                state.currentWeather == WeatherType.RAIN && !overFlowerbed && clampedX > 0.14f -> {
                    val safeTime = if (movedState.timeOfDay >= 0.80f) 0.36f else movedState.timeOfDay
                    applyWeatherTransition(
                        state = movedState.copy(timeOfDay = safeTime),
                        weather = WeatherType.SUNNY,
                        forceCloudBounce = false,
                        customPrefix = "乌云散开迎来阳光，水洼散开与彩虹浮现！",
                        countAsIntervention = true,
                    ).also(::persistState)
                }

                else -> {
                    movedState
                }
            }
        }
    }

    /**
     * 天际日月球调节昼夜时间 [0f..1f]（晨曦粉紫 -> 正午暖白 -> 黄昏琥珀 -> 静夜深蓝）。
     */
    fun onSunOrbScrubbed(newTimeOfDay: Float) {
        val clamped = newTimeOfDay.coerceIn(0f, 1f)
        val newPhase = DayPhase.fromTimeOfDay(clamped)
        _uiState.update { state ->
            val oldPhase = state.dayPhase
            val crossedToNight = state.currentWeather != WeatherType.NIGHT && newPhase == DayPhase.NIGHT
            val crossedToDay = state.currentWeather == WeatherType.NIGHT && newPhase != DayPhase.NIGHT

            when {
                crossedToNight -> applyWeatherTransition(
                    state = state.copy(timeOfDay = clamped, onboardingActive = false, hasInteractedWeather = true),
                    weather = WeatherType.NIGHT,
                    forceCloudBounce = false,
                    customPrefix = "点太阳落山入夜，路灯窗灯逐亮，萤火虫浮现。",
                    countAsIntervention = true,
                ).also(::persistState)

                crossedToDay -> applyWeatherTransition(
                    state = state.copy(timeOfDay = clamped, onboardingActive = false, hasInteractedWeather = true),
                    weather = WeatherType.SUNNY,
                    forceCloudBounce = false,
                    customPrefix = "点月亮球迎回${newPhase.displayName}日光，小镇苏醒！",
                    countAsIntervention = true,
                ).also(::persistState)

                else -> {
                    val nextState = state.copy(
                        timeOfDay = clamped,
                        onboardingActive = false,
                        hasInteractedWeather = true,
                        causalHeadline = if (oldPhase != newPhase) {
                            "${newPhase.displayName}天色 · ${state.currentWeather.displayName}"
                        } else {
                            state.causalHeadline
                        },
                        feedbackMessage = if (oldPhase != newPhase) {
                            "点天际日月：进入「${newPhase.displayName}」暖调光影。"
                        } else {
                            state.feedbackMessage
                        },
                    )
                    nextState
                }
            }
        }
    }

    fun onWindmillSwiped(strength: Float = 1f) {
        _uiState.update { state ->
            val boostMsg = if (strength > 0.7f) "指尖轻扫风车，叶片呼啦加速旋转！" else "轻推风车叶片，山坡微风轻轻扩散。"
            val next = state.copy(
                windmillBoostTick = state.windmillBoostTick + 1,
                onboardingActive = false,
                feedbackMessage = boostMsg,
                residentNote = "山坡风声随着风车转动扩散开来，风铃轻轻作响。",
                residentMoodTag = "迎风舒展",
            )
            persistState(next)
            next
        }
    }

    fun onHmdProximityChanged(distanceMeters: Float, isLeanedIn: Boolean) {
        _uiState.update { state ->
            if (state.isUserLeanedIn == isLeanedIn && kotlin.math.abs(state.hmdDistanceMeters - distanceMeters) < 0.05f) {
                return@update state
            }
            if (!state.isUserLeanedIn && isLeanedIn) {
                state.copy(
                    hmdDistanceMeters = distanceMeters,
                    isUserLeanedIn = true,
                    residentNote = "你俯身凑近桌面，广场小人们好奇停步并抬头张望你！",
                    residentMoodTag = "近距张望",
                )
            } else {
                state.copy(
                    hmdDistanceMeters = distanceMeters,
                    isUserLeanedIn = isLeanedIn,
                    residentMoodTag = if (!isLeanedIn && state.residentMoodTag == "近距张望") {
                        moodTagForWeather(state.currentWeather, state.isCelebration)
                    } else {
                        state.residentMoodTag
                    },
                )
            }
        }
    }

    fun onMrPlaneStatusChanged(tableDetected: Boolean, statusText: String) {
        _uiState.update { state ->
            if (state.mrTableDetected == tableDetected && state.mrPlaneStatus == statusText) state
            else state.copy(mrTableDetected = tableDetected, mrPlaneStatus = statusText)
        }
    }

    fun onSpatialAudioStatusChanged(statusText: String) {
        _uiState.update { state ->
            if (state.spatialAudioEngineStatus == statusText) state
            else state.copy(spatialAudioEngineStatus = statusText)
        }
    }

    fun dismissOnboarding() {
        _uiState.update { state ->
            if (!state.onboardingActive) state
            else state.copy(onboardingActive = false).also(::persistState)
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
                val nextTime = if (nextWeather == WeatherType.NIGHT) 0.90f else 0.36f
                val prefix = if (nextWeather == WeatherType.NIGHT) {
                    "轻触天际太阳，夜幕与星月温柔降临。"
                } else {
                    "轻触夜空弯月，晨光重新照亮小镇广场。"
                }
                applyWeatherTransition(
                    state = state.copy(timeOfDay = nextTime, onboardingActive = false, hasInteractedWeather = true),
                    weather = nextWeather,
                    forceCloudBounce = false,
                    customPrefix = prefix,
                    countAsIntervention = true,
                ).also(::persistState)
            }
            return
        }
        _uiState.update { state ->
            when (target) {
                TownInteractable.TREE -> state.copy(
                    treeBounceTick = state.treeBounceTick + 1,
                    onboardingActive = false,
                    feedbackMessage = "轻触了小镇大树",
                    residentNote = when (state.currentWeather) {
                        WeatherType.RAIN -> "大树沙沙作响：甘甜的雨水顺着树叶落进花圃！"
                        WeatherType.SNOW -> "大树顶着厚厚的雪帽：像一团软绵绵的棉花糖！"
                        else -> "大树留言：居民们常在三层树荫与广场长椅乘凉聊天。"
                    },
                )

                TownInteractable.HOUSE -> state.copy(
                    houseBounceTick = state.houseBounceTick + 1,
                    onboardingActive = false,
                    feedbackMessage = "轻触了奶油小屋与面包屋",
                    residentNote = when (state.currentWeather) {
                        WeatherType.RAIN -> "面包屋暖灯早早亮起，躲在屋檐下的居民正闻着面包香。"
                        WeatherType.NIGHT -> "夜色温柔，面包屋与小屋窗户一扇扇亮起暖黄光。"
                        WeatherType.SUNNY -> "晒着太阳的小屋门前，居民们走向广场原木长椅。"
                        else -> "小屋居民：欢迎随时俯瞰云朵小镇，这里永远温暖安静。"
                    },
                )

                TownInteractable.WINDMILL -> state.copy(
                    windmillBoostTick = state.windmillBoostTick + 1,
                    onboardingActive = false,
                    feedbackMessage = "点击了山坡风车（风叶加速欢转）",
                    residentNote = if (state.currentWeather == WeatherType.WIND) {
                        "风车呼啦飞转：山坡上的风声与风铃声清晰随风扩散！"
                    } else {
                        "风车转了两圈：点击扇叶加速转动，刮风天会更欢快！"
                    },
                )

                TownInteractable.STREETLAMP -> state.copy(
                    lampTwinkleTick = state.lampTwinkleTick + 1,
                    onboardingActive = false,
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
                onboardingActive = false,
                feedbackMessage = "已选择「${preset.label}」专注陪伴，开始后太阳将伴随进度缓沉。",
            ).also(::persistState)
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
                    onboardingActive = false,
                    feedbackMessage = "专注陪伴开始（${state.focusPreset.label}）：暖阳将经过黄昏琥珀缓缓西沉。",
                )
            }
        }
    }

    fun tickFocusSecond() {
        _uiState.update { state ->
            if (!state.focusRunning) return@update state
            val nextRemaining = (state.focusRemainingSeconds - 1).coerceAtLeast(0)
            if (nextRemaining > 0) {
                val prog = ((state.focusPreset.durationSeconds - nextRemaining).toFloat() /
                    state.focusPreset.durationSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val sunsetTime = if (state.currentWeather == WeatherType.NIGHT) state.timeOfDay else (0.38f + prog * 0.41f)
                return@update state.copy(
                    focusRemainingSeconds = nextRemaining,
                    timeOfDay = sunsetTime,
                )
            }
            val nextCompleted = state.focusCompletedCount + 1
            val postcard = CloudPostcard(
                id = state.postcards.size + 1,
                title = "专注寄语 #${nextCompleted}",
                weather = state.currentWeather,
                weatherBadge = "${state.currentWeather.displayName} · ${state.focusPreset.label}专注",
                message = "你静静陪着小镇走完这段时光，广场小人停步抬头看向你并大幅挥手，愿温柔长伴左右。",
                reasonLabel = "完成${state.focusPreset.label}专注",
            )
            val nextPostcards = state.postcards + postcard
            val newLog = "${state.focusPreset.label} · ${state.currentWeather.displayName}完成"
            val nextLogs = (state.focusLogs + newLog).takeLast(12)
            state.copy(
                focusRunning = false,
                focusRemainingSeconds = state.focusPreset.durationSeconds,
                timeOfDay = if (state.currentWeather == WeatherType.NIGHT) state.timeOfDay else 0.76f,
                focusCompletedCount = nextCompleted,
                focusLogs = nextLogs,
                focusCompleteTick = state.focusCompleteTick + 1,
                residentLookUpTick = state.residentLookUpTick + 1,
                postcardPopupTick = state.postcardPopupTick + 1,
                atlasHighlightTick = state.atlasHighlightTick + 1,
                showAtlasWindow = true,
                postcards = nextPostcards,
                selectedPostcardIndex = nextPostcards.lastIndex,
                residentMoodTag = "抬头挥手",
                causalHeadline = "专注完成 · 破壁回望",
                causalSteps = listOf("黄昏暖灯亮起", "居民放飞光灯", "抬头望向你挥手", "手账收下明信片"),
                feedbackMessage = "专注完成！钢琴轻响，居民放飞小光灯并向你挥手，云端明信片已自动弹出并保存。",
                residentNote = "广场小人们停下脚步，面向你的头显位置高举双手挥舞致谢！",
            ).also(::persistState)
        }
    }

    fun setTrackVolume(track: AudioTrack, value: Float, persistNow: Boolean = true) {
        _uiState.update { state ->
            val clamped = value.coerceIn(0f, 1f)
            val next = state.copy(
                audioVolumes = state.audioVolumes.withTrack(track, clamped),
                feedbackMessage = "已将「${track.displayName}」调节为 ${(clamped * 100f).toInt()}%",
            )
            if (persistNow) persistState(next)
            next
        }
    }

    fun cycleTrackVolume(track: AudioTrack) {
        val current = _uiState.value.audioVolumes.volumeOf(track)
        val nextVal = when {
            current < 0.05f -> 0.35f
            current < 0.50f -> 0.70f
            current < 0.85f -> 1.00f
            else -> 0.00f
        }
        setTrackVolume(track, nextVal, persistNow = true)
    }

    fun selectPostcard(index: Int) {
        _uiState.update { state ->
            if (state.postcards.isEmpty()) return@update state
            val safe = index.coerceIn(0, state.postcards.lastIndex)
            state.copy(selectedPostcardIndex = safe).also(::persistState)
        }
    }

    fun setAmbienceEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                isAmbienceEnabled = enabled,
                feedbackMessage = if (enabled) "已开启 3D 空间声场与四轨环境音" else "已静音环境音（可随时再开启）",
            ).also(::persistState)
        }
    }

    fun setWeatherWindowVisible(visible: Boolean) {
        _uiState.update { state ->
            state.copy(
                showWeatherWindow = visible,
                feedbackMessage = if (visible) "已展开「气象与氛围控制台」" else "已收起「气象与氛围控制台」",
            )
        }
    }

    fun setCausalWindowVisible(visible: Boolean) {
        _uiState.update { state ->
            state.copy(
                showCausalWindow = visible,
                feedbackMessage = if (visible) "已展开「因果观测台」" else "已收起「因果观测台」",
            )
        }
    }

    fun setAtlasWindowVisible(visible: Boolean) {
        _uiState.update { state ->
            state.copy(
                showAtlasWindow = visible,
                feedbackMessage = if (visible) "已展开「云端手账 / 愿望信箱」" else "已收起「云端手账」",
            )
        }
    }

    /**
     * 一键重置：清空内存状态与本地持久化存储（明信片、专注记录、印章全清空），恢复首次入场引导。
     */
    fun restartTown() {
        storage?.clear()
        _uiState.value = CloudTownUiState(
            feedbackMessage = "已一键重置《云朵小镇》并清空本地手账存档，新的治愈之旅开始啦！",
            residentNote = "广场居民重新回到清朗的午后，大树和花圃正等着你的第一场雨。",
        )
    }

    private fun applyWeatherTransition(
        state: CloudTownUiState,
        weather: WeatherType,
        forceCloudBounce: Boolean,
        customPrefix: String?,
        countAsIntervention: Boolean,
        overFlowerbedRain: Boolean = false,
    ): CloudTownUiState {
        val prev = state.currentWeather
        val rainbowTriggered = prev == WeatherType.RAIN && weather == WeatherType.SUNNY
        val nextRainbow = if (state.isCelebration) {
            rainbowTriggered || (state.showPostRainRainbow && weather == WeatherType.SUNNY)
        } else {
            rainbowTriggered
        }
        val nextBloom = when {
            weather == WeatherType.RAIN -> true
            state.isCelebration -> true
            else -> state.isFlowerbedBlooming
        }
        val nextBounce = if (forceCloudBounce || weather == WeatherType.RAIN) {
            state.cloudBounceTick + 1
        } else {
            state.cloudBounceTick
        }
        val phase = DayPhase.fromTimeOfDay(state.timeOfDay)
        val (headline, steps) = buildCausalChain(
            weather = weather,
            dayPhase = phase,
            rainbowTriggered = nextRainbow,
            celebrationJustReached = false,
            overFlowerbed = overFlowerbedRain,
        )
        val baseNote = buildWeatherNote(weather, nextRainbow, overFlowerbedRain)
        val moodTag = moodTagForWeather(weather, state.isCelebration)
        val activeWish = state.currentWish

        // 1. 心愿命中 -> 点亮印章、解锁装饰、触发抬头回望并自动弹开手账明信片
        if (activeWish != null && !state.isCelebration && weather == activeWish.requiredWeather) {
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
                buildCausalChain(weather, phase, nextRainbow, celebrationJustReached = true, overFlowerbed = false)
            } else {
                headline to steps
            }

            val rainbowSuffix = if (nextRainbow) " 天空还架起了雨后彩虹！" else ""
            val message = if (reachedCelebration) {
                "五枚印章集齐！解锁「${activeWish.decoration.displayName}」，居民围圈跃舞并抬头向你挥手！"
            } else {
                "心愿达成！「${activeWish.stampName}」点亮，新增${activeWish.decoration.displayName}，居民抬头向你挥手。$rainbowSuffix"
            }

            return state.copy(
                currentWeather = weather,
                previousWeather = prev,
                showPostRainRainbow = nextRainbow,
                isFlowerbedBlooming = nextBloom,
                currentWishIndex = nextIndex,
                unlockedStamps = nextStamps,
                unlockedDecorations = nextDecorations,
                isCelebration = reachedCelebration,
                cloudBounceTick = nextBounce,
                wishCompleteTick = state.wishCompleteTick + 1,
                residentLookUpTick = state.residentLookUpTick + 1,
                postcardPopupTick = state.postcardPopupTick + 1,
                atlasHighlightTick = state.atlasHighlightTick + 1,
                showAtlasWindow = true,
                gentleInterventionCount = 0,
                postcards = nextPostcards,
                selectedPostcardIndex = nextPostcards.lastIndex,
                residentMoodTag = if (reachedCelebration) "庆典欢舞" else "抬头挥手",
                causalHeadline = finalCausal.first,
                causalSteps = finalCausal.second,
                feedbackMessage = if (customPrefix != null) "$customPrefix $message" else message,
                residentNote = baseNote,
            )
        }

        // 2. 连续温和干预累计（庆典后或自由拨动 3 次温和变化同样触发破壁回望与心情明信片）
        val nextIntervention = if (countAsIntervention && prev != weather) state.gentleInterventionCount + 1 else state.gentleInterventionCount
        val triggeredInterventionCard = countAsIntervention && prev != weather && nextIntervention >= 3

        val updatedPostcards = if (triggeredInterventionCard) {
            state.postcards + CloudPostcard(
                id = state.postcards.size + 1,
                title = "温柔天象来信",
                weather = weather,
                weatherBadge = "${phase.displayName} · ${weather.displayName}",
                message = "谢谢你反复温柔照看这座浮空小岛，居民们停步抬头望向你所在的方向，送出一张此刻心情明信片。",
                reasonLabel = "连续温和照拂触发",
            )
        } else {
            state.postcards
        }

        val finalMessage = when {
            triggeredInterventionCard ->
                (customPrefix ?: "切至「${weather.displayName}」") + " 居民感受到了你的连续照拂，停步抬头向你挥手并寄出明信片！"
            activeWish == null || state.isCelebration ->
                customPrefix ?: "小镇处于庆典中，已同步「${weather.displayName}」与居民动态。"
            customPrefix != null ->
                "$customPrefix 当前${activeWish.title}，好像更需要「${activeWish.requiredWeather.displayName}」哦~"
            else ->
                "现在${activeWish.title}，好像更需要「${activeWish.requiredWeather.displayName}」哦，再试试看~"
        }

        return state.copy(
            currentWeather = weather,
            previousWeather = prev,
            showPostRainRainbow = nextRainbow,
            isFlowerbedBlooming = nextBloom,
            cloudBounceTick = nextBounce,
            gentleInterventionCount = if (triggeredInterventionCard) 0 else nextIntervention,
            residentLookUpTick = if (triggeredInterventionCard) state.residentLookUpTick + 1 else state.residentLookUpTick,
            postcardPopupTick = if (triggeredInterventionCard) state.postcardPopupTick + 1 else state.postcardPopupTick,
            atlasHighlightTick = if (triggeredInterventionCard) state.atlasHighlightTick + 1 else state.atlasHighlightTick,
            showAtlasWindow = if (triggeredInterventionCard) true else state.showAtlasWindow,
            postcards = updatedPostcards,
            selectedPostcardIndex = if (triggeredInterventionCard) updatedPostcards.lastIndex else state.selectedPostcardIndex,
            residentMoodTag = if (triggeredInterventionCard) "抬头挥手" else moodTag,
            causalHeadline = headline,
            causalSteps = steps,
            feedbackMessage = finalMessage,
            residentNote = baseNote,
        )
    }

    private fun moodTagForWeather(weather: WeatherType, isCelebration: Boolean): String {
        if (isCelebration) return "庆典欢舞"
        return when (weather) {
            WeatherType.SUNNY -> "广场散步"
            WeatherType.RAIN -> "抱头避雨"
            WeatherType.SNOW -> "跃雪欢呼"
            WeatherType.WIND -> "迎风仰望"
            WeatherType.NIGHT -> "灯旁静憩"
        }
    }

    private fun buildCausalChain(
        weather: WeatherType,
        dayPhase: DayPhase,
        rainbowTriggered: Boolean,
        celebrationJustReached: Boolean,
        overFlowerbed: Boolean,
    ): Pair<String, List<String>> {
        if (celebrationJustReached) {
            return "小镇庆典 · 破壁回望" to listOf("五印章集齐", "居民围圈跃舞", "抬头望向你挥手", "手账存明信片")
        }
        if (weather == WeatherType.SUNNY && rainbowTriggered) {
            return "放晴因果链 · 雨歇虹现" to listOf("移云水洼散开", "居民回长椅", "风车活力转", "雨后彩虹架起")
        }
        return when (weather) {
            WeatherType.SUNNY -> "晴朗${dayPhase.displayName} · 广场生机" to listOf("日光铺洒", "长椅与花坛", "居民广场漫步", "微风推风车")
            WeatherType.RAIN -> if (overFlowerbed) {
                "落雨因果链 · 花圃绽放" to listOf("云朵降雨", "花朵喝饱绽放", "居民抱头避屋檐", "面包屋亮灯")
            } else {
                "落雨因果链 · 温暖避雨" to listOf("云朵降雨", "花圃绽放", "居民抱头避屋檐", "面包屋提前亮灯")
            }
            WeatherType.SNOW -> "初雪因果链 · 暖冬陪伴" to listOf("雪花落满屋顶", "草坪覆白毯", "路灯暖光守候", "居民跃雪欢呼")
            WeatherType.WIND -> "清风因果链 · 风车轻歌" to listOf("清风拂过小岛", "花叶横向飞扬", "风车加速欢转", "风声贴风车扩散")
            WeatherType.NIGHT -> "入夜因果链 · 温柔守候" to listOf("色温滑入深蓝", "街灯窗灯逐亮", "萤火虫浮现", "居民灯旁静憩")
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
                message = "星灯和月光把广场照得暖融融，小人们停下舞步抬头看向你的方向挥手：谢谢你的每一次温柔照拂。",
                reasonLabel = "集齐五枚天气印章",
            )
        }
        val (title, text) = when (wish) {
            TownWish.WISH_1_TREE_THIRST ->
                "第一场雨的来信" to "大树和干枯花圃喝饱了雨水绽放，躲在面包屋屋檐下的居民正透过暖窗抬头向你道谢。"
            TownWish.WISH_2_DRY_QUILT ->
                (if (rainbowTriggered) "雨后彩虹来信" else "暖阳晒被来信") to
                    "水洼散开，居民回到广场长椅旁活动，风车活力转动，天边还留着一道温柔彩虹。"
            TownWish.WISH_3_WINDMILL_SPIN ->
                "山坡清风的来信" to "叶片飞快旋转，清风伴随风铃声阵阵扩散，听着风声心里也跟着松快下来。"
            TownWish.WISH_4_KIDS_SNOW ->
                "初雪屋顶的来信" to "整座小岛盖上白雪绒毯，戴草帽与毛线帽的孩子们围着雪人跃起欢呼，仰头朝你招手。"
            TownWish.WISH_5_NIGHT_LIGHTS ->
                "星夜守候的来信" to "街灯与窗灯依次亮起，萤火虫落在池塘边，居民在暖灯旁安静休憩，祝你今晚好梦。"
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

    private fun buildWeatherNote(
        weather: WeatherType,
        rainbowTriggered: Boolean,
        overFlowerbedRain: Boolean,
    ): String {
        if (rainbowTriggered) {
            return "水洼与云雾慢慢散开，居民回到广场长椅，风车更有活力，天边挂起雨后彩虹。"
        }
        if (weather == WeatherType.RAIN && overFlowerbedRain) {
            return "雨云停在花圃上方落下细雨，干枯花丛绽放，广场居民抱头跑向面包屋屋檐避雨。"
        }
        return when (weather) {
            WeatherType.SUNNY -> "暖阳照在广场与原木长椅上，穿着草帽、贝雷帽的居民散步聊天。"
            WeatherType.RAIN -> "云朵落雨滋润花圃，居民抱头快步躲到屋檐下，面包屋提前亮起暖灯。"
            WeatherType.SNOW -> "白雪覆盖屋顶与草坪，路灯暖黄点亮，居民们在广场高高跳起戏雪。"
            WeatherType.WIND -> "树叶随风横向飘飞，风车加速旋转，风声贴着风车吹散。"
            WeatherType.NIGHT -> "夜色滑入深蓝，路灯窗灯逐一亮起，萤火虫浮出，居民聚在灯旁休憩。"
        }
    }
}
