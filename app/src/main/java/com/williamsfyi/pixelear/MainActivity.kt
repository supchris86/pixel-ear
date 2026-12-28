/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import android.Manifest
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.williamsfyi.pixelear.ui.PixelEarApp
import com.williamsfyi.pixelear.ui.PixelEarTheme

class PixelEarApplication : Application() {
    override fun onCreate() { super.onCreate(); Ear.init(this) }
}

class MainActivity : ComponentActivity() {
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Ear.retry() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra("demo", false) == true) Ear.demo()
        setContent { PixelEarTheme { PixelEarApp(requestPermission = { permission.launch(Manifest.permission.BLUETOOTH_CONNECT) }) } }
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    override fun onStart() { super.onStart(); Ear.hold() }
    override fun onStop() { super.onStop(); Ear.release() }
}
