package com.instantdocs.app.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.instantdocs.app.DocItem
import com.instantdocs.app.TourStep
import com.instantdocs.app.TourTarget
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleElevatedSurface
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tracks immediate touch-down state on PointerEventPass.Initial so controls
 * react on frame zero even inside LazyColumn or verticalScroll, canceling
 * cleanly when the user drags past touch slop to scroll.
 */
fun Modifier.appleImmediatePress(
    enabled: Boolean,
    onPressChanged: (Boolean) -> Unit,
): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(enabled) {
            val slop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                var trackingId: Long? = null
                var downPos = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Press -> {
                            val change = event.changes.firstOrNull { it.pressed }
                            if (change != null) {
                                trackingId = change.id.value
                                downPos = change.position
                                onPressChanged(true)
                            }
                        }
                        PointerEventType.Move -> {
                            val id = trackingId
                            if (id != null) {
                                val change = event.changes.firstOrNull { it.id.value == id }
                                val movedPastSlop =
                                    change == null ||
                                        !change.pressed ||
                                        (change.position - downPos).getDistance() > slop
                                if (movedPastSlop) {
                                    trackingId = null
                                    onPressChanged(false)
                                }
                            }
                        }
                        PointerEventType.Release,
                        PointerEventType.Exit,
                        -> {
                            if (trackingId != null) {
                                trackingId = null
                                onPressChanged(false)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

@Composable
private fun rememberApplePressAlpha(
    pressed: Boolean,
    pressedAlpha: Float,
    label: String,
): Float {
    val value by animateFloatAsState(
        targetValue = if (pressed) pressedAlpha else 1f,
        animationSpec = if (pressed) tween(0) else tween(140),
        label = label,
    )
    return value
}

@Composable
private fun rememberApplePressScale(
    pressed: Boolean,
    pressedScale: Float,
    label: String,
): Float {
    val reduceMotion = AppleTheme.reduceMotion
    val value by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) pressedScale else 1f,
        animationSpec =
            when {
                reduceMotion -> tween(0)
                pressed -> tween(60)
                else -> AppleMotion.pressSpring()
            },
        label = label,
    )
    return value
}

@Composable
fun AppleHairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
    endIndent: Dp = 0.dp,
    color: Color = AppleTheme.colors.separator,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = startIndent, end = endIndent)
                .height(AppleSpacing.hairline)
                .background(color),
    )
}

@Composable
fun AppleNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scrolled: Boolean = false,
    titleVisible: Boolean = true,
    transparentWhenTop: Boolean = true,
    applyStatusBarPadding: Boolean = true,
    leadingContent: @Composable RowScope.() -> Unit = {},
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion
    val bgColor by animateColorAsState(
        targetValue =
            when {
                scrolled -> colors.barChrome
                transparentWhenTop -> Color.Transparent
                else -> colors.barChrome
            },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
        label = "navBarBg",
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (titleVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
        label = "navTitleAlpha",
    )

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(bgColor)
                .then(if (applyStatusBarPadding) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier),
    ) {
        val barHeight = if (subtitle.isNullOrBlank()) AppleSpacing.navBarHeight else 52.dp
        Layout(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = barHeight)
                    .padding(start = 6.dp, end = 4.dp),
            content = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = leadingContent,
                )
                Column(
                    modifier = Modifier.alpha(titleAlpha),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = title,
                        style = typography.headline,
                        color = colors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = typography.caption2,
                            color = colors.secondaryLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = trailingContent,
                )
            },
        ) { measurables, constraints ->
            val gap = 8.dp.roundToPx()
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val leading = measurables[0].measure(loose)
            val trailing = measurables[2].measure(loose)
            val centerMaxW = (constraints.maxWidth - leading.width - trailing.width - gap * 2).coerceAtLeast(0)
            val center = measurables[1].measure(loose.copy(maxWidth = centerMaxW))

            val width = constraints.maxWidth
            val contentHeight = maxOf(leading.height, trailing.height, center.height)
            val height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
            val minCenterX = leading.width + gap
            val maxCenterX = (width - trailing.width - gap - center.width).coerceAtLeast(minCenterX)
            val centeredX = (width - center.width) / 2
            val centerX = centeredX.coerceIn(minCenterX, maxCenterX)

            layout(width, height) {
                leading.placeRelative(0, (height - leading.height) / 2)
                trailing.placeRelative(width - trailing.width, (height - trailing.height) / 2)
                center.placeRelative(centerX, (height - center.height) / 2)
            }
        }
        if (scrolled) {
            AppleHairlineDivider()
        }
    }
}

