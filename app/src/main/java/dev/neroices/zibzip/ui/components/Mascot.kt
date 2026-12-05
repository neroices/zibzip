package dev.neroices.zibzip.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.neroices.zibzip.R

enum class MascotExpression {
    Neutral,
    Sad,
    Locked,
    Dizzy,
}

/** Renders zibzip's original themed launcher mascot with an optional bordered status badge. */
@Composable
fun ZibzipMascot(
    expression: MascotExpression,
    modifier: Modifier = Modifier,
    onDarkCanvas: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val iconTint = if (onDarkCanvas) Color.White.copy(alpha = 0.85f) else cs.primary
    val badgeIcon = when (expression) {
        MascotExpression.Neutral -> null
        MascotExpression.Locked -> Icons.Rounded.Lock
        MascotExpression.Sad -> Icons.Rounded.ErrorOutline
        MascotExpression.Dizzy -> Icons.Rounded.WarningAmber
    }

    BoxWithConstraints(
        modifier = modifier.size(84.dp),
        contentAlignment = Alignment.Center,
    ) {
        val boxSize = minOf(maxWidth, maxHeight)
        Icon(
            painter = painterResource(R.drawable.ic_launcher_monochrome),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.requiredSize(boxSize * MONOCHROME_SCALE_MULTIPLIER),
        )

        if (badgeIcon != null) {
            val badgeSize = (boxSize * 0.34f).coerceIn(24.dp, 32.dp)
            val borderColor = if (onDarkCanvas) Color.Black else cs.surface
            val badgeContainer = if (onDarkCanvas) Color(0xFF2B2B2B) else cs.primaryContainer
            val badgeContent = if (onDarkCanvas) Color.White else cs.onPrimaryContainer

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = -(boxSize * 0.07f), y = -(boxSize * 0.10f))
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(badgeContainer)
                    .border(2.5.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = badgeContent,
                    modifier = Modifier.size(badgeSize * 0.56f),
                )
            }
        }
    }
}

private const val MONOCHROME_SCALE_MULTIPLIER = 1.66f
