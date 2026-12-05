package dev.neroices.zibzip.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

enum class MascotExpression {
    Neutral,
    Sad,
    Locked,
    Dizzy,
}

private val MascotWhite = Color(0xFFFFFFFF)
private val MascotIndigo = Color(0xFF1B1750)
private val MascotTeeth = Color(0xFFC9C6FF)
private val MascotAmber = Color(0xFFFFB84D)
private val MascotTear = Color(0xFF64B5F6)

/** Renders zibzip's zippered character mascot with an expression matching the UI state. */
@Composable
fun ZibzipMascot(
    expression: MascotExpression,
    modifier: Modifier = Modifier,
    onDarkCanvas: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val haloColor = if (onDarkCanvas) {
        Color.White.copy(alpha = 0.12f)
    } else {
        cs.primaryContainer.copy(alpha = 0.52f)
    }
    val headOutlineColor = MascotIndigo.copy(alpha = if (onDarkCanvas) 0.35f else 0.75f)

    Canvas(modifier = modifier.size(96.dp)) {
        drawCircle(color = haloColor, radius = size.minDimension * 0.48f)

        val scale = size.minDimension / 78f
        val left = (size.width - 108f * scale) / 2f
        val top = (size.height - 108f * scale) / 2f - 4f * scale

        withTransform({
            translate(left = left, top = top)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            if (expression == MascotExpression.Dizzy) {
                rotate(degrees = -5f, pivot = Offset(54f, 62f))
            }
        }) {
            drawMascotBody(
                expression = expression,
                headOutlineColor = headOutlineColor,
            )
        }
    }
}

private fun DrawScope.drawMascotBody(
    expression: MascotExpression,
    headOutlineColor: Color,
) {
    val headOffsetY = when (expression) {
        MascotExpression.Sad -> 2f
        MascotExpression.Locked -> 3.5f
        MascotExpression.Neutral, MascotExpression.Dizzy -> 0f
    }
    val leftEarRotation = when (expression) {
        MascotExpression.Sad -> -34f
        MascotExpression.Dizzy -> -10f
        MascotExpression.Locked -> -15f
        MascotExpression.Neutral -> -20f
    }

    rotate(degrees = leftEarRotation, pivot = Offset(33.5f, 48f + headOffsetY)) {
        drawOval(
            color = MascotWhite,
            topLeft = Offset(30.1f, 41.5f + headOffsetY),
            size = Size(6.8f, 13f),
        )
        drawOval(
            color = headOutlineColor,
            topLeft = Offset(30.1f, 41.5f + headOffsetY),
            size = Size(6.8f, 13f),
            style = Stroke(width = 1.2f),
        )
    }

    translate(top = headOffsetY) {
        val headPath = Path().apply {
            moveTo(36f, 64f)
            lineTo(36f, 47f)
            quadraticTo(36f, 33f, 54f, 33f)
            quadraticTo(72f, 33f, 72f, 47f)
            lineTo(72f, 64f)
            close()
        }
        drawPath(path = headPath, color = MascotWhite)
        drawPath(
            path = headPath,
            color = headOutlineColor,
            style = Stroke(width = 1.2f, join = StrokeJoin.Round),
        )
        drawMascotFace(expression)
    }

    drawRoundRect(
        color = MascotIndigo,
        topLeft = Offset(24f, 62f),
        size = Size(60f, 24f),
        cornerRadius = CornerRadius(6f, 6f),
    )

    drawOval(
        color = MascotWhite,
        topLeft = Offset(63.5f, 59.3f),
        size = Size(9f, 6.4f),
    )
    drawOval(
        color = headOutlineColor,
        topLeft = Offset(63.5f, 59.3f),
        size = Size(9f, 6.4f),
        style = Stroke(width = 1.1f),
    )

    drawZipperDetails(locked = expression == MascotExpression.Locked)
}

