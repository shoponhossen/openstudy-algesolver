package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EditorCursor
import com.example.model.FractionNode
import com.example.model.LogNode
import com.example.model.MathNode
import com.example.model.MathSlot
import com.example.model.PowerNode
import com.example.model.RootNode
import com.example.model.SymbolNode
import com.example.ui.theme.MathSerifFont
import shopon.openstudy.algesolver.R
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shared vertical math-axis alignment line so symbols (+, -, =), numbers, variables,
 * fraction bars, power bases, log baselines, and radical radicands all align on the
 * exact same horizontal axis regardless of tall superscripts or deep subscripts.
 */
private val MathAxisLine = HorizontalAlignmentLine(merger = { old, new -> max(old, new) })

@Composable
fun MathEquationCanvas(
    equationIndex: Int,
    rootSlot: MathSlot,
    cursor: EditorCursor?,
    highlightedEmptySlotId: String?,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFocusedEquation = cursor?.equationIndex == equationIndex
    val activeSlotId = if (isFocusedEquation) cursor.slotId else null
    val activeIndex = if (isFocusedEquation) cursor.indexInSlot else null

    val infiniteTransition = rememberInfiniteTransition(label = "caret_blink")
    val caretAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "caret_alpha"
    )

    Box(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onTapSlot(rootSlot.id, rootSlot.nodes.size)
            }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (rootSlot.nodes.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlaceholderBox(
                    slotId = rootSlot.id,
                    isFocused = activeSlotId == rootSlot.id,
                    isHighlightedWarning = highlightedEmptySlotId == rootSlot.id,
                    caretAlpha = caretAlpha,
                    scale = 1.05f,
                    onClick = { onTapSlot(rootSlot.id, 0) }
                )
                Text(
                    text = stringResource(R.string.empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        } else {
            MathSlotRenderer(
                slot = rootSlot,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = 1.0f,
                onTapSlot = onTapSlot
            )
        }
    }
}

@Composable
fun MathSlotRenderer(
    slot: MathSlot,
    activeSlotId: String?,
    activeIndex: Int?,
    highlightedEmptySlotId: String?,
    caretAlpha: Float,
    scale: Float,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isThisSlotActive = activeSlotId == slot.id

    if (slot.nodes.isEmpty()) {
        PlaceholderBox(
            slotId = slot.id,
            isFocused = isThisSlotActive,
            isHighlightedWarning = highlightedEmptySlotId == slot.id,
            caretAlpha = caretAlpha,
            scale = scale,
            onClick = { onTapSlot(slot.id, 0) },
            modifier = modifier
        )
        return
    }

    val horizontalPad = (2f * scale).dp

    Layout(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onTapSlot(slot.id, slot.nodes.size)
            }
            .padding(horizontal = horizontalPad),
        content = {
            if (isThisSlotActive && activeIndex == 0) {
                BlinkingCaret(alpha = caretAlpha, scale = scale)
            }

            slot.nodes.forEachIndexed { index, node ->
                MathNodeRenderer(
                    node = node,
                    parentSlotId = slot.id,
                    indexInParent = index,
                    activeSlotId = activeSlotId,
                    activeIndex = activeIndex,
                    highlightedEmptySlotId = highlightedEmptySlotId,
                    caretAlpha = caretAlpha,
                    scale = scale,
                    onTapSlot = onTapSlot
                )
                if (isThisSlotActive && activeIndex == index + 1) {
                    BlinkingCaret(alpha = caretAlpha, scale = scale)
                }
            }
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        if (placeables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }

        val axes = placeables.map { p ->
            val line = p[MathAxisLine]
            if (line != AlignmentLine.Unspecified) line else p.height / 2
        }
        val maxAscent = axes.maxOrNull() ?: 0
        val maxDescent = placeables.indices.maxOf { i -> placeables[i].height - axes[i] }
        val totalWidth = placeables.sumOf { it.width }
        val totalHeight = (maxAscent + maxDescent).coerceAtLeast(1)

        layout(
            width = totalWidth,
            height = totalHeight,
            alignmentLines = mapOf(MathAxisLine to maxAscent)
        ) {
            var x = 0
            placeables.forEachIndexed { i, p ->
                val y = maxAscent - axes[i]
                p.placeRelative(x, y)
                x += p.width
            }
        }
    }
}

