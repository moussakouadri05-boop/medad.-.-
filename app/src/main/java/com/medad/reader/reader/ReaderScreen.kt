package com.medad.reader.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StickyNote2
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medad.reader.R
import com.medad.reader.data.AppSettings
import com.medad.reader.domain.AutoScroll
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val ZOOM_STEP = 0.25f
private const val ZOOM_MIN = 1f
private const val ZOOM_MAX = 3f

private class BodySpec(
    val title: String,
    val total: Int,
    val initialPosition: Int,
    /** Non-null for PDF documents. */
    val session: PdfSession?,
    /** Non-null for text documents. */
    val paragraphs: List<String>?,
)

@Composable
fun ReaderScreen(vm: ReaderViewModel, startPosition: Int, onBack: () -> Unit) {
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
            spec = BodySpec(
                s.doc.name, s.session.pageCount,
                if (startPosition >= 0) startPosition else s.doc.lastPosition,
                s.session, null,
            ),
            invert = invert, settings = settings, vm = vm, onBack = onBack,
        )
        is ReaderState.Text -> ReaderBody(
            spec = BodySpec(
                s.doc.name, s.paragraphs.size,
                if (startPosition >= 0) startPosition else s.doc.lastPosition,
                null, s.paragraphs,
            ),
            invert = invert, settings = settings, vm = vm, onBack = onBack,
        )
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
    spec: BodySpec,
    invert: Boolean,
    settings: AppSettings,
    vm: ReaderViewModel,
    onBack: () -> Unit,
) {
    val session = spec.session
    val paragraphs = spec.paragraphs
    val isPdf = session != null
    val total = spec.total
    val lastIndex = (total - 1).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = spec.initialPosition.coerceIn(0, lastIndex))
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var showGoTo by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showAuto by remember { mutableStateOf(false) }
    var highlightMode by remember { mutableStateOf(false) }
    var highlightColor by remember { mutableIntStateOf(0) }
    var autoMode by remember { mutableStateOf(AutoScrollMode.IDLE) }
    var rootWidthPx by remember { mutableIntStateOf(0) }
    val current by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    val search by vm.search.collectAsStateWithLifecycle()
    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val highlights by vm.highlights.collectAsStateWithLifecycle()
    val autoSeconds by vm.autoScrollSeconds.collectAsStateWithLifecycle()

    val secondsNow by rememberUpdatedState(autoSeconds)
    val zoomNow by rememberUpdatedState(zoom)
    val widthNow by rememberUpdatedState(rootWidthPx)
    val spacingPx = with(density) { 8.dp.toPx() }

    val showControls = controlsVisible || search.active
    val bookmarked = bookmarks.any { it.position == current }
    val highlightMap = remember(highlights) { highlights.associate { it.position to it.colorIndex } }
    val matchesByParagraph = remember(search.matches, isPdf) {
        if (isPdf) emptyMap() else search.matches.groupBy { it.position }
    }

    BackHandler(enabled = search.active) { vm.closeSearch() }

    // Persist reading position.
    LaunchedEffect(listState, total) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .debounce(500)
            .collect { vm.saveProgress(it, total) }
    }
    DisposableEffect(listState, total) {
        onDispose { vm.saveProgress(listState.firstVisibleItemIndex, total) }
    }

    // Jump to the current search match.
    LaunchedEffect(search.current) {
        search.current?.let { listState.scrollToItem(it.position.coerceIn(0, lastIndex)) }
    }

    // Continuous auto-scroll. The calibration unit (five pages) is measured from the layout every frame
    // and is only a speed reference: scrolling continues through the whole document until the end.
    LaunchedEffect(autoMode) {
        if (autoMode != AutoScrollMode.RUNNING) return@LaunchedEffect
        var velocity = 0f
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            if (!listState.canScrollForward) {
                autoMode = AutoScrollMode.IDLE
                break
            }
            val unitPx = if (session != null) {
                AutoScroll.calibrationUnitPx(
                    startIndex = listState.firstVisibleItemIndex,
                    pageCount = total,
                    pageHeightPx = { i -> widthNow * zoomNow * session.ratio(i) },
                    spacingPx = spacingPx,
                )
            } else {
                AutoScroll.UNIT_PAGES * listState.layoutInfo.viewportSize.height.toFloat()
            }
            val target = AutoScroll.targetVelocity(unitPx, secondsNow)
            velocity = AutoScroll.smooth(velocity, target, dt)
            listState.scrollBy(velocity * dt)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (invert) Color.Black else Color(0xFF8A8A8A))
            .onSizeChanged { rootWidthPx = it.width }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    // Only the central part of the screen toggles the controls.
                    if (offset.y > size.height * 0.2f && offset.y < size.height * 0.8f) {
                        controlsVisible = !controlsVisible
                    }
                }
            },
    ) {
        val paragraphClick: ((Int) -> Unit)? = if (highlightMode && paragraphs != null) {
            { index: Int ->
                if (paragraphs[index].isNotBlank()) {
                    if (highlightMap[index] == highlightColor) vm.clearHighlight(index)
                    else vm.setHighlight(index, highlightColor, paragraphs[index])
                }
            }
        } else {
            null
        }
        if (session != null) {
            PdfPages(session, listState, zoom, invert)
        } else if (paragraphs != null) {
            TextPages(
                paragraphs = paragraphs,
                listState = listState,
                textSizeSp = settings.textSize,
                invert = invert,
                matchesByParagraph = matchesByParagraph,
                currentMatch = search.current,
                highlights = highlightMap,
                onParagraphClick = paragraphClick,
            )
        }

        AnimatedVisibility(
            visible = showControls,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (search.active) {
                SearchTopBar(
                    state = search,
                    onQuery = vm::setQuery,
                    onNext = vm::nextMatch,
                    onPrevious = vm::previousMatch,
                    onClose = vm::closeSearch,
                )
            } else {
                Surface(tonalElevation = 3.dp, shadowElevation = 2.dp) {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                        }
                        Text(
                            spec.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        )
                        IconButton(onClick = vm::openSearch) {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search))
                        }
                        IconButton(onClick = { vm.toggleBookmark(current) }) {
                            Icon(
                                if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_bookmark),
                                tint = if (bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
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
        }

        AnimatedVisibility(
            visible = showControls && !search.active,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Column {
                if (showAuto) {
                    AutoScrollPanel(
                        seconds = autoSeconds,
                        mode = autoMode,
                        isPdf = isPdf,
                        onSeconds = vm::setAutoScrollSeconds,
                        onStart = { autoMode = AutoScrollMode.RUNNING },
                        onPause = { autoMode = AutoScrollMode.PAUSED },
                        onResume = { autoMode = AutoScrollMode.RUNNING },
                        onStop = { autoMode = AutoScrollMode.IDLE },
                    )
                }
                if (highlightMode && !isPdf) {
                    HighlightPalette(
                        selected = highlightColor,
                        onSelect = { highlightColor = it },
                        onClose = { highlightMode = false },
                    )
                }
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
                        IconButton(onClick = { showNotes = true }) {
                            Icon(
                                Icons.Outlined.StickyNote2,
                                contentDescription = stringResource(R.string.cd_notes),
                                tint = if (notes.any { it.position == current }) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (!isPdf) {
                            IconButton(onClick = { highlightMode = !highlightMode }) {
                                Icon(
                                    Icons.Outlined.Highlight,
                                    contentDescription = stringResource(R.string.cd_highlight),
                                    tint = if (highlightMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        IconButton(onClick = { showAuto = !showAuto }) {
                            Icon(
                                Icons.Outlined.Speed,
                                contentDescription = stringResource(R.string.cd_auto_scroll),
                                tint = if (autoMode != AutoScrollMode.IDLE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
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
    if (showNotes) {
        val label = stringResource(
            if (isPdf) R.string.position_label_page else R.string.position_label_paragraph,
            current + 1,
        )
        NotesDialog(
            locationLabel = label,
            notes = notes.filter { it.position == current },
            onAdd = { vm.addNote(current, it) },
            onDelete = vm::deleteNote,
            onDismiss = { showNotes = false },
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
