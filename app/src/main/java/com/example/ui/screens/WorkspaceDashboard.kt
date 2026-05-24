package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.LogType
import com.example.data.PortRoute
import com.example.data.WorkflowTask
import com.example.ui.theme.*
import com.example.viewmodel.WorkspaceViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceDashboard(
    viewModel: WorkspaceViewModel,
    modifier: Modifier = Modifier
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val expertMode by viewModel.expertMode.collectAsState()
    val metrics by viewModel.metrics.collectAsState()
    val activeTaskName by viewModel.activeRunningTaskName.collectAsState()

    var showAddPortDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Standard NavigationBar with safe-drawing / navigation-bar window padding handled beautifully
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("bottom_nav_bar"),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == "dashboard",
                    onClick = { viewModel.selectTab("dashboard") },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Overview") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == "ports",
                    onClick = { viewModel.selectTab("ports") },
                    icon = { Icon(Icons.Default.SettingsEthernet, contentDescription = "Ports") },
                    label = { Text("Port Router") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == "terminal",
                    onClick = { viewModel.selectTab("terminal") },
                    icon = { Icon(Icons.Default.Terminal, contentDescription = "Terminal") },
                    label = { Text("Terminal") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                if (expertMode) {
                    NavigationBarItem(
                        selected = selectedTab == "editor",
                        onClick = { viewModel.selectTab("editor") },
                        icon = { Icon(Icons.Default.Code, contentDescription = "TOML Script") },
                        label = { Text("TOML Spec") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // IDE Window Header bar
            WindowHeader(
                expertMode = expertMode,
                activeTaskName = activeTaskName,
                onToggleExpert = { viewModel.toggleExpertMode() }
            )

            // Dynamic system metrics banner
            TelemetryBar(metrics = metrics)

            // Main display screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                when (selectedTab) {
                    "dashboard" -> OverviewPanel(viewModel = viewModel)
                    "ports" -> PortRouterPanel(
                        viewModel = viewModel,
                        onRequestAddPort = { showAddPortDialog = true }
                    )
                    "terminal" -> TerminalPanel(viewModel = viewModel)
                    "editor" -> EditorPanel(viewModel = viewModel)
                }
            }
        }
    }

    if (showAddPortDialog) {
        CreatePortDialog(
            onDismiss = { showAddPortDialog = false },
            onConfirm = { local, external, label, type ->
                viewModel.addPort(local, external, label, type)
                showAddPortDialog = false
            }
        )
    }
}

// --- Header component ---
@Composable
fun WindowHeader(
    expertMode: Boolean,
    activeTaskName: String?,
    onToggleExpert: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (activeTaskName != null) CyberTertiary else CyberPrimary
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "dev_router_workspace",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "branch:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = " [main] ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "stack:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = " [pnpm] ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Expert Mode Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EXPERT_MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (expertMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Switch(
                    checked = expertMode,
                    onCheckedChange = { onToggleExpert() },
                    modifier = Modifier
                        .graphicsLayer(scaleX = 0.8f, scaleY = 0.8f)
                        .testTag("expert_mode_switch")
                )
            }
        }
    }
}

// --- Telemetry dashboard banner ---
@Composable
fun TelemetryBar(metrics: com.example.data.SystemMetrics) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // CPU Load Bar
        Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONTAINER_CPU",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = String.format("%.1f%%", metrics.cpuUsagePercent),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (metrics.cpuUsagePercent > 80f) CyberError else CyberPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { metrics.cpuUsagePercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = if (metrics.cpuUsagePercent > 80f) CyberError else CyberPrimary,
                    trackColor = MaterialTheme.colorScheme.background
                )
            }
        }

        // Memory Usage Bar
        Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "VIRTUAL_MEM",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = String.format("%d/%d MB", metrics.memoryUsageMb.toInt(), metrics.memoryMaxMb.toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = CyberSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { metrics.memoryUsageMb / metrics.memoryMaxMb },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = CyberSecondary,
                    trackColor = MaterialTheme.colorScheme.background
                )
            }
        }
    }
}