@Composable
fun AppleNavBackButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AppleTheme.colors.accent,
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = pressed || immediatePressed
    val alpha = rememberApplePressAlpha(active, 0.25f, "navBackAlpha")

    Row(
        modifier =
            modifier
                .heightIn(min = AppleSpacing.minTouchTarget)
                .clip(AppleRadii.pill)
                .background(if (hovered && !active) colors.quaternarySystemFill else Color.Transparent)
                .hoverable(interactionSource)
                .appleImmediatePress(enabled = true) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = 6.dp)
                .alpha(alpha),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(AppleSymbols.ChevronLeft),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(1.dp))
        Text(
            text = label,
            style = AppleTheme.typography.body,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
fun AppleNavTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    tint: Color = AppleTheme.colors.accent,
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = enabled && (pressed || immediatePressed)
    val alpha = rememberApplePressAlpha(active, 0.25f, "navTextAlpha")
    val effectiveColor = if (!enabled) colors.tertiaryLabel else tint

    Box(
        modifier =
            modifier
                .heightIn(min = AppleSpacing.minTouchTarget)
                .clip(AppleRadii.pill)
                .background(if (hovered && enabled && !active) colors.quaternarySystemFill else Color.Transparent)
                .hoverable(interactionSource)
                .appleImmediatePress(enabled = enabled) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = 10.dp)
                .alpha(alpha),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (emphasized) AppleTheme.typography.headline else AppleTheme.typography.body,
            color = effectiveColor,
            maxLines = 1,
        )
    }
}

@Composable
fun AppleNavIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = AppleTheme.colors.accent,
    iconSize: Dp = 22.dp,
    touchSize: Dp = AppleSpacing.minTouchTarget,
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = enabled && (pressed || immediatePressed)
    val alpha = rememberApplePressAlpha(active, 0.25f, "navIconAlpha")

    Box(
        modifier =
            modifier
                .size(touchSize)
                .clip(AppleRadii.pill)
                .background(if (hovered && enabled && !active) colors.quaternarySystemFill else Color.Transparent)
                .hoverable(interactionSource)
                .appleImmediatePress(enabled = enabled) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { this.contentDescription = contentDescription }
                .alpha(alpha),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (enabled) tint else colors.tertiaryLabel,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun AppleSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search documents",
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val showCancel = focused || query.isNotEmpty()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .height(AppleSpacing.searchBarHeight)
                    .clip(AppleRadii.search)
                    .background(colors.tertiarySystemFill)
                    .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(AppleSymbols.MagnifyingGlass),
                contentDescription = null,
                tint = colors.secondaryLabel,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = typography.body,
                        color = colors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = typography.body.copy(color = colors.label),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .semantics { contentDescription = placeholder },
                )
            }
            if (query.isNotEmpty()) {
                val clearInteraction = remember { MutableInteractionSource() }
                val clearPressed by clearInteraction.collectIsPressedAsState()
                var clearImmediate by remember { mutableStateOf(false) }
                val clearAlpha = rememberApplePressAlpha(clearPressed || clearImmediate, 0.25f, "searchClearAlpha")
                Box(
                    modifier =
                        Modifier
                            .size(AppleSpacing.minTouchTarget)
                            .appleImmediatePress(enabled = true) { clearImmediate = it }
                            .clickable(
                                interactionSource = clearInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = { onQueryChange("") },
                            ).semantics { contentDescription = "Clear search" }
                            .alpha(clearAlpha),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(AppleSymbols.XmarkCircleFill),
                        contentDescription = null,
                        tint = colors.secondaryLabel,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showCancel,
            enter = fadeIn(tween(150)) + expandHorizontally(),
            exit = fadeOut(tween(120)) + shrinkHorizontally(),
        ) {
            AppleNavTextButton(
                label = "Cancel",
                onClick = {
                    onQueryChange("")
                    focusManager.clearFocus()
                },
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
fun AppleSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .height(AppleSpacing.segmentedHeight)
                .clip(AppleRadii.segmentedTrack)
                .background(colors.tertiarySystemFill)
                .padding(2.dp),
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = if (reduceMotion) tween(0) else AppleMotion.pressSpring(),
            label = "segmentedThumb",
        )

        Box(
            modifier =
                Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .shadow(elevation = 1.dp, shape = AppleRadii.segmentedThumb, clip = false)
                    .clip(AppleRadii.segmentedThumb)
                    .background(colors.segmentedThumb)
                    .then(
                        if (!AppleTheme.isDark) {
                            Modifier.border(
                                width = AppleSpacing.hairline,
                                color = colors.separator,
                                shape = AppleRadii.segmentedThumb,
                            )
                        } else {
                            Modifier
                        },
                    ),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, title ->
                val isSelected = index == safeIndex
                val segInteraction = remember { MutableInteractionSource() }
                val segPressed by segInteraction.collectIsPressedAsState()
                var segImmediate by remember { mutableStateOf(false) }
                val segAlpha = rememberApplePressAlpha(segPressed || segImmediate, 0.35f, "segAlpha_$index")
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .appleImmediatePress(enabled = true) { segImmediate = it }
                            .clickable(
                                interactionSource = segInteraction,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelected(index)
                                },
                            ).semantics { selected = isSelected }
                            .alpha(segAlpha),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        style =
                            typography.footnote.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        color = colors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun AppleInsetGroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = AppleSpacing.screenMargin),
    ) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header.uppercase(),
                style = typography.footnote,
                color = colors.secondaryLabel,
                modifier =
                    Modifier
                        .padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                        .semantics { heading() },
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(AppleRadii.grouped)
                    .background(colors.secondarySystemGroupedBackground),
            content = content,
        )
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = typography.footnote,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleListRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    showChevron: Boolean = false,
    verticalPadding: Dp = 11.dp,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AppleTheme.colors
    val haptics = LocalHapticFeedback.current
    val interactive = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = interactive && (pressed || immediatePressed)
    val bgColor by animateColorAsState(
        targetValue = if (active) colors.systemFill else Color.Transparent,
        animationSpec = if (active) tween(0) else tween(160),
        label = "listRowBg",
    )

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = AppleSpacing.minTouchTarget)
                .background(bgColor)
                .appleImmediatePress(enabled = interactive) { immediatePressed = it }
                .then(
                    when {
                        onLongClick != null ->
                            Modifier.combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = { onClick?.invoke() },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongClick()
                                },
                            )
                        onClick != null ->
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = onClick,
                            )
                        else -> Modifier
                    },
                ).padding(horizontal = 16.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(AppleSymbols.ChevronRight),
                contentDescription = null,
                tint = colors.tertiaryLabel,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun ApplePrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = enabled && !loading && (pressed || immediatePressed)
    val scale = rememberApplePressScale(active, 0.97f, "primaryBtnScale")
    val alpha = rememberApplePressAlpha(active, 0.78f, "primaryBtnAlpha")

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = AppleSpacing.primaryButtonHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(AppleRadii.button)
                .background(if (enabled) colors.accentFill else colors.tertiarySystemFill)
                .hoverable(interactionSource)
                .appleImmediatePress(enabled = enabled && !loading) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled && !loading,
                    role = Role.Button,
                    onClick = onClick,
                ).alpha(if (hovered && enabled && !active) 0.92f else alpha)
                .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            AppleActivityIndicator(color = colors.onAccent, size = 20.dp)
        } else {
            Text(
                text = label,
                style = AppleTheme.typography.headline,
                color = if (enabled) colors.onAccent else colors.tertiaryLabel,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun AppleSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = enabled && (pressed || immediatePressed)
    val scale = rememberApplePressScale(active, 0.97f, "secondaryBtnScale")
    val alpha = rememberApplePressAlpha(active, 0.70f, "secondaryBtnAlpha")

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = AppleSpacing.primaryButtonHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(AppleRadii.button)
                .background(if (hovered && enabled && !active) colors.systemFill else colors.accentSoft)
                .hoverable(interactionSource)
                .appleImmediatePress(enabled = enabled) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).alpha(alpha)
                .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppleTheme.typography.headline,
            color = if (enabled) colors.accent else colors.tertiaryLabel,
            maxLines = 1,
        )
    }
}

