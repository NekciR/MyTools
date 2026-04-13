package com.rickendy.mytools.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

enum class ConnectionState {
    DISCONNECTED, CONNECTING, CONNECTED
}

data class LogItem(
    val time: String,
    val message: String,
    val json: String? = null
)

@Composable
fun SocketTesterScreen() {
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf("") }
    var socket by remember { mutableStateOf<Socket?>(null) }
    var connectionState by remember { mutableStateOf(ConnectionState.DISCONNECTED) }
    var timeoutJob by remember { mutableStateOf<Job?>(null) }

    var subscribeEvent by remember { mutableStateOf("") }
    var joinedRoom by remember { mutableStateOf<String?>(null) }

    var newListener by remember { mutableStateOf("") }
    var listeners by remember { mutableStateOf(listOf<String>()) }

    var logs by remember { mutableStateOf(listOf<LogItem>()) }
    var showRoomSection by remember { mutableStateOf(true) }

    val listState = rememberLazyListState()

    fun formatJson(input: String): String {
        return try {
            JSONObject(input).toString(2)
        } catch (_: Exception) {
            try {
                JSONArray(input).toString(2)
            } catch (_: Exception) {
                input
            }
        }
    }

    fun addLog(msg: String, rawJson: String? = null) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            .format(Date())

        val formatted = rawJson?.let { formatJson(it) }

        logs = (logs + LogItem(time, msg, formatted)).takeLast(300)
    }

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    fun connect() {
        try {
            when (connectionState) {

                ConnectionState.CONNECTED -> {
                    timeoutJob?.cancel()
                    socket?.off()
                    socket?.disconnect()
                    socket = null
                    connectionState = ConnectionState.DISCONNECTED
                    listeners = emptyList()
                    joinedRoom = null
                    addLog("Disconnected")
                }

                ConnectionState.DISCONNECTED -> {
                    connectionState = ConnectionState.CONNECTING
                    addLog("Connecting...")

                    val newSocket = IO.socket(url)

                    timeoutJob?.cancel()
                    timeoutJob = scope.launch {
                        delay(15_000)
                        if (connectionState == ConnectionState.CONNECTING) {
                            socket?.disconnect()
                            socket = null
                            connectionState = ConnectionState.DISCONNECTED
                            addLog("Connection timeout (15s)")
                        }
                    }

                    newSocket.on(Socket.EVENT_CONNECT) {
                        scope.launch {
                            timeoutJob?.cancel()
                            connectionState = ConnectionState.CONNECTED
                            addLog("Connected")
                        }
                    }

                    newSocket.on(Socket.EVENT_DISCONNECT) {
                        scope.launch {
                            timeoutJob?.cancel()
                            connectionState = ConnectionState.DISCONNECTED
                            addLog("Disconnected")
                        }
                    }

                    newSocket.on(Socket.EVENT_CONNECT_ERROR) { args ->
                        scope.launch {
                            timeoutJob?.cancel()
                            connectionState = ConnectionState.DISCONNECTED
                            addLog("Error", args.joinToString())
                        }
                    }

                    newSocket.connect()
                    socket = newSocket
                }

                ConnectionState.CONNECTING -> {}
            }
        } catch (e: Exception) {
            timeoutJob?.cancel()
            connectionState = ConnectionState.DISCONNECTED
            addLog("Error: ${e.message}")
        }
    }

    fun addListener(event: String) {
        socket?.off(event)

        socket?.on(event) { args ->
            val raw = args.firstOrNull()?.toString() ?: ""
            scope.launch {
                addLog("[$event]", raw)
            }
        }

        listeners = listeners + event
        addLog("Listening: $event")
    }

    fun removeListener(event: String) {
        socket?.off(event)
        listeners = listeners - event
        addLog("Stopped: $event")
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {

        val isLandscape = maxWidth > maxHeight

        val controls: @Composable () -> Unit = {
            Controls(
                url, { url = it },
                connectionState, { connect() },
                subscribeEvent, { subscribeEvent = it },
                {
                    socket?.emit(subscribeEvent)
                    joinedRoom = subscribeEvent
                    addLog("Joined via: $subscribeEvent")
                },
                joinedRoom,
                newListener, { newListener = it },
                {
                    if (newListener.isNotBlank()) {
                        addListener(newListener.trim())
                        newListener = ""
                    }
                },
                listeners,
                { removeListener(it) },
                showRoomSection,
                { showRoomSection = !showRoomSection }
            )
        }

        val logsUI: @Composable () -> Unit = {
            Logs(logs, listState) { logs = emptyList() }
        }

        if (isLandscape) {
            Row {
                Box(Modifier.weight(1f).padding(16.dp)) { controls() }
                Box(Modifier.weight(1.5f).padding(16.dp)) { logsUI() }
            }
        } else {
            Column(Modifier.padding(16.dp)) {
                controls()
                Spacer(Modifier.height(16.dp))
                logsUI()
            }
        }
    }
}

