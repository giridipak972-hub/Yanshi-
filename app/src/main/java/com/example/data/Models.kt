package com.example.data

import androidx.compose.runtime.Immutable
import java.util.UUID

@Immutable
data class PortRoute(
    val id: String = UUID.randomUUID().toString(),
    val localPort: Int,
    val externalPort: Int,
    val label: String,
    val isOnline: Boolean = true,
    val serviceType: String = "HTTP", // HTTP, WebSocket, TCP, gRPC
    val bandwidthUp: Float = 0f, // KB/s
    val bandwidthDown: Float = 0f, // KB/s
    val latencyMs: Int = 0,
    val activityHistory: List<Float> = List(15) { 0f }
)

enum class LogType {
    INFO, SUCCESS, WARNING, ERROR, COMMAND
}

@Immutable
data class TerminalLog(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val type: LogType = LogType.INFO,
    val timestamp: String = ""
)

@Immutable
data class WorkflowTask(
    val id: String,
    val name: String,
    val command: String,
    val status: TaskStatus = TaskStatus.IDLE,
    val type: String = "Shell" // "Shell", "Nix", "NPM"
) {
    enum class TaskStatus {
        IDLE, RUNNING, COMPLETED, FAILED
    }
}

@Immutable
data class SystemMetrics(
    val cpuUsagePercent: Float = 0f,
    val memoryUsageMb: Float = 0f,
    val memoryMaxMb: Float = 1024f,
    val activeConnections: Int = 0,
    val totalRequestsServed: Long = 0L
)
