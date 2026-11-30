package com.autoflow.moneymanager.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

object MoneyMotion {
    /** Workhorse glide: single ~14% soft settle (~280ms), used for period slides, pushes, sheets. */
    val GlideInt = spring<IntOffset>(
        dampingRatio = 0.82f,
        stiffness = 280f
    )

    val GlideIntSize = spring<IntSize>(
        dampingRatio = 0.82f,
        stiffness = 280f
    )

    val GlideFloat = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 280f
    )

    /** Tight micro-interaction snap (~160-220ms), used for underlines, FAB morph, press bounce. */
    val SnapDp = spring<Dp>(
        dampingRatio = 0.72f,
        stiffness = 500f
    )

    val SnapFloat = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 500f
    )

    val SnapInt = spring<IntOffset>(
        dampingRatio = 0.72f,
        stiffness = 500f
    )

    /** Opacity and color transitions (avoids spring overshoot artifacts on alpha). */
    val Tween220 = tween<Float>(
        durationMillis = 220,
        easing = FastOutSlowInEasing
    )

    val TweenColor220 = tween<Color>(
        durationMillis = 220,
        easing = FastOutSlowInEasing
    )

    val Tween180 = tween<Float>(
        durationMillis = 180,
        easing = FastOutSlowInEasing
    )

    val Tween140 = tween<Float>(
        durationMillis = 140,
        easing = FastOutSlowInEasing
    )
}

/**
 * Chronological/ordinal composite key for [PeriodSlideContainer].
 * Changes within the same [group] slide horizontally based on [period] then [sub];
 * changes across [group] (e.g. Monthly <-> Weekly mode) perform a clean scale-fade.
 */
data class PeriodSlideKey(
    val group: Int = 0,
    val period: Int = 0,
    val sub: Int = 0
)

/**
 * Wraps period-scoped content with C1-continuous finger-follow drag preview and directional
 * spring-settled horizontal transitions on period or sub-tab changes.
 */
@Composable
fun PeriodSlideContainer(
    targetKey: PeriodSlideKey,
    modifier: Modifier = Modifier,
    onSwipeLeft: (() -> Unit)? = null,
    onSwipeRight: (() -> Unit)? = null,
    content: @Composable (PeriodSlideKey) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    val latestLeft by rememberUpdatedState(onSwipeLeft)
    val latestRight by rememberUpdatedState(onSwipeRight)

    val gestureModifier = if (onSwipeLeft != null && onSwipeRight != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var totalDx = 0f
                var totalDy = 0f
                var prevX = down.position.x
                var prevY = down.position.y
                // 0 = undecided, 1 = locked horizontal, -1 = yielded to vertical scroll/child
                var lockState = 0
                val touchSlop = viewConfiguration.touchSlop

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (lockState == 1) change.consume()
                        break
                    }
                    if (lockState == 0 && change.isConsumed && change.positionChanged()) {
                        lockState = -1
                        break
                    }
                    val dx = change.position.x - prevX
                    val dy = change.position.y - prevY
                    prevX = change.position.x
                    prevY = change.position.y
                    totalDx += dx
                    totalDy += dy

                    if (lockState == 0 && hypot(totalDx, totalDy) > touchSlop) {
                        if (abs(totalDx) > abs(totalDy) * 1.5f) {
                            lockState = 1
                        } else {
                            lockState = -1
                            break
                        }
                    }

                    if (lockState == 1) {
                        change.consume()
                        val maxTravel = (size.width * 0.45f).coerceAtLeast(120f)
                        val rubberOffset = (totalDx / 3f).coerceIn(-maxTravel, maxTravel)
                        scope.launch { dragOffset.snapTo(rubberOffset) }
                    }
                }

                if (lockState == 1) {
                    val minSwipePx = 90.dp.toPx()
                    if (abs(totalDx) >= minSwipePx && abs(totalDx) > abs(totalDy) * 1.5f) {
                        if (totalDx < 0f) latestLeft?.invoke() else latestRight?.invoke()
                        scope.launch { dragOffset.animateTo(0f, MoneyMotion.GlideFloat) }
                    } else {
                        scope.launch { dragOffset.animateTo(0f, MoneyMotion.SnapFloat) }
                    }
                } else if (dragOffset.value != 0f) {
                    scope.launch { dragOffset.animateTo(0f, MoneyMotion.SnapFloat) }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .then(gestureModifier)
            .graphicsLayer { translationX = dragOffset.value }
    ) {
        AnimatedContent(
            targetState = targetKey,
            transitionSpec = { periodSlideTransitionSpec() },
            label = "PeriodSlideContent"
        ) { state ->
            content(state)
        }
    }
}

/**
 * Keeps [current] live while [isActive] is true, and preserves the last seen snapshot
 * while an outgoing AnimatedContent branch is exiting.
 */
@Composable
fun <T> rememberActiveSnapshot(isActive: Boolean, current: T): T {
    var holder by remember { mutableStateOf(current) }
    if (isActive) {
        holder = current
    }
    return holder
}

private fun AnimatedContentTransitionScope<PeriodSlideKey>.periodSlideTransitionSpec(): ContentTransform {
    if (targetState.group != initialState.group) {
        return (fadeIn(MoneyMotion.Tween220) + scaleIn(initialScale = 0.97f, animationSpec = MoneyMotion.GlideFloat))
            .togetherWith(fadeOut(MoneyMotion.Tween140))
    }

    val dir = when {
        targetState.period != initialState.period -> targetState.period.compareTo(initialState.period)
        targetState.sub != initialState.sub -> targetState.sub.compareTo(initialState.sub)
        else -> 0
    }

    return when {
        dir > 0 -> (slideInHorizontally(MoneyMotion.GlideInt) { it / 4 } + fadeIn(MoneyMotion.Tween220))
            .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { -it / 3 } + fadeOut(MoneyMotion.Tween220))
        dir < 0 -> (slideInHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeIn(MoneyMotion.Tween220))
            .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { it / 3 } + fadeOut(MoneyMotion.Tween220))
        else -> EnterTransition.None.togetherWith(ExitTransition.None)
    }
}

/**
 * Shared spring-driven sliding underline indicator for multi-tab bars.
 */
@Composable
fun SlidingTabUnderline(
    tabCount: Int,
    selectedIndex: Int,
    indicatorColor: Color,
    modifier: Modifier = Modifier,
    indicatorHeight: Dp = 2.5.dp
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(indicatorHeight)
    ) {
        val safeCount = tabCount.coerceAtLeast(1)
        val tabWidth = maxWidth / safeCount
        val targetOffset = tabWidth * selectedIndex.coerceIn(0, safeCount - 1)
        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = MoneyMotion.SnapDp,
            label = "SlidingTabUnderlineOffset"
        )
        val animatedColor by animateColorAsState(
            targetValue = indicatorColor,
            animationSpec = MoneyMotion.TweenColor220,
            label = "SlidingTabUnderlineColor"
        )
        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(tabWidth)
                .height(indicatorHeight)
                .background(animatedColor)
        )
    }
}

/**
 * Tactile press compression and spring release without altering layout bounds or interfering
 * with clickable children or scrollable parents.
 */
fun Modifier.pressBounce(
    targetScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) targetScale else 1f,
        animationSpec = MoneyMotion.SnapFloat,
        label = "PressBounceScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val anyPressed = event.changes.any { it.pressed }
                    if (!anyPressed) break
                    if (event.changes.any { it.positionChanged() && it.isConsumed }) break
                }
                isPressed = false
            }
        }
}
