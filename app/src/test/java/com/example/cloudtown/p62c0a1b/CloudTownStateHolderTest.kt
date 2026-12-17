package com.example.cloudtown.p62c0a1b

import com.example.cloudtown.p62c0a1b.state.AudioTrack
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.example.cloudtown.p62c0a1b.state.FocusPreset
import com.example.cloudtown.p62c0a1b.state.TownDecoration
import com.example.cloudtown.p62c0a1b.state.TownInteractable
import com.example.cloudtown.p62c0a1b.state.TownWish
import com.example.cloudtown.p62c0a1b.state.WeatherType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudTownStateHolderTest {

    @Test
    fun initialStateMatchesSpecification() {
        val holder = CloudTownStateHolder()
        val s = holder.uiState.value

        assertEquals(WeatherType.SUNNY, s.currentWeather)
        assertEquals(0, s.completedWishCount)
        assertEquals(TownWish.WISH_1_TREE_THIRST, s.currentWish)
        assertTrue(s.unlockedStamps.isEmpty())
        assertTrue(s.unlockedDecorations.isEmpty())
        assertFalse(s.isCelebration)
        assertTrue(s.isAmbienceEnabled)
        assertTrue(s.showWeatherWindow)
        assertTrue(s.showAtlasWindow)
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
    }

    @Test
    fun fullFiveWishLoopUnlocksAllStampsCelebratesAndRestarts() {
        val holder = CloudTownStateHolder()

        // 1. 大树口渴 -> 下雨
        holder.selectWeather(WeatherType.RAIN)
        assertEquals(1, holder.uiState.value.completedWishCount)
        assertTrue(TownDecoration.FLOWERBED in holder.uiState.value.unlockedDecorations)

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
        assertTrue(TownDecoration.STAR_LIGHTS in celeb.unlockedDecorations)

        // 重新开始恢复初始状态
        holder.restartTown()
        val reset = holder.uiState.value
        assertEquals(WeatherType.SUNNY, reset.currentWeather)
        assertEquals(0, reset.completedWishCount)
        assertFalse(reset.isCelebration)
        assertTrue(reset.unlockedStamps.isEmpty())
        assertTrue(reset.unlockedDecorations.isEmpty())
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
        holder.setAtlasWindowVisible(false)

        val updated = holder.uiState.value
        assertFalse(updated.isAmbienceEnabled)
        assertFalse(updated.showWeatherWindow)
        assertFalse(updated.showAtlasWindow)
    }

    @Test
    fun cloudTapAndCelestialSyncCausalChainAndPostcardHighlights() {
        val holder = CloudTownStateHolder()
        // 点云从晴天切到下雨，完成心愿 1 并触发落雨因果链与明信片 + 抬头挥手
        holder.onTapCloud()
        val rain = holder.uiState.value
        assertEquals(WeatherType.RAIN, rain.currentWeather)
        assertEquals(1, rain.completedWishCount)
        assertEquals(listOf("云朵降雨", "花圃绽放", "居民躲避屋檐", "面包屋点灯"), rain.causalSteps)
        assertEquals(1, rain.postcards.size)
        assertEquals(1, rain.residentLookUpTick)

        // 点天际日月直接切换夜晚/白天
        holder.onTapObject(TownInteractable.CELESTIAL)
        val night = holder.uiState.value
        assertEquals(WeatherType.NIGHT, night.currentWeather)
        assertTrue(night.causalSteps.contains("萤火虫浮现"))

        holder.onTapObject(TownInteractable.CELESTIAL)
        assertEquals(WeatherType.SUNNY, holder.uiState.value.currentWeather)
    }

    @Test
    fun focusTimerAndFourTrackVolumesWorkCleanly() {
        val holder = CloudTownStateHolder()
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
        assertTrue(afterFocus.currentPostcard?.title?.contains("专注寄语") == true)

        // 4 轨独立音量循环调节（默认 0.70 -> 1.00 -> 0.00 -> 0.35）
        holder.cycleTrackVolume(AudioTrack.RAIN)
        assertEquals(1.0f, holder.uiState.value.audioVolumes.rain, 0.01f)
        holder.cycleTrackVolume(AudioTrack.RAIN)
        assertEquals(0.0f, holder.uiState.value.audioVolumes.rain, 0.01f)
        holder.cycleTrackVolume(AudioTrack.RAIN)
        assertEquals(0.35f, holder.uiState.value.audioVolumes.rain, 0.01f)
    }
}
