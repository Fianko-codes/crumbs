package com.crumbs.ui.receipt

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crumbs.ui.theme.CounterLine
import com.crumbs.ui.theme.CounterText
import com.crumbs.ui.theme.CounterTextFaded
import com.crumbs.ui.theme.Highlighter
import com.crumbs.ui.theme.HighlighterEdge
import com.crumbs.ui.theme.Ink
import com.crumbs.ui.theme.InkFaded
import com.crumbs.ui.theme.Paper
import com.crumbs.ui.theme.PaperRule
import com.crumbs.ui.theme.ReceiptType

private val KeyShape = RoundedCornerShape(4.dp)

/** A small till key on the counter. The chosen one is lit like paper. */
@Composable
fun CounterKey(top: String, bottom: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(KeyShape)
            .then(if (selected) Modifier.background(Paper).keyEdge(PaperRule) else Modifier.border(1.dp, CounterLine, KeyShape))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(top, style = ReceiptType.key, color = if (selected) Ink else CounterText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(bottom, style = ReceiptType.key, color = if (selected) InkFaded else CounterTextFaded, maxLines = 1)
    }
}

/** The one big key. */
@Composable
fun PrimaryKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(KeyShape)
            .background(if (enabled) Highlighter else Highlighter.copy(alpha = 0.55f))
            .keyEdge(HighlighterEdge)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ReceiptType.keyPrimary, modifier = Modifier.padding(bottom = 3.dp))
    }
}

/** A quiet full-width key, outlined on the counter. */
@Composable
fun GhostKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(KeyShape)
            .border(1.dp, CounterLine, KeyShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ReceiptType.key, color = CounterText)
    }
}

/** The darker lip along the bottom of a raised key. */
private fun Modifier.keyEdge(color: androidx.compose.ui.graphics.Color): Modifier = drawBehind {
    val lip = 3.dp.toPx()
    drawRect(color, topLeft = Offset(0f, size.height - lip), size = Size(size.width, lip))
}
