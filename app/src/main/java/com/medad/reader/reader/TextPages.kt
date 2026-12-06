package com.medad.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PaperBackground = Color(0xFFFBF7EF)
private val PaperText = Color(0xFF1B1B1B)
private val NightBackground = Color(0xFF101010)
private val NightText = Color(0xFFE6E6E6)

/** Selectable, copyable text. Each paragraph picks its own direction, so mixed Arabic/Latin text reads correctly. */
@Composable
fun TextPages(
    paragraphs: List<String>,
    listState: LazyListState,
    textSizeSp: Int,
    invert: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = if (invert) NightBackground else PaperBackground
    val color = if (invert) NightText else PaperText
    val style = TextStyle(
        color = color,
        fontSize = textSizeSp.sp,
        lineHeight = (textSizeSp * 1.75f).sp,
        textAlign = TextAlign.Start,
        textDirection = TextDirection.Content,
    )
    SelectionContainer(modifier.fillMaxSize().background(background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 72.dp),
        ) {
            itemsIndexed(paragraphs) { _, paragraph ->
                Text(
                    text = paragraph.ifEmpty { " " },
                    style = style,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}
