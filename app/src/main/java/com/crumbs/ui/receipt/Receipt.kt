package com.crumbs.ui.receipt

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.crumbs.ui.theme.Highlighter
import com.crumbs.ui.theme.Ink
import com.crumbs.ui.theme.InkFaded
import com.crumbs.ui.theme.Paper
import com.crumbs.ui.theme.PaperRule
import com.crumbs.ui.theme.ReceiptType
import com.crumbs.ui.theme.StampRed
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private val ToothWidth = 9.dp
private val ToothDepth = 6.dp

/** A strip of till paper: straight where it leaves the printer, torn along the bottom. */
@Composable
fun ReceiptPaper(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val depth = ToothDepth.toPx()
                val teeth = max(1, (size.width / ToothWidth.toPx()).roundToInt())
                val tooth = size.width / teeth
                val paper = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height - depth)
                    for (i in 0 until teeth) {
                        val x = size.width - i * tooth
                        lineTo(x - tooth / 2, size.height)
                        lineTo(x - tooth, size.height - depth)
                    }
                    close()
                }
                translate(top = 3.dp.toPx()) { drawPath(paper, Color.Black.copy(alpha = 0.4f)) }
                drawPath(paper, Paper)
            }
            .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 24.dp + ToothDepth),
        content = content,
    )
}

/** The dashed line a till prints between sections. */
@Composable
fun DashedRule(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
            .height(1.dp)
            .drawBehind {
                drawLine(
                    color = PaperRule,
                    start = Offset(0f, size.height / 2),
                    end = Offset(size.width, size.height / 2),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                )
            },
    )
}

/** The double line above a total. */
@Composable
fun DoubleRule(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 10.dp)
            .height(5.dp)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawLine(Ink, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
                drawLine(Ink, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
            },
    )
}

/**
 * One printed line: a name on the left, a value on the right and dots between them.
 *
 * The dots run under the whole left side and the name is printed on a patch of paper over them,
 * so the name can use all the room there is before it is cut short.
 */
@Composable
fun LeaderRow(
    left: String,
    right: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ReceiptType.line,
    rightModifier: Modifier = Modifier,
    baselineFromBottom: Dp = 6.dp,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier
                .weight(1f)
                .drawBehind {
                    val y = size.height - baselineFromBottom.toPx()
                    drawLine(
                        color = PaperRule,
                        // Start under the name, so no dot shows to the left of its first letter.
                        start = Offset(4.dp.toPx(), y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 5.dp.toPx())),
                    )
                },
        ) {
            Text(
                text = left,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(Paper)
                    .padding(end = 6.dp),
            )
        }
        Text(text = right, style = style, maxLines = 1, modifier = rightModifier.padding(start = 6.dp))
    }
}

/** A swipe of highlighter behind whatever this is applied to, slightly off square as a hand would leave it. */
fun Modifier.highlighter(top: Float = 0.3f, bottom: Float = 0.9f, overhang: Dp = 5.dp): Modifier = drawBehind {
    val out = overhang.toPx()
    val wobble = 1.5.dp.toPx()
    val swipe = Path().apply {
        moveTo(-out, size.height * top + wobble)
        lineTo(size.width + out * 0.6f, size.height * top - wobble)
        lineTo(size.width + out, size.height * bottom - wobble * 0.5f)
        lineTo(-out * 0.5f, size.height * bottom + wobble)
        close()
    }
    drawPath(swipe, Highlighter)
}

/** Cuts empty space off the top and bottom of a line of display type. Nothing is clipped. */
fun Modifier.trimLine(top: TextUnit, bottom: TextUnit): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val cutTop = top.roundToPx()
    val cutBottom = bottom.roundToPx()
    layout(placeable.width, (placeable.height - cutTop - cutBottom).coerceAtLeast(0)) {
        placeable.place(0, -cutTop)
    }
}

/** A rubber stamp, pressed on at an angle. */
@Composable
fun Stamp(lines: List<String>, modifier: Modifier = Modifier) {
    val ink = StampRed.copy(alpha = 0.88f)
    Column(
        modifier = modifier
            .rotate(-7f)
            .border(2.dp, ink, RoundedCornerShape(3.dp))
            .padding(3.dp)
            .border(1.dp, ink, RoundedCornerShape(1.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        lines.forEach { Text(it, style = ReceiptType.stamp, color = ink, maxLines = 1) }
    }
}

/** Feed like a thermal printer: one line's worth at a time, never a smooth slide. */
private fun feed(steps: Int) = Easing { t -> (ceil(t * steps) / steps).coerceIn(0f, 1f) }

/**
 * Prints [content] out each time [key] changes.
 *
 * The block grows from nothing to its full height in steps and its bottom edge appears first,
 * the way paper leaves a till. Whatever is there when the screen opens was printed earlier,
 * so it is shown at once.
 */
@Composable
fun PrintReveal(key: Any?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val alreadyPrinted = remember { key }
    val progress = remember(key) { Animatable(if (key == alreadyPrinted) 1f else 0f) }
    LaunchedEffect(key) { progress.animateTo(1f, tween(durationMillis = 620, easing = feed(steps = 11))) }
    Layout(content = content, modifier = modifier.clipToBounds()) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints)
        val shown = (placeable.height * progress.value).roundToInt()
        layout(placeable.width, shown) { placeable.place(0, shown - placeable.height) }
    }
}

/** An action printed on the receipt as underlined text. */
@Composable
fun InkLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Text(
        text = text,
        style = ReceiptType.line.copy(fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline),
        color = if (enabled) Ink else InkFaded,
        modifier = modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

/** A button drawn in ink on the paper. */
@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.5.dp, Ink, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 46.dp)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ReceiptType.lineStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