@Composable
fun AppleDestructiveButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = enabled && (pressed || immediatePressed)
    val scale = rememberApplePressScale(active, 0.97f, "destructiveBtnScale")
    val alpha = rememberApplePressAlpha(active, 0.70f, "destructiveBtnAlpha")

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = AppleSpacing.primaryButtonHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(AppleRadii.button)
                .background(colors.secondarySystemGroupedBackground)
                .appleImmediatePress(enabled = enabled) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).alpha(alpha)
                .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppleTheme.typography.headline,
            color = if (enabled) colors.destructiveText else colors.tertiaryLabel,
            maxLines = 1,
        )
    }
}

/** Authentic 12-spoke iOS radial activity indicator, safe for Reduce Motion. */
@Composable
fun AppleActivityIndicator(
    modifier: Modifier = Modifier,
    color: Color = AppleTheme.colors.secondaryLabel,
    size: Dp = 22.dp,
) {
    val reduceMotion = AppleTheme.reduceMotion
    val spokeCount = 12
    val phase =
        if (reduceMotion) {
            0f
        } else {
            val transition = rememberInfiniteTransition(label = "appleSpinner")
            val value by transition.animateFloat(
                initialValue = 0f,
                targetValue = spokeCount.toFloat(),
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 900, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "spinnerPhase",
            )
            value
        }

    Canvas(
        modifier =
            modifier
                .size(size)
                .semantics { contentDescription = "Loading" },
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f
        val innerR = radius * 0.48f
        val outerR = radius * 0.92f
        val strokeWidth = radius * 0.16f

        for (i in 0 until spokeCount) {
            val angle = (i * 360f / spokeCount - 90f) * PI.toFloat() / 180f
            val dist = ((i - phase.toInt()) % spokeCount + spokeCount) % spokeCount
            val alpha =
                if (reduceMotion) {
                    0.35f + 0.55f * (i.toFloat() / spokeCount)
                } else {
                    1f - (dist.toFloat() / spokeCount) * 0.80f
                }
            drawLine(
                color = color.copy(alpha = alpha.coerceIn(0.2f, 1f)),
                start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR),
                end = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

data class AppleAlertAction(
    val label: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false,
    val isPreferred: Boolean = false,
)

@Composable
fun AppleAlertDialog(
    title: String,
    message: String,
    actions: List<AppleAlertAction>,
    onDismissRequest: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AppleElevatedSurface {
            val colors = AppleTheme.colors
            val typography = AppleTheme.typography
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(colors.scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier
                            .width(AppleSpacing.alertWidth)
                            .clip(AppleRadii.alert)
                            .background(colors.secondarySystemGroupedBackground)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = title,
                            style = typography.headline,
                            color = colors.label,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = message,
                            style = typography.footnote,
                            color = colors.label,
                            textAlign = TextAlign.Center,
                        )
                    }

                    AppleHairlineDivider()

                    if (actions.size == 2) {
                        Row(modifier = Modifier.fillMaxWidth().height(AppleSpacing.minTouchTarget)) {
                            actions.forEachIndexed { index, action ->
                                val actionColor = if (action.isDestructive) colors.destructiveText else colors.accent
                                val interaction = remember { MutableInteractionSource() }
                                val pressed by interaction.collectIsPressedAsState()
                                var immediate by remember { mutableStateOf(false) }
                                val active = pressed || immediate
                                val bg by animateColorAsState(
                                    targetValue = if (active) colors.systemFill else Color.Transparent,
                                    animationSpec = if (active) tween(0) else tween(160),
                                    label = "alertBtnBg_$index",
                                )
                                Box(
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(bg)
                                            .appleImmediatePress(enabled = true) { immediate = it }
                                            .clickable(
                                                interactionSource = interaction,
                                                indication = null,
                                                role = Role.Button,
                                                onClick = action.onClick,
                                            ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = action.label,
                                        style = if (action.isPreferred) typography.headline else typography.body,
                                        color = actionColor,
                                        maxLines = 1,
                                    )
                                }
                                if (index == 0) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(AppleSpacing.hairline)
                                                .fillMaxHeight()
                                                .background(colors.separator),
                                    )
                                }
                            }
                        }
                    } else {
                        actions.forEachIndexed { index, action ->
                            val actionColor = if (action.isDestructive) colors.destructiveText else colors.accent
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            var immediate by remember { mutableStateOf(false) }
                            val active = pressed || immediate
                            val bg by animateColorAsState(
                                targetValue = if (active) colors.systemFill else Color.Transparent,
                                animationSpec = if (active) tween(0) else tween(160),
                                label = "alertStackBg_$index",
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = AppleSpacing.minTouchTarget)
                                        .background(bg)
                                        .appleImmediatePress(enabled = true) { immediate = it }
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = action.onClick,
                                        ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = action.label,
                                    style = if (action.isPreferred) typography.headline else typography.body,
                                    color = actionColor,
                                    maxLines = 1,
                                )
                            }
                            if (index < actions.lastIndex) {
                                AppleHairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

data class AppleSheetAction(
    val label: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false,
)

@Composable
fun AppleActionSheet(
    actions: List<AppleSheetAction>,
    onDismissRequest: () -> Unit,
    title: String? = null,
    cancelLabel: String = "Cancel",
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AppleElevatedSurface {
            val colors = AppleTheme.colors
            val typography = AppleTheme.typography
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(colors.scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest,
                        ).navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(AppleRadii.actionSheet)
                                .background(colors.secondarySystemGroupedBackground),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = typography.footnote,
                                color = colors.secondaryLabel,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            )
                            AppleHairlineDivider()
                        }
                        actions.forEachIndexed { index, action ->
                            val actionColor = if (action.isDestructive) colors.destructiveText else colors.accent
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            var immediate by remember { mutableStateOf(false) }
                            val active = pressed || immediate
                            val bg by animateColorAsState(
                                targetValue = if (active) colors.systemFill else Color.Transparent,
                                animationSpec = if (active) tween(0) else tween(160),
                                label = "sheetActionBg_$index",
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .background(bg)
                                        .appleImmediatePress(enabled = true) { immediate = it }
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = action.onClick,
                                        ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = action.label,
                                    style = typography.title3.copy(fontWeight = FontWeight.Normal),
                                    color = actionColor,
                                    maxLines = 1,
                                )
                            }
                            if (index < actions.lastIndex) {
                                AppleHairlineDivider()
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    val cancelInteraction = remember { MutableInteractionSource() }
                    val cancelPressed by cancelInteraction.collectIsPressedAsState()
                    var cancelImmediate by remember { mutableStateOf(false) }
                    val cancelActive = cancelPressed || cancelImmediate
                    val cancelOverlay by animateColorAsState(
                        targetValue = if (cancelActive) colors.systemFill else Color.Transparent,
                        animationSpec = if (cancelActive) tween(0) else tween(160),
                        label = "sheetCancelOverlay",
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(AppleRadii.actionSheet)
                                .background(colors.secondarySystemGroupedBackground)
                                .background(cancelOverlay)
                                .appleImmediatePress(enabled = true) { cancelImmediate = it }
                                .clickable(
                                    interactionSource = cancelInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onDismissRequest,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cancelLabel,
                            style = typography.title3.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppleSheetContainer(
    title: String,
    leadingContent: @Composable RowScope.() -> Unit,
    trailingContent: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {},
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppleElevatedSurface {
        val colors = AppleTheme.colors
        val reduceMotion = AppleTheme.reduceMotion
        val scope = rememberCoroutineScope()
        val offsetY = remember { Animatable(0f) }
        var sheetHeightPx by remember { mutableFloatStateOf(1f) }
        val velocityTracker = remember { VelocityTracker() }

        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                    .graphicsLayer { translationY = offsetY.value }
                    .clip(AppleRadii.sheetTop)
                    .background(colors.systemGroupedBackground)
                    .then(
                        if (reduceMotion) {
                            Modifier
                        } else {
                            Modifier.animateContentSize(animationSpec = AppleMotion.sheetSpring())
                        },
                    ),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(dismissEnabled) {
                            detectVerticalDragGestures(
                                onDragStart = { velocityTracker.resetTracking() },
                                onVerticalDrag = { change, dragAmount ->
                                    if (!dismissEnabled) return@detectVerticalDragGestures
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val candidate = offsetY.value + dragAmount
                                    val next =
                                        if (candidate >= 0f) {
                                            candidate
                                        } else {
                                            (candidate * 0.18f).coerceAtLeast(-24f)
                                        }
                                    scope.launch { offsetY.snapTo(next) }
                                },
                                onDragEnd = {
                                    if (!dismissEnabled) {
                                        scope.launch { offsetY.animateTo(0f, AppleMotion.sheetSpring()) }
                                        return@detectVerticalDragGestures
                                    }
                                    val cur = offsetY.value
                                    val vy = velocityTracker.calculateVelocity().y
                                    val projected = cur + (vy / 1000f) * 0.992f / (1f - 0.992f)
                                    val shouldDismiss =
                                        cur > sheetHeightPx * 0.28f ||
                                            (vy > 900f && cur > 24f) ||
                                            projected > sheetHeightPx * 0.45f
                                    if (shouldDismiss) {
                                        scope.launch {
                                            if (reduceMotion) {
                                                offsetY.snapTo(sheetHeightPx)
                                            } else {
                                                offsetY.animateTo(
                                                    targetValue = sheetHeightPx,
                                                    animationSpec = AppleMotion.standardSpring(),
                                                    initialVelocity = vy.coerceAtLeast(0f),
                                                )
                                            }
                                            onDismiss()
                                        }
                                    } else {
                                        scope.launch {
                                            offsetY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = AppleMotion.sheetSpring(),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetY.animateTo(0f, AppleMotion.sheetSpring()) }
                                },
                            )
                        },
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 4.dp)
                            .semantics { contentDescription = "Drag down to dismiss" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(width = AppleSpacing.grabberWidth, height = AppleSpacing.grabberHeight)
                                .clip(AppleRadii.pill)
                                .background(colors.systemGray3),
                    )
                }
                AppleNavigationBar(
                    title = title,
                    scrolled = false,
                    transparentWhenTop = true,
                    applyStatusBarPadding = false,
                    leadingContent = leadingContent,
                    trailingContent = trailingContent,
                )
            }
            AppleHairlineDivider()
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
fun AppleContentUnavailable(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.secondaryLabel,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = typography.title2,
            color = colors.label,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = typography.subheadline,
            color = colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(20.dp))
            ApplePrimaryButton(
                label = actionLabel,
                onClick = onAction,
                modifier = Modifier.widthIn(max = 240.dp),
            )
        }
    }
}

@Composable
fun categoryColor(category: String): Color = AppleTheme.colors.accent

@DrawableRes
fun categorySymbol(category: String): Int =
    when (category) {
        "Identity" -> AppleSymbols.PersonTextRectangle
        "Education", "School" -> AppleSymbols.GraduationCap
        "Work" -> AppleSymbols.Briefcase
        "Receipts", "Receipt" -> AppleSymbols.Receipt
        else -> AppleSymbols.Folder
    }

@Composable
fun AppleCategoryBadge(
    category: String,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    prominent: Boolean = false,
    @DrawableRes iconOverride: Int? = null,
) {
    val colors = AppleTheme.colors
    val containerColor = if (prominent) colors.accentFill else colors.accentSoft
    val iconColor = if (prominent) colors.onAccent else colors.accent
    Box(
        modifier =
            modifier
                .size(size)
                .clip(AppleRadii.categoryBadge)
                .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconOverride ?: categorySymbol(category)),
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(size * 0.6f),
        )
    }
}

@Composable
fun AppleInlineBanner(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    isError: Boolean = false,
    loading: Boolean = false,
    tint: Color = if (isError) AppleTheme.colors.destructiveText else AppleTheme.colors.secondaryLabel,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(AppleRadii.grouped)
                .background(
                    if (isError) {
                        colors.destructiveText.copy(alpha = 0.12f)
                    } else {
                        colors.secondarySystemGroupedBackground
                    },
                ).padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            loading -> {
                AppleActivityIndicator(color = tint, size = 18.dp)
                Spacer(Modifier.width(10.dp))
            }
            icon != null -> {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
        }
        Text(
            text = text,
            style = typography.footnote,
            color = if (isError) colors.destructiveText else colors.label,
        )
    }
}

