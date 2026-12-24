package com.jaben.jtv.ui.components

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import com.jaben.jtv.data.TvSoundEffectManager
import com.jaben.jtv.data.TvThemeManager

val TvFocusBorderColor: Color get() = TvThemeManager.activePreset.accentColor
val TvSurfaceDark: Color get() = TvThemeManager.activePreset.surfaceColor
val TvSurfaceElevated: Color get() = TvThemeManager.activePreset.elevatedColor
val TvSurfaceSelected: Color get() = TvThemeManager.activePreset.selectedColor
val TvBgColor: Color get() = TvThemeManager.activePreset.bgColor
val TvTextPrimary: Color get() = TvThemeManager.activePreset.textPrimaryColor
val TvTextSecondary: Color get() = TvThemeManager.activePreset.textSecondaryColor
val TvAccentDeep: Color get() = TvThemeManager.activePreset.accentDeepColor
val TvIsDarkTheme: Boolean get() = TvThemeManager.activePreset.isDark
val TvIsLiquidGlass: Boolean get() = TvThemeManager.activePreset.isLiquidGlass
val TvBorderSubtle: Color get() = when {
    TvIsLiquidGlass && TvIsDarkTheme -> Color.White.copy(alpha = 0.16f)
    TvIsLiquidGlass && !TvIsDarkTheme -> Color.White.copy(alpha = 0.65f)
    TvIsDarkTheme -> Color.White.copy(alpha = 0.06f)
    else -> Color.Black.copy(alpha = 0.07f)
}

object TvLiquidFocusTracker {
    var focusCenter by mutableStateOf(Offset.Unspecified)
}

fun isDpadConfirmKey(nativeKeyCode: Int): Boolean {
    return nativeKeyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        nativeKeyCode == KeyEvent.KEYCODE_ENTER ||
        nativeKeyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
}

