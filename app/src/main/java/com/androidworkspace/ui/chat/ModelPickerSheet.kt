package com.androidworkspace.ui.chat

import com.androidworkspace.ui.i18n.t
import com.androidworkspace.ui.i18n.AppLocalization
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidworkspace.model.ModelOption
import com.androidworkspace.runtime.CodexInstallState
import com.androidworkspace.runtime.DynamicModelRepository
import com.androidworkspace.runtime.OpenCodeInstallState
import com.androidworkspace.runtime.OpenCodeModelInfo
import com.androidworkspace.runtime.QuotaGroup
import com.androidworkspace.runtime.QuotaInfo
import com.androidworkspace.runtime.QuotaWindow
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.components.LoadingMorphIndicator
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * MD3 ModalBottomSheet for dynamic model selection and horizontally slideable usage/quota display.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModelPickerSheet(
    availableModels: List<ModelOption>,
    unavailableModels: List<ModelOption>,
    selectedModel: String,
    quotaInfo: QuotaInfo,
    isRefreshing: Boolean,
    lastError: String?,
    isGenerating: Boolean = false,
    onSelectModel: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    reasoningEffort: String = "high",
    onSelectEffort: (String) -> Unit = {},
    executionMode: String = "auto",
    onSelectExecutionMode: (String) -> Unit = {},
    selectedEngine: EngineType = EngineType.AGY,
    openCodeModel: String = "",
    onUpdateOpenCodeModel: (String) -> Unit = {},
    openCodeInstallState: OpenCodeInstallState = OpenCodeInstallState.NotInstalled,
    openCodeFreeModels: List<OpenCodeModelInfo> = emptyList(),
    openCodeAllModels: List<OpenCodeModelInfo> = emptyList(),
    isRefreshingOpenCodeModels: Boolean = false,
    openCodeModelError: String? = null,
    onRefreshOpenCodeModels: (Boolean) -> Unit = {},
    codexModel: String = "",
    onUpdateCodexModel: (String) -> Unit = {},
    codexInstallState: CodexInstallState = CodexInstallState.NotInstalled,
    onOpenEngineHub: (() -> Unit)? = null
) {
    var showAllOpenCodeModels by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(selectedEngine) {
        if (selectedEngine == EngineType.OPENCODE && openCodeAllModels.isEmpty()) {
            onRefreshOpenCodeModels(false)
        }
    }

    val supportedEffortTiers = remember(selectedModel) {
        DynamicModelRepository.supportedEffortTiers(selectedModel)
    }
    val visibleEffortOptions = remember(supportedEffortTiers) {
        val allowed = supportedEffortTiers.map { it.lowercase() }.toSet()
        listOf(
            "low" to "Low",
            "medium" to "Medium",
            "high" to "High",
            "xhigh" to "XHigh",
            "max" to "Max"
        ).filter { (effortId, _) -> effortId in allowed }
    }
    var skipCliDraftDisposeCommit by remember(selectedEngine) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = BottomSheetDefaults.ContainerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .windowInsetsPadding(
                    WindowInsets.displayCutout
                        .union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .padding(horizontal = 20.dp)
                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize()),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            com.androidworkspace.ui.components.EngineLogo(
                                engine = selectedEngine,
                                size = 24.dp
                            )
                            Text(
                                text = t("Select Model", "Selecionar Modelo"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (selectedEngine.isExternalCli) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ) {
                                Text(
                                    text = selectedEngine.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedEngine.isExternalCli) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when (selectedEngine) {
                                EngineType.AGY -> "Antigravity reasoning models & live quota balance"
                                EngineType.OPENCODE -> "OpenCode models & custom provider/model"
                                EngineType.CODEX -> "Codex CLI model configuration"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!selectedEngine.isExternalCli) {
                        FilledTonalIconButton(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = t("Refresh models and quota", "Atualizar modelos e cota")
                                )
                            }
                        }
                    }
                }
            }

            // Streaming deferred-switch notice
            if (isGenerating) {
                item(key = "generating_notice") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = t("Response streaming: model changes apply after this turn finishes.", "Resposta em andamento: a troca vale no próximo turno."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            if (selectedEngine.isExternalCli) {
                item(key = "external_cli_model_section") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = AgyMotion.cardMorphIntSize())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${selectedEngine.displayName.uppercase()} MODEL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            val isSelectedNotReady = (selectedEngine == EngineType.OPENCODE && openCodeInstallState !is OpenCodeInstallState.Ready) ||
                                (selectedEngine == EngineType.CODEX && codexInstallState !is CodexInstallState.Ready)
                            if (isSelectedNotReady) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val isInstallingCurrent = (selectedEngine == EngineType.OPENCODE &&
                                            (openCodeInstallState is OpenCodeInstallState.Downloading ||
                                                openCodeInstallState is OpenCodeInstallState.Extracting)) ||
                                            (selectedEngine == EngineType.CODEX &&
                                                (codexInstallState is CodexInstallState.Downloading ||
                                                    codexInstallState is CodexInstallState.Extracting))
                                        if (isInstallingCurrent) {
                                            LoadingMorphIndicator(
                                                size = 20.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                contentDescription = null
                                            )
                                        }
                                        val guidanceText = when (selectedEngine) {
                                            EngineType.CODEX -> when (codexInstallState) {
                                                is CodexInstallState.Downloading ->
                                                    codexInstallState.phaseLabel.ifBlank { "Installing Codex runtime..." }
                                                is CodexInstallState.Extracting ->
                                                    codexInstallState.statusLabel.ifBlank { "Extracting Codex runtime..." }
                                                is CodexInstallState.Error ->
                                                    "Codex setup needs attention in the Engine Hub."
                                                else -> "Codex runtime is not installed yet."
                                            }
                                            EngineType.OPENCODE -> when (openCodeInstallState) {
                                                is OpenCodeInstallState.Downloading ->
                                                    openCodeInstallState.phaseLabel.ifBlank { "Installing OpenCode runtime..." }
                                                is OpenCodeInstallState.Extracting ->
                                                    openCodeInstallState.statusLabel.ifBlank { "Extracting OpenCode runtime..." }
                                                is OpenCodeInstallState.Error ->
                                                    "OpenCode setup needs attention in the Engine Hub."
                                                else -> "OpenCode runtime is not installed yet."
                                            }
                                            EngineType.AGY -> ""
                                        }
                                        Text(
                                            text = guidanceText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (onOpenEngineHub != null) {
                                            TextButton(
                                                onClick = {
                                                    onDismissRequest()
                                                    onOpenEngineHub()
                                                },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                            ) {
                                                Text("Engine Hub")
                                            }
                                        }
                                    }
                                }
                            }

                            val currentCliModel = when (selectedEngine) {
                                EngineType.OPENCODE -> openCodeModel
                                EngineType.CODEX -> codexModel
                                EngineType.AGY -> ""
                            }
                            val onUpdateCliModel: (String) -> Unit = when (selectedEngine) {
                                EngineType.OPENCODE -> onUpdateOpenCodeModel
                                EngineType.CODEX -> onUpdateCodexModel
                                EngineType.AGY -> ({})
                            }
                            val focusManager = LocalFocusManager.current
                            var draftModel by rememberSaveable(selectedEngine) { mutableStateOf(currentCliModel) }
                            var lastSyncedModel by rememberSaveable(selectedEngine) { mutableStateOf(currentCliModel) }
                            var hadFocus by remember { mutableStateOf(false) }

                            LaunchedEffect(currentCliModel, selectedEngine) {
                                if (currentCliModel != lastSyncedModel) {
                                    lastSyncedModel = currentCliModel
                                    if (currentCliModel != draftModel.trim()) {
                                        draftModel = currentCliModel
                                    }
                                }
                            }

                            val currentDraft by rememberUpdatedState(draftModel)
                            val currentSaved by rememberUpdatedState(currentCliModel)
                            val currentOnUpdate by rememberUpdatedState(onUpdateCliModel)

                            val commitDraftModel = {
                                val trimmed = currentDraft.trim()
                                if (trimmed != currentDraft) {
                                    draftModel = trimmed
                                }
                                lastSyncedModel = trimmed
                                if (trimmed != currentSaved) {
                                    currentOnUpdate(trimmed)
                                }
                            }

                            DisposableEffect(selectedEngine) {
                                onDispose {
                                    if (!skipCliDraftDisposeCommit) {
                                        val trimmed = currentDraft.trim()
                                        if (trimmed != currentSaved) {
                                            currentOnUpdate(trimmed)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draftModel,
                                onValueChange = { updated ->
                                    draftModel = updated
                                },
                                label = { Text(if (selectedEngine == EngineType.OPENCODE) "Provider / model" else "Model") },
                                placeholder = {
                                    Text(
                                        when (selectedEngine) {
                                            EngineType.OPENCODE -> "e.g. anthropic/claude-sonnet-4"
                                            EngineType.CODEX -> "e.g. o3 or gpt-5"
                                            EngineType.AGY -> ""
                                        }
                                    )
                                },
                                supportingText = {
                                    Text("Leave blank to use ${selectedEngine.displayName} default model")
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        commitDraftModel()
                                        focusManager.clearFocus()
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                trailingIcon = if (draftModel.isNotEmpty()) {
                                    {
                                        val clearProviderDesc = t("Clear provider and model", "Limpar provedor e modelo")
                                        IconButton(
                                            onClick = {
                                                draftModel = ""
                                                lastSyncedModel = ""
                                                currentOnUpdate("")
                                            },
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .semantics {
                                                    contentDescription = clearProviderDesc
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = null
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focusState ->
                                        if (hadFocus && !focusState.isFocused) {
                                            commitDraftModel()
                                        }
                                        hadFocus = focusState.isFocused
                                    }
                            )
                        }
                    }
                }
            }

            if (selectedEngine == EngineType.OPENCODE) {
                item(key = "opencode_live_models_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (showAllOpenCodeModels) {
                                    "All OpenCode Models (${openCodeAllModels.size})"
                                } else {
                                    "Free OpenCode Models (${openCodeFreeModels.size})"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Live catalog from models.dev ($0 = free)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = !showAllOpenCodeModels,
                                onClick = { showAllOpenCodeModels = !showAllOpenCodeModels },
                                label = { Text(if (showAllOpenCodeModels) "All" else "Free $0") }
                            )
                            IconButton(
                                enabled = !isRefreshingOpenCodeModels,
                                onClick = { onRefreshOpenCodeModels(true) }
                            ) {
                                if (isRefreshingOpenCodeModels) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = t("Refresh OpenCode models", "Atualizar modelos do OpenCode")
                                    )
                                }
                            }
                        }
                    }
                }

                if (openCodeModelError != null && openCodeAllModels.isEmpty()) {
                    item(key = "opencode_models_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = openCodeModelError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                val displayedOpenCodeModels = if (showAllOpenCodeModels) openCodeAllModels else openCodeFreeModels
                if (displayedOpenCodeModels.isEmpty() && isRefreshingOpenCodeModels) {
                    item(key = "opencode_models_loading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            LoadingMorphIndicator(size = 22.dp, contentDescription = null)
                            Text(
                                text = t("Loading OpenCode models...", "Carregando modelos do OpenCode..."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (displayedOpenCodeModels.isEmpty()) {
                    item(key = "opencode_models_empty") {
                        Text(
                            text = t("No models loaded yet. Tap refresh to fetch live OpenCode models.", "Nenhum modelo carregado. Toque em atualizar."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(displayedOpenCodeModels, key = { "oc_${it.id}" }) { model ->
                        val isSelected = openCodeModel.equals(model.id, ignoreCase = true)
                        Surface(
                            onClick = {
                                skipCliDraftDisposeCommit = true
                                onUpdateOpenCodeModel(model.id)
                                onDismissRequest()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = model.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (model.isFree) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = t("FREE", "GRÁTIS"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        if (model.status == "beta") {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    text = "BETA",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = model.id,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!selectedEngine.isExternalCli) {
                // Error banner
                if (lastError != null) {
                    item(key = "error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Slideable Usage / Quota Section
                if (quotaInfo.groups.isNotEmpty()) {
                    item(key = "usage_section") {
                        SlideableUsageSection(quotaInfo = quotaInfo)
                    }
                }

                // Available Models section
                item(key = "available_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = t("AVAILABLE MODELS", "MODELOS DISPONÍVEIS"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${availableModels.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                item(key = "available_models_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (availableModels.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                    Text(
                                        text = t("Fetching available models...", "Buscando modelos disponíveis..."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = t("No models available", "Nenhum modelo disponível"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = t("Refresh to fetch available models and quota balance.", "Atualize para buscar modelos e saldo de cota."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    FilledTonalButton(
                                        onClick = onRefresh,
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = t("Refresh Models", "Atualizar modelos"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.selectableGroup()) {
                                availableModels.forEachIndexed { index, model ->
                                    ModelOptionRow(
                                        model = model,
                                        isSelected = selectedModel == model.id,
                                        isAvailable = true,
                                        onClick = { onSelectModel(model.id) }
                                    )
                                    if (index < availableModels.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Reasoning Effort section
                item(key = "effort_header") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = t("REASONING EFFORT", "ESFORÇO DE RACIOCÍNIO"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                item(key = "effort_buttons") {
                    if (visibleEffortOptions.isEmpty()) {
                        Text(
                            text = t("Reasoning effort is fixed for this model.", "O esforço de raciocínio é fixo neste modelo."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleEffortOptions.forEach { (effortId, effortLabel) ->
                                val isSelected = reasoningEffort == effortId
                                FilledTonalButton(
                                    onClick = { onSelectEffort(effortId) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    Text(
                                        text = effortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                // Execution Mode section
                item(key = "execution_mode_header") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = t("EXECUTION MODE", "MODO DE EXECUÇÃO"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                item(key = "execution_mode_buttons") {
                    val modes = listOf(
                        "" to "Default",
                        "accept-edits" to "Edits",
                        "auto" to "Auto",
                        "plan" to "Plan"
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modes.forEach { (modeId, modeLabel) ->
                            val isSelected = executionMode == modeId
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectExecutionMode(modeId) },
                                label = {
                                    Text(
                                        text = modeLabel,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                shape = CircleShape,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }

                // Unavailable Models section
                if (unavailableModels.isNotEmpty()) {
                    item(key = "unavail_header") {
                        Text(
                            text = t("UNAVAILABLE", "INDISPONÍVEL"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }

                    item(key = "unavail_models_card") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                unavailableModels.forEachIndexed { index, model ->
                                    ModelOptionRow(
                                        model = model,
                                        isSelected = selectedModel == model.id,
                                        isAvailable = false,
                                        onClick = { /* disabled */ }
                                    )
                                    if (index < unavailableModels.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SlideableUsageSection(quotaInfo: QuotaInfo) {
    val groups = quotaInfo.groups
    val pagerState = rememberPagerState(pageCount = { groups.size })
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("USAGE & QUOTA", "USO E COTA"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (quotaInfo.lastRefreshedMs > 0) {
                    val agoSeconds = ((nowMs - quotaInfo.lastRefreshedMs) / 1000).coerceAtLeast(0L)
                    val agoText = when {
                        agoSeconds < 60 -> "just now"
                        agoSeconds < 3600 -> "${agoSeconds / 60}m ago"
                        else -> "${agoSeconds / 3600}h ago"
                    }
                    Text(
                        text = "Updated $agoText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (groups.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1}/${groups.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(end = if (groups.size > 1) 24.dp else 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            QuotaGroupCard(group = groups[page], nowMs = nowMs)
        }

        if (groups.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Quota page ${pagerState.currentPage + 1} of ${groups.size}"
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val reducedMotion = LocalReducedMotion.current
                repeat(groups.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isSelected) 18.dp else 6.dp,
                        animationSpec = AgyMotion.specOrSnap(
                            spring<Dp>(dampingRatio = 0.8f, stiffness = 380f),
                            reducedMotion
                        ),
                        label = "QuotaDotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                            .semantics {
                                contentDescription = if (isSelected) {
                                    "Page ${index + 1}, selected"
                                } else {
                                    "Page ${index + 1}"
                                }
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuotaGroupCard(group: QuotaGroup, nowMs: Long) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = group.groupName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val minRemaining = group.windows.minOfOrNull { w ->
                    when {
                        w.remainingFraction >= 0f -> (w.remainingFraction * 100f).coerceIn(0f, 100f)
                        w.maxRequests > 0 -> (((w.maxRequests - w.usedRequests).toFloat() / w.maxRequests) * 100f).coerceIn(0f, 100f)
                        else -> (100f - w.usagePercent).coerceIn(0f, 100f)
                    }
                } ?: 100f
                val anyExhausted = group.windows.any { it.isExhausted }
                val badgeText = when {
                    anyExhausted || minRemaining <= 5f -> "Exhausted"
                    minRemaining <= 25f -> "Low Quota"
                    else -> "Healthy"
                }
                val badgeContainer = when {
                    anyExhausted || minRemaining <= 5f -> MaterialTheme.colorScheme.errorContainer
                    minRemaining <= 25f -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val badgeContent = when {
                    anyExhausted || minRemaining <= 5f -> MaterialTheme.colorScheme.onErrorContainer
                    minRemaining <= 25f -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(
                    shape = CircleShape,
                    color = badgeContainer
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeContent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            for (window in group.windows) {
                QuotaWindowRow(window, nowMs = nowMs)
            }
        }
    }
}

@Composable
private fun ModelOptionRow(
    model: ModelOption,
    isSelected: Boolean,
    isAvailable: Boolean,
    onClick: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val rowBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            Color.Transparent
        },
        animationSpec = AgyMotion.specOrSnap(
            spring<Color>(dampingRatio = 1f, stiffness = 1600f),
            reducedMotion
        ),
        label = "ModelRowBg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .defaultMinSize(minHeight = 60.dp)
            .alpha(if (isAvailable) 1f else 0.55f)
            .then(
                if (isAvailable) {
                    Modifier.selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = onClick
                    )
                } else {
                    Modifier.semantics(mergeDescendants = true) { disabled() }
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isSelected && isAvailable) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = t("Active", "Ativo"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            if (model.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = model.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (!isAvailable) {
            Icon(
                imageVector = Icons.Default.Block,
                contentDescription = "Unavailable",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        } else if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        } else {
            RadioButton(
                selected = false,
                onClick = null,
                enabled = true
            )
        }
    }
}

@Composable
private fun QuotaWindowRow(window: QuotaWindow, nowMs: Long = System.currentTimeMillis()) {
    val remainingFraction = when {
        window.remainingFraction >= 0f -> window.remainingFraction.coerceIn(0f, 1f)
        window.maxRequests > 0 -> ((window.maxRequests - window.usedRequests).toFloat() / window.maxRequests).coerceIn(0f, 1f)
        else -> (1f - (window.usagePercent / 100f)).coerceIn(0f, 1f)
    }
    val remainingPct = (remainingFraction * 100f).roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val label = window.label.ifBlank {
                when (window.windowName.lowercase()) {
                    "5h", "5_hour", "5hour" -> "5-Hour Limit"
                    "weekly", "7d", "7_day" -> "Weekly Limit"
                    else -> window.windowName.replaceFirstChar { it.uppercase() }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            val statusText = when {
                window.remainingFraction >= 0f -> "$remainingPct% remaining"
                window.maxRequests > 0 -> "${(window.maxRequests - window.usedRequests).coerceAtLeast(0)} / ${window.maxRequests} left"
                else -> "Active"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = when {
                    window.isExhausted || remainingFraction <= 0.10f -> MaterialTheme.colorScheme.error
                    remainingFraction <= 0.30f -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
            )
        }

        if (window.remainingFraction >= 0f || window.maxRequests > 0) {
            LinearProgressIndicator(
                progress = { remainingFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = when {
                    window.isExhausted || remainingFraction <= 0.10f -> MaterialTheme.colorScheme.error
                    remainingFraction <= 0.30f -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
        }

        if (window.resetsAtEpochMs > 0) {
            val remainingMs = (window.resetsAtEpochMs - nowMs).coerceAtLeast(0L)
            val resetText = if (remainingMs == 0L) {
                "Resetting soon"
            } else {
                val totalMinutes = remainingMs / (60 * 1000)
                val days = totalMinutes / (60 * 24)
                val hours = (totalMinutes % (60 * 24)) / 60
                val minutes = totalMinutes % 60
                when {
                    days > 0 -> "Resets in ${days}d ${hours}h"
                    hours > 0 -> "Resets in ${hours}h ${minutes}m"
                    else -> "Resets in ${minutes.coerceAtLeast(1)}m"
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = resetText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
