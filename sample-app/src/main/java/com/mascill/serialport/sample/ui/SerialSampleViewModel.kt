package com.mascill.serialport.sample.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mascill.serialport.BaudRate
import com.mascill.serialport.DeviceInfo
import com.mascill.serialport.Parity
import com.mascill.serialport.SerialModuleAccess
import com.mascill.serialport.sample.AssistBean
import com.mascill.serialport.sample.AssistFormStore
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.theme.SampleUiTokens
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Buffer size for one-shot UI messages. */
private const val MESSAGE_BUFFER_CAPACITY = 8

/** Maximum digit count accepted by the interval field. */
private const val MAX_INTERVAL_DIGITS = 8

/** Default loop-send delay used when the interval field cannot be parsed. */
private const val DEFAULT_INTERVAL_MS = 500L

/** Smallest loop-send delay after parsing, in milliseconds. */
private const val MIN_INTERVAL_MS = 1L

/** Maximum TX/RX lines kept in the terminal. Older lines are dropped. */
private const val MAX_TERMINAL_LINES = 500

/**
 * Longest time a write may keep the post-TX noise window open, in milliseconds.
 *
 * Covers a slow write of a large payload. [TX_NOISE_SETTLE_MS] replaces this
 * after the write finishes.
 */
private const val TX_NOISE_HOLD_MS = 5_000L

/**
 * Time after a write during which non-text RX is treated as line noise, in
 * milliseconds.
 *
 * `ttysWK2` on the sample device returns a different NUL/control burst after
 * every identical write. Real text replies and TX/RX loopback still appear.
 */
private const val TX_NOISE_SETTLE_MS = 500L

/**
 * Idle gap that closes the current RX line, in milliseconds.
 *
 * On the sample device a burst split across reads pauses about 170 ms, and a
 * continuous receive can deliver the next chunk about 270 ms later. 300 ms
 * joins those pieces and still starts a new line after a longer receive gap.
 * The timer does not look at payload contents.
 */
private const val RX_LINE_IDLE_MS = 300L

/** Sentinel index used when no RX terminal row is open. */
private const val NO_RX_LINE_INDEX = -1

/** Closed post-TX noise window, in elapsed realtime milliseconds. */
private const val NOISE_WINDOW_CLOSED_MS = 0L

/** Size of a payload that contains no bytes. */
private const val EMPTY_PAYLOAD_SIZE = 0

/** Empty payload used before the first write. */
private val EMPTY_PAYLOAD = ByteArray(EMPTY_PAYLOAD_SIZE)

/**
 * Holds serial-sample state for the Compose [com.mascill.serialport.sample.MainActivity].
 *
 * Owns one [SerialModuleAccess] session. Incoming bytes are collected on
 * [viewModelScope] and appended to the terminal while connected. Successful
 * writes are appended as TX lines. Incoming chunks are joined into one RX
 * line until CR/LF or a short idle gap, so a burst is not broken across
 * rows and a later burst starts a new row.
 * Non-text RX that arrives during or just after a write is omitted,
 * because that burst changes even when the TX payload stays the same. Safe
 * to keep across configuration changes; [onCleared] disconnects the port.
 */
class SerialSampleViewModel(application: Application) : AndroidViewModel(application) {

    private val serialAccess = SerialModuleAccess()
    private val deviceInfo = DeviceInfo()
    private val formStore = AssistFormStore(application)

    private val baudRates = BaudRate.entries.map { it.bps }
    private val defaultBaudIndex =
        BaudRate.entries.indexOf(BaudRate.B115200).coerceAtLeast(SampleUiTokens.FIRST_INDEX)
    private var loopSendJob: Job? = null
    private var rxIdleJob: Job? = null
    private val rxPending = ByteArrayOutputStream()
    private var rxLineOpen = false

    /**
     * Index of the open RX row in [SerialSampleUiState.terminalLines].
     *
     * [NO_RX_LINE_INDEX] when no RX row is open. TX rows may be appended after
     * this index, so later RX bytes still update the same frame.
     */
    private var rxLineIndex = NO_RX_LINE_INDEX

    /** Last bytes written by [send] or the loop, used to keep TX/RX loopback visible. */
    private var lastTxPayload: ByteArray = EMPTY_PAYLOAD

