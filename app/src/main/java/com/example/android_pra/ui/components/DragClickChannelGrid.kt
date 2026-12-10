package com.example.android_pra.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.android_pra.R
import com.example.android_pra.model.ChannelItem
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

private data class DragOverlayState(
    val item: ChannelItem,
    val offsetInOverlay: Offset,
    val widthPx: Float,
    val heightPx: Float,
)

private data class FlyingChipState(
    val item: ChannelItem,
    val startOffset: Offset,
    val endOffset: Offset,
    val widthPx: Float,
    val heightPx: Float,
    val isToSubscribed: Boolean,
)

private data class GridGeometry(
    val columns: Int,
    val cellWidthPx: Float,
    val cellHeightPx: Float,
    val horizontalSpacingPx: Float,
    val verticalSpacingPx: Float,
) {
    fun slotOffset(index: Int): Offset {
        val col = index % columns
        val row = index / columns
        return Offset(
            x = col * (cellWidthPx + horizontalSpacingPx),
            y = row * (cellHeightPx + verticalSpacingPx),
        )
    }

    fun totalHeightPx(itemCount: Int): Float {
        if (itemCount <= 0) return 0f
        val rows = ceil(itemCount / columns.toFloat()).toInt()
        return rows * cellHeightPx + (rows - 1).coerceAtLeast(0) * verticalSpacingPx
    }

    fun targetIndexForCenter(centerInGrid: Offset, itemCount: Int): Int {
        if (itemCount <= 1) return 0
        val stepX = cellWidthPx + horizontalSpacingPx
        val stepY = cellHeightPx + verticalSpacingPx
        val maxRow = (itemCount - 1) / columns
        val col = (centerInGrid.x / stepX).toInt().coerceIn(0, columns - 1)
        val row = (centerInGrid.y / stepY).toInt().coerceIn(0, maxRow)
        return (row * columns + col).coerceIn(0, itemCount - 1)
    }

    fun hitIndex(pointInGrid: Offset, itemCount: Int): Int {
        if (itemCount <= 0) return -1
        for (index in 0 until itemCount) {
            val topLeft = slotOffset(index)
            val insideX = pointInGrid.x in topLeft.x..(topLeft.x + cellWidthPx)
            val insideY = pointInGrid.y in topLeft.y..(topLeft.y + cellHeightPx)
            if (insideX && insideY) return index
        }
        return -1
    }
}

/**
 * 纯 Jetpack Compose 实现的双区频道网格组件：
 * - 上区（已订阅）：支持长按拖拽实时重排（修复原版 3/4 列错位与 WindowManager 隐患）+ 点击跨区移除
 * - 下区（未订阅）：支持点击跨区飞跃添加至已订阅区
 * - 自适应屏幕宽度列数（竖屏手机 3 列，宽屏/横屏/折叠屏自动扩展 4-5 列）
 */
