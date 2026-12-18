package com.example.cloudtown.p62c0a1b.platform

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.cloudtown.p62c0a1b.spatial.PERMISSION_SPATIAL_DATA
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

private const val REQ_CODE_SPATIAL_DATA = 6201

class LaunchActivity : SpatialLaunchActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            if (ContextCompat.checkSelfPermission(this, PERMISSION_SPATIAL_DATA) != PackageManager.PERMISSION_GRANTED) {
                Log.i("CloudTownLaunch", "Requesting $PERMISSION_SPATIAL_DATA for MR PlaneTrackingManager")
                ActivityCompat.requestPermissions(this, arrayOf(PERMISSION_SPATIAL_DATA), REQ_CODE_SPATIAL_DATA)
            } else {
                Log.i("CloudTownLaunch", "$PERMISSION_SPATIAL_DATA already granted")
            }
        }.onFailure {
            Log.w("CloudTownLaunch", "Permission request skipped cleanly: ${it.message}")
        }
    }
}
