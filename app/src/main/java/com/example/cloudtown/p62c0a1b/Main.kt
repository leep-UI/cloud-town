package com.example.cloudtown.p62c0a1b

import com.example.cloudtown.p62c0a1b.spatial.CloudTownBackdropStage
import com.example.cloudtown.p62c0a1b.state.CloudTownStateHolder
import com.example.cloudtown.p62c0a1b.ui.CloudTownExperience
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage

const val CLOUD_TOWN_STAGE_ID = "CLOUD_TOWN_SKY_STAGE"

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        val sharedStateHolder = CloudTownStateHolder()

        DefaultWindowContainer {
            PicoTheme {
                CloudTownExperience(stateHolder = sharedStateHolder)
            }
        }

        Stage(id = CLOUD_TOWN_STAGE_ID) {
            PicoTheme {
                CloudTownBackdropStage(stateHolder = sharedStateHolder)
            }
        }
    }