    /** [SystemClock.elapsedRealtime] deadline until which non-text RX after TX is ignored. */
    private var ignoreNoisyRxUntilMs: Long = NOISE_WINDOW_CLOSED_MS

    private val _uiState = MutableStateFlow(
        SerialSampleUiState(
            hardwareSerial = application.getString(R.string.hardware_serial_loading),
            baudRates = baudRates,
            selectedBaudIndex = formStore.loadBaudIndex(defaultBaudIndex, baudRates.lastIndex),
        ),
    )

    /** Current screen state. Collect from the Compose UI on the main thread. */
    val uiState: StateFlow<SerialSampleUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(
        extraBufferCapacity = MESSAGE_BUFFER_CAPACITY,
    )

    /** One-shot user messages such as connect or send results. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        restoreForm()
        loadHardwareSerial()
        loadPorts()
        viewModelScope.launch {
            serialAccess.incoming.collect { payload ->
                if (_uiState.value.connected && shouldDisplayRx(payload)) {
                    appendRxChunk(payload)
                }
            }
        }
    }

    /**
     * Reloads the hardware serial number shown in the header card.
     *
     * Safe to call repeatedly. Does not need `READ_PHONE_STATE` unless every other
     * source fails and the library falls back to `Build.getSerial()`.
     */
    fun loadHardwareSerial() {
        _uiState.update {
            it.copy(
                hardwareSerial = getApplication<Application>().getString(R.string.hardware_serial_loading),
                hardwareSerialSource = "",
                serialLoading = true,
                canCopySerial = false,
            )
        }
        viewModelScope.launch {
            val info = deviceInfo.getHardwareSerialNumber(getApplication())
            if (info == null) {
                _uiState.update {
                    it.copy(
                        hardwareSerial = getApplication<Application>().getString(R.string.hardware_serial_empty),
                        hardwareSerialSource = "",
                        serialLoading = false,
                        canCopySerial = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        hardwareSerial = info.value,
                        hardwareSerialSource = getApplication<Application>().getString(
                            R.string.hardware_serial_source,
                            info.source.name,
                        ),
                        serialLoading = false,
                        canCopySerial = true,
                    )
                }
            }
        }
    }

    /**
     * Rescans `/dev/tty*` and restores the last saved port when it is still present.
     *
     * Safe to call while connected; the open session is left unchanged.
     */
    fun loadPorts() {
        _uiState.update { it.copy(portsLoading = true) }
        viewModelScope.launch {
            val ports = serialAccess.getListPort().filter { it.isNotBlank() }.distinct()
            val savedPort = formStore.loadPortName()
            val selected = when {
                savedPort != null && savedPort in ports -> savedPort
                else -> _uiState.value.selectedPort?.takeIf { it in ports }
            }
            _uiState.update {
                it.copy(
                    ports = ports,
                    selectedPort = selected,
                    portsLoading = false,
                )
            }
        }
    }

    /**
     * Enables or disables dock mode.
     *
     * When enabled, looks up the USB dock `ttyUSB*` node and emits a message with
     * the result. Does not connect by itself.
     *
     * @param enabled `true` to prefer the dock port on the next connect
     */
    fun setDockMode(enabled: Boolean) {
        _uiState.update { it.copy(dockMode = enabled) }
        emitMessage(if (enabled) "Fitur diaktifkan" else "Fitur dinonaktifkan")
        if (enabled) {
            viewModelScope.launch {
                val tty = serialAccess.getSerialDeviceTtyUSB()
                emitMessage(tty ?: "Dock ttyUSB tidak ditemukan")
            }
        }
    }

    /**
     * Selects a detected port and persists the choice.
     *
     * @param portName device node name without the `/dev/` prefix
     */
    fun selectPort(portName: String) {
        _uiState.update { it.copy(selectedPort = portName) }
        formStore.savePortName(portName)
    }

    /**
     * Updates the optional typed port name.
     *
     * A non-blank value is used instead of [SerialSampleUiState.selectedPort] on connect,
     * unless dock mode is on.
     *
     * @param value raw field text
     */
    fun updateManualPort(value: String) {
        _uiState.update { it.copy(manualPort = value) }
    }

    /**
     * Selects a baud rate by index and persists it.
     *
     * @param index index into [SerialSampleUiState.baudRates]
     */
    fun selectBaudIndex(index: Int) {
        val clamped = index.coerceIn(SampleUiTokens.FIRST_INDEX, baudRates.lastIndex)
        _uiState.update { it.copy(selectedBaudIndex = clamped) }
        formStore.saveBaudIndex(clamped)
    }

