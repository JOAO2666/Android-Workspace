package com.androidworkspace.ui.settings

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.androidworkspace.runtime.MarketplaceCategory
import com.androidworkspace.runtime.MarketplacePluginCatalog
import com.androidworkspace.runtime.MarketplacePluginEntry
import com.androidworkspace.runtime.PluginAuthPhase
import com.androidworkspace.ui.i18n.isPtBr
import com.androidworkspace.ui.i18n.t
import com.androidworkspace.ui.theme.LocalIsDarkTheme
import com.androidworkspace.ui.theme.onSemanticSuccessContainerColor
import com.androidworkspace.ui.theme.semanticSuccessColor
import com.androidworkspace.ui.theme.semanticSuccessContainerColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McpServersSheet(
    settingsViewModel: SettingsViewModel,
    onOpenTerminalFallback: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedEngine by settingsViewModel.selectedEngine.collectAsState()
    val targetEngine by settingsViewModel.mcpTargetEngine.collectAsState()
    val servers by settingsViewModel.mcpServers.collectAsState()
    val isLoading by settingsViewModel.isLoadingMcp.collectAsState()
    val actionInProgress by settingsViewModel.mcpActionInProgress.collectAsState()
    val statusMessage by settingsViewModel.mcpStatusMessage.collectAsState()
    val pluginAuthPhase by settingsViewModel.pluginAuthPhase.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var addDialogError by remember { mutableStateOf<String?>(null) }
    var lastOAuthServer by remember { mutableStateOf<McpServerItem?>(null) }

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
                title = t("MCP Servers", "Servidores MCP"),
                subtitle = t(
                    "${targetEngine.displayName} • Model Context Protocol tools",
                    "${targetEngine.displayName} • Ferramentas Model Context Protocol"
                ),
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
                    Text(t("Add MCP Server", "Adicionar servidor MCP"))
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
                        text = t("Loading MCP servers...", "Carregando servidores MCP..."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (servers.isEmpty()) {
                EmptyEcosystemState(
                    title = t("No MCP servers configured", "Nenhum servidor MCP configurado"),
                    subtitle = t(
                        "Add a stdio command or HTTP MCP endpoint for ${targetEngine.displayName}.",
                        "Adicione um comando stdio ou endpoint HTTP MCP para ${targetEngine.displayName}."
                    )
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
                                            onClick = {
                                                lastOAuthServer = server
                                                settingsViewModel.signInMcpServer(server)
                                            },
                                            enabled = !actionInProgress,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(t("OAuth Sign-In", "Login OAuth"))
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
                                            contentDescription = t("Remove ${server.name}", "Remover ${server.name}"),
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

    if (pluginAuthPhase !is PluginAuthPhase.Idle) {
        PluginAuthModalSheet(
            phase = pluginAuthPhase,
            onSubmitCode = { code -> settingsViewModel.submitPluginAuthCode(code) },
            onRetry = lastOAuthServer?.let { srv ->
                { settingsViewModel.connectMcpServerOAuth(srv) }
            },
            onOpenTerminalFallback = onOpenTerminalFallback,
            onDismiss = { settingsViewModel.dismissPluginAuth() }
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
        title = { Text(t("Add MCP Server ($targetEngineLabel)", "Adicionar MCP ($targetEngineLabel)")) },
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
                    label = { Text(t("Server Name", "Nome do servidor")) },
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
                    label = {
                        Text(
                            if (transport == "http") {
                                t("Server URL (HTTPS / localhost)", "URL do servidor (HTTPS / localhost)")
                            } else {
                                t("Command", "Comando")
                            }
                        )
                    },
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
                        label = { Text(t("Arguments (supports quotes)", "Argumentos (aceita aspas)")) },
                        placeholder = { Text("-y @modelcontextprotocol/server-filesystem \"/my work\"") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (transport == "http") {
                        t("HTTP Headers (-H)", "Cabeçalhos HTTP (-H)")
                    } else {
                        t("Environment Variables (-e)", "Variáveis de ambiente (-e)")
                    },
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
                            Icon(Icons.Default.Delete, contentDescription = t("Remove entry", "Remover item"))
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
                        label = { Text(if (transport == "http") "Header" else t("Key", "Chave")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newValue,
                        onValueChange = { newValue = it },
                        label = { Text(t("Value", "Valor")) },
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
                        Icon(Icons.Default.Add, contentDescription = t("Add entry", "Adicionar item"))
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
                        text = t(
                            "Also add to all installed engines (Antigravity, OpenCode, Codex)",
                            "Também adicionar em todos os motores instalados (Antigravity, OpenCode, Codex)"
                        ),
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
                Text(t("Save", "Salvar"))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text(t("Cancel", "Cancelar"))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginsSheet(
    settingsViewModel: SettingsViewModel,
    onOpenTerminalFallback: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val plugins by settingsViewModel.plugins.collectAsState()
    val connectedMap by settingsViewModel.pluginConnectedMap.collectAsState()
    val isLoading by settingsViewModel.isLoadingPlugins.collectAsState()
    val actionInProgress by settingsViewModel.pluginActionInProgress.collectAsState()
    val statusMessage by settingsViewModel.pluginStatusMessage.collectAsState()
    val pluginAuthPhase by settingsViewModel.pluginAuthPhase.collectAsState()
    val ptBr = isPtBr()
    val isDark = LocalIsDarkTheme.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Marketplace, 1 = Installed
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MarketplaceCategory.ALL) }
    var showManualInstall by remember { mutableStateOf(false) }
    var installTarget by remember { mutableStateOf("") }
    var lastConnectEntry by remember { mutableStateOf<MarketplacePluginEntry?>(null) }

    val installedById = remember(plugins) {
        plugins.associateBy { it.name.lowercase() }
    }
    val filteredCatalog = remember(searchQuery, selectedCategory) {
        MarketplacePluginCatalog.filter(searchQuery, selectedCategory)
    }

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
                .heightIn(max = 700.dp)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                        .only(WindowInsetsSides.Horizontal)
                )
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            SheetHeaderRow(
                icon = Icons.Default.Extension,
                title = t("Plugins & Marketplaces", "Plugins e Marketplaces"),
                subtitle = t(
                    "Connect Google Workspace, GitHub & Partner tools",
                    "Conecte Google Workspace, GitHub e parceiros"
                ),
                isBusy = isLoading || actionInProgress,
                onRefresh = { settingsViewModel.loadPlugins() },
                onClose = onDismiss
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    t("Marketplace", "Marketplace"),
                    t("Installed (${plugins.size})", "Instalados (${plugins.size})")
                )
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size)
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isLoading || actionInProgress) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                )
            }

            if (!statusMessage.isNullOrBlank()) {
                StatusBanner(
                    message = statusMessage!!,
                    onDismiss = { settingsViewModel.clearPluginStatus() }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(t("Search plugins...", "Buscar plugins..."))
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = t("Clear search", "Limpar busca"))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(MarketplaceCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(if (ptBr) cat.labelPt else cat.labelEn) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (filteredCatalog.isEmpty()) {
                        item(key = "empty_catalog") {
                            EmptyEcosystemState(
                                title = t("No plugins match your search", "Nenhum plugin encontrado"),
                                subtitle = t(
                                    "Try another term or use manual install below.",
                                    "Tente outro termo ou use a instalação manual abaixo."
                                )
                            )
                        }
                    } else {
                        items(filteredCatalog, key = { it.installTarget }) { entry ->
                            val isInstalled = installedById.containsKey(entry.id.lowercase())
                            val isConnected = connectedMap[entry.id] == true
                            MarketplacePluginCard(
                                entry = entry,
                                ptBr = ptBr,
                                isDark = isDark,
                                isInstalled = isInstalled,
                                isConnected = isConnected,
                                isBusy = actionInProgress || pluginAuthPhase !is PluginAuthPhase.Idle,
                                onConnect = {
                                    lastConnectEntry = entry
                                    settingsViewModel.connectMarketplacePlugin(entry)
                                },
                                onInstall = {
                                    settingsViewModel.installPlugin(entry.installTarget)
                                },
                                onOpenInstalled = { selectedTab = 1 }
                            )
                        }
                    }

                    item(key = "manual_install") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { showManualInstall = !showManualInstall },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = if (showManualInstall) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = t(
                                            "Install manually (plugin@marketplace)",
                                            "Instalar manualmente (plugin@marketplace)"
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                AnimatedVisibility(visible = showManualInstall) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = installTarget,
                                            onValueChange = { installTarget = it },
                                            label = { Text("plugin[@marketplace]") },
                                            placeholder = { Text("ex: stripe@antigravity-plugins-partners") },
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
                                            Text(t("Install", "Instalar"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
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
                            text = t("Loading plugins...", "Carregando plugins..."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (plugins.isEmpty()) {
                    EmptyEcosystemState(
                        title = t("No plugins installed", "Nenhum plugin instalado"),
                        subtitle = t(
                            "Switch to Marketplace to connect Google Workspace, GitHub, Canva, Vercel and more.",
                            "Abra a aba Marketplace para conectar Google Workspace, GitHub, Canva, Vercel e outros."
                        )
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
                            val catalogEntry = MarketplacePluginCatalog.findById(plugin.name)
                            val isConnected = connectedMap[plugin.name] == true ||
                                (catalogEntry != null && connectedMap[catalogEntry.id] == true)
                            val supportsOAuth = catalogEntry?.requiresAuth != false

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
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = catalogEntry?.displayName ?: plugin.name,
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
                                                if (isConnected) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = semanticSuccessContainerColor(isDark)
                                                    ) {
                                                        Text(
                                                            text = t("Connected", "Conectado"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = onSemanticSuccessContainerColor(isDark),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                } else if (catalogEntry?.requiresAuth == true) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer
                                                    ) {
                                                        Text(
                                                            text = t("Sign in needed", "Login pendente"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                                            val desc = when {
                                                catalogEntry != null -> if (ptBr) catalogEntry.descriptionPt else catalogEntry.descriptionEn
                                                else -> plugin.description
                                            }
                                            if (desc.isNotBlank()) {
                                                Text(
                                                    text = desc,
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
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (supportsOAuth) {
                                            if (isConnected) {
                                                OutlinedButton(
                                                    onClick = {
                                                        lastConnectEntry = catalogEntry
                                                        settingsViewModel.connectInstalledPlugin(plugin)
                                                    },
                                                    enabled = !actionInProgress && pluginAuthPhase is PluginAuthPhase.Idle,
                                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(t("Reconnect", "Reconectar"))
                                                }
                                            } else {
                                                Button(
                                                    onClick = {
                                                        lastConnectEntry = catalogEntry
                                                        settingsViewModel.connectInstalledPlugin(plugin)
                                                    },
                                                    enabled = !actionInProgress && pluginAuthPhase is PluginAuthPhase.Idle,
                                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                                ) {
                                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(t("Connect", "Conectar"))
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        IconButton(
                                            onClick = { settingsViewModel.uninstallPlugin(plugin.name) },
                                            enabled = !actionInProgress,
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = t("Uninstall ${plugin.name}", "Desinstalar ${plugin.name}"),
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
    }

    if (pluginAuthPhase !is PluginAuthPhase.Idle) {
        PluginAuthModalSheet(
            phase = pluginAuthPhase,
            onSubmitCode = { code -> settingsViewModel.submitPluginAuthCode(code) },
            onRetry = lastConnectEntry?.let { entry ->
                { settingsViewModel.connectMarketplacePlugin(entry) }
            },
            onOpenTerminalFallback = onOpenTerminalFallback,
            onDismiss = { settingsViewModel.dismissPluginAuth() }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketplacePluginCard(
    entry: MarketplacePluginEntry,
    ptBr: Boolean,
    isDark: Boolean,
    isInstalled: Boolean,
    isConnected: Boolean,
    isBusy: Boolean,
    onConnect: () -> Unit,
    onInstall: () -> Unit,
    onOpenInstalled: () -> Unit
) {
    val isOfficial = entry.marketplace == MarketplacePluginCatalog.OFFICIAL_MARKETPLACE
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isOfficial) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = if (isOfficial) "Google" else if (ptBr) "Parceiro" else "Partner",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOfficial) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                when {
                    isConnected -> {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = semanticSuccessContainerColor(isDark)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = semanticSuccessColor(isDark),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (ptBr) "Conectado" else "Connected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onSemanticSuccessContainerColor(isDark)
                                )
                            }
                        }
                    }
                    isInstalled && entry.requiresAuth -> {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (ptBr) "Login pendente" else "Sign in needed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    isInstalled -> {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = semanticSuccessContainerColor(isDark)
                        ) {
                            Text(
                                text = if (ptBr) "Instalado" else "Installed",
                                style = MaterialTheme.typography.labelSmall,
                                color = onSemanticSuccessContainerColor(isDark),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = if (ptBr) entry.descriptionPt else entry.descriptionEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val note = if (ptBr) entry.alpineNotePt else entry.alpineNoteEn
            if (!note.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(14.dp)
                    )
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    entry.requiresAuth && isConnected -> {
                        OutlinedButton(
                            onClick = onConnect,
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (ptBr) "Reconectar" else "Reconnect")
                        }
                    }
                    entry.requiresAuth -> {
                        Button(
                            onClick = onConnect,
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (ptBr) "Conectar" else "Connect")
                        }
                    }
                    isInstalled -> {
                        OutlinedButton(
                            onClick = onOpenInstalled,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (ptBr) "Instalado" else "Installed")
                        }
                    }
                    else -> {
                        FilledTonalButton(
                            onClick = onInstall,
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (ptBr) "Instalar" else "Install")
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
                title = editingItem?.name ?: t("Skills, Rules & Hooks", "Skills, Regras e Hooks"),
                subtitle = editingItem?.let { "${it.scope} • ${it.category.name} • ${it.compatibilityLabel}" }
                    ?: t(
                        "Skills & AGENTS.md: All Engines • Rules & Hooks: Antigravity",
                        "Skills e AGENTS.md: Todos os Motores • Regras e Hooks: Antigravity"
                    ),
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
                                text = t(
                                    "Managed rule: deployed automatically by the environment bootstrapper. Manual edits may be overwritten on reset.",
                                    "Regra gerenciada: implantada automaticamente pelo app. Edições manuais podem ser redefinidas ao reiniciar o ambiente."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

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
                        Text(t("Cancel", "Cancelar"))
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
                        Text(t("Save", "Salvar"))
                    }
                }
            } else {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val options = listOf<Pair<EcosystemConfigCategory?, String>>(
                        null to t("All", "Todos"),
                        EcosystemConfigCategory.SKILL to "Skills",
                        EcosystemConfigCategory.RULE to t("Rules", "Regras"),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { settingsViewModel.restoreDefaultWebSkills() },
                        enabled = !isLoading,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(t("Restore Web Skills", "Restaurar Skills Web"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = {
                            createDialogError = null
                            showCreateDialog = true
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(t("New File", "Novo arquivo"))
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
                            text = t("Loading ecosystem files...", "Carregando arquivos do ecossistema..."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (filtered.isEmpty()) {
                    EmptyEcosystemState(
                        title = t("No configuration files found", "Nenhum arquivo encontrado"),
                        subtitle = t(
                            "Create a new Skill, Rule, or hooks.json file.",
                            "Crie uma nova Skill, Regra ou arquivo hooks.json."
                        )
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
                                                    text = if (item.compatibilityLabel == "All Engines") {
                                                        t("All Engines", "Todos")
                                                    } else {
                                                        item.compatibilityLabel
                                                    },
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
                                                        text = t("Managed", "Gerenciada"),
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
                                        contentDescription = t("Edit ${item.name}", "Editar ${item.name}"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    IconButton(
                                        onClick = { pendingDeleteItem = item },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = t("Delete ${item.name}", "Excluir ${item.name}"),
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
            title = { Text(t("Delete ${item.name}?", "Excluir ${item.name}?")) },
            text = {
                Text(
                    if (item.isManaged) {
                        t(
                            "This is a managed rule deployed automatically by the environment bootstrapper. Deleting it removes it from disk, though it may be recreated on environment reset.",
                            "Esta é uma regra gerenciada criada automaticamente pelo app. Ao excluir, ela pode ser recriada ao reiniciar o ambiente."
                        )
                    } else {
                        t(
                            "This will permanently delete ${item.name} (${item.scope}).",
                            "Isto excluirá permanentemente ${item.name} (${item.scope})."
                        )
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
                    Text(t("Delete", "Excluir"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(t("Cancel", "Cancelar"))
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
        title = { Text(t("Create Ecosystem File", "Criar arquivo do ecossistema")) },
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
                            Text(
                                if (category == EcosystemConfigCategory.SKILL) {
                                    t("Skill Directory Name", "Nome da pasta da Skill")
                                } else {
                                    t("Rule File Name", "Nome do arquivo da Regra")
                                }
                            )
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
                                Text(t("Use AGENTS.md (All Engines)", "Usar AGENTS.md (Todos)"))
                            }
                        }
                    }
                }
                Text(
                    text = when {
                        category == EcosystemConfigCategory.SKILL ->
                            t(
                                "Shared across Antigravity, OpenCode, and Codex (~/.agents/skills).",
                                "Compartilhada entre Antigravity, OpenCode e Codex (~/.agents/skills)."
                            )
                        category == EcosystemConfigCategory.RULE && name.trim().equals("AGENTS.md", ignoreCase = true) ->
                            t(
                                "Portable instructions synced for Antigravity, OpenCode, and Codex.",
                                "Instruções portáteis sincronizadas entre Antigravity, OpenCode e Codex."
                            )
                        else ->
                            t(
                                "Antigravity-only rule/hook configuration.",
                                "Configuração de regra/hook exclusiva do Antigravity."
                            )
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
                Text(t("Create", "Criar"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(t("Cancel", "Cancelar"))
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
                Icon(Icons.Default.Refresh, contentDescription = t("Refresh", "Atualizar"))
            }
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = t("Close", "Fechar"))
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
                        contentDescription = t("Dismiss error", "Fechar erro"),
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
                Icon(Icons.Default.Close, contentDescription = t("Dismiss message", "Fechar mensagem"), modifier = Modifier.size(16.dp))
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