@Composable
fun Controls(
    url: String,
    onUrlChange: (String) -> Unit,
    state: ConnectionState,
    onConnect: () -> Unit,
    subscribeEvent: String,
    onSubscribeChange: (String) -> Unit,
    onJoin: () -> Unit,
    joinedRoom: String?,
    newListener: String,
    onNewListenerChange: (String) -> Unit,
    onAddListener: () -> Unit,
    listeners: List<String>,
    onRemoveListener: (String) -> Unit,
    show: Boolean,
    onToggle: () -> Unit
) {
    val isConnected = state == ConnectionState.CONNECTED
    val isConnecting = state == ConnectionState.CONNECTING

    Column {

        Row(verticalAlignment = Alignment.CenterVertically) {
            val color = when (state) {
                ConnectionState.CONNECTED -> Color.Green
                ConnectionState.CONNECTING -> Color.Yellow
                else -> Color.Red
            }

            Box(Modifier.size(10.dp).background(color))
            Spacer(Modifier.width(8.dp))
            Text(state.name)

            if (isConnecting) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Socket URL") },
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(8.dp))

            IconButton(onClick = { showScanner = true }) {
                Text("QR")
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onConnect,
            enabled = !isConnecting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when (state) {
                    ConnectionState.CONNECTED -> "Disconnect"
                    ConnectionState.CONNECTING -> "Connecting..."
                    else -> "Connect"
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth().clickable { onToggle() }) {
            Text("Room & Listener", Modifier.weight(1f))
            Text(if (show) "Hide" else "Show")
        }

        if (show) {
            Spacer(Modifier.height(8.dp))

            Card {
                Column(Modifier.padding(12.dp)) {

                    OutlinedTextField(
                        value = subscribeEvent,
                        onValueChange = onSubscribeChange,
                        label = { Text("Subscribe Event") },
                        enabled = isConnected,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = onJoin,
                        enabled = isConnected,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Join Room")
                    }

                    if (joinedRoom != null) {
                        Text("Joined: $joinedRoom")
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = newListener,
                        onValueChange = onNewListenerChange,
                        label = { Text("Add Listener") },
                        enabled = isConnected,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = onAddListener,
                        enabled = isConnected,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Listener")
                    }

                    listeners.forEach {
                        Row(Modifier.fillMaxWidth()) {
                            Text(it, Modifier.weight(1f))
                            TextButton(onClick = { onRemoveListener(it) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Logs(
    logs: List<LogItem>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onClear: () -> Unit
) {
    val clipboard = LocalClipboardManager.current

    Column {

        Row {
            Text("Logs", Modifier.weight(1f))
            TextButton(onClick = onClear) { Text("Clear") }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            items(logs) { log ->

                Column(Modifier.padding(bottom = 8.dp)) {

                    Text("[${log.time}] ${log.message}")

                    log.json?.let {
                        Spacer(Modifier.height(4.dp))

                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFEEEEEE))
                                .padding(8.dp)
                        ) {
                            Column {
                                Text(it, style = MaterialTheme.typography.bodySmall)

                                Spacer(Modifier.height(4.dp))

                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(it))
                                }) {
                                    Text("Copy")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}