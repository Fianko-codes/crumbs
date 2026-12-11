package com.crumbs.ui.receipt

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.crumbs.ui.theme.Counter
import com.crumbs.ui.theme.CounterLine
import com.crumbs.ui.theme.CounterSlot

private val SlotHeight = 12.dp

/**
 * The frame every Crumbs screen shares: a strip of paper hanging out of a printer slot, and the
 * keys on the counter below it. The paper scrolls; the keys stay put.
 */
@Composable
fun ReceiptScaffold(
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    keys: @Composable ColumnScope.() -> Unit,
    paper: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Counter)
            .semantics { testTagsAsResourceId = true },
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 14.dp),
            ) {
                Spacer(Modifier.height(SlotHeight - 2.dp))
                ReceiptPaper(content = paper)
                Spacer(Modifier.height(30.dp))
            }
            PrinterSlot(Modifier.align(Alignment.TopCenter))
            // The shadow the key panel throws on the paper that runs down behind it.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f)))),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(Counter)
                .drawBehind {
                    val lip = 1.dp.toPx()
                    drawLine(CounterLine, Offset(0f, lip / 2), Offset(size.width, lip / 2), lip)
                }
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = keys,
        )
    }
}

/** The mouth of the printer. The paper comes out from under it and scrolls back in. */
@Composable
private fun PrinterSlot(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp)
                .height(SlotHeight)
                .clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp))
                .background(CounterSlot)
                .drawBehind {
                    val lip = 1.dp.toPx()
                    drawLine(CounterLine, Offset(0f, size.height - lip / 2), Offset(size.width, size.height - lip / 2), lip)
                },
        )
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(12.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent))),
        )
    }
}
