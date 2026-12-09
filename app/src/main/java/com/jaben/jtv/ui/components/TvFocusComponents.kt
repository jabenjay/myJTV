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
    onFocused: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    var cardCenter by remember { mutableStateOf(Offset.Unspecified) }
    val liquidMode = TvIsLiquidGlass
    val targetScale = if (isFocused && enabled) (if (liquidMode) (focusScale + 0.03f) else focusScale) else 1f
    val scaleXAnim by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (liquidMode) {
            spring(dampingRatio = 0.48f, stiffness = 310f)
        } else {
            tween(durationMillis = 140)
        },
        label = "tvFocusScaleX"
    )
    val scaleYAnim by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (liquidMode) {
            spring(dampingRatio = 0.54f, stiffness = 280f)
        } else {
            tween(durationMillis = 140)
        },
        label = "tvFocusScaleY"
    )
    val glintProgress by animateFloatAsState(
        targetValue = if (liquidMode && isFocused) 1.35f else -0.35f,
        animationSpec = tween(durationMillis = if (isFocused) 520 else 180),
        label = "tvLiquidGlint"
    )
    val activeFocusCenter = if (liquidMode) TvLiquidFocusTracker.focusCenter else Offset.Unspecified
    val proximityBoost by animateFloatAsState(
        targetValue = if (liquidMode && !isFocused && activeFocusCenter != Offset.Unspecified && cardCenter != Offset.Unspecified) {
            val dx = cardCenter.x - activeFocusCenter.x
            val dy = cardCenter.y - activeFocusCenter.y
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            (1f - (dist / 560f)).coerceIn(0f, 1f)
        } else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 210f),
        label = "tvLiquidProximity"
    )

    val rawBg = when {
        isFocused -> focusedContainerColor
        selected -> selectedContainerColor
        else -> containerColor
    }
    val bg = if (liquidMode) {
        val targetAlpha = when {
            isFocused -> if (TvIsDarkTheme) 0.78f else 0.88f
            selected -> if (TvIsDarkTheme) 0.68f else 0.80f
            else -> if (TvIsDarkTheme) (0.54f + proximityBoost * 0.22f) else (0.64f + proximityBoost * 0.22f)
        }
        rawBg.copy(alpha = targetAlpha.coerceIn(0.45f, 0.94f))
    } else {
        rawBg
    }

    val strokeColor = when {
        isFocused -> focusedBorderColor
        selected -> TvFocusBorderColor.copy(alpha = 0.55f)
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
                isFocused -> if (TvIsDarkTheme) 0.26f else 0.52f
                else -> if (TvIsDarkTheme) (0.07f + proximityBoost * 0.14f) else (0.22f + proximityBoost * 0.22f)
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
                            Color.White.copy(alpha = if (TvIsDarkTheme) 0.28f else 0.45f),
                            Color.Transparent
                        ),
                        start = Offset(cx - band, 0f),
                        end = Offset(cx + band, h)
                    )
                )
            }
            // 3. 邻近光影联动内辉光（随焦点距离照亮旁边卡片）
            if (!isFocused && proximityBoost > 0.05f) {
                drawRect(
                    color = Color.White.copy(alpha = proximityBoost * (if (TvIsDarkTheme) 0.10f else 0.22f))
                )
            }
        }
    } else {
        Modifier
    }

    val glassBorderMod = if (liquidMode) {
        val rimHighlight = if (TvIsDarkTheme) {
            Color.White.copy(alpha = if (isFocused) 0.92f else (0.28f + proximityBoost * 0.42f))
        } else {
            Color.White.copy(alpha = if (isFocused) 1.0f else (0.72f + proximityBoost * 0.25f))
        }
        val rimMid = if (TvIsDarkTheme) {
            Color(0xFF94A3B8).copy(alpha = if (isFocused) 0.48f else (0.14f + proximityBoost * 0.16f))
        } else {
            Color(0xFF64748B).copy(alpha = if (isFocused) 0.55f else (0.22f + proximityBoost * 0.18f))
        }
        Modifier.border(
            width = if (isFocused) (focusedBorderWidth + 0.8.dp) else (1.1.dp + (proximityBoost * 0.5f).dp),
            brush = Brush.linearGradient(listOf(rimHighlight, rimMid, rimHighlight.copy(alpha = rimHighlight.alpha * 0.72f))),
            shape = shape
        )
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
            .onGloballyPositioned { coords ->
                if (liquidMode) {
                    val pos = coords.positionInRoot()
                    val cx = pos.x + coords.size.width * 0.5f
                    val cy = pos.y + coords.size.height * 0.5f
                    cardCenter = Offset(cx, cy)
                    if (isFocused) {
                        TvLiquidFocusTracker.focusCenter = cardCenter
                    }
                }
            }
            .graphicsLayer {
                scaleX = scaleXAnim
                scaleY = scaleYAnim
            }
            .shadow(
                elevation = if (isFocused && enabled) (if (liquidMode) 18.dp else 10.dp) else (if (liquidMode && proximityBoost > 0.2f) 4.dp else 0.dp),
                shape = shape,
                ambientColor = if (liquidMode) Color.White.copy(alpha = 0.45f) else focusedBorderColor.copy(alpha = 0.45f),
                spotColor = if (liquidMode) Color.White.copy(alpha = 0.55f) else focusedBorderColor.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(bg, shape)
            .then(glassBorderMod)
            .then(glassOverlayMod)
            .then(reqModifier)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) {
                    if (liquidMode && cardCenter != Offset.Unspecified) {
                        TvLiquidFocusTracker.focusCenter = cardCenter
                    }
                    onFocused?.invoke()
                }
            }
            .onPreviewKeyEvent { ev ->
                if (enabled && ev.type == KeyEventType.KeyUp && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .focusable(enabled = enabled)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
    focusRequester: FocusRequester? = null,
    marqueeWhenFocused: Boolean = false,
    onFocused: (() -> Unit)? = null
) {
    val baseBg = when {
        !enabled -> TvSurfaceDark.copy(alpha = 0.45f)
        accent -> TvAccentDeep
        selected -> TvSurfaceSelected.copy(alpha = if (TvIsDarkTheme) 0.25f else 0.16f)
        else -> TvSurfaceDark
    }
    val focusBg = if (accent) TvSurfaceSelected else TvSurfaceElevated
    val fgColor = when {
        !enabled -> TvTextPrimary.copy(alpha = 0.35f)
        accent -> Color.White
        selected -> if (TvIsDarkTheme) TvFocusBorderColor else TvAccentDeep
        else -> TvTextPrimary.copy(alpha = 0.90f)
    }

    TvFocusCard(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        selected = selected,
        focusScale = 1.05f,
        shape = RoundedCornerShape(50),
        containerColor = baseBg,
        focusedContainerColor = focusBg,
        selectedContainerColor = baseBg,
        focusRequester = focusRequester,
        onFocused = onFocused
    ) { isFocused ->
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isFocused && !accent) TvFocusBorderColor else fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = if (isFocused) (if (accent || TvIsDarkTheme) Color.White else TvTextPrimary) else fgColor,
                fontSize = fontSize,
                fontWeight = if (isFocused || selected || accent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = if (marqueeWhenFocused && isFocused) {
                    Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 200)
                } else {
                    Modifier
                }
            )
        }
    }
}

@Composable
fun TvSingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}
