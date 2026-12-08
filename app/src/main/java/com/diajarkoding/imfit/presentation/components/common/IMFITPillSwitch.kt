package com.diajarkoding.imfit.presentation.components.common

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diajarkoding.imfit.R
import com.diajarkoding.imfit.theme.IMFITColors
import com.diajarkoding.imfit.theme.IMFITComponentSizes
import com.diajarkoding.imfit.theme.IMFITMotion
import com.diajarkoding.imfit.theme.IMFITPreferenceSizes
import com.diajarkoding.imfit.theme.IMFITSizes
import com.diajarkoding.imfit.theme.IMFITTypography

@Composable
fun IMFITPillSwitch(
    checked: Boolean,
    trackColor: Color,
    trackBorderColor: Color,
    thumbColor: Color,
    thumbBorderColor: Color,
    modifier: Modifier = Modifier,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    trackTag: String? = null,
    contentDescription: String? = null,
    stateDescription: String? = null,
    thumbContent: @Composable () -> Unit
) {
    val offset by animateDpAsState(
        targetValue = if (checked) IMFITPreferenceSizes.thumbTravel else 0.dp,
        animationSpec = tween(IMFITMotion.ThemeTransitionDurationMillis),
        label = "pill_switch_thumb"
    )
    val interaction = if (onCheckedChange != null) {
        Modifier
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics {
                contentDescription?.let { this.contentDescription = it }
                stateDescription?.let { this.stateDescription = it }
            }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(interaction)
            .width(IMFITPreferenceSizes.trackWidth)
            .height(IMFITSizes.minimumInteractiveTarget),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .size(IMFITPreferenceSizes.trackWidth, IMFITPreferenceSizes.trackHeight)
                .then(if (trackTag != null) Modifier.testTag(trackTag) else Modifier)
                .clearAndSetSemantics {},
            shape = CircleShape,
            color = trackColor,
            border = BorderStroke(IMFITComponentSizes.border, trackBorderColor)
        ) {
            Box(Modifier.size(IMFITPreferenceSizes.trackWidth, IMFITPreferenceSizes.trackHeight), contentAlignment = Alignment.CenterStart) {
                Surface(
                    modifier = Modifier
                        .padding(start = IMFITPreferenceSizes.thumbInset)
                        .offset { IntOffset(offset.roundToPx(), 0) }
                        .size(IMFITPreferenceSizes.thumb),
                    shape = CircleShape,
                    color = thumbColor,
                    border = BorderStroke(IMFITComponentSizes.border, thumbBorderColor)
                ) {
                    Box(contentAlignment = Alignment.Center) { thumbContent() }
                }
            }
        }
    }
}

@Composable
fun IMFITThemeSwitch(
    isDarkMode: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
    trackTag: String? = null,
    contentDescription: String? = null,
    stateDescription: String? = null
) {
    val colors = IMFITColors.training
    IMFITPillSwitch(
        checked = isDarkMode,
        trackColor = if (isDarkMode) colors.primary else colors.raised,
        trackBorderColor = if (isDarkMode) colors.primary else colors.border,
        thumbColor = if (isDarkMode) colors.onPrimary else colors.surface,
        thumbBorderColor = if (isDarkMode) colors.onPrimary else colors.border,
        modifier = modifier,
        onCheckedChange = onToggle?.let { toggle -> { _: Boolean -> toggle() } },
        trackTag = trackTag,
        contentDescription = contentDescription,
        stateDescription = stateDescription
    ) {
        Icon(
            imageVector = if (isDarkMode) Symbols.Default.DarkMode else Symbols.Default.LightMode,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = colors.primary
        )
    }
}

@Composable
fun IMFITLanguageSwitch(
    isIndonesian: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
    trackTag: String? = null,
    contentDescription: String? = null,
    stateDescription: String? = null
) {
    val colors = IMFITColors.training
    IMFITPillSwitch(
        checked = !isIndonesian,
        trackColor = colors.raised,
        trackBorderColor = colors.border,
        thumbColor = colors.primary,
        thumbBorderColor = colors.primary,
        modifier = modifier,
        onCheckedChange = onToggle?.let { toggle -> { _: Boolean -> toggle() } },
        trackTag = trackTag,
        contentDescription = contentDescription,
        stateDescription = stateDescription
    ) {
        Text(
            text = stringResource(if (isIndonesian) R.string.profile_option_id else R.string.profile_option_en),
            color = colors.onPrimary,
            style = IMFITTypography.caption.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
        )
    }
}