/**
 * TV 遥控器获焦容器：
 * - 获焦时微放大（默认 1.05x）并显示高亮边框与发光阴影
 * - 兼容遥控器 OK / Enter / 触摸点击
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    focusScale: Float = 1.05f,
    shape: Shape = RoundedCornerShape(12.dp),
    containerColor: Color = TvSurfaceDark,
    focusedContainerColor: Color = TvSurfaceElevated,
    selectedContainerColor: Color = TvSurfaceSelected.copy(alpha = 0.24f),
    borderColor: Color = TvBorderSubtle,
    focusedBorderColor: Color = TvFocusBorderColor,
    focusedBorderWidth: Dp = 2.dp,
    focusRequester: FocusRequester? = null,
    playFocusSound: Boolean = true,
    onFocused: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    val context = LocalContext.current
    var isFocused by remember { mutableStateOf(false) }
    var dpadDownAtMs by remember { mutableStateOf(0L) }
    var dpadLongPressTriggered by remember { mutableStateOf(false) }
    val cardCenterXY = remember { floatArrayOf(Float.NaN, Float.NaN) }
    val liquidMode = TvIsLiquidGlass
    val targetScale = if (isFocused && enabled) focusScale else 1f
    val scaleAnim by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 100),
        label = "tvFocusScale"
    )
    val glintProgress by animateFloatAsState(
        targetValue = if (liquidMode && isFocused) 1.35f else -0.35f,
        animationSpec = tween(durationMillis = if (isFocused) 320 else 120),
        label = "tvLiquidGlint"
    )
    val proximityBoost = 0f

    val rawBg = when {
        isFocused -> focusedContainerColor
        selected -> selectedContainerColor
        else -> containerColor
    }
    val bg = if (liquidMode) {
        val targetAlpha = when {
            isFocused -> if (TvIsDarkTheme) 0.82f else 0.90f
            selected -> if (TvIsDarkTheme) 0.72f else 0.84f
            else -> if (TvIsDarkTheme) (0.58f + proximityBoost * 0.22f) else (0.68f + proximityBoost * 0.22f)
        }
        // 保留调用方有意设置的低透明度浅染底（如 selected 0.16..0.28f），避免白玻/黑玻模式将其强行拉高到 0.80f 导致文字糊成一片
        val finalAlpha = if (rawBg.alpha < 0.45f) rawBg.alpha else targetAlpha.coerceIn(0.45f, 0.94f)
        rawBg.copy(alpha = finalAlpha)
    } else {
        rawBg
    }

    val strokeColor = when {
        isFocused -> focusedBorderColor.copy(alpha = 0.78f)
        selected -> TvFocusBorderColor.copy(alpha = 0.45f)
        else -> borderColor
    }

    val reqModifier = if (focusRequester != null) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }

    val glassOverlayMod = if (liquidMode) {
        Modifier.drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            // 1. 顶部曲面液态玻璃高光穹顶（覆盖在海报/按钮前景之上，呈现真实玻璃反光）
            val domeAlpha = when {
                isFocused -> if (TvIsDarkTheme) 0.12f else 0.24f
                else -> if (TvIsDarkTheme) 0.04f else 0.11f
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = domeAlpha), Color.White.copy(alpha = domeAlpha * 0.22f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.52f
                )
            )
            // 2. 获焦时斜向扫过的液态反光束（Liquid Glint Sweep）
            if (glintProgress in -0.25f..1.25f) {
                val cx = w * glintProgress
                val band = (w * 0.42f).coerceAtLeast(60f)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (TvIsDarkTheme) 0.14f else 0.22f),
                            Color.Transparent
                        ),
                        start = Offset(cx - band, 0f),
                        end = Offset(cx + band, h)
                    )
                )
            }

        }
    } else {
        Modifier
    }

    val glassBorderMod = if (liquidMode) {
        if (TvIsDarkTheme) {
            val rimHighlight = Color.White.copy(alpha = if (isFocused) 0.56f else 0.22f)
            val rimMid = Color(0xFF94A3B8).copy(alpha = if (isFocused) 0.30f else 0.14f)
            Modifier.border(
                width = if (isFocused) focusedBorderWidth else 1.dp,
                brush = Brush.verticalGradient(listOf(rimHighlight, rimMid, rimHighlight.copy(alpha = rimHighlight.alpha * 0.78f))),
                shape = shape
            )
        } else {
            // 白玻主题：使用连续闭环的冷灰/主题色垂直微渐变描边，避免左右圆弧用白色导致融进浅色背景
            val topEdge = when {
                isFocused -> focusedBorderColor.copy(alpha = 0.85f)
                selected -> TvFocusBorderColor.copy(alpha = 0.55f)
                else -> Color(0xFF475569).copy(alpha = 0.30f)
            }
            val bottomEdge = when {
                isFocused -> focusedBorderColor.copy(alpha = 0.62f)
                selected -> TvFocusBorderColor.copy(alpha = 0.42f)
                else -> Color(0xFF334155).copy(alpha = 0.38f)
            }
            Modifier.border(
                width = if (isFocused) focusedBorderWidth else 1.2.dp,
                brush = Brush.verticalGradient(listOf(topEdge, bottomEdge)),
                shape = shape
            )
        }
    } else {
        Modifier.border(
            width = if (isFocused) focusedBorderWidth else 1.dp,
            color = strokeColor,
            shape = shape
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .zIndex(if (isFocused) 2f else 0f)

            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .clip(shape)
            .background(bg, shape)
            .then(glassBorderMod)
            .then(glassOverlayMod)
            .then(reqModifier)
            .onFocusChanged { state ->
                val becameFocused = state.isFocused && !isFocused
                isFocused = state.isFocused
                if (state.isFocused) {
                    if (becameFocused && playFocusSound) {
                        TvSoundEffectManager.playMoveTick(context)
                    }

                    onFocused?.invoke()
                }
            }
            .onPreviewKeyEvent { ev ->
                TvSoundEffectManager.onKeyEvent(ev.nativeKeyEvent)
                if (enabled && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                    if (onLongClick != null) {
                        when (ev.type) {
                            KeyEventType.KeyDown -> {
                                if (ev.nativeKeyEvent.repeatCount == 0) {
                                    dpadDownAtMs = android.os.SystemClock.uptimeMillis()
                                    dpadLongPressTriggered = false
                                    // 消费 KeyDown，防止 combinedClickable 同时启动自己的短阈值长按计时器
                                    true
                                } else {
                                    val heldMs = if (dpadDownAtMs > 0L) {
                                        android.os.SystemClock.uptimeMillis() - dpadDownAtMs
                                    } else 0L
                                    if (!dpadLongPressTriggered && dpadDownAtMs > 0L &&
                                        (ev.nativeKeyEvent.isLongPress || ev.nativeKeyEvent.repeatCount >= 2) &&
                                        heldMs >= 550L
                                    ) {
                                        dpadLongPressTriggered = true
                                        onLongClick()
                                    }
                                    true
                                }
                            }
                            KeyEventType.KeyUp -> {
                                val wasTriggered = dpadLongPressTriggered
                                dpadDownAtMs = 0L
                                dpadLongPressTriggered = false
                                if (!wasTriggered) {
                                    onClick()
                                }
                                true
                            }
                            else -> false
                        }
                    } else if (ev.type == KeyEventType.KeyUp) {
                        onClick()
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                }
            )
    ) {
        content(isFocused)
    }
}

/**
 * TV 遥控器单行按钮/标签：确保所有文字严格单行不换行，获焦高亮放大
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    accent: Boolean = false,
    fontSize: TextUnit = 16.sp,
    minFontSize: TextUnit = 11.5.sp,
    autoShrinkText: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
    focusRequester: FocusRequester? = null,
    marqueeWhenFocused: Boolean = false,
    marqueeWhenSelected: Boolean = false,
    onDarkOverlay: Boolean = false,
    playFocusSound: Boolean = true,
    onFocused: (() -> Unit)? = null
) {
    val baseBg = if (onDarkOverlay) {
        when {
            !enabled -> Color(0xFF0F172A).copy(alpha = 0.48f)
            accent -> Color(0xFF0284C7)
            selected -> Color(0xFF0369A1)
            else -> Color(0xFF0F172A).copy(alpha = 0.78f)
        }
    } else {
        when {
            !enabled -> TvSurfaceDark.copy(alpha = 0.45f)
            accent -> TvAccentDeep
            selected -> TvSurfaceSelected.copy(alpha = if (TvIsDarkTheme) 0.25f else 0.18f)
            TvIsLiquidGlass && !TvIsDarkTheme -> Color(0xFFE2E8F0).copy(alpha = 0.55f)
            else -> TvSurfaceDark
        }
    }
    val focusBg = if (onDarkOverlay) {
        if (accent) Color(0xFF0284C7) else Color(0xFF1E293B)
    } else {
        if (accent) TvAccentDeep else TvSurfaceElevated
    }
    val fgColor = if (onDarkOverlay) {
        when {
            !enabled -> Color.White.copy(alpha = 0.45f)
            accent -> Color.White
            selected -> Color.White
            else -> Color.White
        }
    } else {
        when {
            !enabled -> TvTextPrimary.copy(alpha = 0.35f)
            accent -> Color.White
            selected -> if (TvIsDarkTheme) TvFocusBorderColor else TvAccentDeep
            else -> TvTextPrimary.copy(alpha = 0.90f)
        }
    }

    TvFocusCard(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        selected = selected,
        focusScale = 1.018f,
        shape = RoundedCornerShape(50),
        containerColor = baseBg,
        focusedContainerColor = focusBg,
        selectedContainerColor = baseBg,
        focusedBorderColor = if (onDarkOverlay) Color(0xFF38BDF8) else TvFocusBorderColor,
        focusRequester = focusRequester,
        playFocusSound = playFocusSound,
        onFocused = onFocused
    ) { isFocused ->
        var fittedFontSize by remember(text, fontSize, autoShrinkText) { mutableStateOf(fontSize) }
        val useMarquee = (marqueeWhenFocused && isFocused) || (marqueeWhenSelected && selected)
        val activeFontSize = if (autoShrinkText && !useMarquee) fittedFontSize else fontSize
        val compactIcon = activeFontSize.value < 12.5f
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isFocused && !accent) (if (onDarkOverlay) Color(0xFF7DD3FC) else if (TvIsDarkTheme) TvFocusBorderColor else TvAccentDeep) else fgColor,
                    modifier = Modifier.size(if (compactIcon) 15.dp else 18.dp)
                )
                Spacer(Modifier.width(if (compactIcon) 4.dp else 6.dp))
            }
            Text(
                text = text,
                color = if (isFocused) (if (onDarkOverlay || accent || TvIsDarkTheme) Color.White else TvTextPrimary) else fgColor,
                fontSize = activeFontSize,
                fontWeight = if (isFocused || selected || accent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = if (useMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (autoShrinkText && !useMarquee &&
                        (layoutResult.didOverflowWidth || layoutResult.hasVisualOverflow) &&
                        fittedFontSize.value > minFontSize.value
                    ) {
                        fittedFontSize = (fittedFontSize.value - 0.75f).coerceAtLeast(minFontSize.value).sp
                    }
                },
                modifier = if (useMarquee) {
                    Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 150,
                        velocity = 48.dp
                    )
                } else {
                    Modifier
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvSingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    marquee: Boolean = false
) {
    Text(
        text = text,
        modifier = if (marquee) {
            modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                initialDelayMillis = 300,
                velocity = 48.dp
            )
        } else {
            modifier
        },
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis
    )
}
