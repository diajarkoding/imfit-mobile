package com.diajarkoding.imfit.presentation.components.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.diajarkoding.imfit.R
import com.diajarkoding.imfit.theme.IMFITColors
import com.diajarkoding.imfit.theme.IMFITComponentSizes
import com.diajarkoding.imfit.theme.IMFITCornerRadius
import com.diajarkoding.imfit.theme.IMFITDialogTokens

enum class IMFITDialogType {
    DEFAULT,
    DESTRUCTIVE,
    SUCCESS
}

enum class IMFITDialogActionLayout {
    CompactEnd,
    EqualSplit
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IMFITStandardDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    type: IMFITDialogType = IMFITDialogType.DEFAULT,
    dismissText: String = stringResource(R.string.action_cancel),
    onDismiss: (() -> Unit)? = null,
    processing: Boolean = false,
    confirmEnabled: Boolean = true,
    errorMessage: String? = null,
    actionLayout: IMFITDialogActionLayout = IMFITDialogActionLayout.CompactEnd,
    confirmTag: String? = null,
    content: @Composable (() -> Unit)? = null
) {
    val colors = IMFITColors.training
    val destructive = type == IMFITDialogType.DESTRUCTIVE
    val iconTint = when (type) {
        IMFITDialogType.DESTRUCTIVE -> colors.error
        IMFITDialogType.SUCCESS -> colors.success
        IMFITDialogType.DEFAULT -> colors.primary
    }
    val iconContainer = when (type) {
        IMFITDialogType.DESTRUCTIVE -> colors.errorContainer
        IMFITDialogType.SUCCESS -> colors.successContainer
        IMFITDialogType.DEFAULT -> colors.primaryContainer
    }
    val confirmContainer = if (destructive) colors.errorContainer else colors.primary
    val confirmContent = if (destructive) colors.error else colors.onPrimary
    val handleDismiss = { if (!processing) (onDismiss ?: onDismissRequest)() }

    IMFITPlatformDialog(
        onDismissRequest = { if (!processing) onDismissRequest() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .padding(horizontal = IMFITDialogTokens.padding)
                .widthIn(max = IMFITDialogTokens.maxWidth)
                .fillMaxWidth(),
            shape = RoundedCornerShape(IMFITDialogTokens.cornerRadius),
            color = colors.surface,
            border = BorderStroke(IMFITComponentSizes.border, colors.border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(IMFITDialogTokens.padding),
                verticalArrangement = Arrangement.spacedBy(IMFITDialogTokens.sectionGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(IMFITDialogTokens.actionGap + 4.dp)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(IMFITDialogTokens.headerBadgeSize)
                                .clip(CircleShape)
                                .background(iconContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(IMFITDialogTokens.headerIconSize)
                            )
                        }
                    }
                    Text(
                        text = title,
                        color = colors.text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        color = colors.muted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (content != null) {
                    content()
                }

                if (!errorMessage.isNullOrBlank()) {
                    IMFITStatusBanner(
                        message = errorMessage,
                        tone = IMFITFeedbackTone.Error
                    )
                }

                when (actionLayout) {
                    IMFITDialogActionLayout.EqualSplit -> {
                        val density = LocalDensity.current
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackVertically =
                                maxWidth < IMFITDialogTokens.equalSplitStackThreshold ||
                                    density.fontScale >= IMFITDialogTokens.equalSplitFontScaleThreshold
                            if (stackVertically) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(IMFITDialogTokens.actionGap)
                                ) {
                                    ConfirmDialogButton(
                                        text = confirmText,
                                        processing = processing,
                                        enabled = !processing && confirmEnabled,
                                        containerColor = confirmContainer,
                                        contentColor = confirmContent,
                                        progressTint = if (destructive) colors.error else colors.onPrimary,
                                        onClick = onConfirm,
                                        modifier = Modifier.fillMaxWidth().let {
                                            if (confirmTag != null) it.testTag(confirmTag) else it
                                        }
                                    )
                                    OutlinedButton(
                                        onClick = handleDismiss,
                                        enabled = !processing,
                                        shape = RoundedCornerShape(IMFITCornerRadius.small),
                                        border = BorderStroke(IMFITComponentSizes.border, colors.border),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.text),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = IMFITDialogTokens.actionMinHeight)
                                    ) {
                                        Text(
                                            text = dismissText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(IMFITDialogTokens.actionGap)
                                ) {
                                    OutlinedButton(
                                        onClick = handleDismiss,
                                        enabled = !processing,
                                        shape = RoundedCornerShape(IMFITCornerRadius.small),
                                        border = BorderStroke(IMFITComponentSizes.border, colors.border),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.text),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = IMFITDialogTokens.actionMinHeight)
                                    ) {
                                        Text(
                                            text = dismissText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    ConfirmDialogButton(
                                        text = confirmText,
                                        processing = processing,
                                        enabled = !processing && confirmEnabled,
                                        containerColor = confirmContainer,
                                        contentColor = confirmContent,
                                        progressTint = if (destructive) colors.error else colors.onPrimary,
                                        onClick = onConfirm,
                                        modifier = Modifier.weight(1f).let {
                                            if (confirmTag != null) it.testTag(confirmTag) else it
                                        }
                                    )
                                }
                            }
                        }
                    }

                    IMFITDialogActionLayout.CompactEnd -> {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(
                                IMFITDialogTokens.actionGap,
                                Alignment.End
                            ),
                            verticalArrangement = Arrangement.spacedBy(IMFITDialogTokens.actionGap)
                        ) {
                            TextButton(
                                onClick = handleDismiss,
                                enabled = !processing,
                                modifier = Modifier.heightIn(min = IMFITDialogTokens.actionMinHeight)
                            ) {
                                Text(
                                    text = dismissText,
                                    color = colors.muted,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            ConfirmDialogButton(
                                text = confirmText,
                                processing = processing,
                                enabled = !processing && confirmEnabled,
                                containerColor = confirmContainer,
                                contentColor = confirmContent,
                                progressTint = if (destructive) colors.error else colors.onPrimary,
                                onClick = onConfirm,
                                modifier = Modifier.let {
                                    if (confirmTag != null) it.testTag(confirmTag) else it
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialogButton(
    text: String,
    processing: Boolean,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    progressTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IMFITColors.training
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = IMFITDialogTokens.actionMinHeight)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(IMFITCornerRadius.small),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = colors.border,
            disabledContentColor = colors.muted
        )
    ) {
        if (processing) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = progressTint,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(IMFITDialogTokens.actionGap))
        }
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IMFITBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = IMFITColors.training
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        shape = RoundedCornerShape(
            topStart = IMFITDialogTokens.cornerRadius,
            topEnd = IMFITDialogTokens.cornerRadius
        ),
        containerColor = colors.surface,
        contentColor = colors.text,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.border)
            )
        },
        content = content
    )
}

@Composable
fun IMFITDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    icon: ImageVector? = null,
    type: IMFITDialogType = IMFITDialogType.DEFAULT,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    onConfirm: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    content: @Composable (() -> Unit)? = null
) {
    IMFITStandardDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        message = message,
        icon = icon,
        type = type,
        confirmText = confirmText,
        dismissText = dismissText,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        actionLayout = if (type == IMFITDialogType.DESTRUCTIVE) {
            IMFITDialogActionLayout.EqualSplit
        } else {
            IMFITDialogActionLayout.CompactEnd
        },
        content = content
    )
}

@Composable
fun IMFITInputDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    icon: ImageVector? = null,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    IMFITStandardDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        message = message,
        icon = icon,
        type = IMFITDialogType.DEFAULT,
        confirmText = confirmText,
        dismissText = dismissText,
        confirmEnabled = confirmEnabled,
        onConfirm = onConfirm,
        actionLayout = IMFITDialogActionLayout.CompactEnd,
        content = content
    )
}
