package com.example.cloudtown.p62c0a1b

import com.example.cloudtown.p62c0a1b.state.AudioTrack
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.example.cloudtown.p62c0a1b.state.DayPhase
import com.example.cloudtown.p62c0a1b.state.FocusPreset
import com.example.cloudtown.p62c0a1b.state.InMemoryCloudTownStorage
import com.example.cloudtown.p62c0a1b.state.TownDecoration
import com.example.cloudtown.p62c0a1b.state.TownInteractable
import com.example.cloudtown.p62c0a1b.state.TownWish
import com.example.cloudtown.p62c0a1b.state.WeatherType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudTownStateHolderTest {

    @Test
    fun initialStateMatchesRestrainedLaunchSpec() {
        val holder = CloudTownStateHolder()
        val s = holder.uiState.value

        assertEquals(WeatherType.SUNNY, s.currentWeather)
        assertEquals(DayPhase.NOON, s.dayPhase)
        assertEquals(0, s.completedWishCount)
        assertEquals(TownWish.WISH_1_TREE_THIRST, s.currentWish)
        assertTrue(s.unlockedStamps.isEmpty())
        assertTrue(s.unlockedDecorations.isEmpty())
        assertFalse(s.isCelebration)
        assertTrue(s.isAmbienceEnabled)
        assertTrue(s.showWeatherWindow)
        assertFalse(s.showCausalWindow)
        assertFalse(s.showAtlasWindow)
        assertTrue(s.onboardingActive)
        assertFalse(s.hasInteractedWeather)
        assertEquals(0.40f, s.audioVolumes.rain, 0.001f)
        assertEquals(0.40f, s.audioVolumes.wind, 0.001f)
        assertEquals(0.40f, s.audioVolumes.crickets, 0.001f)
        assertEquals(0.40f, s.audioVolumes.music, 0.001f)
    }

    @Test
    fun wrongWeatherGivesGentleHintWithoutPenalty() {
        val holder = CloudTownStateHolder()
        holder.selectWeather(WeatherType.SNOW)
        val s = holder.uiState.value

        assertEquals(WeatherType.SNOW, s.currentWeather)
        assertEquals(0, s.completedWishCount)
        assertEquals(TownWish.WISH_1_TREE_THIRST, s.currentWish)
        assertTrue(s.feedbackMessage.contains("下雨"))
        assertFalse(s.isCelebration)
        assertFalse(s.onboardingActive)
        assertTrue(s.hasInteractedWeather)
    }

    @Test
    fun fullFiveWishLoopUnlocksAllStampsCelebratesAndRestartsWithPersistenceReset() {
        val storage = InMemoryCloudTownStorage()
        val holder = CloudTownStateHolder(storage)

        // 1. 大树口渴 -> 下雨
        holder.selectWeather(WeatherType.RAIN)
        assertEquals(1, holder.uiState.value.completedWishCount)
        assertTrue(TownDecoration.FLOWERBED in holder.uiState.value.unlockedDecorations)
        assertTrue(holder.uiState.value.isFlowerbedBlooming)
        assertTrue(holder.uiState.value.showAtlasWindow)

        // 2. 居民想晒被子 -> 晴天（雨后切晴触发彩虹）
        holder.selectWeather(WeatherType.SUNNY)
        assertEquals(2, holder.uiState.value.completedWishCount)
        assertTrue(holder.uiState.value.showPostRainRainbow)
        assertTrue(TownDecoration.RAINBOW_BRIDGE in holder.uiState.value.unlockedDecorations)

        // 3. 风车想转动 -> 刮风
        holder.selectWeather(WeatherType.WIND)
        assertEquals(3, holder.uiState.value.completedWishCount)
        assertFalse(holder.uiState.value.showPostRainRainbow)
        assertTrue(TownDecoration.WINDCHIME in holder.uiState.value.unlockedDecorations)

        // 4. 孩子想看雪 -> 下雪
        holder.selectWeather(WeatherType.SNOW)
        assertEquals(4, holder.uiState.value.completedWishCount)
        assertTrue(TownDecoration.SNOWMAN in holder.uiState.value.unlockedDecorations)

        // 5. 夜里需要灯光 -> 夜晚（进入庆典状态）
        holder.selectWeather(WeatherType.NIGHT)
        val celeb = holder.uiState.value
        assertEquals(5, celeb.completedWishCount)
        assertTrue(celeb.isCelebration)
        assertNull(celeb.currentWish)
        assertEquals(5, celeb.unlockedStamps.size)
        assertEquals(5, celeb.unlockedDecorations.size)
        assertEquals(5, celeb.postcards.size)
        assertTrue(TownDecoration.STAR_LIGHTS in celeb.unlockedDecorations)

        // 模拟冷重启恢复本地持久存档
        val coldRestarted = CloudTownStateHolder(storage)
        assertTrue(coldRestarted.uiState.value.isCelebration)
        assertEquals(5, coldRestarted.uiState.value.postcards.size)
        assertEquals(5, coldRestarted.uiState.value.completedWishCount)

        // 一键重置清空内存与持久化存档
        coldRestarted.restartTown()
        val reset = coldRestarted.uiState.value
        assertEquals(WeatherType.SUNNY, reset.currentWeather)
        assertEquals(0, reset.completedWishCount)
        assertFalse(reset.isCelebration)
        assertTrue(reset.unlockedStamps.isEmpty())
        assertTrue(reset.unlockedDecorations.isEmpty())
        assertTrue(reset.postcards.isEmpty())
        assertNull(storage.load())
    }

    @Test
    fun cloudDragSunScrubWindmillSwipeAndHmdProximitySync() {
        val storage = InMemoryCloudTownStorage()
        val holder = CloudTownStateHolder(storage)

        // 1. 触发局部落雨与花圃绽放并完成心愿 1
        holder.onCloudDragged(offsetX = -0.16f, offsetZ = 0.05f, overFlowerbed = true)
        val rainState = holder.uiState.value
        assertEquals(WeatherType.RAIN, rainState.currentWeather)
        assertTrue(rainState.isCloudOverFlowerbed)
        assertTrue(rainState.isFlowerbedBlooming)
        assertEquals(1, rainState.completedWishCount)

        // 2. 将乌云向右移开 -> 放晴并出现彩虹，完成心愿 2
        holder.onCloudDragged(offsetX = 0.20f, offsetZ = 0f, overFlowerbed = false)
        val sunnyState = holder.uiState.value
        assertEquals(WeatherType.SUNNY, sunnyState.currentWeather)
        assertTrue(sunnyState.showPostRainRainbow)
        assertEquals(2, sunnyState.completedWishCount)

        // 3. 调节太阳球体验晨曦/黄昏/静夜四段色温
        holder.onSunOrbScrubbed(0.12f)
        assertEquals(DayPhase.DAWN, holder.uiState.value.dayPhase)
        holder.onSunOrbScrubbed(0.70f)
        assertEquals(DayPhase.DUSK, holder.uiState.value.dayPhase)
        holder.onSunOrbScrubbed(0.88f)
        assertEquals(DayPhase.NIGHT, holder.uiState.value.dayPhase)
        assertEquals(WeatherType.NIGHT, holder.uiState.value.currentWeather)

        // 4. 点击风车与头显凑近关注
        holder.onWindmillSwiped(1.2f)
        assertEquals(1, holder.uiState.value.windmillBoostTick)
        holder.onHmdProximityChanged(distanceMeters = 0.55f, isLeanedIn = true)
        assertTrue(holder.uiState.value.isUserLeanedIn)
        assertEquals("近距张望", holder.uiState.value.residentMoodTag)
    }

    @Test
    fun threeGentleInterventionsTriggerLookBackAndPersistedPostcard() {
        val storage = InMemoryCloudTownStorage()
        val holder = CloudTownStateHolder(storage)

        // 在第1心愿需要 RAIN 时，先用 3 次非目标温和天象干预（WIND -> SNOW -> WIND）
        holder.selectWeather(WeatherType.WIND)
        holder.selectWeather(WeatherType.SNOW)
        holder.selectWeather(WeatherType.WIND)

        val s = holder.uiState.value
        assertEquals(1, s.residentLookUpTick)
        assertEquals(1, s.postcards.size)
        assertTrue(s.showAtlasWindow)
        assertNotNull(storage.load())
        assertEquals(1, storage.load()?.postcards?.size)
    }

    @Test
    fun focusTimerAndSlidersWorkAndPersist() {
        val storage = InMemoryCloudTownStorage()
        val holder = CloudTownStateHolder(storage)
        holder.selectFocusPreset(FocusPreset.DEMO_1M)
        assertEquals(60, holder.uiState.value.focusRemainingSeconds)

        holder.toggleFocusTimer()
        assertTrue(holder.uiState.value.focusRunning)

        repeat(60) { holder.tickFocusSecond() }
        val afterFocus = holder.uiState.value
        assertFalse(afterFocus.focusRunning)
        assertEquals(1, afterFocus.focusCompletedCount)
        assertEquals(1, afterFocus.focusCompleteTick)
        assertEquals(1, afterFocus.postcards.size)
        assertTrue(afterFocus.showAtlasWindow)
        assertTrue(afterFocus.currentPostcard?.title?.contains("专注寄语") == true)

        // 原生 Slider 连续音量调节与持久化
        holder.setTrackVolume(AudioTrack.RAIN, 0.42f, persistNow = true)
        assertEquals(0.42f, holder.uiState.value.audioVolumes.rain, 0.001f)
        val reloaded = CloudTownStateHolder(storage)
        assertEquals(0.42f, reloaded.uiState.value.audioVolumes.rain, 0.001f)
        assertEquals(1, reloaded.uiState.value.focusCompletedCount)
    }

    @Test
    fun interactiveObjectsAndWindowSwitchesUpdateSharedState() {
        val holder = CloudTownStateHolder()
        holder.onTapCloud()
        holder.onTapObject(TownInteractable.TREE)
        holder.onTapObject(TownInteractable.HOUSE)
        holder.onTapObject(TownInteractable.WINDMILL)
        holder.onTapObject(TownInteractable.STREETLAMP)

        val s = holder.uiState.value
        assertEquals(1, s.cloudBounceTick)
        assertEquals(1, s.treeBounceTick)
        assertEquals(1, s.houseBounceTick)
        assertEquals(1, s.windmillBoostTick)
        assertEquals(1, s.lampTwinkleTick)

        holder.setAmbienceEnabled(false)
        holder.setWeatherWindowVisible(false)
        holder.setCausalWindowVisible(true)
        holder.setAtlasWindowVisible(true)

        val updated = holder.uiState.value
        assertFalse(updated.isAmbienceEnabled)
        assertFalse(updated.showWeatherWindow)
        assertTrue(updated.showCausalWindow)
        assertTrue(updated.showAtlasWindow)
    }
}
