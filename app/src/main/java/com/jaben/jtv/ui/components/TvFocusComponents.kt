package com.jaben.jtv.ui.components

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
val TvBorderSubtle: Color get() = if (TvIsDarkTheme) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.07f)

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
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) focusScale else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "tvFocusScale"
    )
    val bg = when {
        isFocused -> focusedContainerColor
        selected -> selectedContainerColor
        else -> containerColor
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

    Box(
        modifier = modifier
            .zIndex(if (isFocused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isFocused && enabled) 10.dp else 0.dp,
                shape = shape,
                ambientColor = focusedBorderColor.copy(alpha = 0.45f),
                spotColor = focusedBorderColor.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(bg, shape)
            .border(
                width = if (isFocused) focusedBorderWidth else 1.dp,
                color = strokeColor,
                shape = shape
            )
            .then(reqModifier)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) {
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
