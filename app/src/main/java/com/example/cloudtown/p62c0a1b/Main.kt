package com.example.cloudtown.p62c0a1b

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cloudtown.p62c0a1b.spatial.CloudTownBackdropStage
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.example.cloudtown.p62c0a1b.state.SharedPrefsCloudTownStorage
import com.example.cloudtown.p62c0a1b.ui.CloudTownExperience
import com.example.cloudtown.p62c0a1b.ui.SeasonAtlasWindow
import com.example.cloudtown.p62c0a1b.ui.WeatherControlWindow
import com.example.cloudtown.p62c0a1b.ui.WishCenterWindow
import com.example.cloudtown.p62c0a1b.ui.rememberCloudTownPalette
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.resize.ContainerResizeType

const val CLOUD_TOWN_STAGE_ID = "CLOUD_TOWN_SKY_STAGE"
const val CLOUD_TOWN_WEATHER_WIN_ID = "CLOUD_TOWN_WEATHER_WIN"
const val CLOUD_TOWN_CAUSAL_WIN_ID = "CLOUD_TOWN_CAUSAL_WIN"
const val CLOUD_TOWN_ATLAS_WIN_ID = "CLOUD_TOWN_ATLAS_WIN"

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        val sharedStateHolder = CloudTownStateHolder(
            storage = SharedPrefsCloudTownStorage(context),
        )

        DefaultWindowContainer {
            PicoTheme {
                CloudTownExperience(stateHolder = sharedStateHolder)
            }
        }

        // 独立可系统拖拽摆放/钉墙的「气象与氛围控制台」WindowContainer
        WindowContainer(
            id = CLOUD_TOWN_WEATHER_WIN_ID,
            form = Form.Planar,
            resizeType = ContainerResizeType.ContentMinSize,
            defaultSize = WindowContainerSize(width = 276.dp, height = 528.dp),
            enableMaterialBackground = false,
        ) {
            PicoTheme {
                val uiState by sharedStateHolder.uiState.collectAsState()
                val palette = rememberCloudTownPalette(
                    weather = uiState.currentWeather,
                    dayPhase = uiState.dayPhase,
                    isCelebration = uiState.isCelebration,
                )
                val navigator = LocalSpatialNavigator.current
                Box(modifier = Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                    WeatherControlWindow(
                        uiState = uiState,
                        palette = palette,
                        onSelectWeather = sharedStateHolder::selectWeather,
                        onToggleAmbience = sharedStateHolder::setAmbienceEnabled,
                        onSetTrackVolume = sharedStateHolder::setTrackVolume,
                        onSelectFocusPreset = sharedStateHolder::selectFocusPreset,
                        onToggleFocusTimer = sharedStateHolder::toggleFocusTimer,
                        onCollapse = { navigator.closeWindowContainer() },
                        isDetached = true,
                    )
                }
            }
        }

        // 独立可系统拖拽摆放/钉墙的「因果观测台」WindowContainer
        WindowContainer(
            id = CLOUD_TOWN_CAUSAL_WIN_ID,
            form = Form.Planar,
            resizeType = ContainerResizeType.ContentMinSize,
            defaultSize = WindowContainerSize(width = 540.dp, height = 186.dp),
            enableMaterialBackground = false,
        ) {
            PicoTheme {
                val uiState by sharedStateHolder.uiState.collectAsState()
                val palette = rememberCloudTownPalette(
                    weather = uiState.currentWeather,
                    dayPhase = uiState.dayPhase,
                    isCelebration = uiState.isCelebration,
                )
                val navigator = LocalSpatialNavigator.current
                Box(modifier = Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                    WishCenterWindow(
                        uiState = uiState,
                        palette = palette,
                        onToggleWeatherWindow = sharedStateHolder::setWeatherWindowVisible,
                        onToggleAtlasWindow = sharedStateHolder::setAtlasWindowVisible,
                        onCollapse = { navigator.closeWindowContainer() },
                        isDetached = true,
                        modifier = Modifier.width(528.dp).height(174.dp),
                    )
                }
            }
        }

        // 独立可系统拖拽摆放/钉墙的「云端手账 / 愿望信箱」WindowContainer
        WindowContainer(
            id = CLOUD_TOWN_ATLAS_WIN_ID,
            form = Form.Planar,
            resizeType = ContainerResizeType.ContentMinSize,
            defaultSize = WindowContainerSize(width = 296.dp, height = 528.dp),
            enableMaterialBackground = false,
        ) {
            PicoTheme {
                val uiState by sharedStateHolder.uiState.collectAsState()
                val palette = rememberCloudTownPalette(
                    weather = uiState.currentWeather,
                    dayPhase = uiState.dayPhase,
                    isCelebration = uiState.isCelebration,
                )
                val navigator = LocalSpatialNavigator.current
                Box(modifier = Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                    SeasonAtlasWindow(
                        uiState = uiState,
                        palette = palette,
                        onSelectPostcard = sharedStateHolder::selectPostcard,
                        onRestart = sharedStateHolder::restartTown,
                        onCollapse = { navigator.closeWindowContainer() },
                        isDetached = true,
                    )
                }
            }
        }

        Stage(id = CLOUD_TOWN_STAGE_ID) {
            PicoTheme {
                CloudTownBackdropStage(stateHolder = sharedStateHolder)
            }
        }
    }