@Composable
fun DragClickChannelContent(
    subscribedChannels: List<ChannelItem>,
    unsubscribedChannels: List<ChannelItem>,
    canUnsubscribe: Boolean,
    onReorderSubscribed: (fromIndex: Int, toIndex: Int) -> Unit,
    onUnsubscribeChannel: (channelId: String) -> Unit,
    onSubscribeChannel: (channelId: String) -> Unit,
    onMinSubscribedViolation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val latestSubscribed by rememberUpdatedState(subscribedChannels)
    val latestUnsubscribed by rememberUpdatedState(unsubscribedChannels)
    val latestCanUnsubscribe by rememberUpdatedState(canUnsubscribe)

    // Overlay 根容器与两个网格在 Root 坐标系中的起点，彻底消除状态栏/TopBar/滚动偏移误差
    var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var subscribedOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var unsubscribedOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    // 拖拽浮层与飞行动画状态
    var dragOverlay by remember { mutableStateOf<DragOverlayState?>(null) }
    var dragTouchAnchorInCell by remember { mutableStateOf(Offset.Zero) }
    var flyingChip by remember { mutableStateOf<FlyingChipState?>(null) }
    val flyProgress = remember { Animatable(0f) }

    val horizontalSpacing = 12.dp
    val verticalSpacing = 12.dp
    val itemHeight = 46.dp
    val contentHorizontalPadding = 16.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                overlayOriginInRoot = coordinates.positionInRoot()
            },
    ) {
        val columns = when {
            maxWidth >= 720.dp -> 5
            maxWidth >= 480.dp -> 4
            else -> 3
        }
        val contentMaxWidth = maxWidth.coerceAtMost(840.dp)
        val gridWidthDp = (contentMaxWidth - contentHorizontalPadding * 2).coerceAtLeast(180.dp)

        val geometry = remember(gridWidthDp, columns, density) {
            with(density) {
                val hSpacePx = horizontalSpacing.toPx()
                val vSpacePx = verticalSpacing.toPx()
                val heightPx = itemHeight.toPx()
                val gridWidthPx = gridWidthDp.toPx()
                val cellWidthPx = (gridWidthPx - hSpacePx * (columns - 1)) / columns
                GridGeometry(
                    columns = columns,
                    cellWidthPx = cellWidthPx,
                    cellHeightPx = heightPx,
                    horizontalSpacingPx = hSpacePx,
                    verticalSpacingPx = vSpacePx,
                )
            }
        }

        val cellWidthDp = with(density) { geometry.cellWidthPx.toDp() }

        fun launchCrossSectionTransfer(
            item: ChannelItem,
            sourceIndex: Int,
            toSubscribed: Boolean,
        ) {
            if (dragOverlay != null || flyingChip != null) return

            if (!toSubscribed && !latestCanUnsubscribe) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                onMinSubscribedViolation()
                return
            }

            val startInOverlay = if (toSubscribed) {
                (unsubscribedOriginInRoot - overlayOriginInRoot) + geometry.slotOffset(sourceIndex)
            } else {
                (subscribedOriginInRoot - overlayOriginInRoot) + geometry.slotOffset(sourceIndex)
            }

            // 预判目标区域末尾新槽位坐标，动画结束瞬间原子切换状态，彻底杜绝 50ms Handler 竞态
            val targetIndex = if (toSubscribed) {
                latestSubscribed.size
            } else {
                latestUnsubscribed.size
            }
            val endInOverlay = if (toSubscribed) {
                (subscribedOriginInRoot - overlayOriginInRoot) + geometry.slotOffset(targetIndex)
            } else {
                (unsubscribedOriginInRoot - overlayOriginInRoot) + geometry.slotOffset(targetIndex)
            }

            coroutineScope.launch {
                flyingChip = FlyingChipState(
                    item = item,
                    startOffset = startInOverlay,
                    endOffset = endInOverlay,
                    widthPx = geometry.cellWidthPx,
                    heightPx = geometry.cellHeightPx,
                    isToSubscribed = toSubscribed,
                )
                flyProgress.snapTo(0f)
                flyProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                )
                if (toSubscribed) {
                    onSubscribeChannel(item.id)
                } else {
                    onUnsubscribeChannel(item.id)
                }
                flyingChip = null
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(
                    state = scrollState,
                    enabled = dragOverlay == null,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .width(contentMaxWidth)
                    .padding(horizontal = contentHorizontalPadding, vertical = 12.dp),
            ) {
                // 区域一：已订阅频道（可拖拽排序 + 点击移出）
                SectionHeader(
                    title = stringResource(R.string.section_subscribed),
                    subtitle = if (dragOverlay != null) {
                        stringResource(R.string.dragging_hint)
                    } else {
                        stringResource(R.string.section_subscribed_hint)
                    },
                    count = subscribedChannels.size,
                    highlightSubtitle = dragOverlay != null,
                )

                Spacer(modifier = Modifier.height(14.dp))

                val subscribedGridHeightDp = with(density) {
                    geometry.totalHeightPx(subscribedChannels.size).coerceAtLeast(geometry.cellHeightPx).toDp()
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(subscribedGridHeightDp)
                        .onGloballyPositioned { coordinates ->
                            subscribedOriginInRoot = coordinates.positionInRoot()
                        }
                        .pointerInput(geometry) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { downOffset ->
                                    if (flyingChip != null) return@detectDragGesturesAfterLongPress
                                    val hitIdx = geometry.hitIndex(downOffset, latestSubscribed.size)
                                    if (hitIdx !in latestSubscribed.indices) return@detectDragGesturesAfterLongPress
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val slotTopLeft = geometry.slotOffset(hitIdx)
                                    dragTouchAnchorInCell = downOffset - slotTopLeft
                                    val initialOverlayOffset =
                                        (subscribedOriginInRoot - overlayOriginInRoot) + slotTopLeft
                                    dragOverlay = DragOverlayState(
                                        item = latestSubscribed[hitIdx],
                                        offsetInOverlay = initialOverlayOffset,
                                        widthPx = geometry.cellWidthPx,
                                        heightPx = geometry.cellHeightPx,
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val currentDrag = dragOverlay ?: return@detectDragGesturesAfterLongPress
                                    val cardTopLeftInGrid = change.position - dragTouchAnchorInCell
                                    val gridOriginInOverlay = subscribedOriginInRoot - overlayOriginInRoot
                                    val nextOverlayOffset = gridOriginInOverlay + cardTopLeftInGrid
                                    dragOverlay = currentDrag.copy(offsetInOverlay = nextOverlayOffset)

                                    val cardCenterInGrid = cardTopLeftInGrid + Offset(
                                        x = geometry.cellWidthPx / 2f,
                                        y = geometry.cellHeightPx / 2f,
                                    )
                                    val currentIdx = latestSubscribed.indexOfFirst { it.id == currentDrag.item.id }
                                    if (currentIdx != -1) {
                                        val targetIdx = geometry.targetIndexForCenter(
                                            centerInGrid = cardCenterInGrid,
                                            itemCount = latestSubscribed.size,
                                        )
                                        if (targetIdx != currentIdx) {
                                            onReorderSubscribed(currentIdx, targetIdx)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    dragOverlay = null
                                },
                                onDragCancel = {
                                    dragOverlay = null
                                },
                            )
                        },
                ) {
                    subscribedChannels.forEachIndexed { index, item ->
                        key(item.id) {
                            val targetSlot = geometry.slotOffset(index)
                            val animatedOffset by animateIntOffsetAsState(
                                targetValue = IntOffset(
                                    x = targetSlot.x.roundToInt(),
                                    y = targetSlot.y.roundToInt(),
                                ),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "subscribed_slot_${item.id}",
                            )

                            val isBeingDragged = dragOverlay?.item?.id == item.id
                            val isFlyingOut = flyingChip?.let {
                                !it.isToSubscribed && it.item.id == item.id
                            } ?: false

                            Box(
                                modifier = Modifier
                                    .offset { animatedOffset }
                                    .size(width = cellWidthDp, height = itemHeight),
                            ) {
                                when {
                                    isBeingDragged -> DragPlaceholderSlot(
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    isFlyingOut -> Spacer(modifier = Modifier.fillMaxSize())
                                    else -> ChannelChipCard(
                                        item = item,
                                        isSubscribed = true,
                                        onClick = {
                                            val currentIdx = latestSubscribed.indexOfFirst { it.id == item.id }
                                            if (currentIdx != -1) {
                                                launchCrossSectionTransfer(
                                                    item = item,
                                                    sourceIndex = currentIdx,
                                                    toSubscribed = false,
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Spacer(modifier = Modifier.height(22.dp))

                // 区域二：未订阅频道（点击添加）
                SectionHeader(
                    title = stringResource(R.string.section_unsubscribed),
                    subtitle = stringResource(R.string.section_unsubscribed_hint),
                    count = unsubscribedChannels.size,
                    highlightSubtitle = false,
                )

                Spacer(modifier = Modifier.height(14.dp))

                val unsubscribedGridHeightDp = with(density) {
                    geometry.totalHeightPx(unsubscribedChannels.size)
                        .coerceAtLeast(geometry.cellHeightPx)
                        .toDp()
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(unsubscribedGridHeightDp)
                        .onGloballyPositioned { coordinates ->
                            unsubscribedOriginInRoot = coordinates.positionInRoot()
                        },
                ) {
                    if (unsubscribedChannels.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.empty_unsubscribed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        unsubscribedChannels.forEachIndexed { index, item ->
                            key(item.id) {
                                val targetSlot = geometry.slotOffset(index)
                                val animatedOffset by animateIntOffsetAsState(
                                    targetValue = IntOffset(
                                        x = targetSlot.x.roundToInt(),
                                        y = targetSlot.y.roundToInt(),
                                    ),
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                    label = "unsubscribed_slot_${item.id}",
                                )

                                val isFlyingIn = flyingChip?.let {
                                    it.isToSubscribed && it.item.id == item.id
                                } ?: false

                                Box(
                                    modifier = Modifier
                                        .offset { animatedOffset }
                                        .size(width = cellWidthDp, height = itemHeight),
                                ) {
                                    if (!isFlyingIn) {
                                        ChannelChipCard(
                                            item = item,
                                            isSubscribed = false,
                                            onClick = {
                                                val currentIdx = latestUnsubscribed.indexOfFirst { it.id == item.id }
                                                if (currentIdx != -1) {
                                                    launchCrossSectionTransfer(
                                                        item = item,
                                                        sourceIndex = currentIdx,
                                                        toSubscribed = true,
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        // 顶层应用内拖拽浮层（彻底替代旧版 WindowManager 悬浮窗）
        dragOverlay?.let { drag ->
            val widthDp = with(density) { drag.widthPx.toDp() }
            val heightDp = with(density) { drag.heightPx.toDp() }
            Box(
                modifier = Modifier
                    .zIndex(20f)
                    .offset {
                        IntOffset(
                            x = drag.offsetInOverlay.x.roundToInt(),
                            y = drag.offsetInOverlay.y.roundToInt(),
                        )
                    }
                    .size(width = widthDp, height = heightDp)
                    .graphicsLayer {
                        scaleX = 1.07f
                        scaleY = 1.07f
                        alpha = 0.94f
                    },
            ) {
                ChannelChipCard(
                    item = drag.item,
                    isSubscribed = true,
                    isDragging = true,
                    onClick = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 顶层跨区飞跃动画浮层（彻底替代旧版 DrawingCache + DecorView + Handler）
        flyingChip?.let { fly ->
            val t = flyProgress.value
            val currentX = fly.startOffset.x + (fly.endOffset.x - fly.startOffset.x) * t
            val currentY = fly.startOffset.y + (fly.endOffset.y - fly.startOffset.y) * t
            val scale = 1f + 0.06f * (1f - kotlin.math.abs(2f * t - 1f))
            val widthDp = with(density) { fly.widthPx.toDp() }
            val heightDp = with(density) { fly.heightPx.toDp() }

            Box(
                modifier = Modifier
                    .zIndex(25f)
                    .offset {
                        IntOffset(
                            x = currentX.roundToInt(),
                            y = currentY.roundToInt(),
                        )
                    }
                    .size(width = widthDp, height = heightDp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
            ) {
                ChannelChipCard(
                    item = fly.item,
                    isSubscribed = fly.isToSubscribed,
                    isDragging = true,
                    onClick = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    count: Int,
    highlightSubtitle: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlightSubtitle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun DragPlaceholderSlot(modifier: Modifier = Modifier) {
    val dashColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    Canvas(modifier = modifier) {
        val radius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        drawRoundRect(
            color = bgColor,
            cornerRadius = radius,
        )
        drawRoundRect(
            color = dashColor,
            cornerRadius = radius,
            style = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            ),
        )
    }
}

@Composable
private fun ChannelChipCard(
    item: ChannelItem,
    isSubscribed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDragging: Boolean = false,
) {
    val isHighlighted = isSubscribed && item.isSelected

    val containerColor = when {
        isDragging -> MaterialTheme.colorScheme.primary
        isHighlighted -> MaterialTheme.colorScheme.primary
        isSubscribed -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }

    val contentColor = when {
        isDragging -> MaterialTheme.colorScheme.onPrimary
        isHighlighted -> MaterialTheme.colorScheme.onPrimary
        isSubscribed -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val borderStroke: BorderStroke? = when {
        isDragging || isHighlighted -> null
        isSubscribed -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    val elevation: Dp = when {
        isDragging -> 10.dp
        isHighlighted -> 2.dp
        isSubscribed -> 1.dp
        else -> 0.dp
    }

    val actionDesc = if (isSubscribed) {
        "已订阅频道 ${item.name}，点击移出或长按拖动排序"
    } else {
        "未订阅频道 ${item.name}，点击添加至已订阅"
    }

    Surface(
        modifier = modifier
            .semantics { contentDescription = actionDesc }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = borderStroke,
        shadowElevation = elevation,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (!isSubscribed) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isHighlighted || isDragging) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isSubscribed && !isDragging) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier
                        .size(13.dp)
                        .alpha(if (isHighlighted) 0.9f else 0.45f),
                )
            }
        }
    }
}