@Composable
fun DocThumbnail(
    doc: DocItem,
    bitmap: Bitmap?,
    modifier: Modifier = Modifier,
    formatBadge: String? = null,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Box(
        modifier =
            modifier
                .size(width = 42.dp, height = 54.dp)
                .clip(AppleRadii.categoryBadge)
                .background(colors.tertiarySystemFill)
                .border(width = AppleSpacing.hairline, color = colors.separator, shape = AppleRadii.categoryBadge),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bitmap != null -> {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            !formatBadge.isNullOrBlank() -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(AppleSymbols.DocText),
                        contentDescription = null,
                        tint = categoryColor(doc.category),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatBadge,
                        style = typography.caption2.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.secondaryLabel,
                        maxLines = 1,
                    )
                }
            }
            else -> {
                Icon(
                    painter = painterResource(categorySymbol(doc.category)),
                    contentDescription = null,
                    tint = categoryColor(doc.category),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

data class AppleFabAction(
    val label: String,
    @param:DrawableRes val icon: Int,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleExpandingFab(
    expanded: Boolean,
    menuOpen: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "New",
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = pressed || immediatePressed
    val scale = rememberApplePressScale(active, 0.96f, "fabScale")
    val alpha = rememberApplePressAlpha(active, 0.82f, "fabAlpha")
    val iconRotation by animateFloatAsState(
        targetValue = if (menuOpen) 45f else 0f,
        animationSpec = if (reduceMotion) tween(0) else AppleMotion.standardSpring(),
        label = "fabIconRotation",
    )
    val showLabel = expanded && !menuOpen

    Row(
        modifier =
            modifier
                .height(56.dp)
                .widthIn(min = 56.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.shadow(elevation = 8.dp, shape = AppleRadii.pill, clip = false)
                .clip(AppleRadii.pill)
                .background(colors.accentFill)
                .appleImmediatePress(enabled = true) { immediatePressed = it }
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    },
                ).alpha(alpha)
                .semantics {
                    contentDescription = if (menuOpen) "Close quick actions" else "New document"
                }.padding(horizontal = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(AppleSymbols.Plus),
            contentDescription = null,
            tint = colors.onAccent,
            modifier =
                Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = iconRotation },
        )
        AnimatedVisibility(
            visible = showLabel,
            enter =
                if (reduceMotion) {
                    fadeIn(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    expandHorizontally(AppleMotion.standardSpring()) + fadeIn(tween(150))
                },
            exit =
                if (reduceMotion) {
                    fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    shrinkHorizontally(AppleMotion.standardSpring()) + fadeOut(tween(100))
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = typography.headline,
                    color = colors.onAccent,
                    maxLines = 1,
                )
                Spacer(Modifier.width(2.dp))
            }
        }
    }
}

@Composable
fun AppleFabActionMenu(
    visible: Boolean,
    actions: List<AppleFabAction>,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = AppleTheme.reduceMotion
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter =
            if (reduceMotion) {
                fadeIn(tween(AppleMotion.REDUCED_FADE_MS))
            } else {
                fadeIn(tween(140)) +
                    slideInVertically(AppleMotion.sheetSpring()) { it / 3 } +
                    scaleIn(
                        animationSpec = AppleMotion.sheetSpring(),
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(1f, 1f),
                    )
            },
        exit =
            if (reduceMotion) {
                fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
            } else {
                fadeOut(tween(110)) +
                    slideOutVertically(AppleMotion.standardSpring()) { it / 4 } +
                    scaleOut(
                        animationSpec = AppleMotion.standardSpring(),
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin(1f, 1f),
                    )
            },
    ) {
        AppleElevatedSurface {
            val colors = AppleTheme.colors
            val typography = AppleTheme.typography
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                actions.forEach { action ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    var immediatePressed by remember { mutableStateOf(false) }
                    val active = pressed || immediatePressed
                    val scale = rememberApplePressScale(active, 0.97f, "fabActionScale_${action.label}")
                    val overlay by animateColorAsState(
                        targetValue = if (active) colors.systemFill else Color.Transparent,
                        animationSpec = if (active) tween(0) else tween(160),
                        label = "fabActionOverlay_${action.label}",
                    )
                    Row(
                        modifier =
                            Modifier
                                .heightIn(min = 48.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }.shadow(elevation = 6.dp, shape = AppleRadii.pill, clip = false)
                                .clip(AppleRadii.pill)
                                .background(colors.secondarySystemGroupedBackground)
                                .background(overlay)
                                .border(
                                    width = AppleSpacing.hairline,
                                    color = colors.separator,
                                    shape = AppleRadii.pill,
                                ).appleImmediatePress(enabled = true) { immediatePressed = it }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = action.onClick,
                                ).padding(start = 10.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppleCategoryBadge(
                            category = action.label,
                            size = 30.dp,
                            prominent = true,
                            iconOverride = action.icon,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = action.label,
                            style = typography.headline,
                            color = colors.label,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppleToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val colors = AppleTheme.colors
    val reduceMotion = AppleTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var immediatePressed by remember { mutableStateOf(false) }
    val active = enabled && (pressed || immediatePressed)

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accentFill else colors.secondarySystemFill,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
        label = "toggleTrackColor",
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (active && !reduceMotion) 33.dp else 27.dp,
        animationSpec = if (reduceMotion) tween(0) else AppleMotion.pressSpring(),
        label = "toggleThumbWidth",
    )
    val targetOffset =
        if (checked) {
            51.dp - 2.dp - thumbWidth
        } else {
            2.dp
        }
    val thumbOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = if (reduceMotion) tween(0) else AppleMotion.pressSpring(),
        label = "toggleThumbOffset",
    )

    Box(
        modifier =
            modifier
                .heightIn(min = AppleSpacing.minTouchTarget)
                .widthIn(min = 51.dp)
                .alpha(if (enabled) 1f else 0.45f)
                .appleImmediatePress(enabled = enabled) { immediatePressed = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Switch,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckedChange(!checked)
                    },
                ).semantics {
                    toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                    if (contentDescription != null) {
                        this.contentDescription = contentDescription
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 51.dp, height = 31.dp)
                    .clip(AppleRadii.pill)
                    .background(trackColor),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier =
                    Modifier
                        .offset(x = thumbOffset.coerceAtLeast(2.dp))
                        .size(width = thumbWidth.coerceAtLeast(27.dp), height = 27.dp)
                        .shadow(elevation = 3.dp, shape = AppleRadii.pill, clip = false)
                        .clip(AppleRadii.pill)
                        .background(Color.White),
            )
        }
    }
}

enum class PopoverArrowDirection {
    Up,
    Down,
}

@Composable
fun AppleTipPopover(
    title: String,
    body: String,
    @DrawableRes icon: Int,
    stepIndex: Int,
    totalSteps: Int,
    arrowDirection: PopoverArrowDirection,
    arrowOffsetXFraction: Float,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppleElevatedSurface {
        val colors = AppleTheme.colors
        val typography = AppleTheme.typography
        val focusRequester = remember { FocusRequester() }
        val isLastStep = stepIndex >= totalSteps - 1
        val cardShape = RoundedCornerShape(14.dp)
        val surfaceColor = colors.secondarySystemGroupedBackground.copy(alpha = 0.97f)
        val borderColor = colors.separator
        val clampedFraction = arrowOffsetXFraction.coerceIn(0.10f, 0.90f)

        LaunchedEffect(stepIndex) {
            runCatching { focusRequester.requestFocus() }
        }

        Column(
            modifier =
                modifier
                    .focusRequester(focusRequester)
                    .focusable()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ).semantics {
                        liveRegion = LiveRegionMode.Assertive
                        contentDescription =
                            "Tour step ${stepIndex + 1} of $totalSteps. $title. $body"
                    },
        ) {
            if (arrowDirection == PopoverArrowDirection.Up) {
                PopoverArrow(
                    direction = PopoverArrowDirection.Up,
                    offsetXFraction = clampedFraction,
                    fillColor = surfaceColor,
                    borderColor = borderColor,
                )
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 10.dp, shape = cardShape, clip = false)
                        .clip(cardShape)
                        .background(surfaceColor)
                        .border(AppleSpacing.hairline, borderColor, cardShape)
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = typography.headline,
                        color = colors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stepIndex + 1} of $totalSteps",
                        style = typography.caption1,
                        color = colors.tertiaryLabel,
                        maxLines = 1,
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = body,
                    style = typography.subheadline,
                    color = colors.secondaryLabel,
                )

                Spacer(Modifier.height(8.dp))

                AppleHairlineDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val skipInteraction = remember { MutableInteractionSource() }
                    val skipPressed by skipInteraction.collectIsPressedAsState()
                    var skipImmediate by remember { mutableStateOf(false) }
                    val skipAlpha = rememberApplePressAlpha(skipPressed || skipImmediate, 0.25f, "tipSkipAlpha")
                    Box(
                        modifier =
                            Modifier
                                .heightIn(min = AppleSpacing.minTouchTarget)
                                .appleImmediatePress(enabled = true) { skipImmediate = it }
                                .clickable(
                                    interactionSource = skipInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onSkip,
                                ).padding(end = 12.dp)
                                .alpha(skipAlpha),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Skip",
                            style = typography.subheadline,
                            color = colors.secondaryLabel,
                            maxLines = 1,
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (stepIndex > 0) {
                        val prevInteraction = remember { MutableInteractionSource() }
                        val prevPressed by prevInteraction.collectIsPressedAsState()
                        var prevImmediate by remember { mutableStateOf(false) }
                        val prevAlpha = rememberApplePressAlpha(prevPressed || prevImmediate, 0.25f, "tipPrevAlpha")
                        Box(
                            modifier =
                                Modifier
                                    .heightIn(min = AppleSpacing.minTouchTarget)
                                    .appleImmediatePress(enabled = true) { prevImmediate = it }
                                    .clickable(
                                        interactionSource = prevInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onPrevious,
                                    ).padding(horizontal = 12.dp)
                                    .alpha(prevAlpha),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Previous",
                                style = typography.subheadline.copy(fontWeight = FontWeight.Medium),
                                color = colors.accent,
                                maxLines = 1,
                            )
                        }
                    }

                    val nextInteraction = remember { MutableInteractionSource() }
                    val nextPressed by nextInteraction.collectIsPressedAsState()
                    var nextImmediate by remember { mutableStateOf(false) }
                    val nextActive = nextPressed || nextImmediate
                    val nextScale = rememberApplePressScale(nextActive, 0.97f, "tipNextScale")
                    val nextAlpha = rememberApplePressAlpha(nextActive, 0.78f, "tipNextAlpha")
                    Box(
                        modifier =
                            Modifier
                                .heightIn(min = AppleSpacing.minTouchTarget)
                                .appleImmediatePress(enabled = true) { nextImmediate = it }
                                .clickable(
                                    interactionSource = nextInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onNext,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .heightIn(min = 34.dp)
                                    .graphicsLayer {
                                        scaleX = nextScale
                                        scaleY = nextScale
                                    }.clip(AppleRadii.pill)
                                    .background(colors.accentFill)
                                    .alpha(nextAlpha)
                                    .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (isLastStep) "Done" else "Next",
                                style = typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onAccent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (arrowDirection == PopoverArrowDirection.Down) {
                PopoverArrow(
                    direction = PopoverArrowDirection.Down,
                    offsetXFraction = clampedFraction,
                    fillColor = surfaceColor,
                    borderColor = borderColor,
                )
            }
        }
    }
}

