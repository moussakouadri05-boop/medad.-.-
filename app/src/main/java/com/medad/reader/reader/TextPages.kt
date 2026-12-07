package com.medad.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medad.reader.domain.TextMatch

private val PaperBackground = Color(0xFFFBF7EF)
private val PaperText = Color(0xFF1B1B1B)
private val NightBackground = Color(0xFF101010)
private val NightText = Color(0xFFE6E6E6)
private val MatchColor = Color(0xFFFFD54F)
private val CurrentMatchColor = Color(0xFFFF9800)

/**
 * Selectable, copyable text. Each paragraph picks its own direction, so mixed Arabic/Latin reads correctly.
 * [highlights] maps paragraph index to a palette index; [onParagraphClick] is non-null only in highlight mode.
 */
@Composable
fun TextPages(
    paragraphs: List<String>,
    listState: LazyListState,
    textSizeSp: Int,
    invert: Boolean,
    matchesByParagraph: Map<Int, List<TextMatch>>,
    currentMatch: TextMatch?,
    highlights: Map<Int, Int>,
    onParagraphClick: ((Int) -> Unit)?,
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
    val highlightAlpha = if (invert) 0.35f else 0.6f
    SelectionContainer(modifier.fillMaxSize().background(background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 72.dp),
        ) {
            itemsIndexed(paragraphs) { index, paragraph ->
                val matches = matchesByParagraph[index]
                val text = buildAnnotatedString {
                    append(paragraph.ifEmpty { " " })
                    matches?.forEach { m ->
                        val isCurrent = currentMatch != null && currentMatch.position == index && currentMatch.start == m.start
                        val end = m.end.coerceAtMost(length)
                        if (m.start in 0 until end) {
                            addStyle(
                                SpanStyle(
                                    background = if (isCurrent) CurrentMatchColor else MatchColor.copy(alpha = 0.7f),
                                    color = Color.Black,
                                ),
                                m.start,
                                end,
                            )
                        }
                    }
                }
                val hlIndex = highlights[index]
                var rowModifier: Modifier = Modifier.padding(vertical = 2.dp).clip(RoundedCornerShape(6.dp))
                if (hlIndex != null) {
                    rowModifier = rowModifier.background(
                        HighlightColors[hlIndex.coerceIn(0, HighlightColors.lastIndex)].copy(alpha = highlightAlpha),
                    )
                }
                if (onParagraphClick != null) rowModifier = rowModifier.clickable { onParagraphClick(index) }
                Text(text = text, style = style, modifier = rowModifier.padding(horizontal = 4.dp, vertical = 2.dp))
            }
        }
    }
}
