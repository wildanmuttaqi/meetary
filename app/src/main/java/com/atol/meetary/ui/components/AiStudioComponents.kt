package com.atol.meetary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.theme.MeetaryThemeTokens

// Modern floating pill toast/snackbar matching Meetary's studio obsidian aesthetic.
@Composable
fun MeetarySnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val colors = MeetaryThemeTokens.colors
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 560.dp)
    ) { data ->
        val isErrorLike = data.visuals.message.contains("gagal", ignoreCase = true) ||
            data.visuals.message.contains("failed", ignoreCase = true) ||
            data.visuals.message.contains("error", ignoreCase = true)
        val accent = if (isErrorLike) colors.error else colors.terracotta

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { data.dismiss() },
            shape = RoundedCornerShape(16.dp),
            color = if (colors.isDark) Color(0xFF171E2B) else colors.heroSurface,
            border = BorderStroke(
                1.dp,
                if (isErrorLike) colors.error.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f)
            ),
            shadowElevation = if (colors.isDark) 4.dp else 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isErrorLike) LucideIcons.AlertCircle else LucideIcons.CheckCircle2,
                        contentDescription = null,
                        tint = if (isErrorLike) Color(0xFFFF8A80) else Color(0xFFFFA596),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.onHeroSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { data.dismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LucideIcons.X,
                        contentDescription = null,
                        tint = colors.onHeroMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

// Sleek modern Studio Bottom Sheet for AI-assisted editing (used in MoM Detail and Document Brainstorming).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiEditBottomSheet(
    title: String,
    subtitle: String,
    placeholder: String,
    quickSuggestions: List<String>,
    instruction: String,
    onInstructionChange: (String) -> Unit,
    isApplying: Boolean,
    applyingLabel: String,
    applyButtonLabel: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            if (!isApplying) onDismiss()
        },
        sheetState = sheetState,
        containerColor = colors.sheet,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.rule)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModernIconBadge(
                    icon = LucideIcons.Sparkles,
                    tint = colors.terracotta,
                    containerColor = colors.accentSoft,
                    size = 42.dp,
                    iconSize = 20.dp,
                    cornerRadius = 13.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ModernTonalIconButton(
                    icon = LucideIcons.X,
                    contentDescription = strings.cancelLabel,
                    onClick = onDismiss,
                    enabled = !isApplying
                )
            }

            if (quickSuggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(quickSuggestions) { suggestion ->
                        val isSelected = instruction.trim().equals(suggestion.trim(), ignoreCase = true)
                        Surface(
                            onClick = {
                                if (!isApplying) onInstructionChange(suggestion)
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) colors.accentSoft else colors.sheetTinted,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.terracotta.copy(alpha = 0.55f) else colors.rule
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Sparkles,
                                    contentDescription = null,
                                    tint = if (isSelected) colors.terracotta else colors.slateInk,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) colors.terracotta else colors.ink
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = instruction,
                onValueChange = onInstructionChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isApplying,
                placeholder = {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted
                    )
                },
                trailingIcon = {
                    if (instruction.isNotEmpty() && !isApplying) {
                        IconButton(onClick = { onInstructionChange("") }) {
                            Icon(
                                imageVector = LucideIcons.X,
                                contentDescription = strings.clearSearch,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.paper,
                    unfocusedContainerColor = colors.paper,
                    focusedBorderColor = colors.terracotta,
                    unfocusedBorderColor = colors.rule,
                    focusedTextColor = colors.ink,
                    unfocusedTextColor = colors.ink
                )
            )

            errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = colors.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = LucideIcons.AlertCircle,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onApply,
                enabled = !isApplying && instruction.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = Color.White,
                    disabledContainerColor = colors.sheetTinted,
                    disabledContentColor = colors.inkMuted
                )
            ) {
                if (isApplying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.2.dp,
                        color = colors.terracotta
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = applyingLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = LucideIcons.Sparkles,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = applyButtonLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

// Template selector sheet shown before launching the audio/video file picker for import.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioImportTemplateBottomSheet(
    selectedTemplate: MeetingTemplate,
    onSelectTemplate: (MeetingTemplate) -> Unit,
    onDismiss: () -> Unit,
    onConfirmChooseFile: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheet,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.rule)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModernIconBadge(
                    icon = LucideIcons.FileAudio,
                    tint = colors.terracotta,
                    containerColor = colors.accentSoft,
                    size = 42.dp,
                    iconSize = 20.dp,
                    cornerRadius = 13.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.importTemplateSheetTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.importTemplateSheetSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ModernTonalIconButton(
                    icon = LucideIcons.X,
                    contentDescription = strings.cancelLabel,
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MeetingTemplate.entries.forEach { template ->
                    val isSelected = template == selectedTemplate
                    Surface(
                        onClick = { onSelectTemplate(template) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) colors.accentSoft else colors.paper,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) colors.terracotta else colors.rule
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.templateName(template),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (isSelected) colors.terracotta else colors.ink
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.templateDescription(template),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            SelectionCheckBadge(selected = isSelected)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onConfirmChooseFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = LucideIcons.FileAudio,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.importTemplateContinueCta,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
