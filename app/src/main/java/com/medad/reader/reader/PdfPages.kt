package com.medad.reader.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Inverts RGB channels (leaving alpha), applied at draw time so the document is never modified. */
private val InvertFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private const val MAX_RENDER_WIDTH_PX = 2200

@Composable
fun PdfPages(
    session: PdfSession,
    listState: LazyListState,
    zoom: Float,
    invert: Boolean,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageWidth: Dp = maxWidth * zoom
        val density = LocalDensity.current
        val widthPx = with(density) { pageWidth.roundToPx() }.coerceAtMost(MAX_RENDER_WIDTH_PX)
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            LazyColumn(
                state = listState,
                modifier = Modifier.width(pageWidth).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 64.dp),
            ) {
                items(session.pageCount, key = { it }) { index ->
                    PdfPage(session, index, pageWidth, widthPx, invert)
                }
            }
        }
    }
}

@Composable
private fun PdfPage(session: PdfSession, index: Int, width: Dp, widthPx: Int, invert: Boolean) {
    var bitmap by remember(session, index, widthPx) { mutableStateOf<Bitmap?>(session.cached(index, widthPx)) }
    LaunchedEffect(session, index, widthPx) {
        if (bitmap == null) bitmap = session.render(index, widthPx)
    }
    Box(
        modifier = Modifier.width(width).height(width * session.ratio(index)).background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        val current = bitmap
        if (current == null) {
            CircularProgressIndicator()
        } else {
            val image = remember(current) { current.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = if (invert) InvertFilter else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
