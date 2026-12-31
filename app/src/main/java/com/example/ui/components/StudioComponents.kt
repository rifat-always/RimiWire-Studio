package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.studioColors
import kotlin.math.max
import kotlin.math.min

enum class StudioBadgeTone {
    STANDBY,
    LIVE,
    RECORDING,
    WARNING,
    INFO,
    ERROR,
}

@Composable
fun CueCastBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    val primary = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.studioColors.cyan
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = w * 0.095f
        val radius = min(w, h) * 0.39f
        val center = Offset(w * 0.48f, h * 0.52f)

        drawCircle(
            color = primary,
            radius = radius,
            center = center,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )

        val triSize = radius * 0.58f
        val path = Path().apply {
            moveTo(center.x - triSize * 0.32f, center.y - triSize * 0.52f)
            lineTo(center.x + triSize * 0.58f, center.y)
            lineTo(center.x - triSize * 0.32f, center.y + triSize * 0.52f)
            close()
        }
        drawPath(
            path = path,
            color = primary,
            style = Stroke(width = strokeWidth * 0.85f, cap = StrokeCap.Round),
        )

        drawCircle(
            color = cyan,
            radius = w * 0.125f,
            center = Offset(w * 0.82f, h * 0.20f),
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    tone: StudioBadgeTone,
    modifier: Modifier = Modifier,
    pulsing: Boolean = false,
) {
    val studio = MaterialTheme.studioColors
    val dotColor by animateColorAsState(
        targetValue = when (tone) {
            StudioBadgeTone.STANDBY -> MaterialTheme.colorScheme.onSurfaceVariant
            StudioBadgeTone.LIVE -> studio.live
            StudioBadgeTone.RECORDING -> studio.danger
            StudioBadgeTone.WARNING -> studio.warning
            StudioBadgeTone.INFO -> studio.cyan
            StudioBadgeTone.ERROR -> studio.danger
        },
        label = "status_dot_color",
    )
    val bgColor = when (tone) {
        StudioBadgeTone.STANDBY -> MaterialTheme.colorScheme.surfaceVariant
        StudioBadgeTone.LIVE -> studio.liveContainer
        StudioBadgeTone.RECORDING -> studio.dangerContainer
        StudioBadgeTone.WARNING -> studio.warningContainer
        StudioBadgeTone.INFO -> studio.cyanContainer
        StudioBadgeTone.ERROR -> studio.dangerContainer
    }

    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(750),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse_alpha",
        )
        a
    } else {
        1f
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = alpha)),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (tone == StudioBadgeTone.STANDBY) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    dotColor
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun BroadcastCard(
    modifier: Modifier = Modifier,
    highlightedBorder: Color? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (highlightedBorder != null) 1.5.dp else 1.dp,
            color = highlightedBorder ?: MaterialTheme.studioColors.border,
        ),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = androidx.compose.ui.unit.TextUnit(0.8f, androidx.compose.ui.unit.TextUnitType.Sp),
        )
        trailing?.invoke()
    }
}

/**
 * Multi-segment broadcast peak meter mapping normalized RMS/peak level [0f..1f]
 * to green (-60..-12 dBFS), amber (-12..-3 dBFS), and red (-3..0 dBFS) zones.
 */
@Composable
fun AudioLevelMeter(
    levelNormalized: Float,
    dbReadout: String,
    muted: Boolean,
    modifier: Modifier = Modifier,
    segments: Int = 24,
) {
    val studio = MaterialTheme.studioColors
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val clamped = if (muted) 0f else levelNormalized.coerceIn(0f, 1f)
    val peakColor = when {
        muted -> MaterialTheme.colorScheme.onSurfaceVariant
        clamped >= 0.88f -> studio.danger
        clamped >= 0.65f -> studio.warning
        else -> studio.live
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(10.dp),
        ) {
            val gap = 2.dp.toPx()
            val segWidth = max(2f, (size.width - gap * (segments - 1)) / segments)
            val activeCount = (clamped * segments).toInt()
            for (i in 0 until segments) {
                val fraction = (i + 1f) / segments.toFloat()
                val segColor = when {
                    fraction >= 0.88f -> studio.danger
                    fraction >= 0.68f -> studio.warning
                    else -> studio.live
                }
                val isLit = !muted && i < activeCount
                drawRoundRect(
                    color = if (isLit) segColor else trackColor.copy(alpha = 0.7f),
                    topLeft = Offset(x = i * (segWidth + gap), y = 0f),
                    size = Size(width = segWidth, height = size.height),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
        Text(
            text = if (muted) "MUTED" else dbReadout,
            style = TelemetryTextStyle,
            color = peakColor,
            modifier = Modifier.width(56.dp),
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

@Composable
fun SparklineChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.studioColors.live,
) {
    val gridColor = MaterialTheme.studioColors.border
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
        )
        if (values.size < 2) {
            drawLine(
                color = lineColor.copy(alpha = 0.35f),
                start = Offset(0f, size.height * 0.82f),
                end = Offset(size.width, size.height * 0.82f),
                strokeWidth = 2.dp.toPx(),
            )
            return@Canvas
        }
        val maxVal = max(values.maxOrNull() ?: 1f, 100f) * 1.15f
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value / maxVal).coerceIn(0f, 1f)
            val y = size.height - (normalized * size.height * 0.88f) - size.height * 0.06f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(path = fillPath, color = lineColor.copy(alpha = 0.14f))
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun SafeAreaOverlay(modifier: Modifier = Modifier) {
    val guideColor = MaterialTheme.studioColors.cyan.copy(alpha = 0.55f)
    val titleSafeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        // Action-safe 90%
        val ax = size.width * 0.05f
        val ay = size.height * 0.05f
        drawRect(
            color = guideColor,
            topLeft = Offset(ax, ay),
            size = Size(size.width * 0.90f, size.height * 0.90f),
            style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
        )
        // Title-safe 80%
        val tx = size.width * 0.10f
        val ty = size.height * 0.10f
        drawRect(
            color = titleSafeColor,
            topLeft = Offset(tx, ty),
            size = Size(size.width * 0.80f, size.height * 0.80f),
            style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
        )
        // Center crosshair
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawLine(guideColor, Offset(cx - 12.dp.toPx(), cy), Offset(cx + 12.dp.toPx(), cy), 1.dp.toPx())
        drawLine(guideColor, Offset(cx, cy - 12.dp.toPx()), Offset(cx, cy + 12.dp.toPx()), 1.dp.toPx())
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAction,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_action"),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun PermissionGateCard(
    title: String,
    rationale: String,
    buttonLabel: String = "Grant Permission",
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BroadcastCard(
        modifier = modifier,
        highlightedBorder = MaterialTheme.studioColors.warning.copy(alpha = 0.55f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.studioColors.warning,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onGrantClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("permission_grant_button"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(buttonLabel, maxLines = 1)
            }
        }
    }
}

@Composable
fun ConfirmStopDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.studioColors.danger,
            )
        },
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.studioColors.danger),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_stop_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}