// ==========================================
// SCREEN 1: Overview Panel
// ==========================================
@Composable
fun OverviewPanel(viewModel: WorkspaceViewModel) {
    val stack by viewModel.stack.collectAsState()
    val nixChannel by viewModel.nixChannel.collectAsState()
    val modules by viewModel.modules.collectAsState()
    val workflows by viewModel.workflows.collectAsState()
    val metrics by viewModel.metrics.collectAsState()
    val activeTaskName by viewModel.activeRunningTaskName.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // System Config Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "WORKSPACE DESCRIPTOR",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                    // Details
                    ConfigRow(key = "nix.channel", value = nixChannel)
                    ConfigRow(key = "node.packageStack", value = stack)
                    ConfigRow(key = "router.mode", value = "internal-port-mirroring")
                    
                    // Modules list as little tags
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "active_modules:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modules.forEach { module ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Terminal,
                                        contentDescription = null,
                                        modifier = Modifier.size(10.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = module,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live stats counter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ACTIVE_CONNS",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${metrics.activeConnections}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = CyberPrimary
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1.5f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "TOTAL_REQ_SERVED",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format("%,d", metrics.totalRequestsServed),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CyberSecondary
                        )
                    }
                }
            }
        }

        // Automation Script Tasks Triggers
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "WORKFLOW AUTOMATION (RUN_BUTTONS)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Trigger containers and script tasks in simulated environment",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                    workflows.forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                when(task.type) {
                                                    "Nix" -> CyberSecondary.copy(alpha = 0.15f)
                                                    "NPM" -> CyberPrimary.copy(alpha = 0.15f)
                                                    else -> CyberTertiary.copy(alpha = 0.15f)
                                                }
                                            )
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = task.type.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = when(task.type) {
                                                "Nix" -> CyberSecondary
                                                "NPM" -> CyberPrimary
                                                else -> CyberTertiary
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = task.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Text(
                                    text = "$ ${task.command}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    fontFamily = FontFamily.Monospace,
                                    overflow = TextOverflow.Ellipsis,
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }

                            // Trigger Button
                            Button(
                                onClick = { viewModel.executeWorkflow(task.id) },
                                modifier = Modifier
                                    .testTag("run_${task.id}_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (task.status == WorkflowTask.TaskStatus.RUNNING) CyberTertiary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (task.status == WorkflowTask.TaskStatus.RUNNING) Color.Black else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                enabled = activeTaskName == null
                            ) {
                                if (task.status == WorkflowTask.TaskStatus.RUNNING) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp, color = Color.Black)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Running", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                                } else {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Run", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Run", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ConfigRow(key: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

// ==========================================
// SCREEN 2: Port Router Panel
// ==========================================
@Composable
fun PortRouterPanel(
    viewModel: WorkspaceViewModel,
    onRequestAddPort: () -> Unit
) {
    val ports by viewModel.ports.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PORT GATEWAYS (${ports.size})",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Button(
                onClick = { onRequestAddPort() },
                modifier = Modifier.testTag("add_custom_port_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Proxy Route", modifier = Modifier.size(16.dp), tint = Color.Black)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Mapping", style = MaterialTheme.typography.labelMedium, color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ports.isEmpty()) {
                item {
                    EmptyPortsPlaceholder(onRequestAddPort)
                }
            } else {
                items(ports, key = { it.id }) { port ->
                    PortCardItem(
                        port = port,
                        onToggle = { viewModel.togglePort(port.id) },
                        onPing = { viewModel.testPingPort(port.id) },
                        onDelete = { viewModel.removePort(port.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun PortCardItem(
    port: PortRoute,
    onToggle: () -> Unit,
    onPing: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (port.isOnline) CyberSecondary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Port Title & Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = " :${port.localPort} ",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (port.isOnline) CyberPrimary else Color.Gray
                            )
                        }
                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = "maps to",
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = " :${port.externalPort} ",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (port.isOnline) CyberSecondary else Color.Gray
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (port.isOnline) CyberPrimary.copy(alpha = 0.15f) else CyberError.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (port.isOnline) "ONLINE" else "OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (port.isOnline) CyberPrimary else CyberError
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = port.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Switch(
                    checked = port.isOnline,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CyberPrimary,
                        checkedTrackColor = CyberPrimary.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.graphicsLayer(scaleX = 0.85f, scaleY = 0.85f).testTag("port_switch_${port.localPort}")
                )
            }

            AnimatedVisibility(
                visible = port.isOnline,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                    // Bandwidth speed reading
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Upload", modifier = Modifier.size(11.dp), tint = CyberPrimary)
                                Text(
                                    text = String.format(" %.1f KB/s ", port.bandwidthUp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Download", modifier = Modifier.size(11.dp), tint = CyberSecondary)
                                Text(
                                    text = String.format(" %.1f KB/s ", port.bandwidthDown),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "last latency: ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                                Text(
                                    text = "${port.latencyMs}ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (port.latencyMs < 15) CyberPrimary else if (port.latencyMs < 45) CyberSecondary else CyberTertiary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Sparkline graph visualizing live custom canvas drawing!
                        Box(
                            modifier = Modifier
                                .width(90.dp)
                                .height(26.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val points = port.activityHistory
                                if (points.size > 1) {
                                    val maxVal = points.maxOrNull()?.coerceAtLeast(1f) ?: 1f
                                    val path = Path()
                                    val widthBetween = size.width / (points.size - 1)
                                    points.forEachIndexed { i, pt ->
                                        val x = i * widthBetween
                                        val y = size.height - (pt / maxVal) * size.height
                                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = CyberSecondary,
                                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Diagnostic Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ping tool
                IconButton(
                    onClick = { onPing() },
                    modifier = Modifier
                        .testTag("ping_port_${port.localPort}"),
                    enabled = port.isOnline
                ) {
                    Icon(
                        Icons.Outlined.WifiTethering,
                        contentDescription = "Ping diagnostic connection test",
                        tint = if (port.isOnline) CyberSecondary else Color.Gray.copy(alpha = 0.4f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = port.serviceType,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CyberError.copy(alpha = 0.1f))
                            .clickable { onDelete() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "REMOVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = CyberError
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyPortsPlaceholder(onRequestAddPort: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Dns,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No ports registered",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Prune your TOML or click add below to declare custom reverse proxy routings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = { onRequestAddPort() },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
        ) {
            Text("Create Tunnel Link", color = Color.Black)
        }
    }
}

// ==========================================
// SCREEN 3: Terminal Console Panel
// ==========================================
@Composable
fun TerminalPanel(viewModel: WorkspaceViewModel) {
    val logs by viewModel.terminalLogs.collectAsState()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    // Auto-scroll logic as logs stream in!
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WORKSPACE TERMINAL OUTPUT",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Copy terminal button
                IconButton(
                    onClick = {
                        val textToCopy = logs.joinToString("\n") { "[${it.timestamp}] ${it.message}" }
                        clipboard.setText(AnnotatedString(textToCopy))
                    },
                    modifier = Modifier.testTag("copy_terminal_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy terminal stream logs", tint = MaterialTheme.colorScheme.onSurface)
                }

                IconButton(
                    onClick = { viewModel.clearLogs() },
                    modifier = Modifier.testTag("clear_terminal_btn")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear logs", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Terminal Box
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF030406))
                .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (logs.isEmpty()) {
                    item {
                        Text(
                            text = "terminal initialized. ready for commands.",
                            color = Color.Green.copy(alpha = 0.5f),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        val logColor = when (log.type) {
                            LogType.COMMAND -> CyberTertiary
                            LogType.SUCCESS -> CyberPrimary
                            LogType.WARNING -> Color(0xFFFF9F43)
                            LogType.ERROR -> CyberError
                            LogType.INFO -> Color(0xFFECEFF1).copy(alpha = 0.85f)
                        }

                        val annotatedLog = buildAnnotatedString {
                            withStyle(style = SpanStyle(color = Color.Gray, fontSize = 11.sp)) {
                                append("[${log.timestamp}] ")
                            }
                            withStyle(style = SpanStyle(color = logColor, fontWeight = if (log.type == LogType.COMMAND) FontWeight.Bold else FontWeight.Normal)) {
                                append(
                                    if (log.type == LogType.COMMAND) "$ ${log.message}" else log.message
                                )
                            }
                        }

                        Text(
                            text = annotatedLog,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN 4: Editor SPEC Panel
// ==========================================
@Composable
fun EditorPanel(viewModel: WorkspaceViewModel) {
    val tomlText by viewModel.tomlText.collectAsState()
    var rawInputState by remember(tomlText) { mutableStateOf(tomlText) }
    var compileStatus by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "INTERACTIVE TOML WRITER",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Button(
                onClick = {
                    viewModel.updateFromRawToml(rawInputState)
                    compileStatus = "SUCCESS"
                },
                modifier = Modifier.testTag("apply_toml_changes_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text("Compile Spec", color = Color.Black, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        }

        // Live TOML editor text box
        OutlinedTextField(
            value = rawInputState,
            onValueChange = {
                rawInputState = it
                compileStatus = null
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("toml_editor_field"),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF07090C),
                unfocusedContainerColor = Color(0xFF030406),
                focusedBorderColor = CyberPrimary.copy(alpha = 0.5f),
                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(8.dp)
        )

        // Compile confirmation messages
        AnimatedVisibility(
            visible = compileStatus != null,
            enter = slideInVertically() + fadeIn(),
            exit = slideOutVertically() + fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                colors = CardDefaults.cardColors(containerColor = CyberPrimary.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CyberPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "VIRTUAL COMPILE SUCCESSFUL: Workspace configurations refreshed.",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = CyberPrimary
                    )
                }
            }
        }
    }
}

// Dialog to add custom proxy maps
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePortDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int, Int, String, String) -> Unit
) {
    var lPortText by remember { mutableStateOf("") }
    var ePortText by remember { mutableStateOf("") }
    var serviceLabel by remember { mutableStateOf("") }
    var protocolSelection by remember { mutableStateOf("HTTP") }

    val protocols = listOf("HTTP", "HTTP Proxy", "WebSocket", "TCP", "gRPC")

    Dialog(onDismissRequest = { onDismiss() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Configure Tunnel Route",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = lPortText,
                    onValueChange = { lPortText = it.filter { char -> char.isDigit() } },
                    label = { Text("Local Proxy Port") },
                    placeholder = { Text("e.g. 8082") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_local_port_field")
                )

                OutlinedTextField(
                    value = ePortText,
                    onValueChange = { ePortText = it.filter { char -> char.isDigit() } },
                    label = { Text("External Translated Port") },
                    placeholder = { Text("e.g. 80") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_external_port_field")
                )

                OutlinedTextField(
                    value = serviceLabel,
                    onValueChange = { serviceLabel = it },
                    label = { Text("Service Label") },
                    placeholder = { Text("e.g. Redis Store Cache") },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_label_field")
                )

                // Service type layout selector
                Column {
                    Text(
                        text = "Protocol Service Header:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        protocols.forEach { prot ->
                            FilterChip(
                                selected = protocolSelection == prot,
                                onClick = { protocolSelection = prot },
                                label = { Text(prot, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyberSecondary,
                                    selectedLabelColor = Color.Black
                                ),
                                modifier = Modifier.testTag("chip_$prot")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onDismiss() }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val local = lPortText.toIntOrNull() ?: 8000
                            val ext = ePortText.toIntOrNull() ?: 80
                            onConfirm(local, ext, serviceLabel, protocolSelection)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("confirm_dialog_btn")
                    ) {
                        Text("Create Mapping", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
