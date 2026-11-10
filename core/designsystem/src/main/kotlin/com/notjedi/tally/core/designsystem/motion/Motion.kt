package com.notjedi.tally.core.designsystem.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * Tally's motion tokens. One duration and one easing for screen changes, springs for things
 * you touch. Compose scales all of these by the system animator scale, so "Remove animations"
 * turns every one of them into an instant cut without extra code.
 */
object TallyMotion {
    /** Screen-to-screen duration. */
    const val DURATION = 350

    /** Fade-through: the outgoing screen leaves in the first 90ms, the new one arrives after. */
    const val FADE_OUT = 90

    /**
     * Material's fast-out-slow-in. (An earlier, front-loaded curve did half the move in the first
     * 60ms, so screen changes read as instant.)
     */
    val Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    fun <T> standard(duration: Int = DURATION, delay: Int = 0): FiniteAnimationSpec<T> =
        tween(duration, delay, Easing)

    /** Things that move under your finger: the nav pill, chips, sheets. */
    fun <T> touch(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
}

/** Shared-element keys used on both ends of a container transform. */
object SharedKeys {
    const val ADD = "add-fab"
    const val FROM_HOME = "home"
    const val FROM_ACTIVITY = "activity"

    /**
     * A transaction row and the detail screen it opens. [from] names the list the row is on, so
     * this key only links a row to its detail; the tab-to-tab slide uses [row].
     */
    fun txn(id: String, from: String) = "txn-$from-$id"

    /** The same row on Home's Recent and in Activity: it slides between the two on a tab switch. */
    fun row(id: String) = "row-$id"
}

/**
 * Stacking inside the shared-transition layer, which draws above every screen: rows sliding
 * between tabs stay under the nav bar, and screens growing out of a row or the + stay above it.
 */
private object OverlayZ {
    const val ROW = 0f
    const val BAR = 1f
    const val CONTAINER = 2f
}

/** Set by the app shell around the NavHost. Null in previews and screenshot tests. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The visibility scope of the screen being drawn (a nav destination, or the bottom bar). */
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Lets a nav destination's content take part in shared transitions. */
@Composable
fun AnimatedVisibilityScope.ProvideNavAnimation(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this, content = content)
}

/**
 * Container transform: the element with the same [key] on the next screen grows out of this one
 * (row → detail, + button → Add). A no-op when there is no shared scope (previews, tests).
 *
 * [openOnly]: take part only while this screen opens, so leaving it uses the normal back
 * animation. For screens whose source isn't there during a back swipe (Add and its + button).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.containerTransform(key: Any, shape: Shape, openOnly: Boolean = false): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    if (openOnly) {
        // Drop out once fully open. (A back swipe seeks the exit without reporting it as the
        // target, so "is it leaving?" can't be asked mid-gesture.)
        val t = visibility.transition
        var opened by remember { mutableStateOf(false) }
        LaunchedEffect(t.currentState, t.targetState) {
            if (t.currentState == EnterExitState.Visible && t.targetState == EnterExitState.Visible) opened = true
        }
        if (opened) return this
    }
    return with(shared) {
        this@containerTransform.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            enter = fadeIn(TallyMotion.standard()),
            exit = fadeOut(TallyMotion.standard(duration = TallyMotion.DURATION / 2)),
            boundsTransform = ContainerBounds,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
            zIndexInOverlay = OverlayZ.CONTAINER,
        )
    }
}

/**
 * A row that also appears on the other tab (Home's Recent and Activity show the same latest
 * transactions). On a tab switch it slides from its place on one to its place on the other.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedRow(key: Any): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(shared) {
        this@sharedRow.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            boundsTransform = ContainerBounds,
            zIndexInOverlay = OverlayZ.ROW,
        )
    }
}

/** For the nav bar: while rows slide between tabs, draw the bar over them, not under. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.aboveSharedRows(): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    return with(shared) { this@aboveSharedRows.renderInSharedTransitionScopeOverlay(zIndexInOverlay = OverlayZ.BAR) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val ContainerBounds = BoundsTransform { _, _ -> TallyMotion.standard() }