    /**
     * Updates the outgoing payload text.
     *
     * @param value text that [send] will write as UTF-8
     */
    fun updateSendText(value: String) {
        _uiState.update { it.copy(sendText = value) }
    }

    /**
     * Updates the persisted interval field.
     *
     * Used as the delay between writes while [SerialSampleUiState.loopSendEnabled]
     * is `true`. A running loop picks up the new value on the next wait.
     *
     * @param value interval text, in milliseconds
     */
    fun updateSendInterval(value: String) {
        _uiState.update {
            it.copy(
                sendIntervalMs = value.filter { ch -> ch.isDigit() }
                    .take(MAX_INTERVAL_DIGITS),
            )
        }
    }

    /**
     * Turns repeated send on or off.
     *
     * Turning it off stops a running loop. Turning it on does not start sending
     * until [send] is tapped.
     *
     * @param enabled `true` to make [send] repeat at [SerialSampleUiState.sendIntervalMs]
     */
    fun setLoopSendEnabled(enabled: Boolean) {
        if (!enabled) {
            stopLoopSend()
        }
        _uiState.update { it.copy(loopSendEnabled = enabled) }
    }

    /** Clears the terminal and the send field. Stops a running loop first. */
    fun clearIo() {
        stopLoopSend()
        resetRxLine()
        _uiState.update { it.copy(terminalLines = emptyList(), sendText = "") }
    }

    /**
     * Opens the chosen port at the selected baud rate with [Parity.NONE].
     *
     * Port priority matches the XML screen: dock `ttyUSB*`, then manual name, then
     * the selected list item. Emits a message on success or failure.
     */
    fun connect() {
        val state = _uiState.value
        val manualInput = state.manualPort.trim()
        if (!state.dockMode && manualInput.isEmpty() && state.selectedPort.isNullOrBlank()) {
            emitMessage("Pilih port terlebih dahulu")
            return
        }
        viewModelScope.launch {
            val selectedName: String? = when {
                state.dockMode -> serialAccess.getSerialDeviceTtyUSB()
                manualInput.isNotEmpty() -> manualInput
                else -> state.selectedPort
            }
            if (selectedName.isNullOrBlank()) {
                emitMessage("Port tidak ditemukan")
                return@launch
            }
            val baud = BaudRate.entries.getOrElse(state.selectedBaudIndex) { _ -> BaudRate.B115200 }
            serialAccess.connect(selectedName, baud, Parity.NONE)
                .onSuccess { _ ->
                    _uiState.update {
                        it.copy(connected = true, connectedPort = selectedName)
                    }
                    emitMessage("Terhubung ke $selectedName @ ${baud.bps}")
                }
                .onFailure {
                    _uiState.update { it.copy(connected = false, connectedPort = null) }
                    emitMessage(it.message ?: "Gagal terhubung")
                }
        }
    }

    /**
     * Closes the open port if any.
     *
     * Safe to call when already disconnected. Does not block.
     */
    fun disconnect() {
        stopLoopSend()
        serialAccess.disconnect()
        ignoreNoisyRxUntilMs = NOISE_WINDOW_CLOSED_MS
        resetRxLine()
        _uiState.update { it.copy(connected = false, connectedPort = null) }
    }

    /**
     * Sends [SerialSampleUiState.sendText] once, or starts/stops repeated send.
     *
     * When [SerialSampleUiState.loopSendEnabled] is `false`, writes once.
     * When it is `true`, the first tap starts a loop that writes, then waits
     * [SerialSampleUiState.sendIntervalMs]; the next tap stops the loop.
     * Does nothing when [SerialSampleUiState.sendText] is empty, except stopping
     * a loop that is already running.
     * Emits a message when the port is closed or a write fails.
     */
    fun send() {
        if (!serialAccess.isConnected) {
            emitMessage("Port belum terhubung")
            return
        }
        if (_uiState.value.loopSendEnabled) {
            if (_uiState.value.loopSending) {
                stopLoopSend()
                emitMessage("Kirim berulang dihentikan")
            } else if (_uiState.value.canSend) {
                startLoopSend()
            }
            return
        }
        val data = _uiState.value.sendText
        if (data.isEmpty()) {
            return
        }
        viewModelScope.launch {
            val payload = data.toByteArray(Charsets.UTF_8)
            beginTxNoiseWindow(payload)
            serialAccess.sendDataText(data)
                .onSuccess {
                    finishTxNoiseWindow()
                    appendTerminal(TerminalDirection.TX, payload)
                    emitMessage("Kirim berhasil")
                }
                .onFailure {
                    finishTxNoiseWindow()
                    emitMessage(it.message ?: "Kirim gagal")
                }
        }
    }

