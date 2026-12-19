package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent as AndroidKeyEvent
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

enum class EscapeAction {
    CLOSE_INNER_POPUP,
    CLEAR_TEXT_FOCUS,
    DISMISS
}

fun resolveEscapeAction(
    hasInnerPopup: Boolean,
    hasFocusedTextInput: Boolean
): EscapeAction = when {
    hasInnerPopup -> EscapeAction.CLOSE_INNER_POPUP
    hasFocusedTextInput -> EscapeAction.CLEAR_TEXT_FOCUS
    else -> EscapeAction.DISMISS
}

class SheetFocusTracker {
    private var focusedCount by mutableIntStateOf(0)

    val hasFocusedTextInput: Boolean
        get() = focusedCount > 0

    internal fun onFieldFocusChanged(focused: Boolean) {
        focusedCount = if (focused) {
            focusedCount + 1
        } else {
            (focusedCount - 1).coerceAtLeast(0)
        }
    }
}

val LocalSheetFocusTracker = compositionLocalOf<SheetFocusTracker?> { null }

fun Modifier.trackSheetTextFocus(): Modifier = composed {
    val tracker = LocalSheetFocusTracker.current
    var wasFocused by remember { mutableStateOf(false) }

    DisposableEffect(tracker) {
        onDispose {
            if (wasFocused) {
                tracker?.onFieldFocusChanged(false)
                wasFocused = false
            }
        }
    }

    onFocusChanged { state ->
        val nowFocused = state.isFocused
        if (nowFocused != wasFocused) {
            wasFocused = nowFocused
            tracker?.onFieldFocusChanged(nowFocused)
        }
    }
}

private data class EscapeHandlerEntry(
    val id: Int,
    val onEscape: () -> Boolean
)

class WindowEscapeRegistry {
    private var nextId = 1
    private val stack = mutableStateListOf<EscapeHandlerEntry>()
    private var lastHandledDownTime = -1L

    fun register(onEscape: () -> Boolean): Int {
        val id = nextId++
        stack.add(EscapeHandlerEntry(id, onEscape))
        return id
    }

    fun unregister(id: Int) {
        stack.removeAll { it.id == id }
    }

    fun dispatchKeyEvent(event: AndroidKeyEvent?): Boolean {
        if (event == null || event.keyCode != AndroidKeyEvent.KEYCODE_ESCAPE) return false
        if (stack.isEmpty()) return false
        return when (event.action) {
            AndroidKeyEvent.ACTION_DOWN -> {
                if (event.repeatCount > 0) return true
                if (event.downTime == lastHandledDownTime) return true
                val top = stack.lastOrNull() ?: return false
                val handled = top.onEscape()
                if (handled) {
                    lastHandledDownTime = event.downTime
                }
                handled
            }

            AndroidKeyEvent.ACTION_UP -> {
                if (event.downTime == lastHandledDownTime) {
                    lastHandledDownTime = -1L
                    true
                } else {
                    false
                }
            }

            else -> false
        }
    }
}

val LocalWindowEscapeRegistry = compositionLocalOf<WindowEscapeRegistry?> { null }

