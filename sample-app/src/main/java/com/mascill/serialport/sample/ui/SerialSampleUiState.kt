package com.mascill.serialport.sample.ui

import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/**
 * Immutable snapshot of the Compose serial sample screen.
 *
 * @property hardwareSerial device serial text, or a loading/empty placeholder
 * @property hardwareSerialSource source label such as `RO_SERIALNO`, or empty
 * @property serialLoading `true` while [com.mascill.serialport.DeviceInfo] is reading
 * @property canCopySerial `true` when [hardwareSerial] is a real value
 * @property ports detected `/dev/tty*` names, without a placeholder row
 * @property selectedPort currently chosen port, or `null` if none
 * @property portsLoading `true` while the port list is being scanned
 * @property baudRates supported speeds in bits per second
 * @property selectedBaudIndex index into [baudRates]
 * @property manualPort optional typed port name; wins over [selectedPort] when not blank
 * @property dockMode `true` when connect should use the USB dock `ttyUSB*` node
 * @property connected `true` after a successful serial connect
 * @property connectedPort port name of the open session, or `null`
 * @property terminalLines sent and received payloads shown in the terminal
 * @property sendText payload typed by the user
 * @property sendIntervalMs delay between repeated writes, in milliseconds
 * @property loopSendEnabled `true` when Send repeats until stopped
 * @property loopSending `true` while a repeated-send loop is running
 * @property canSend `true` when the port is open and [sendText] is not empty
 */
data class SerialSampleUiState(
    val hardwareSerial: String = "",
    val hardwareSerialSource: String = "",
    val serialLoading: Boolean = true,
    val canCopySerial: Boolean = false,
    val ports: List<String> = emptyList(),
    val selectedPort: String? = null,
    val portsLoading: Boolean = true,
    val baudRates: List<Int> = emptyList(),
    val selectedBaudIndex: Int = SampleUiTokens.FIRST_INDEX,
    val manualPort: String = "",
    val dockMode: Boolean = false,
    val connected: Boolean = false,
    val connectedPort: String? = null,
    val terminalLines: List<TerminalLine> = emptyList(),
    val sendText: String = "",
    val sendIntervalMs: String = SampleUiTokens.DEFAULT_INTERVAL_TEXT,
    val loopSendEnabled: Boolean = false,
    val loopSending: Boolean = false,
) {
    /**
     * `true` when Send may write [sendText].
     *
     * Requires an open session and a non-empty payload. A running loop still
     * uses Stop, which does not depend on this flag.
     */
    val canSend: Boolean
        get() = connected && sendText.isNotEmpty()
}