@Composable
private fun MathNodeRenderer(
    node: MathNode,
    parentSlotId: String,
    indexInParent: Int,
    activeSlotId: String?,
    activeIndex: Int?,
    highlightedEmptySlotId: String?,
    caretAlpha: Float,
    scale: Float,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit
) {
    when (node) {
        is SymbolNode -> SymbolTokenView(
            symbol = node.value,
            scale = scale,
            onTap = { onTapSlot(parentSlotId, indexInParent + 1) }
        )
        is PowerNode -> PowerNodeView(
            node = node,
            activeSlotId = activeSlotId,
            activeIndex = activeIndex,
            highlightedEmptySlotId = highlightedEmptySlotId,
            caretAlpha = caretAlpha,
            scale = scale,
            onTapSlot = onTapSlot
        )
        is LogNode -> LogNodeView(
            node = node,
            activeSlotId = activeSlotId,
            activeIndex = activeIndex,
            highlightedEmptySlotId = highlightedEmptySlotId,
            caretAlpha = caretAlpha,
            scale = scale,
            onTapSlot = onTapSlot
        )
        is RootNode -> RootNodeView(
            node = node,
            activeSlotId = activeSlotId,
            activeIndex = activeIndex,
            highlightedEmptySlotId = highlightedEmptySlotId,
            caretAlpha = caretAlpha,
            scale = scale,
            onTapSlot = onTapSlot
        )
        is FractionNode -> FractionNodeView(
            node = node,
            activeSlotId = activeSlotId,
            activeIndex = activeIndex,
            highlightedEmptySlotId = highlightedEmptySlotId,
            caretAlpha = caretAlpha,
            scale = scale,
            onTapSlot = onTapSlot
        )
    }
}

@Composable
private fun SymbolTokenView(
    symbol: String,
    scale: Float,
    onTap: () -> Unit
) {
    val isVar = symbol in setOf("x", "y", "z", "e")
    val isOperator = symbol in setOf("+", "-", "−", "×", "÷", "=")
    val displayText = when (symbol) {
        "-" -> "−"
        "*" -> "×"
        "/" -> "÷"
        else -> symbol
    }
    val fontSize = (24f * scale).coerceAtLeast(12f).sp
    val horizontalPad = if (isOperator) (4f * scale).dp else (0.5f * scale).dp

    val textColor = when {
        isVar -> MaterialTheme.colorScheme.primary
        symbol == "=" -> MaterialTheme.colorScheme.secondary
        isOperator -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    val baseStyle = LocalTextStyle.current.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    Text(
        text = displayText,
        style = baseStyle,
        fontFamily = if (isVar) MathSerifFont else MaterialTheme.typography.headlineMedium.fontFamily,
        fontStyle = if (isVar) FontStyle.Italic else FontStyle.Normal,
        fontWeight = when {
            isVar -> FontWeight.SemiBold
            isOperator -> FontWeight.Medium
            else -> FontWeight.Medium
        },
        fontSize = fontSize,
        lineHeight = fontSize,
        color = textColor,
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
            .padding(horizontal = horizontalPad)
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                val axis = (p.height * 0.50f).roundToInt()
                layout(p.width, p.height, alignmentLines = mapOf(MathAxisLine to axis)) {
                    p.placeRelative(0, 0)
                }
            }
    )
}

/**
 * Checks whether a base slot represents a single unambiguous atom (empty, single variable,
 * unsigned number literal, or already parenthesized), so compound bases like `2x` or `x+1`
 * automatically display soft parentheses `(2x)²`.
 */
