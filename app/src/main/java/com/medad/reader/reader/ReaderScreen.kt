package com.medad.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medad.reader.R
import com.medad.reader.data.AppSettings
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val ZOOM_STEP = 0.25f
private const val ZOOM_MIN = 1f
private const val ZOOM_MAX = 3f

@Composable
fun ReaderScreen(vm: ReaderViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val invertMode by vm.invertMode.collectAsStateWithLifecycle()
    val invert = if (invertMode == -1) settings.invertByDefault else invertMode == 1

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    when (val s = state) {
        ReaderState.Loading -> CenteredMessage(onBack) {
            CircularProgressIndicator()
            Text(
                stringResource(R.string.reader_loading),
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        is ReaderState.Error -> CenteredMessage(onBack) {
            Text(s.message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            TextButton(onClick = onBack, modifier = Modifier.padding(top = 12.dp)) {
                Text(stringResource(R.string.reader_back))
            }
        }
        is ReaderState.Pdf -> ReaderBody(
            title = s.doc.name,
            total = s.session.pageCount,
            initialPosition = s.doc.lastPosition,
            isPdf = true,
            invert = invert,
            settings = settings,
            vm = vm,
            onBack = onBack,
        ) { listState, zoom ->
            PdfPages(s.session, listState, zoom, invert)
        }
        is ReaderState.Text -> ReaderBody(
            title = s.doc.name,
            total = s.paragraphs.size,
            initialPosition = s.doc.lastPosition,
            isPdf = false,
            invert = invert,
            settings = settings,
            vm = vm,
            onBack = onBack,
        ) { listState, _ ->
            TextPages(s.paragraphs, listState, settings.textSize, invert)
        }
    }
}

@Composable
private fun CenteredMessage(onBack: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding().align(Alignment.TopStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
        }
        Column(
            Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun ReaderBody(
    title: String,
    total: Int,
    initialPosition: Int,
    isPdf: Boolean,
    invert: Boolean,
    settings: AppSettings,
    vm: ReaderViewModel,
    onBack: () -> Unit,
    content: @Composable (LazyListState, Float) -> Unit,
) {
    val lastIndex = (total - 1).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPosition.coerceIn(0, lastIndex))
    var controlsVisible by remember { mutableStateOf(true) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var showGoTo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val current by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    LaunchedEffect(listState, total) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .debounce(500)
            .collect { vm.saveProgress(it, total) }
    }
    DisposableEffect(listState, total) {
        onDispose { vm.saveProgress(listState.firstVisibleItemIndex, total) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (invert) Color.Black else Color(0xFF8A8A8A))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    // Only the central part of the screen toggles the controls.
                    if (offset.y > size.height * 0.2f && offset.y < size.height * 0.8f) {
                        controlsVisible = !controlsVisible
                    }
                }
            },
    ) {
        content(listState, zoom)

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(tonalElevation = 3.dp, shadowElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = { vm.toggleInvert(invert) }) {
                        Icon(
                            Icons.Outlined.InvertColors,
                            contentDescription = stringResource(R.string.cd_invert),
                            tint = if (invert) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(tonalElevation = 3.dp, shadowElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { showGoTo = true }) {
                        Text(
                            stringResource(R.string.reader_position, current + 1, total),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Box(Modifier.weight(1f))
                    if (isPdf) {
                        IconButton(onClick = { zoom = (zoom - ZOOM_STEP).coerceAtLeast(ZOOM_MIN) }, enabled = zoom > ZOOM_MIN) {
                            Icon(Icons.Outlined.ZoomOut, contentDescription = stringResource(R.string.cd_zoom_out))
                        }
                        IconButton(onClick = { zoom = (zoom + ZOOM_STEP).coerceAtMost(ZOOM_MAX) }, enabled = zoom < ZOOM_MAX) {
                            Icon(Icons.Outlined.ZoomIn, contentDescription = stringResource(R.string.cd_zoom_in))
                        }
                    } else {
                        IconButton(
                            onClick = { vm.setTextSize(settings.textSize - 2) },
                            enabled = settings.textSize > AppSettings.MIN_TEXT_SIZE,
                        ) {
                            Icon(Icons.Outlined.TextDecrease, contentDescription = stringResource(R.string.cd_text_smaller))
                        }
                        IconButton(
                            onClick = { vm.setTextSize(settings.textSize + 2) },
                            enabled = settings.textSize < AppSettings.MAX_TEXT_SIZE,
                        ) {
                            Icon(Icons.Outlined.TextIncrease, contentDescription = stringResource(R.string.cd_text_bigger))
                        }
                    }
                }
            }
        }
    }

    if (showGoTo) {
        GoToDialog(
            total = total,
            onDismiss = { showGoTo = false },
            onGo = { page ->
                showGoTo = false
                scope.launch { listState.scrollToItem((page - 1).coerceIn(0, lastIndex)) }
            },
        )
    }
}

@Composable
private fun GoToDialog(total: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var input by remember { mutableStateOf("") }
    val number = input.toIntOrNull()
    val valid = number != null && number in 1..total
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_goto_title)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { value -> input = value.filter { it.isDigit() }.take(7) },
                singleLine = true,
                isError = input.isNotEmpty() && !valid,
                label = { Text(stringResource(R.string.reader_goto_label, total)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onGo(number!!) }, enabled = valid) {
                Text(stringResource(R.string.reader_goto_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
