package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class WorkspaceViewModel : ViewModel() {

    // --- Core Workspace Config ---
    private val _stack = MutableStateFlow("PNPM_WORKSPACE")
    val stack: StateFlow<String> = _stack.asStateFlow()

    private val _nixChannel = MutableStateFlow("stable-25_05")
    val nixChannel: StateFlow<String> = _nixChannel.asStateFlow()

    private val _modules = MutableStateFlow(listOf("nodejs-24", "router"))
    val modules: StateFlow<List<String>> = _modules.asStateFlow()

    private val _expertMode = MutableStateFlow(true)
    val expertMode: StateFlow<Boolean> = _expertMode.asStateFlow()

    // --- Ports / Routes ---
    private val _ports = MutableStateFlow<List<PortRoute>>(emptyList())
    val ports: StateFlow<List<PortRoute>> = _ports.asStateFlow()

    // --- Logs stream ---
    private val _terminalLogs = MutableStateFlow<List<TerminalLog>>(emptyList())
    val terminalLogs: StateFlow<List<TerminalLog>> = _terminalLogs.asStateFlow()

    // --- Available Workflows ---
    private val _workflows = MutableStateFlow<List<WorkflowTask>>(emptyList())
    val workflows: StateFlow<List<WorkflowTask>> = _workflows.asStateFlow()

    // --- Live System Metrics ---
    private val _metrics = MutableStateFlow(SystemMetrics())
    val metrics: StateFlow<SystemMetrics> = _metrics.asStateFlow()

    // --- Raw TOML State ---
    private val _tomlText = MutableStateFlow("")
    val tomlText: StateFlow<String> = _tomlText.asStateFlow()

    // --- Navigation / Selected Mode ---
    private val _selectedTab = MutableStateFlow("dashboard") // "dashboard", "ports", "automation", "editor"
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    // Current running task status
    private val _activeRunningTaskName = MutableStateFlow<String?>(null)
    val activeRunningTaskName: StateFlow<String?> = _activeRunningTaskName.asStateFlow()

    private var metricsJob: Job? = null
    private var loggerJob: Job? = null

    init {
        // Hydrate default state matching user's config code
        _ports.value = listOf(
            PortRoute(localPort = 8080, externalPort = 8080, label = "Gateway Router / Reverse Proxy", serviceType = "HTTP Proxy", latencyMs = 8),
            PortRoute(localPort = 8081, externalPort = 80, label = "Main API backend Server", serviceType = "HTTP", latencyMs = 15),
            PortRoute(localPort = 22568, externalPort = 3000, label = "Vite Front-end (Local Workspace)", serviceType = "Vite App", latencyMs = 3)
        )

        _workflows.value = listOf(
            WorkflowTask("prune", "pnpm store prune", "pnpm store prune", WorkflowTask.TaskStatus.IDLE, "NPM"),
            WorkflowTask("post-merge", "scripts/post-merge.sh", "bash ./scripts/post-merge.sh", WorkflowTask.TaskStatus.IDLE, "Shell"),
            WorkflowTask("rebuild", "Nix Environment Rebuild", "nix-shell --command 'pnpm run build'", WorkflowTask.TaskStatus.IDLE, "Nix"),
            WorkflowTask("router-reboot", "Restart Router Agent", "router reload", WorkflowTask.TaskStatus.IDLE, "Shell")
        )

        addLog("SYSTEM: Initialize Workspace Connection on stack PNPM_WORKSPACE", LogType.INFO)
        addLog("NIX: Loading environment settings from stable-25_05...", LogType.INFO)
        addLog("NETWORK: 3 Proxy route gateways successfully established.", LogType.SUCCESS)
        addLog("TASK: Run Button configured to [Project] target.", LogType.INFO)

        // Generate matching TOML text
        regenerateToml()

        // Start simulations
        startMetricsSimulation()
        startActiveBackgroundRouterSimulation()
    }

    fun selectTab(tab: String) {
        _selectedTab.value = tab
    }

    fun toggleExpertMode() {
        _expertMode.update { !it }
        addLog("WS: ExpertMode toggled to ${_expertMode.value}", LogType.INFO)
        regenerateToml()
    }

    // --- Logger helper ---
    fun addLog(message: String, type: LogType = LogType.INFO) {
        val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        val timeString = formatter.format(Date())
        val newLine = TerminalLog(message = message, type = type, timestamp = timeString)
        _terminalLogs.update { current ->
            // Keep last 150 logs for performance
            (current + newLine).takeLast(150)
        }
    }

    fun clearLogs() {
        _terminalLogs.value = emptyList()
        addLog("Console log history cleared.", LogType.INFO)
    }

    fun togglePort(id: String) {
        _ports.update { current ->
            current.map { port ->
                if (port.id == id) {
                    val nextState = !port.isOnline
                    addLog("ROUTE: Port ${port.localPort} is now ${if (nextState) "ONLINE" else "SHUTDOWN"}", 
                        if (nextState) LogType.SUCCESS else LogType.WARNING)
                    port.copy(
                        isOnline = nextState,
                        bandwidthUp = 0f,
                        bandwidthDown = 0f,
                        latencyMs = if (nextState) (5..25).random() else 0
                    )
                } else port
            }
        }
        regenerateToml()
    }

    fun addPort(local: Int, external: Int, label: String, type: String) {
        val newRoute = PortRoute(
            localPort = local,
            externalPort = external,
            label = label.ifEmpty { "Custom Service Gateway" },
            serviceType = type,
            latencyMs = (3..30).random()
        )
        _ports.update { it + newRoute }
        addLog("ROUTE: Added proxy translation route $local -> $external ($type)", LogType.SUCCESS)
        regenerateToml()
    }

    fun removePort(id: String) {
        _ports.update { current ->
            current.firstOrNull { it.id == id }?.let {
                addLog("ROUTE: Unregistered port mapping ${it.localPort} -> ${it.externalPort}", LogType.WARNING)
            }
            current.filterNot { it.id == id }
        }
        regenerateToml()
    }

    // --- Network Handshake Simulator ---
    fun testPingPort(id: String) {
        viewModelScope.launch {
            val portList = _ports.value
            val target = portList.firstOrNull { it.id == id } ?: return@launch

            if (!target.isOnline) {
                addLog("PING FAIL: connection reset on port :${target.localPort}. Reason: LOCAL_OFFLINE", LogType.ERROR)
                return@launch
            }

            addLog("PING: curl -i -X GET http://localhost:${target.localPort}/healthz", LogType.COMMAND)
            delay(330)

            val successCodes = listOf(200, 204, 301, 302, 401)
            val statusCode = successCodes.random()
            val latency = (5..85).random()
            
            // Random connection details
            addLog("PING: <= HTTP/1.1 $statusCode ${if(statusCode == 200) "OK" else "REDIRECT"}", LogType.SUCCESS)
            addLog("PING: latency: ${latency}ms, size: ${(120..1500).random()} bytes", LogType.INFO)
            addLog("PING: connection status: healthy", LogType.INFO)

            // Update latency on actual route model
            _ports.update { current ->
                current.map {
                    if (it.id == id) it.copy(latencyMs = latency) else it
                }
            }
        }
    }

    // --- Workflows Simulator ---
    fun executeWorkflow(taskId: String) {
        val task = _workflows.value.firstOrNull { it.id == taskId } ?: return
        if (activeRunningTaskName.value != null) {
            addLog("ENGINE ERROR: A terminal operation is already in progress. Wait for it to yield.", LogType.ERROR)
            return
        }

        viewModelScope.launch {
            _activeRunningTaskName.value = task.name
            _workflows.update { current ->
                current.map { if (it.id == taskId) it.copy(status = WorkflowTask.TaskStatus.RUNNING) else it }
            }

            addLog("SHELL: Executing `$ ${task.command}`", LogType.COMMAND)
            delay(500)

            when (taskId) {
                "prune" -> {
                    addLog("PNPM: Checking store package integrity and orphan symlinks...", LogType.INFO)
                    delay(800)
                    addLog("PNPM: Pruning ~/.pnpm-store content-addressable storage...", LogType.INFO)
                    delay(900)
                    _metrics.update { it.copy(memoryUsageMb = maxOf(250f, it.memoryUsageMb - 120f)) }
                    addLog("PNPM: ✔ Cleaned up 342 packages from virtual cache registries.", LogType.SUCCESS)
                    addLog("PNPM: ✔ Reclaimed 452.8 MB of disk space in workspace container.", LogType.SUCCESS)
                }
                "post-merge" -> {
                     addLog("BASH: scripts/post-merge.sh - trigger post git pull install", LogType.INFO)
                     delay(600)
                     addLog("BASH: Checking branch synchronization state... (Up to date)", LogType.INFO)
                     delay(700)
                     addLog("BASH: Rebuilding layout tree and module graphs...", LogType.INFO)
                     delay(800)
                     addLog("BASH: Reloading router nodes and pnpm workers...", LogType.SUCCESS)
                     _ports.update { p -> p.map { it.copy(isOnline = true) } }
                     addLog("BASH: All ports restored and listening.", LogType.SUCCESS)
                }
                "rebuild" -> {
                    addLog("NIX: Rebuilding sandbox configuration with stable-25_05...", LogType.INFO)
                    delay(1000)
                    addLog("NIX: fetching package definitions for nodejs-24 package registry...", LogType.INFO)
                    delay(700)
                    addLog("NIX: compiler binding complete for architecture: arm64-v8a", LogType.INFO)
                    delay(900)
                    addLog("NIX: ✔ System configuration successfully built and synchronized.", LogType.SUCCESS)
                }
                "router-reboot" -> {
                    addLog("PROXY: Terminating active HTTP tunnels...", LogType.WARNING)
                    delay(600)
                    _ports.update { p -> p.map { it.copy(isOnline = false) } }
                    addLog("PROXY: Restarting routing supervisor daemon...", LogType.INFO)
                    delay(1000)
                    _ports.update { p -> p.map { it.copy(isOnline = true) } }
                    addLog("PROXY: ✔ Routing tables updated. All links online.", LogType.SUCCESS)
                }
            }

            addLog("SHELL: Task [${task.name}] finished compiling with exit status: 0", LogType.SUCCESS)

            _workflows.update { current ->
                current.map { if (it.id == taskId) it.copy(status = WorkflowTask.TaskStatus.COMPLETED) else it }
            }
            _activeRunningTaskName.value = null

            // Reset execution status after brief window
            delay(3000)
            _workflows.update { current ->
                current.map { if (it.id == taskId && it.status == WorkflowTask.TaskStatus.COMPLETED) it.copy(status = WorkflowTask.TaskStatus.IDLE) else it }
            }
        }
    }

    // --- Metrics simulation ---
    private fun startMetricsSimulation() {
        metricsJob?.cancel()
        metricsJob = viewModelScope.launch {
            var requestCounter = 3824L
            while (true) {
                delay(1200)
                val onlinePortsCount = _ports.value.count { it.isOnline }
                if (onlinePortsCount == 0) {
                    _metrics.update {
                        it.copy(
                            cpuUsagePercent = (1..3).random().toFloat(),
                            activeConnections = 0
                        )
                    }
                    continue
                }

                // Smooth pseudo-random walk for cpu and memory
                val scaleFactor = onlinePortsCount * 12.5f
                val baseCpu = 5f + scaleFactor
                val targetCpu = (baseCpu + (-4..8).random()).coerceIn(2f, 98f)

                val baseMem = 340f + (onlinePortsCount * 90f)
                val targetMem = (baseMem + (-20..35).random()).coerceIn(120f, 950f)

                val activeConns = (onlinePortsCount * 4) + (-3..7).random().coerceAtLeast(0)
                requestCounter += (1..4).random()

                _metrics.update {
                    SystemMetrics(
                        cpuUsagePercent = targetCpu,
                        memoryUsageMb = targetMem,
                        memoryMaxMb = 1024f,
                        activeConnections = activeConns,
                        totalRequestsServed = requestCounter
                    )
                }

                // Also update individual port speeds
                _ports.update { current ->
                    current.map { port ->
                        if (port.isOnline) {
                            val up = (12..480).random().toFloat() / 10f
                            val down = (45..3800).random().toFloat() / 10f
                            val nextHistory = (port.activityHistory + (up + down)).takeLast(15)
                            port.copy(
                                bandwidthUp = up,
                                bandwidthDown = down,
                                activityHistory = nextHistory
                            )
                        } else {
                            val nextHistory = (port.activityHistory + 0f).takeLast(15)
                            port.copy(
                                bandwidthUp = 0f,
                                bandwidthDown = 0f,
                                activityHistory = nextHistory
                            )
                        }
                    }
                }
            }
        }
    }

    // --- General log background simulation ---
    private fun startActiveBackgroundRouterSimulation() {
        loggerJob?.cancel()
        loggerJob = viewModelScope.launch {
            val endpointUris = listOf(
                "/v1/api/users", "/v1/api/auth/token", "/v1/api/workspace", 
                "/static/bundle.css", "/static/vendor-bundle.js", "/index.html", 
                "/ws/live-reload", "/v1/api/posts/latest", "/favicon.ico"
            )
            while (true) {
                delay((6000..18000).random().toLong())
                val onlinePorts = _ports.value.filter { it.isOnline }
                if (onlinePorts.isNotEmpty() && _activeRunningTaskName.value == null) {
                    val port = onlinePorts.random()
                    val uri = endpointUris.random()
                    val methods = listOf("GET", "GET", "POST", "OPTIONS")
                    val method = methods.random()
                    val status = if ((1..20).random() == 20) 404 else 200

                    addLog("ROUTER: [${port.serviceType}] :${port.localPort} -> :${port.externalPort} | $method $uri - $status", LogType.INFO)
                }
            }
        }
    }

    // --- TOML generator & compiler ---
    private fun regenerateToml() {
        val sb = StringBuilder()
        sb.append("# Generated by DevRouter Workspace Manager\n")
        sb.append("modules = [")
        sb.append(_modules.value.joinToString { "\"$it\"" })
        sb.append("]\n")
        sb.append("stack = \"${_stack.value}\"\n")
        sb.append("expertMode = ${_expertMode.value}\n")
        sb.append("channel = \"${_nixChannel.value}\"\n\n")

        sb.append("[deployment]\n")
        sb.append("target = \"autosubmit.postBuild\"\n")
        sb.append("args = [\"pnpm\", \"store\", \"prune\"]\n\n")

        sb.append("[workflows]\n")
        sb.append("runButton = \"Project\"\n")
        sb.append("postMerge = \"scripts/post-merge.sh\"\n\n")

        sb.append("# Port Mappings\n")
        _ports.value.forEach { port ->
            sb.append("[[ports]]\n")
            sb.append("localPort = ${port.localPort}\n")
            sb.append("externalPort = ${port.externalPort}\n")
            sb.append("label = \"${port.label}\"\n")
            sb.append("serviceType = \"${port.serviceType}\"\n")
            sb.append("isOnline = ${port.isOnline}\n\n")
        }

        _tomlText.value = sb.toString()
    }

    // Try parsing raw TOML text back into the models!
    fun updateFromRawToml(rawText: String) {
        _tomlText.value = rawText
        try {
            val lines = rawText.split("\n")
            val newPorts = mutableListOf<PortRoute>()
            var currentModules = _modules.value
            var currentStack = _stack.value
            var currentNix = _nixChannel.value
            var currentExpert = _expertMode.value

            var isPortBlock = false
            var currentLocal: Int? = null
            var currentExternal: Int? = null
            var currentLabel: String? = null
            var currentType: String? = null
            var currentOnline = true

            fun flushPort() {
                if (currentLocal != null && currentExternal != null) {
                    newPorts.add(
                        PortRoute(
                            localPort = currentLocal!!,
                            externalPort = currentExternal!!,
                            label = currentLabel ?: "Parsed Service",
                            serviceType = currentType ?: "HTTP",
                            isOnline = currentOnline
                        )
                    )
                }
                currentLocal = null
                currentExternal = null
                currentLabel = null
                currentType = null
                currentOnline = true
            }

            for (lineClean in lines) {
                val line = lineClean.trim()
                if (line.isEmpty() || line.startsWith("#")) continue

                if (line == "[[ports]]") {
                    if (isPortBlock) {
                        flushPort()
                    }
                    isPortBlock = true
                    continue
                }

                if (line.contains("=")) {
                    val parts = line.split("=", limit = 2)
                    val key = parts[0].trim()
                    val value = parts[1].trim()

                    if (isPortBlock) {
                        when (key) {
                            "localPort" -> currentLocal = value.toIntOrNull()
                            "externalPort" -> currentExternal = value.toIntOrNull()
                            "label" -> currentLabel = value.removeSurrounding("\"")
                            "serviceType" -> currentType = value.removeSurrounding("\"")
                            "isOnline" -> currentOnline = value.toBoolean()
                        }
                    } else {
                        when (key) {
                            "modules" -> {
                                val cleanVal = value.removeSurrounding("[", "]")
                                if (cleanVal.isNotEmpty()) {
                                    currentModules = cleanVal.split(",").map { it.trim().removeSurrounding("\"") }
                                }
                            }
                            "stack" -> currentStack = value.removeSurrounding("\"")
                            "channel" -> currentNix = value.removeSurrounding("\"")
                            "expertMode" -> currentExpert = value.toBoolean()
                        }
                    }
                }
            }

            if (isPortBlock) {
                flushPort()
            }

            // Standardize validations
            if (newPorts.isNotEmpty()) {
                _ports.value = newPorts
            }
            _modules.value = currentModules
            _stack.value = currentStack
            _nixChannel.value = currentNix
            _expertMode.value = currentExpert

            // Success feedback
            addLog("TOML ENGINE: Config recompiled successfully. Applied ${newPorts.size} ports.", LogType.SUCCESS)
        } catch (e: Exception) {
            // Failure logging but keep state robust
            addLog("TOML PARSE FAIL: inline syntax error. Retaining original configuration.", LogType.ERROR)
        }
    }
}
