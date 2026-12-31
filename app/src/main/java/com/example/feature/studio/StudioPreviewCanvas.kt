package com.example.feature.studio

import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.SceneItem
import com.example.domain.model.SourceItem
import com.example.domain.model.SourceType
import com.example.domain.model.StudioSessionState
import com.example.domain.model.TextAlignmentOption
import com.example.domain.model.TransitionType
import com.example.domain.model.formatDurationMs
import com.example.ui.components.SafeAreaOverlay
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.studioColors
import kotlin.math.roundToInt

@Composable
fun StudioPreviewCanvas(
    scene: SceneItem?,
    sources: List<SourceItem>,
    sessionState: StudioSessionState,
    resolutionLabel: String,
    fps: Int,
    editMode: Boolean,
    showSafeAreas: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onSelectAndMoveSource: (sourceId: Long, x: Float, y: Float, w: Float, h: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val studio = MaterialTheme.studioColors
    val borderColor = when {
        sessionState.isRecording -> studio.danger.copy(alpha = 0.7f)
        sessionState.isLive -> studio.live.copy(alpha = 0.7f)
        editMode -> studio.cyan
        else -> studio.border
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        shape = MaterialTheme.shapes.small,
        color = parseHexColor(scene?.backgroundColorHex ?: "#0B0D12", studio.surfaceDeep),
        border = BorderStroke(if (editMode || sessionState.isRecording || sessionState.isLive) 1.5.dp else 1.dp, borderColor),
    ) {
        AnimatedContent(
            targetState = scene,
            transitionSpec = {
                val type = targetState?.transitionType ?: TransitionType.FADE
                when (type) {
                    TransitionType.CUT -> fadeIn(tween(10)) togetherWith fadeOut(tween(10))
                    TransitionType.FADE -> fadeIn(tween(280)) togetherWith fadeOut(tween(280))
                    TransitionType.SLIDE -> (slideInHorizontally(tween(300)) { it / 2 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it / 2 } + fadeOut(tween(260)))
                }
            },
            label = "scene_transition",
        ) { renderedScene ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(parseHexColor(renderedScene?.backgroundColorHex ?: "#0B0D12", studio.surfaceDeep)),
            ) {
                val canvasWpx = with(LocalDensity.current) { maxWidth.toPx() }
                val canvasHpx = with(LocalDensity.current) { maxHeight.toPx() }

                // Base background drawable if present
                renderedScene?.backgroundDrawable?.let { name ->
                    val resId = resolveSceneDrawable(name)
                    if (resId != null) {
                        val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                        AsyncImage(
                            model = resId,
                            contentDescription = "${renderedScene.name} backdrop",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Render visible sources in zIndex order
                sources.filter { it.visible }.sortedBy { it.zIndex }.forEach { source ->
                    SourceLayerBox(
                        source = source,
                        canvasWpx = canvasWpx,
                        canvasHpx = canvasHpx,
                        editMode = editMode,
                        isScreenCaptureActive = sessionState.isScreenCaptureActive,
                        onTransformCommit = onSelectAndMoveSource,
                    )
                }

                if (showSafeAreas || editMode) {
                    SafeAreaOverlay()
                }

                // Bottom info overlay strip
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = renderedScene?.name ?: "No Scene",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        if (editMode) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenWith,
                                    contentDescription = null,
                                    tint = studio.cyan,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Drag layers",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = studio.cyan,
                                )
                            }
                        } else {
                            Text(
                                text = "$resolutionLabel • ${fps}fps • ${formatDurationMs(if (sessionState.isRecording) sessionState.recordingElapsedMs else sessionState.streamElapsedMs)}",
                                style = TelemetryTextStyle,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.testTag("preview_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (isFullscreen) "Exit fullscreen preview" else "Fullscreen preview",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceLayerBox(
    source: SourceItem,
    canvasWpx: Float,
    canvasHpx: Float,
    editMode: Boolean,
    isScreenCaptureActive: Boolean,
    onTransformCommit: (sourceId: Long, x: Float, y: Float, w: Float, h: Float) -> Unit,
) {
    val studio = MaterialTheme.studioColors
    var liveX by remember(source.id, source.posX) { mutableFloatStateOf(source.posX) }
    var liveY by remember(source.id, source.posY) { mutableFloatStateOf(source.posY) }
    val widthDp = with(LocalDensity.current) { (source.widthFraction * canvasWpx).toDp() }
    val heightDp = with(LocalDensity.current) { (source.heightFraction * canvasHpx).toDp() }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (liveX * canvasWpx).roundToInt(),
                    y = (liveY * canvasHpx).roundToInt(),
                )
            }
            .width(widthDp)
            .height(heightDp)
            .alpha(source.opacity)
            .clip(RoundedCornerShape(if (source.type == SourceType.CAMERA && source.widthFraction < 0.8f) 8.dp else 0.dp))
            .then(
                if (editMode && !source.locked) {
                    Modifier
                        .border(1.5.dp, studio.cyan, RoundedCornerShape(4.dp))
                        .pointerInput(source.id, source.widthFraction, source.heightFraction, canvasWpx, canvasHpx) {
                            detectDragGestures(
                                onDragEnd = {
                                    onTransformCommit(source.id, liveX, liveY, source.widthFraction, source.heightFraction)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (canvasWpx > 0f && canvasHpx > 0f) {
                                        liveX = (liveX + dragAmount.x / canvasWpx).coerceIn(0f, (1f - source.widthFraction).coerceAtLeast(0f))
                                        liveY = (liveY + dragAmount.y / canvasHpx).coerceIn(0f, (1f - source.heightFraction).coerceAtLeast(0f))
                                    }
                                },
                            )
                        }
                } else if (source.type == SourceType.CAMERA && source.widthFraction < 0.8f) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                } else {
                    Modifier
                },
            ),
    ) {
        when (source.type) {
            SourceType.BACKGROUND -> {
                val resId = resolveSceneDrawable(source.mediaUri)
                when {
                    resId != null -> AsyncImage(
                        model = resId,
                        contentDescription = source.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    source.mediaUri != null -> AsyncImage(
                        model = Uri.parse(source.mediaUri),
                        contentDescription = source.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(studio.surfaceDeep),
                    )
                }
            }

            SourceType.SCREEN_CAPTURE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = "Screen capture layer",
                            tint = if (isScreenCaptureActive) studio.live else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = if (isScreenCaptureActive) "Capturing Screen" else "Screen Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isScreenCaptureActive) studio.live else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SourceType.CAMERA -> {
                CameraPreviewPane(lensFacing = source.lensFacing)
            }

            SourceType.IMAGE, SourceType.LOGO -> {
                val resId = resolveSceneDrawable(source.mediaUri)
                if (resId != null) {
                    AsyncImage(
                        model = resId,
                        contentDescription = source.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (!source.mediaUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(source.mediaUri),
                        contentDescription = source.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = source.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            SourceType.VIDEO -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = "Video source",
                            tint = studio.cyan,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = source.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            SourceType.TEXT -> {
                val align = when (source.textAlign) {
                    TextAlignmentOption.START -> TextAlign.Start
                    TextAlignmentOption.CENTER -> TextAlign.Center
                    TextAlignmentOption.END -> TextAlign.End
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = when (source.textAlign) {
                        TextAlignmentOption.START -> Alignment.CenterStart
                        TextAlignmentOption.CENTER -> Alignment.Center
                        TextAlignmentOption.END -> Alignment.CenterEnd
                    },
                ) {
                    Text(
                        text = source.textContent.orEmpty().ifBlank { source.label },
                        color = parseHexColor(source.textColorHex, Color.White),
                        fontSize = (source.textSizeSp * 0.72f).sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = align,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            SourceType.MICROPHONE -> {
                Surface(
                    color = studio.liveContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = studio.live, modifier = Modifier.size(14.dp))
                        Text("MIC", style = MaterialTheme.typography.labelSmall, color = studio.live)
                    }
                }
            }
        }
    }
}

fun resolveSceneDrawable(nameOrUri: String?): Int? {
    val key = nameOrUri?.removePrefix("drawable://") ?: return null
    return when (key) {
        "img_scene_starting_soon" -> R.drawable.img_scene_starting_soon_1798753222844
        "img_scene_just_chatting" -> R.drawable.img_scene_just_chatting_1798753222954
        "img_scene_ending_screen" -> R.drawable.img_scene_ending_screen_1798753235993
        else -> null
    }
}

fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(fallback)
}