private fun isSingleUnambiguousPowerBase(slot: MathSlot): Boolean {
    val nodes = slot.nodes
    if (nodes.isEmpty()) return true
    if (nodes.size == 1 && nodes[0] is SymbolNode) return true
    if (nodes.all { it is SymbolNode && (it.value.all { ch -> ch.isDigit() || ch == '.' }) }) {
        return true
    }
    if (nodes.size >= 2) {
        val first = nodes.first()
        val last = nodes.last()
        if (first is SymbolNode && first.value == "(" && last is SymbolNode && last.value == ")") {
            var depth = 0
            var closesBeforeEnd = false
            for (i in 0 until nodes.lastIndex) {
                val sym = (nodes[i] as? SymbolNode)?.value
                if (sym == "(") depth++
                else if (sym == ")") depth--
                if (depth == 0) {
                    closesBeforeEnd = true
                    break
                }
            }
            if (!closesBeforeEnd) return true
        }
    }
    return false
}

@Composable
private fun PowerNodeView(
    node: PowerNode,
    activeSlotId: String?,
    activeIndex: Int?,
    highlightedEmptySlotId: String?,
    caretAlpha: Float,
    scale: Float,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit
) {
    val expScale = (scale * 0.58f).coerceAtLeast(0.44f)
    val gapPx = with(LocalDensity.current) { (1.5f * scale).dp.roundToPx() }
    val needsAutoParens = !isSingleUnambiguousPowerBase(node.base)
    val parenColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val parenFontSize = (24f * scale).coerceAtLeast(12f).sp
    val parenStyle = LocalTextStyle.current.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    Layout(
        content = {
            if (needsAutoParens) {
                Text(
                    text = "(",
                    style = parenStyle,
                    fontSize = parenFontSize,
                    lineHeight = parenFontSize,
                    fontWeight = FontWeight.Light,
                    color = parenColor
                )
            }
            MathSlotRenderer(
                slot = node.base,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = scale,
                onTapSlot = onTapSlot
            )
            if (needsAutoParens) {
                Text(
                    text = ")",
                    style = parenStyle,
                    fontSize = parenFontSize,
                    lineHeight = parenFontSize,
                    fontWeight = FontWeight.Light,
                    color = parenColor
                )
            }
            MathSlotRenderer(
                slot = node.exponent,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = expScale,
                onTapSlot = onTapSlot
            )
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val lpP = if (needsAutoParens) measurables[0].measure(loose) else null
        val baseP = measurables[if (needsAutoParens) 1 else 0].measure(loose)
        val rpP = if (needsAutoParens) measurables[2].measure(loose) else null
        val expP = measurables[if (needsAutoParens) 3 else 1].measure(loose)

        val baseAxis = baseP[MathAxisLine].let {
            if (it != AlignmentLine.Unspecified) it else baseP.height / 2
        }
        val lpAxis = lpP?.let { it.height / 2 } ?: 0
        val rpAxis = rpP?.let { it.height / 2 } ?: 0
        val baseGroupAscent = maxOf(baseAxis, lpAxis, rpAxis)
        val baseGroupDescent = maxOf(
            baseP.height - baseAxis,
            lpP?.let { it.height - lpAxis } ?: 0,
            rpP?.let { it.height - rpAxis } ?: 0
        )
        val baseGroupHeight = baseGroupAscent + baseGroupDescent
        val baseGroupWidth = (lpP?.width ?: 0) + baseP.width + (rpP?.width ?: 0)

        // Lift exponent above the top-right shoulder of the base group while keeping its bottom
        // anchored near the upper third of the base.
        val desiredOverlap = (baseGroupHeight * 0.34f).roundToInt()
        val minLift = (expP.height * 0.55f).roundToInt()
        val expLift = max(minLift, expP.height - desiredOverlap)

        val totalWidth = baseGroupWidth + gapPx + expP.width
        val totalHeight = max(expLift + baseGroupHeight, expP.height)
        val baseGroupTop = totalHeight - baseGroupHeight

        layout(
            width = totalWidth,
            height = totalHeight,
            alignmentLines = mapOf(MathAxisLine to (baseGroupTop + baseGroupAscent))
        ) {
            var x = 0
            if (lpP != null) {
                lpP.placeRelative(x, baseGroupTop + baseGroupAscent - lpAxis)
                x += lpP.width
            }
            baseP.placeRelative(x, baseGroupTop + baseGroupAscent - baseAxis)
            x += baseP.width
            if (rpP != null) {
                rpP.placeRelative(x, baseGroupTop + baseGroupAscent - rpAxis)
                x += rpP.width
            }
            expP.placeRelative(x + gapPx, 0)
        }
    }
}

@Composable
private fun LogNodeView(
    node: LogNode,
    activeSlotId: String?,
    activeIndex: Int?,
    highlightedEmptySlotId: String?,
    caretAlpha: Float,
    scale: Float,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit
) {
    val subScale = (scale * 0.62f).coerceAtLeast(0.45f)
    val fontSize = (21f * scale).coerceAtLeast(12f).sp
    val parenFontSize = (23f * scale).coerceAtLeast(12f).sp
    val ink = MaterialTheme.colorScheme.onSurface
    val parenColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cleanStyle = LocalTextStyle.current.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val density = LocalDensity.current
    val subGapPx = with(density) { (1f * scale).dp.roundToPx() }
    val argGapPx = with(density) { (2.5f * scale).dp.roundToPx() }

    Layout(
        modifier = Modifier.padding(horizontal = (2f * scale).dp),
        content = {
            Text(
                text = "log",
                style = cleanStyle,
                fontFamily = MathSerifFont,
                fontWeight = FontWeight.Medium,
                fontSize = fontSize,
                lineHeight = fontSize,
                color = ink
            )
            MathSlotRenderer(
                slot = node.base,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = subScale,
                onTapSlot = onTapSlot
            )
            Text(
                text = "(",
                style = cleanStyle,
                fontSize = parenFontSize,
                lineHeight = parenFontSize,
                color = parenColor,
                fontWeight = FontWeight.Light
            )
            MathSlotRenderer(
                slot = node.argument,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = scale,
                onTapSlot = onTapSlot
            )
            Text(
                text = ")",
                style = cleanStyle,
                fontSize = parenFontSize,
                lineHeight = parenFontSize,
                color = parenColor,
                fontWeight = FontWeight.Light
            )
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val logP = measurables[0].measure(loose)
        val subP = measurables[1].measure(loose)
        val lpP = measurables[2].measure(loose)
        val argP = measurables[3].measure(loose)
        val rpP = measurables[4].measure(loose)

        val logAxis = logP.height / 2
        val lpAxis = lpP.height / 2
        val rpAxis = rpP.height / 2
        val argAxis = argP[MathAxisLine].let {
            if (it != AlignmentLine.Unspecified) it else argP.height / 2
        }

        val mainAscent = maxOf(logAxis, lpAxis, argAxis, rpAxis)
        val logBottom = (mainAscent - logAxis) + logP.height
        val subY = (logBottom - (subP.height * 0.45f).roundToInt()).coerceAtLeast(mainAscent)

        val mainDescent = maxOf(
            logP.height - logAxis,
            lpP.height - lpAxis,
            argP.height - argAxis,
            rpP.height - rpAxis
        )
        val totalHeight = max(mainAscent + mainDescent, subY + subP.height)
        val totalWidth = logP.width + subGapPx + subP.width + argGapPx + lpP.width + argP.width + rpP.width

        layout(
            width = totalWidth,
            height = totalHeight,
            alignmentLines = mapOf(MathAxisLine to mainAscent)
        ) {
            var x = 0
            logP.placeRelative(x, mainAscent - logAxis)
            x += logP.width + subGapPx
            subP.placeRelative(x, subY)
            x += subP.width + argGapPx
            lpP.placeRelative(x, mainAscent - lpAxis)
            x += lpP.width
            argP.placeRelative(x, mainAscent - argAxis)
            x += argP.width
            rpP.placeRelative(x, mainAscent - rpAxis)
        }
    }
}

@Composable
private fun RootNodeView(
    node: RootNode,
    activeSlotId: String?,
    activeIndex: Int?,
    highlightedEmptySlotId: String?,
    caretAlpha: Float,
    scale: Float,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit
) {
    val radColor = MaterialTheme.colorScheme.onSurface
    val degScale = (scale * 0.56f).coerceAtLeast(0.44f)
    val density = LocalDensity.current
    val hookWidthPx = with(density) { (16f * scale).dp.roundToPx() }
    val topPadPx = with(density) { (5f * scale).dp.roundToPx() }
    val rightPadPx = with(density) { (4f * scale).dp.roundToPx() }
    val leftExtraForDegPx = with(density) { (4f * scale).dp.roundToPx() }
    val strokeWidthPx = with(density) { (2.1f * scale).coerceAtLeast(1.3f).dp.toPx() }

    Layout(
        modifier = Modifier.padding(horizontal = (2f * scale).dp),
        content = {
            if (node.degree != null) {
                MathSlotRenderer(
                    slot = node.degree,
                    activeSlotId = activeSlotId,
                    activeIndex = activeIndex,
                    highlightedEmptySlotId = highlightedEmptySlotId,
                    caretAlpha = caretAlpha,
                    scale = degScale,
                    onTapSlot = onTapSlot
                )
            }
            Box(
                modifier = Modifier
                    .drawBehind {
                        val stroke = Stroke(
                            width = strokeWidthPx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val radLeft = 0f
                        val topY = strokeWidthPx
                        val bottomY = size.height - strokeWidthPx
                        val hookX = -hookWidthPx.toFloat()
                        val valleyX = hookX + hookWidthPx * 0.42f
                        val tickStartX = hookX
                        val tickY = size.height * 0.56f

                        val path = Path().apply {
                            moveTo(tickStartX, tickY)
                            lineTo(tickStartX + hookWidthPx * 0.18f, tickY - hookWidthPx * 0.1f)
                            lineTo(valleyX, bottomY)
                            lineTo(radLeft, topY)
                            lineTo(size.width + rightPadPx, topY)
                        }
                        drawPath(path = path, color = radColor, style = stroke)
                    }
                    .padding(top = (5f * scale).dp, start = (3f * scale).dp, end = (3f * scale).dp)
            ) {
                MathSlotRenderer(
                    slot = node.radicand,
                    activeSlotId = activeSlotId,
                    activeIndex = activeIndex,
                    highlightedEmptySlotId = highlightedEmptySlotId,
                    caretAlpha = caretAlpha,
                    scale = scale,
                    onTapSlot = onTapSlot
                )
            }
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        if (node.degree != null) {
            val degPlaceable = measurables[0].measure(loose)
            val radPlaceable = measurables[1].measure(loose)
            val radAxis = radPlaceable[MathAxisLine].let {
                if (it != AlignmentLine.Unspecified) it else radPlaceable.height / 2
            }

            val degSectionWidth = max(hookWidthPx, degPlaceable.width + leftExtraForDegPx)
            val totalWidth = degSectionWidth + radPlaceable.width + rightPadPx
            val totalHeight = max(radPlaceable.height + topPadPx / 2, degPlaceable.height + (radPlaceable.height * 0.45f).roundToInt())
            val radY = totalHeight - radPlaceable.height

            layout(
                width = totalWidth,
                height = totalHeight,
                alignmentLines = mapOf(MathAxisLine to (radY + radAxis))
            ) {
                val degY = (radY + (radPlaceable.height * 0.42f).roundToInt() - degPlaceable.height).coerceAtLeast(0)
                val degX = (degSectionWidth - hookWidthPx * 0.5f - degPlaceable.width).roundToInt().coerceAtLeast(0)
                degPlaceable.placeRelative(degX, degY)
                radPlaceable.placeRelative(degSectionWidth, radY)
            }
        } else {
            val radPlaceable = measurables[0].measure(loose)
            val radAxis = radPlaceable[MathAxisLine].let {
                if (it != AlignmentLine.Unspecified) it else radPlaceable.height / 2
            }
            val totalWidth = hookWidthPx + radPlaceable.width + rightPadPx
            val totalHeight = radPlaceable.height

            layout(
                width = totalWidth,
                height = totalHeight,
                alignmentLines = mapOf(MathAxisLine to radAxis)
            ) {
                radPlaceable.placeRelative(hookWidthPx, 0)
            }
        }
    }
}

@Composable
private fun FractionNodeView(
    node: FractionNode,
    activeSlotId: String?,
    activeIndex: Int?,
    highlightedEmptySlotId: String?,
    caretAlpha: Float,
    scale: Float,
    onTapSlot: (slotId: String, indexInSlot: Int?) -> Unit
) {
    val fracScale = (scale * 0.84f).coerceAtLeast(0.55f)
    val barColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val minBarWidthPx = with(density) { (32f * scale).dp.roundToPx() }
    val barHeightPx = with(density) { (2.2f * scale).coerceAtLeast(1.4f).dp.roundToPx() }
    val gapPx = with(density) { (3f * scale).dp.roundToPx() }
    val horizPadPx = with(density) { (4f * scale).dp.roundToPx() }

    Layout(
        modifier = Modifier.padding(horizontal = (4f * scale).dp),
        content = {
            MathSlotRenderer(
                slot = node.numerator,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = fracScale,
                onTapSlot = onTapSlot
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(1.dp))
                    .background(barColor)
            )
            MathSlotRenderer(
                slot = node.denominator,
                activeSlotId = activeSlotId,
                activeIndex = activeIndex,
                highlightedEmptySlotId = highlightedEmptySlotId,
                caretAlpha = caretAlpha,
                scale = fracScale,
                onTapSlot = onTapSlot
            )
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val numP = measurables[0].measure(loose)
        val denP = measurables[2].measure(loose)

        val contentWidth = maxOf(numP.width + horizPadPx * 2, denP.width + horizPadPx * 2, minBarWidthPx)
        val barP = measurables[1].measure(
            constraints.copy(minWidth = contentWidth, maxWidth = contentWidth, minHeight = barHeightPx, maxHeight = barHeightPx)
        )

        val barY = numP.height + gapPx
        val denY = barY + barP.height + gapPx
        val totalHeight = denY + denP.height
        val barCenterAxis = barY + barP.height / 2

        layout(
            width = contentWidth,
            height = totalHeight,
            alignmentLines = mapOf(MathAxisLine to barCenterAxis)
        ) {
            numP.placeRelative((contentWidth - numP.width) / 2, 0)
            barP.placeRelative(0, barY)
            denP.placeRelative((contentWidth - denP.width) / 2, denY)
        }
    }
}

@Composable
fun PlaceholderBox(
    slotId: String,
    isFocused: Boolean,
    isHighlightedWarning: Boolean,
    caretAlpha: Float,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val idleBorder = MaterialTheme.colorScheme.outline
    val idleBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val warnColor = MaterialTheme.colorScheme.error
    val warnBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)

    val borderColor = when {
        isHighlightedWarning -> warnColor
        isFocused -> primaryColor
        else -> idleBorder
    }
    val fillColor = when {
        isHighlightedWarning -> warnBg
        isFocused -> primaryBg
        else -> idleBg
    }

    val boxWidth = (34f * scale).coerceAtLeast(22f).dp
    val boxHeight = (34f * scale).coerceAtLeast(22f).dp
    val desc = stringResource(R.string.placeholder_box_desc)

    Box(
        modifier = modifier
            .testTag("placeholder_box_$slotId")
            .semantics { contentDescription = desc }
            .clickable(onClick = onClick)
            .padding((2f * scale).dp)
            .size(width = boxWidth, height = boxHeight)
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                layout(p.width, p.height, alignmentLines = mapOf(MathAxisLine to p.height / 2)) {
                    p.placeRelative(0, 0)
                }
            }
            .drawBehind {
                val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                drawRoundRect(
                    color = fillColor,
                    cornerRadius = corner
                )
                val strokeStyle = if (isFocused || isHighlightedWarning) {
                    Stroke(width = 2.dp.toPx())
                } else {
                    Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                }
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = corner,
                    style = strokeStyle
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (isFocused) {
            BlinkingCaret(alpha = caretAlpha, scale = scale * 0.8f)
        }
    }
}

@Composable
private fun BlinkingCaret(
    alpha: Float,
    scale: Float
) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = alpha)
    val h = (26f * scale).coerceAtLeast(14f).dp
    Canvas(
        modifier = Modifier
            .padding(horizontal = 1.dp)
            .size(width = 2.2.dp, height = h)
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                layout(p.width, p.height, alignmentLines = mapOf(MathAxisLine to p.height / 2)) {
                    p.placeRelative(0, 0)
                }
            }
    ) {
        drawLine(
            color = color,
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height),
            strokeWidth = size.width,
            cap = StrokeCap.Round
        )
    }
}