@Composable
private fun PopoverArrow(
    direction: PopoverArrowDirection,
    offsetXFraction: Float,
    fillColor: Color,
    borderColor: Color,
) {
    val density = LocalDensity.current
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(9.dp),
    ) {
        val basePx = with(density) { 18.dp.toPx() }
        val halfBase = basePx / 2f
        val minCenter = with(density) { 24.dp.toPx() }
        val maxCenter = (size.width - minCenter).coerceAtLeast(minCenter)
        val cx = (size.width * offsetXFraction).coerceIn(minCenter, maxCenter)

        val fillPath =
            Path().apply {
                if (direction == PopoverArrowDirection.Up) {
                    moveTo(cx - halfBase, size.height)
                    lineTo(cx, 0f)
                    lineTo(cx + halfBase, size.height)
                    close()
                } else {
                    moveTo(cx - halfBase, 0f)
                    lineTo(cx, size.height)
                    lineTo(cx + halfBase, 0f)
                    close()
                }
            }
        drawPath(path = fillPath, color = fillColor)

        val strokePath =
            Path().apply {
                if (direction == PopoverArrowDirection.Up) {
                    moveTo(cx - halfBase, size.height)
                    lineTo(cx, 0f)
                    lineTo(cx + halfBase, size.height)
                } else {
                    moveTo(cx - halfBase, 0f)
                    lineTo(cx, size.height)
                    lineTo(cx + halfBase, 0f)
                }
            }
        drawPath(
            path = strokePath,
            color = borderColor,
            style = Stroke(width = with(density) { AppleSpacing.hairline.toPx() }),
        )
    }
}

