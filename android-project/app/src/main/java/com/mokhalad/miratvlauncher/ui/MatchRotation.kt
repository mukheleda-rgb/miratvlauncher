package com.mokhalad.miratvlauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import coil.compose.SubcomposeAsyncImage
import com.mokhalad.miratvlauncher.data.Fixture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

internal const val MATCH_ROTATION_MILLIS = 10_000L

/** Cycle through every confirmed fixture, without fetching data on each tick. */
internal fun matchRotation(count: Int): Flow<Int> = flow {
    if (count <= 0) return@flow
    var index = 0
    emit(index)
    if (count == 1) return@flow
    while (true) {
        delay(MATCH_ROTATION_MILLIS)
        index = (index + 1) % count
        emit(index)
    }
}

@Composable
internal fun rotatingMatchIndex(fixtures: List<Fixture>): Int {
    var index by remember(fixtures) { mutableIntStateOf(0) }
    LaunchedEffect(fixtures) {
        matchRotation(fixtures.size).collect { index = it }
    }
    return index
}

/** Real provider logo, or a neutral football icon if absent/unavailable. */
@Composable
internal fun MatchTeamBadge(url: String, name: String, tint: Color, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (url.startsWith("https://")) {
            SubcomposeAsyncImage(
                model = url, contentDescription = name,
                modifier = Modifier.size(size),
                loading = { Icon(Icons.Default.SportsSoccer, name, tint = tint, modifier = Modifier.size(size)) },
                error = { Icon(Icons.Default.SportsSoccer, name, tint = tint, modifier = Modifier.size(size)) }
            )
        } else {
            Icon(Icons.Default.SportsSoccer, name, tint = tint, modifier = Modifier.size(size))
        }
    }
}
