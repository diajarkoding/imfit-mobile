package com.diajarkoding.imfit.presentation.components.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diajarkoding.imfit.R
import com.diajarkoding.imfit.theme.IMFITColors
import com.diajarkoding.imfit.theme.IMFITComponentSizes
import com.diajarkoding.imfit.theme.IMFITCornerRadius
import com.diajarkoding.imfit.theme.IMFITDialogTokens
import com.diajarkoding.imfit.theme.IMFITFeedbackTokens
import com.diajarkoding.imfit.theme.IMFITPalette
import com.diajarkoding.imfit.theme.IMFITSpacing

enum class IMFITFeedbackTone {
    Error,
    Warning,
    Success,
    Info
}

private data class ToneStyle(
    val accent: Color,
    val container: Color
)

private fun toneStyle(tone: IMFITFeedbackTone, palette: IMFITPalette): ToneStyle = when (tone) {
    IMFITFeedbackTone.Error -> ToneStyle(palette.error, palette.errorContainer)
    IMFITFeedbackTone.Warning -> ToneStyle(palette.warning, palette.warningContainer)
    IMFITFeedbackTone.Success -> ToneStyle(palette.success, palette.successContainer)
    IMFITFeedbackTone.Info -> ToneStyle(palette.primary, palette.primaryContainer)
}

@Composable
fun IMFITFieldError(
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = IMFITColors.training
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(IMFITSpacing.compact),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_auth_error),
            contentDescription = null,
            tint = colors.error,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = message,
            color = colors.error,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun IMFITStatusBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: IMFITFeedbackTone = IMFITFeedbackTone.Error,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTag: String? = null
) {
    val colors = IMFITColors.training
    val style = toneStyle(tone, colors)
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(IMFITFeedbackTokens.bannerRadius),
        border = BorderStroke(IMFITComponentSizes.border, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(IMFITFeedbackTokens.accentBarWidth)
                    .fillMaxHeight()
                    .background(style.accent)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = IMFITSpacing.lg, vertical = IMFITSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(IMFITSpacing.md),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(IMFITFeedbackTokens.iconPlateSize)
                        .clip(CircleShape)
                        .background(style.container),
                    contentAlignment = Alignment.Center
                ) {
                    when (tone) {
                        IMFITFeedbackTone.Error -> Icon(
                            painter = painterResource(R.drawable.ic_auth_error),
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(IMFITFeedbackTokens.iconSize)
                        )
                        IMFITFeedbackTone.Warning -> Icon(
                            imageVector = Symbols.Default.Schedule,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(IMFITFeedbackTokens.iconSize)
                        )
                        IMFITFeedbackTone.Success,
                        IMFITFeedbackTone.Info -> Icon(
                            imageVector = Symbols.Default.CheckCircle,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(IMFITFeedbackTokens.iconSize)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(IMFITSpacing.xs)
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            color = colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = message,
                        color = colors.muted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!actionLabel.isNullOrBlank() && onAction != null) {
                        TextButton(
                            onClick = onAction,
                            contentPadding = PaddingValues(horizontal = IMFITSpacing.sm, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .let { if (actionTag != null) it.testTag(actionTag) else it }
                        ) {
                            Text(
                                text = actionLabel,
                                color = colors.primary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IMFITStateCard(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tone: IMFITFeedbackTone = IMFITFeedbackTone.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTag: String? = null
) {
    val colors = IMFITColors.training
    val style = toneStyle(tone, colors)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(IMFITFeedbackTokens.cardRadius),
        color = colors.surface,
        border = BorderStroke(IMFITComponentSizes.border, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = IMFITSpacing.xl, vertical = IMFITSpacing.sectionSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(IMFITSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(IMFITFeedbackTokens.stateBadgeSize)
                    .clip(CircleShape)
                    .background(style.container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = style.accent,
                    modifier = Modifier.size(IMFITFeedbackTokens.stateIconSize)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(IMFITSpacing.xs)
            ) {
                Text(
                    text = title,
                    color = colors.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    color = colors.muted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(IMFITSpacing.xs))
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .heightIn(min = IMFITDialogTokens.actionMinHeight)
                        .let { if (actionTag != null) it.testTag(actionTag) else it },
                    shape = RoundedCornerShape(IMFITCornerRadius.small),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