private class EscapeInterceptingWindowCallback(
    private val delegate: Window.Callback,
    private val onKeyEvent: (AndroidKeyEvent?) -> Boolean
) : Window.Callback by delegate {
    override fun dispatchKeyEvent(event: AndroidKeyEvent?): Boolean {
        if (onKeyEvent(event)) return true
        return delegate.dispatchKeyEvent(event)
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
fun rememberWindowEscapeRegistry(): WindowEscapeRegistry = remember { WindowEscapeRegistry() }

@Composable
fun InstallWindowEscapeHost(registry: WindowEscapeRegistry) {
    val view = LocalView.current
    DisposableEffect(view, registry) {
        val window = (view.parent as? DialogWindowProvider)?.window
            ?: view.context.findHostActivity()?.window
        val original = window?.callback
        val wrapped = if (window != null && original != null) {
            EscapeInterceptingWindowCallback(original) { registry.dispatchKeyEvent(it) }.also {
                window.callback = it
            }
        } else {
            null
        }
        onDispose {
            if (window != null && original != null && window.callback === wrapped) {
                window.callback = original
            }
        }
    }
}

@Composable
fun RegisterWindowEscapeHandler(
    enabled: Boolean = true,
    hasInnerPopup: () -> Boolean = { false },
    hasFocusedTextInput: () -> Boolean = { false },
    onCloseInnerPopup: () -> Unit = {},
    onClearTextFocus: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val registry = LocalWindowEscapeRegistry.current ?: return
    val currentHasPopup by rememberUpdatedState(hasInnerPopup)
    val currentHasFocus by rememberUpdatedState(hasFocusedTextInput)
    val currentClosePopup by rememberUpdatedState(onCloseInnerPopup)
    val currentClearFocus by rememberUpdatedState(onClearTextFocus)
    val currentDismiss by rememberUpdatedState(onDismiss)

    DisposableEffect(registry, enabled) {
        if (!enabled) {
            onDispose { }
        } else {
            val id = registry.register {
                when (resolveEscapeAction(currentHasPopup(), currentHasFocus())) {
                    EscapeAction.CLOSE_INNER_POPUP -> currentClosePopup()
                    EscapeAction.CLEAR_TEXT_FOCUS -> currentClearFocus()
                    EscapeAction.DISMISS -> currentDismiss()
                }
                true
            }
            onDispose {
                registry.unregister(id)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseSheetDragHandlePill(
    modifier: Modifier = Modifier,
    color: Color = BottomSheetDefaults.ScrimColor.copy(alpha = 0f),
    testTagName: String = "sheet_drag_handle"
) {
    val pillColor = if (color.alpha > 0f) {
        color
    } else {
        androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(pillColor)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    sheetGesturesEnabled: Boolean = true,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { PulseSheetDragHandlePill() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    hasInnerPopup: () -> Boolean = { false },
    onCloseInnerPopup: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val focusTracker = remember { SheetFocusTracker() }
    val lastPointerWasMouse: MutableState<Boolean> = remember { mutableStateOf(false) }
    var mouseBodyBlocked by remember { mutableStateOf(false) }
    val lastHandledEscapeDownTime = remember { mutableStateOf(-1L) }

    val currentHasPopup by rememberUpdatedState(hasInnerPopup)
    val currentClosePopup by rememberUpdatedState(onCloseInnerPopup)
    val currentDismiss by rememberUpdatedState(onDismissRequest)

    val mouseOverscrollAbsorber = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                return if (lastPointerWasMouse.value && available.y > 0f) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return if (lastPointerWasMouse.value && available.y > 0f) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }

    val wrappedDragHandle: (@Composable () -> Unit)? = if (dragHandle != null) {
        {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val hasMouse = event.changes.any { it.type == PointerType.Mouse }
                                val hasTouch = event.changes.any { it.type == PointerType.Touch }
                                if (hasMouse) {
                                    lastPointerWasMouse.value = true
                                    mouseBodyBlocked = false
                                } else if (hasTouch) {
                                    lastPointerWasMouse.value = false
                                    mouseBodyBlocked = false
                                }
                            }
                        }
                    }
            ) {
                dragHandle()
            }
        }
    } else {
        null
    }

    val effects = LocalVisualEffectsConfig.current
    val liveCrossWindowBlur = effects.windowBackdropBlur && rememberCrossWindowBlurEnabled()
    val liquidGlass = effects.liquidGlassEdges && isLiquidGlassSupported()
    val effectiveScrimColor = if (liveCrossWindowBlur) {
        scrimColor.copy(alpha = (scrimColor.alpha * 0.56f).coerceIn(0.08f, 0.34f))
    } else {
        scrimColor
    }
    val effectiveContainerColor = if (liquidGlass) {
        containerColor.copy(alpha = 0.92f)
    } else {
        containerColor
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        sheetGesturesEnabled = sheetGesturesEnabled && !mouseBodyBlocked,
        shape = shape,
        containerColor = effectiveContainerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        scrimColor = effectiveScrimColor,
        dragHandle = wrappedDragHandle,
        contentWindowInsets = contentWindowInsets,
        properties = properties
    ) {
        val focusManager = LocalFocusManager.current
        val dialogView = LocalView.current

        WindowBackdropBlurEffect(
            enabled = effects.windowBackdropBlur,
            blurRadiusDp = 28.dp
        )

        fun handleEscapeKey(event: AndroidKeyEvent?): Boolean {
            if (event == null || event.keyCode != AndroidKeyEvent.KEYCODE_ESCAPE) return false
            return when (event.action) {
                AndroidKeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount > 0) return true
                    if (event.downTime == lastHandledEscapeDownTime.value) return true
                    lastHandledEscapeDownTime.value = event.downTime
                    when (resolveEscapeAction(currentHasPopup(), focusTracker.hasFocusedTextInput)) {
                        EscapeAction.CLOSE_INNER_POPUP -> currentClosePopup()
                        EscapeAction.CLEAR_TEXT_FOCUS -> focusManager.clearFocus(force = true)
                        EscapeAction.DISMISS -> currentDismiss()
                    }
                    true
                }

                AndroidKeyEvent.ACTION_UP -> {
                    if (event.downTime == lastHandledEscapeDownTime.value) {
                        lastHandledEscapeDownTime.value = -1L
                        true
                    } else {
                        false
                    }
                }

                else -> false
            }
        }

        DisposableEffect(dialogView) {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
            val original = dialogWindow?.callback
            val wrapped = if (dialogWindow != null && original != null) {
                EscapeInterceptingWindowCallback(original) { handleEscapeKey(it) }.also {
                    dialogWindow.callback = it
                }
            } else {
                null
            }
            onDispose {
                if (dialogWindow != null && original != null && dialogWindow.callback === wrapped) {
                    dialogWindow.callback = original
                }
            }
        }

        CompositionLocalProvider(LocalSheetFocusTracker provides focusTracker) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassRim(cornerRadius = 28.dp, enabled = liquidGlass, topOnly = true, intensity = 0.95f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val hasMouse = event.changes.any { it.type == PointerType.Mouse }
                                val hasTouch = event.changes.any { it.type == PointerType.Touch }
                                if (hasMouse) {
                                    lastPointerWasMouse.value = true
                                    mouseBodyBlocked = true
                                } else if (hasTouch) {
                                    lastPointerWasMouse.value = false
                                    mouseBodyBlocked = false
                                }
                            }
                        }
                    }
                    .nestedScroll(mouseOverscrollAbsorber)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.key == Key.Escape &&
                            (keyEvent.type == KeyEventType.KeyDown || keyEvent.type == KeyEventType.KeyUp)
                        ) {
                            handleEscapeKey(keyEvent.nativeKeyEvent)
                        } else {
                            false
                        }
                    }
            ) {
                content()
            }
        }
    }
}