    /**
     * Stops a running repeated-send loop.
     *
     * Safe to call when no loop is active. Does not disconnect the port.
     */
    fun stopLoopSend() {
        loopSendJob?.cancel()
        loopSendJob = null
        if (_uiState.value.loopSending) {
            _uiState.update { it.copy(loopSending = false) }
        }
    }

    /**
     * Persists the send form.
     *
     * Call from the Activity `onPause` so the XML and Compose screens share the same
     * stored payload.
     */
    fun persistForm() {
        val state = _uiState.value
        val data = formStore.loadAssistData()
        data.sTimeA = state.sendIntervalMs
        data.isTxt = true
        data.sendTxtA = state.sendText
        formStore.saveAssistData(data)
    }

    override fun onCleared() {
        stopLoopSend()
        persistForm()
        resetRxLine()
        serialAccess.disconnect()
        super.onCleared()
    }

    /**
     * Starts writing [SerialSampleUiState.sendText] until [stopLoopSend] or a failure.
     *
     * The first write happens immediately. Later writes wait [resolveIntervalMs].
     */
    private fun startLoopSend() {
        if (loopSendJob?.isActive == true) return
        loopSendJob = viewModelScope.launch {
            _uiState.update { it.copy(loopSending = true) }
            emitMessage("Kirim berulang dimulai")
            try {
                while (isActive && serialAccess.isConnected) {
                    val text = _uiState.value.sendText
                    val payload = text.toByteArray(Charsets.UTF_8)
                    beginTxNoiseWindow(payload)
                    val result = serialAccess.sendDataText(text)
                    finishTxNoiseWindow()
                    if (result.isFailure) {
                        emitMessage(result.exceptionOrNull()?.message ?: "Kirim gagal")
                        break
                    }
                    appendTerminal(TerminalDirection.TX, payload)
                    delay(resolveIntervalMs())
                }
            } finally {
                loopSendJob = null
                _uiState.update { it.copy(loopSending = false) }
            }
        }
    }

    /**
     * Parses [SerialSampleUiState.sendIntervalMs] for the loop wait.
     *
     * Blank or invalid text falls back to 500 ms. Zero is raised to 1 ms so the
     * loop cannot spin without delay.
     *
     * @return delay in milliseconds, at least 1
     */
    private fun resolveIntervalMs(): Long {
        val parsed = _uiState.value.sendIntervalMs.toLongOrNull()
        return when {
            parsed == null -> DEFAULT_INTERVAL_MS
            parsed < MIN_INTERVAL_MS -> MIN_INTERVAL_MS
            else -> parsed
        }
    }

    private fun restoreForm() {
        val data: AssistBean = formStore.loadAssistData()
        _uiState.update {
            it.copy(
                sendText = data.getSendA(),
                sendIntervalMs = data.sTimeA.ifBlank { SampleUiTokens.DEFAULT_INTERVAL_TEXT },
            )
        }
    }

    /**
     * Opens the post-TX window that hides unstable non-text RX.
     *
     * Call immediately before the write so noise that arrives during TX is
     * already covered.
     *
     * @param payload bytes about to be written
     */
    private fun beginTxNoiseWindow(payload: ByteArray) {
        lastTxPayload = payload
        ignoreNoisyRxUntilMs = SystemClock.elapsedRealtime() + TX_NOISE_HOLD_MS
    }

    /**
     * Shortens the post-TX noise window after the write finishes.
     *
     * Safe to call after both success and failure.
     */
    private fun finishTxNoiseWindow() {
        ignoreNoisyRxUntilMs = SystemClock.elapsedRealtime() + TX_NOISE_SETTLE_MS
    }

