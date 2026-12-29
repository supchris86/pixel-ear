/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.protocol.EarState

enum class Page { HOME, SOUND, CONTROLS, FIND, FIT, CONNECTION, ABOUT }

/** The whole app: one screen at a time, with Back going home. */
@Composable
fun PixelEarApp(start: Page = Page.HOME, requestPermission: () -> Unit) {
    val state by Ear.state.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(start) }
    BackHandler(page != Page.HOME) { page = Page.HOME }
    AnimatedContent(page, transitionSpec = {
        val forward = targetState != Page.HOME
        (slideInHorizontally(tween(320)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(220))) togetherWith
            (slideOutHorizontally(tween(320)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(160)))
    }, label = "page") { p ->
        when (p) {
            Page.HOME -> HomeScreen(state, open = { page = it }, requestPermission = requestPermission)
            Page.SOUND -> SoundScreen(state) { page = Page.HOME }
            Page.CONTROLS -> ControlsScreen(state) { page = Page.HOME }
            Page.FIND -> FindScreen(state) { page = Page.HOME }
            Page.FIT -> FitScreen(state) { page = Page.HOME }
            Page.CONNECTION -> ConnectionScreen(state) { page = Page.HOME }
            Page.ABOUT -> AboutScreen(state) { page = Page.HOME }
        }
    }
    // A shared EQ (scanned code or tapped link): offer to add it, then show it in Sound.
    SharedEqPrompt(state) { if (state.model?.customEq == true) page = Page.SOUND }
}

/** A detail page: large title that collapses, Back, and a list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailPage(title: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(title = { Text(title) }, scrollBehavior = scroll,
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer))
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

fun openBluetoothSettings(context: android.content.Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** "Not connected" text for a feature row. */
fun EarState.offline(text: String) = if (connected) text else "Connect your earbuds to change this"

@Composable
fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))

@Composable
fun Spaced(content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