@Composable
fun AppleTourOverlay(
    steps: List<TourStep>,
    currentStepIndex: Int,
    targetBounds: Map<TourTarget, Rect>,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = steps.getOrNull(currentStepIndex) ?: return
    val colors = AppleTheme.colors
    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val accent = colors.accent

    BackHandler(onBack = onSkip)

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSkip,
                ),
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val marginPx = with(density) { 16.dp.toPx() }
        val maxCardWidthDp = 360.dp
        val cardWidthDp = minOf(maxWidth - 32.dp, maxCardWidthDp).coerceAtLeast(220.dp)
        val cardWidthPx = with(density) { cardWidthDp.toPx() }
        val ringPadPx = with(density) { 6.dp.toPx() }
        val gapPx = with(density) { 10.dp.toPx() }
        val safeTopPx = statusTopPx + with(density) { 12.dp.toPx() }
        val safeBottomPx = containerH - navBottomPx - with(density) { 12.dp.toPx() }

        var popoverHeightPx by remember { mutableIntStateOf(with(density) { 180.dp.roundToPx() }) }

        val rawRect = targetBounds[step.target]
        if (rawRect != null && !rawRect.isEmpty) {
            val cornerPx =
                if (step.target == TourTarget.Fab) {
                    (rawRect.height + ringPadPx * 2f) / 2f
                } else {
                    with(density) { 12.dp.toPx() }
                }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val topLeft = Offset(rawRect.left - ringPadPx, rawRect.top - ringPadPx)
                val rectSize = Size(rawRect.width + ringPadPx * 2f, rawRect.height + ringPadPx * 2f)
                val radius = CornerRadius(cornerPx, cornerPx)
                drawRoundRect(
                    color = accent.copy(alpha = 0.10f),
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = accent,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = radius,
                    style = Stroke(width = with(density) { 2.dp.toPx() }),
                )
            }
        }

        val arrowDirection =
            if (rawRect != null && rawRect.center.y > containerH * 0.52f) {
                PopoverArrowDirection.Down
            } else {
                PopoverArrowDirection.Up
            }

        val targetCenterX = rawRect?.center?.x ?: (containerW / 2f)
        val desiredX = targetCenterX - cardWidthPx / 2f
        val maxPopoverX = (containerW - cardWidthPx - marginPx).coerceAtLeast(marginPx)
        val popoverX = desiredX.coerceIn(marginPx, maxPopoverX)
        val arrowOffsetFraction = ((targetCenterX - popoverX) / cardWidthPx).coerceIn(0.10f, 0.90f)

        val desiredY =
            when {
                rawRect == null -> (containerH - popoverHeightPx) / 2f
                arrowDirection == PopoverArrowDirection.Up -> rawRect.bottom + ringPadPx + gapPx
                else -> rawRect.top - ringPadPx - gapPx - popoverHeightPx
            }
        val maxPopoverY = (safeBottomPx - popoverHeightPx).coerceAtLeast(safeTopPx)
        val popoverY = desiredY.coerceIn(safeTopPx, maxPopoverY)

        AppleTipPopover(
            title = step.title,
            body = step.body,
            icon = step.icon,
            stepIndex = currentStepIndex,
            totalSteps = steps.size,
            arrowDirection = arrowDirection,
            arrowOffsetXFraction = arrowOffsetFraction,
            onPrevious = onPrevious,
            onNext = onNext,
            onSkip = onSkip,
            modifier =
                Modifier
                    .width(cardWidthDp)
                    .onSizeChanged { popoverHeightPx = it.height }
                    .offset { IntOffset(popoverX.roundToInt(), popoverY.roundToInt()) },
        )
    }
}