    /**
     * Returns whether [payload] should appear as an RX line.
     *
     * Outside the post-TX window every chunk is shown. Inside the window, TX/RX
     * loopback and printable text are kept, and changing control-byte bursts
     * are dropped.
     *
     * @param payload bytes read from the open port
     * @return `true` when the terminal should append an RX line
     */
    private fun shouldDisplayRx(payload: ByteArray): Boolean {
        if (SystemClock.elapsedRealtime() > ignoreNoisyRxUntilMs) return true
        if (payload.contentEquals(lastTxPayload)) return true
        return isPrintableSerialPayload(payload)
    }

    /**
     * Adds [payload] to the open RX line and restarts the idle close timer.
     *
     * CR/LF ends a line immediately. Bytes after the last break stay on the
     * open line until more data arrives or [RX_LINE_IDLE_MS] elapses.
     *
     * @param payload bytes read from the open port
     */
    private fun appendRxChunk(payload: ByteArray) {
        rxPending.write(payload)
        val split = splitSerialPayloadLines(rxPending.toByteArray())
        split.completeLines.forEach { line ->
            publishRxLine(line, closeAfter = true)
        }
        rxPending.reset()
        if (split.remainder.isNotEmpty()) {
            rxPending.write(split.remainder)
            publishRxLine(split.remainder, closeAfter = false)
            rxIdleJob?.cancel()
            rxIdleJob = viewModelScope.launch {
                delay(RX_LINE_IDLE_MS)
                closeRxLine()
            }
        } else {
            closeRxLine()
        }
    }

    /**
     * Shows [payload] on the current RX line, or starts a new RX line.
     *
     * The open RX row is updated by [rxLineIndex], so a TX row written while
     * the frame is still arriving does not split that frame.
     *
     * @param payload bytes that belong to this RX line
     * @param closeAfter `true` when the line is complete
     */
    private fun publishRxLine(payload: ByteArray, closeAfter: Boolean) {
        val text = formatSerialPayload(payload)
        _uiState.update { state ->
            val lines = state.terminalLines.toMutableList()
            val openIndex = rxLineIndex
            if (rxLineOpen && openIndex in lines.indices &&
                lines[openIndex].direction == TerminalDirection.RX
            ) {
                lines[openIndex] = TerminalLine(TerminalDirection.RX, text)
            } else {
                lines += TerminalLine(TerminalDirection.RX, text)
                rxLineIndex = lines.lastIndex
            }
            val trimmed = trimTerminalLines(lines)
            state.copy(terminalLines = trimmed)
        }
        rxLineOpen = !closeAfter
        if (closeAfter) {
            rxLineIndex = NO_RX_LINE_INDEX
        }
    }

    /**
     * Marks the current RX line complete so the next chunk starts a new row.
     *
     * Safe to call when no RX line is open.
     */
    private fun closeRxLine() {
        rxIdleJob?.cancel()
        rxIdleJob = null
        rxPending.reset()
        rxLineOpen = false
        rxLineIndex = NO_RX_LINE_INDEX
    }

    /**
     * Drops any unfinished RX line state without writing it to the terminal.
     *
     * Used by [clearIo], [disconnect], and [onCleared].
     */
    private fun resetRxLine() {
        closeRxLine()
    }

    /**
     * Appends one formatted TX or RX line and drops the oldest lines past the cap.
     *
     * @param direction whether [payload] was written or read
     * @param payload raw serial bytes
     */
    private fun appendTerminal(direction: TerminalDirection, payload: ByteArray) {
        val line = TerminalLine(direction, formatSerialPayload(payload))
        _uiState.update { state ->
            state.copy(terminalLines = trimTerminalLines(state.terminalLines + line))
        }
    }

    /**
     * Keeps the newest [MAX_TERMINAL_LINES] rows and shifts [rxLineIndex] when
     * older rows are dropped.
     *
     * @param lines terminal rows after an append or RX update
     * @return the capped row list
     */
    private fun trimTerminalLines(lines: List<TerminalLine>): List<TerminalLine> {
        if (lines.size <= MAX_TERMINAL_LINES) return lines
        val dropped = lines.size - MAX_TERMINAL_LINES
        if (rxLineIndex > NO_RX_LINE_INDEX) {
            rxLineIndex -= dropped
            if (rxLineIndex <= NO_RX_LINE_INDEX) {
                rxLineOpen = false
                rxLineIndex = NO_RX_LINE_INDEX
            }
        }
        return lines.takeLast(MAX_TERMINAL_LINES)
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }
}