private fun DrawScope.drawMascotFace(expression: MascotExpression) {
    val stroke = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (expression) {
        MascotExpression.Neutral -> {
            drawOval(color = MascotIndigo, topLeft = Offset(44.7f, 43.2f), size = Size(5.6f, 7.6f))
            drawOval(color = MascotIndigo, topLeft = Offset(57.7f, 43.2f), size = Size(5.6f, 7.6f))
        }

        MascotExpression.Sad -> {
            drawOval(color = MascotIndigo, topLeft = Offset(45f, 44.5f), size = Size(5f, 6f))
            drawOval(color = MascotIndigo, topLeft = Offset(58f, 44.5f), size = Size(5f, 6f))
            drawCircle(color = MascotWhite, radius = 0.9f, center = Offset(46.6f, 46.2f))
            drawCircle(color = MascotWhite, radius = 0.9f, center = Offset(59.6f, 46.2f))

            drawLine(
                color = MascotIndigo,
                start = Offset(44.2f, 42.6f),
                end = Offset(50.2f, 40.4f),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = MascotIndigo,
                start = Offset(63.8f, 42.6f),
                end = Offset(57.8f, 40.4f),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round,
            )

            val tear = Path().apply {
                moveTo(43.2f, 49.5f)
                quadraticTo(41.2f, 52.8f, 43.2f, 54f)
                quadraticTo(45.2f, 52.8f, 43.2f, 49.5f)
                close()
            }
            drawPath(tear, color = MascotTear)

            val mouth = Path().apply {
                moveTo(50.5f, 55.6f)
                quadraticTo(54f, 52.6f, 57.5f, 55.6f)
            }
            drawPath(mouth, color = MascotIndigo, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
        }

        MascotExpression.Locked -> {
            drawLine(
                color = MascotIndigo,
                start = Offset(44.4f, 44f),
                end = Offset(50.6f, 45.6f),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = MascotIndigo,
                start = Offset(63.6f, 44f),
                end = Offset(57.4f, 45.6f),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
            drawArc(
                color = MascotIndigo,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(44.9f, 45.2f),
                size = Size(5.2f, 5.2f),
            )
            drawArc(
                color = MascotIndigo,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(57.9f, 45.2f),
                size = Size(5.2f, 5.2f),
            )
            drawLine(
                color = MascotIndigo,
                start = Offset(50.8f, 54.4f),
                end = Offset(57.2f, 54.4f),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round,
            )
        }

        MascotExpression.Dizzy -> {
            drawLine(color = MascotIndigo, start = Offset(44.8f, 43.8f), end = Offset(50.2f, 49.2f), strokeWidth = 1.9f, cap = StrokeCap.Round)
            drawLine(color = MascotIndigo, start = Offset(50.2f, 43.8f), end = Offset(44.8f, 49.2f), strokeWidth = 1.9f, cap = StrokeCap.Round)
            drawLine(color = MascotIndigo, start = Offset(57.8f, 43.8f), end = Offset(63.2f, 49.2f), strokeWidth = 1.9f, cap = StrokeCap.Round)
            drawLine(color = MascotIndigo, start = Offset(63.2f, 43.8f), end = Offset(57.8f, 49.2f), strokeWidth = 1.9f, cap = StrokeCap.Round)

            val wavy = Path().apply {
                moveTo(49.5f, 54.8f)
                quadraticTo(51.8f, 52.8f, 54f, 54.8f)
                quadraticTo(56.2f, 56.8f, 58.5f, 54.8f)
            }
            drawPath(wavy, color = MascotIndigo, style = stroke)
        }
    }
}

private fun DrawScope.drawZipperDetails(locked: Boolean) {
    val teethOffsets = listOf(
        Offset(50.6f, 76f),
        Offset(50.6f, 80f),
        Offset(54.2f, 78f),
        Offset(54.2f, 82f),
    )
    for (offset in teethOffsets) {
        drawRoundRect(
            color = MascotTeeth,
            topLeft = offset,
            size = Size(3.2f, 1.4f),
            cornerRadius = CornerRadius(0.5f, 0.5f),
        )
    }

    drawRoundRect(
        color = MascotAmber,
        topLeft = Offset(51.5f, 65f),
        size = Size(5f, 9f),
        cornerRadius = CornerRadius(2.5f, 2.5f),
    )
    drawRoundRect(
        color = MascotIndigo,
        topLeft = Offset(51.5f, 65f),
        size = Size(5f, 9f),
        cornerRadius = CornerRadius(2.5f, 2.5f),
        style = Stroke(width = 1.2f),
    )
    drawRoundRect(
        color = MascotIndigo,
        topLeft = Offset(53.1f, 67.5f),
        size = Size(1.8f, 4f),
        cornerRadius = CornerRadius(0.9f, 0.9f),
    )

    drawRoundRect(
        color = MascotAmber,
        topLeft = Offset(49.5f, 59f),
        size = Size(9f, 8f),
        cornerRadius = CornerRadius(2.4f, 2.4f),
    )
    drawRoundRect(
        color = MascotIndigo,
        topLeft = Offset(49.5f, 59f),
        size = Size(9f, 8f),
        cornerRadius = CornerRadius(2.4f, 2.4f),
        style = Stroke(width = 1.2f),
    )

    if (locked) {
        drawCircle(
            color = MascotAmber,
            radius = 8.2f,
            center = Offset(77f, 79f),
        )
        drawCircle(
            color = MascotIndigo,
            radius = 8.2f,
            center = Offset(77f, 79f),
            style = Stroke(width = 1.3f),
        )
        drawArc(
            color = MascotIndigo,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(74.4f, 73.6f),
            size = Size(5.2f, 5.2f),
            style = Stroke(width = 1.5f, cap = StrokeCap.Round),
        )
        drawRoundRect(
            color = MascotIndigo,
            topLeft = Offset(73.2f, 77.2f),
            size = Size(7.6f, 5.6f),
            cornerRadius = CornerRadius(1.2f, 1.2f),
        )
        drawCircle(
            color = MascotAmber,
            radius = 0.95f,
            center = Offset(77f, 80f),
        )
    }
}
