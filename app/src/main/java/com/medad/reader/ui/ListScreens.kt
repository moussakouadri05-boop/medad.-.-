package com.medad.reader.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medad.reader.R

@Composable
fun FavoritesScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val docs by vm.favorites.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenTitle(R.string.nav_favorites)
        DocumentsContent(
            docs = docs,
            grid = settings.gridView,
            emptyTitle = R.string.empty_favorites_title,
            emptyHint = R.string.empty_favorites_hint,
            actions = rememberDocActions(vm, onOpen),
        )
    }
}

@Composable
fun RecentScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val docs by vm.recents.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenTitle(R.string.nav_recent)
        DocumentsContent(
            docs = docs,
            grid = settings.gridView,
            emptyTitle = R.string.empty_recent_title,
            emptyHint = R.string.empty_recent_hint,
            actions = rememberDocActions(vm, onOpen),
        )
    }
}

@Composable
fun ScreenTitle(titleRes: Int) {
    Text(
        stringResource(titleRes),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
    )
}
