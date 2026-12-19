package com.androidworkspace.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McpServersSheet(
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedEngine by settingsViewModel.selectedEngine.collectAsState()
    val targetEngine by settingsViewModel.mcpTargetEngine.collectAsState()
    val servers by settingsViewModel.mcpServers.collectAsState()
    val isLoading by settingsViewModel.isLoadingMcp.collectAsState()
    val actionInProgress by settingsViewModel.mcpActionInProgress.collectAsState()
    val statusMessage by settingsViewModel.mcpStatusMessage.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var addDialogError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        settingsViewModel.selectMcpTargetEngine(selectedEngine)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BottomSheetDefaults.ContainerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            SheetHeaderRow(
                icon = Icons.Default.Terminal,
                title = "MCP Servers",
                subtitle = "${targetEngine.displayName} • Model Context Protocol tools",
                isBusy = isLoading || actionInProgress,
                onRefresh = { settingsViewModel.loadMcpServers(targetEngine) },
                onClose = onDismiss
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                com.androidworkspace.service.EngineType.entries.forEachIndexed { idx, engine ->
                    SegmentedButton(
                        selected = targetEngine == engine,
                        onClick = { settingsViewModel.selectMcpTargetEngine(engine) },
                        enabled = !actionInProgress,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = com.androidworkspace.service.EngineType.entries.size
                        )
                    ) {
                        Text(
                            text = engine.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isLoading || actionInProgress) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                )
            }

            if (!statusMessage.isNullOrBlank()) {
                StatusBanner(
                    message = statusMessage!!,
                    onDismiss = { settingsViewModel.clearMcpStatus() }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = {
                        addDialogError = null
                        settingsViewModel.clearMcpStatus()
                        showAddDialog = true
                    },
                    enabled = !actionInProgress,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add MCP Server")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isLoading && servers.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.androidworkspace.ui.components.LoadingMorphIndicator(size = 20.dp, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Loading MCP servers...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (servers.isEmpty()) {
                EmptyEcosystemState(
                    title = "No MCP servers configured",
                    subtitle = "Add a stdio command or HTTP MCP endpoint for ${targetEngine.displayName}."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(servers, key = { "${targetEngine.id}:${it.name}" }) { server ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = server.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = server.transport.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (server.target.isNotBlank()) {
                                            Text(
                                                text = server.target,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Switch(
                                            checked = server.enabled,
                                            enabled = !actionInProgress,
                                            onCheckedChange = { enabled ->
                                                settingsViewModel.toggleMcpServer(server.name, enabled, targetEngine)
                                            }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (server.transport.equals("http", ignoreCase = true)) {
                                        OutlinedButton(
                                            onClick = { settingsViewModel.signInMcpServer(server) },
                                            enabled = !actionInProgress,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("OAuth Sign-In")
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    IconButton(
                                        onClick = { settingsViewModel.removeMcpServer(server.name, targetEngine) },
                                        enabled = !actionInProgress,
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove ${server.name}",
                                            tint = MaterialTheme.colorScheme.error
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

    if (showAddDialog) {
        AddMcpServerDialog(
            targetEngineLabel = targetEngine.displayName,
            isBusy = actionInProgress,
            errorMessage = addDialogError,
            onClearError = { addDialogError = null },
            onDismiss = {
                addDialogError = null
                showAddDialog = false
            },
            onConfirm = { name, transport, commandOrUrl, extraArgs, pairs, syncAllInstalled ->
                addDialogError = null
                settingsViewModel.addMcpServer(
                    name = name,
                    transport = transport,
                    commandOrUrl = commandOrUrl,
                    extraArgs = extraArgs,
                    envOrHeaders = pairs,
                    targetEngine = targetEngine,
                    syncAllInstalled = syncAllInstalled
                ) { success ->
                    if (success) {
                        addDialogError = null
                        showAddDialog = false
                    } else {
                        addDialogError = settingsViewModel.mcpStatusMessage.value
                            ?: "Failed to add MCP server"
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMcpServerDialog(
    targetEngineLabel: String,
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        transport: String,
        commandOrUrl: String,
        extraArgs: String,
        envOrHeaders: List<Pair<String, String>>,
        syncAllInstalled: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf("stdio") }
    var commandOrUrl by remember { mutableStateOf("") }
    var extraArgs by remember { mutableStateOf("") }
    var syncAllInstalled by remember { mutableStateOf(false) }
    val kvPairs = remember { mutableStateListOf<Pair<String, String>>() }
    var newKey by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Add MCP Server ($targetEngineLabel)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    EcosystemErrorBanner(message = errorMessage)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onClearError()
                    },
                    label = { Text("Server Name") },
                    placeholder = { Text("e.g. filesystem") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("stdio", "http").forEachIndexed { idx, option ->
                        SegmentedButton(
                            selected = transport == option,
                            onClick = {
                                transport = option
                                onClearError()
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) {
                            Text(option.uppercase())
                        }
                    }
                }

                OutlinedTextField(
                    value = commandOrUrl,
                    onValueChange = {
                        commandOrUrl = it
                        onClearError()
                    },
                    label = { Text(if (transport == "http") "Server URL (HTTPS / localhost)" else "Command") },
                    placeholder = {
                        Text(if (transport == "http") "https://example.com/mcp" else "npx")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (transport == "stdio") {
                    OutlinedTextField(
                        value = extraArgs,
                        onValueChange = {
                            extraArgs = it
                            onClearError()
                        },
                        label = { Text("Arguments (supports quotes)") },
                        placeholder = { Text("-y @modelcontextprotocol/server-filesystem \"/my work\"") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (transport == "http") "HTTP Headers (-H)" else "Environment Variables (-e)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                kvPairs.forEachIndexed { index, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pair.first}=${pair.second}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { kvPairs.removeAt(index) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove entry")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newKey,
                        onValueChange = { newKey = it },
                        label = { Text(if (transport == "http") "Header" else "Key") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newValue,
                        onValueChange = { newValue = it },
                        label = { Text("Value") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newKey.isNotBlank()) {
                                kvPairs.add(newKey.trim() to newValue.trim())
                                newKey = ""
                                newValue = ""
                            }
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add entry")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .toggleable(
                            value = syncAllInstalled,
                            enabled = !isBusy,
                            role = androidx.compose.ui.semantics.Role.Checkbox,
                            onValueChange = { syncAllInstalled = it }
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = syncAllInstalled,
                        onCheckedChange = null,
                        enabled = !isBusy
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Also add to all installed engines (Antigravity, OpenCode, Codex)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalPairs = if (newKey.isNotBlank()) {
                        kvPairs.toList() + (newKey.trim() to newValue.trim())
                    } else {
                        kvPairs.toList()
                    }
                    onConfirm(name, transport, commandOrUrl, extraArgs, finalPairs, syncAllInstalled)
                },
                enabled = !isBusy && name.isNotBlank() && commandOrUrl.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginsSheet(
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val plugins by settingsViewModel.plugins.collectAsState()
    val isLoading by settingsViewModel.isLoadingPlugins.collectAsState()
    val actionInProgress by settingsViewModel.pluginActionInProgress.collectAsState()
    val statusMessage by settingsViewModel.pluginStatusMessage.collectAsState()

    var installTarget by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        settingsViewModel.loadPlugins()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BottomSheetDefaults.ContainerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            SheetHeaderRow(
                icon = Icons.Default.Extension,
                title = "Plugins & Marketplaces",
                subtitle = "Antigravity Only • Install, enable, or remove CLI plugins",
                isBusy = isLoading || actionInProgress,
                onRefresh = { settingsViewModel.loadPlugins() },
                onClose = onDismiss
            )

            if (isLoading || actionInProgress) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                )
            }

            if (!statusMessage.isNullOrBlank()) {
                StatusBanner(
                    message = statusMessage!!,
                    onDismiss = { settingsViewModel.clearPluginStatus() }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = installTarget,
                    onValueChange = { installTarget = it },
                    label = { Text("Install plugin[@marketplace]") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        settingsViewModel.installPlugin(installTarget) { ok ->
                            if (ok) installTarget = ""
                        }
                    },
                    enabled = !actionInProgress && installTarget.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Install")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading && plugins.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.androidworkspace.ui.components.LoadingMorphIndicator(size = 20.dp, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Loading plugins...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (plugins.isEmpty()) {
                EmptyEcosystemState(
                    title = "No plugins installed",
                    subtitle = "Install a plugin using name@marketplace above."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(plugins, key = { "${it.marketplace}:${it.name}" }) { plugin ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = plugin.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (plugin.version.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    text = plugin.version,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (plugin.marketplace.isNotBlank()) {
                                        Text(
                                            text = plugin.marketplace,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (plugin.description.isNotBlank()) {
                                        Text(
                                            text = plugin.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Switch(
                                        checked = plugin.enabled,
                                        enabled = !actionInProgress,
                                        onCheckedChange = { enabled ->
                                            settingsViewModel.togglePlugin(plugin.name, enabled)
                                        }
                                    )
                                }

                                IconButton(
                                    onClick = { settingsViewModel.uninstallPlugin(plugin.name) },
                                    enabled = !actionInProgress,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Uninstall ${plugin.name}",
                                        tint = MaterialTheme.colorScheme.error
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcosystemConfigSheet(
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val configs by settingsViewModel.ecosystemConfigs.collectAsState()
    val isLoading by settingsViewModel.isLoadingConfigs.collectAsState()
    val statusMessage by settingsViewModel.configStatusMessage.collectAsState()
    val activeWorkspace by settingsViewModel.activeWorkspace.collectAsState()
    val hasDistinctWorkspace = remember(activeWorkspace) { settingsViewModel.hasDistinctWorkspace() }
    val coroutineScope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf<EcosystemConfigCategory?>(null) }
    var editingItem by remember { mutableStateOf<EcosystemConfigItem?>(null) }
    var editorContent by remember { mutableStateOf("") }
    var editorError by remember { mutableStateOf<String?>(null) }
    var listError by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createDialogError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<EcosystemConfigItem?>(null) }

    LaunchedEffect(Unit) {
        settingsViewModel.loadEcosystemConfigs()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BottomSheetDefaults.ContainerColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            SheetHeaderRow(
                icon = Icons.Default.Code,
                title = editingItem?.name ?: "Skills, Rules & Hooks",
                subtitle = editingItem?.let { "${it.scope} • ${it.category.name} • ${it.compatibilityLabel}" }
                    ?: "Skills & AGENTS.md: All Engines • Rules & Hooks: Antigravity",
                isBusy = isLoading,
                onRefresh = {
                    listError = null
                    settingsViewModel.loadEcosystemConfigs()
                },
                onClose = onDismiss
            )

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                )
            }

            if (!statusMessage.isNullOrBlank()) {
                StatusBanner(
                    message = statusMessage!!,
                    onDismiss = { settingsViewModel.clearConfigStatus() }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            val currentEditing = editingItem
            if (currentEditing != null) {
                // Managed rule banner
                if (currentEditing.isManaged) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Managed rule: deployed automatically by the environment bootstrapper. Manual edits may be overwritten on reset.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // Pinned hooks.json / save error banner outside scrollable editor
                val liveJsonError = if (currentEditing.category == EcosystemConfigCategory.HOOK) {
                    validateHooksJson(editorContent)
                } else {
                    null
                }
                val displayedError = editorError ?: liveJsonError
                if (!displayedError.isNullOrBlank()) {
                    EcosystemErrorBanner(
                        message = displayedError,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                OutlinedTextField(
                    value = editorContent,
                    onValueChange = {
                        editorContent = it
                        editorError = null
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Pinned Save/Cancel action bar outside scrollable OutlinedTextField
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            editingItem = null
                            editorError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            settingsViewModel.saveEcosystemConfigContent(currentEditing, editorContent) { ok, err ->
                                if (ok) {
                                    editingItem = null
                                    editorError = null
                                } else {
                                    editorError = err
                                }
                            }
                        },
                        enabled = liveJsonError == null,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Save")
                    }
                }
            } else {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val options = listOf<Pair<EcosystemConfigCategory?, String>>(
                        null to "All",
                        EcosystemConfigCategory.SKILL to "Skills",
                        EcosystemConfigCategory.RULE to "Rules",
                        EcosystemConfigCategory.HOOK to "Hooks"
                    )
                    options.forEachIndexed { idx, (cat, label) ->
                        SegmentedButton(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (!listError.isNullOrBlank()) {
                    EcosystemErrorBanner(
                        message = listError!!,
                        onDismiss = { listError = null },
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FilledTonalButton(
                        onClick = {
                            createDialogError = null
                            showCreateDialog = true
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New File")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val filtered = remember(configs, selectedCategory) {
                    if (selectedCategory == null) configs else configs.filter { it.category == selectedCategory }
                }

                if (isLoading && filtered.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.androidworkspace.ui.components.LoadingMorphIndicator(size = 20.dp, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Loading ecosystem files...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (filtered.isEmpty()) {
                    EmptyEcosystemState(
                        title = "No configuration files found",
                        subtitle = "Create a new Skill, Rule, or hooks.json file."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filtered, key = { it.path }) { item ->
                            Card(
                                onClick = {
                                    listError = null
                                    coroutineScope.launch {
                                        val res = settingsViewModel.readEcosystemConfigContent(item)
                                        if (res.isSuccess) {
                                            editorContent = res.getOrDefault("")
                                            editorError = null
                                            editingItem = item
                                        } else {
                                            listError = res.exceptionOrNull()?.message
                                                ?: "Failed to read ${item.name}"
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (item.category) {
                                            EcosystemConfigCategory.SKILL -> Icons.Default.Tune
                                            EcosystemConfigCategory.RULE -> Icons.Default.Description
                                            EcosystemConfigCategory.HOOK -> Icons.Default.Settings
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (item.compatibilityLabel == "All Engines") {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                                }
                                            ) {
                                                Text(
                                                    text = item.compatibilityLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (item.compatibilityLabel == "All Engines") {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (item.isManaged) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = "Managed",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${item.scope} • ${item.category.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit ${item.name}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    IconButton(
                                        onClick = { pendingDeleteItem = item },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete ${item.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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

    if (showCreateDialog) {
        CreateEcosystemConfigDialog(
            hasWorkspace = hasDistinctWorkspace,
            errorMessage = createDialogError,
            onClearError = { createDialogError = null },
            onDismiss = {
                createDialogError = null
                showCreateDialog = false
            },
            onCreate = { category, name, useWorkspace ->
                createDialogError = null
                val template = when (category) {
                    EcosystemConfigCategory.SKILL -> "---\nname: $name\ndescription: Custom skill\n---\n\n# $name\n"
                    EcosystemConfigCategory.RULE -> "# ${name.removeSuffix(".md")}\n\n"
                    EcosystemConfigCategory.HOOK -> "{\n  \"hooks\": {}\n}\n"
                }
                settingsViewModel.createEcosystemConfig(
                    category = category,
                    rawName = name,
                    useWorkspaceScope = useWorkspace,
                    initialContent = template
                ) { ok, created, err ->
                    if (ok && created != null) {
                        createDialogError = null
                        showCreateDialog = false
                        editorContent = template
                        editorError = null
                        editingItem = created
                    } else {
                        createDialogError = err ?: "Failed to create configuration file"
                    }
                }
            }
        )
    }

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Delete ${item.name}?") },
            text = {
                Text(
                    if (item.isManaged) {
                        "This is a managed rule deployed automatically by the environment bootstrapper. Deleting it removes it from disk, though it may be recreated on environment reset."
                    } else {
                        "This will permanently delete ${item.name} (${item.scope})."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = item
                        pendingDeleteItem = null
                        listError = null
                        settingsViewModel.deleteEcosystemConfig(target) { ok, err ->
                            if (!ok) {
                                listError = err ?: "Failed to delete ${target.name}"
                            }
                        }
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateEcosystemConfigDialog(
    hasWorkspace: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: (EcosystemConfigCategory, String, Boolean) -> Unit
) {
    var category by remember { mutableStateOf(EcosystemConfigCategory.RULE) }
    var name by remember { mutableStateOf("") }
    var useWorkspace by remember(hasWorkspace) { mutableStateOf(hasWorkspace) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Ecosystem File") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    EcosystemErrorBanner(message = errorMessage)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    EcosystemConfigCategory.entries.forEachIndexed { idx, cat ->
                        SegmentedButton(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                onClearError()
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = EcosystemConfigCategory.entries.size
                            )
                        ) {
                            Text(cat.name)
                        }
                    }
                }

                if (category != EcosystemConfigCategory.HOOK) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            onClearError()
                        },
                        label = {
                            Text(if (category == EcosystemConfigCategory.SKILL) "Skill Directory Name" else "Rule File Name")
                        },
                        placeholder = {
                            Text(if (category == EcosystemConfigCategory.SKILL) "my-skill" else "AGENTS.md or coding-style")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (category == EcosystemConfigCategory.RULE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    name = "AGENTS.md"
                                    onClearError()
                                }
                            ) {
                                Text("Use AGENTS.md (All Engines)")
                            }
                        }
                    }
                }
                Text(
                    text = when {
                        category == EcosystemConfigCategory.SKILL ->
                            "Shared across Antigravity, OpenCode, and Codex (~/.agents/skills)."
                        category == EcosystemConfigCategory.RULE && name.trim().equals("AGENTS.md", ignoreCase = true) ->
                            "Portable instructions synced for Antigravity, OpenCode, and Codex."
                        else ->
                            "Antigravity-only rule/hook configuration."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasWorkspace) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(true to "Workspace", false to "Global").forEachIndexed { idx, (ws, label) ->
                            SegmentedButton(
                                selected = useWorkspace == ws,
                                onClick = {
                                    useWorkspace = ws
                                    onClearError()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val effectiveName = if (category == EcosystemConfigCategory.HOOK) "hooks.json" else name
                    onCreate(category, effectiveName, useWorkspace)
                },
                enabled = category == EcosystemConfigCategory.HOOK || name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SheetHeaderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onRefresh,
            enabled = !isBusy,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }
    }
}

@Composable
private fun EcosystemErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss error",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss message", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyEcosystemState(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
