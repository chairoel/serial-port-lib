package com.mascill.serialport.access

import android.util.Log
import com.mascill.serialport.constant.SerialAccess
import com.mascill.serialport.helper.DataFormatUtils
import com.mascill.serialport.helper.SerialHelper
import com.mascill.serialport.helper.ShellUtils.execCommand
import java.io.IOException
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Public entry point for serial-port access.
 *
 * One instance holds at most one session opened through the [connect] overload that takes
 * an `onData` callback. Port listing helpers such as [getListPort] run shell commands and
 * block; call them off the main thread.
 */
class SerialModuleAccess {

    companion object {
        private const val TAG = "SerialModuleAccess"
    }

    /** Active session opened by [connect] with an `onData` callback, or `null` when disconnected. */
    @Volatile
    private var session: CallbackSerialHelper? = null

    /** Serializes open and close of [session]. Never held while invoking consumer code. */
    private val sessionLock = Any()

    /** Separate from [sessionLock] so [disconnect] does not wait on a stuck write. */
    private val writeLock = Any()

    /**
     * `true` when a port opened by [connect] with an `onData` callback is still open.
     *
     * Reflects only the session API. A port opened through [connect] with a [SerialHelper]
     * is not tracked here.
     */
    val isConnected: Boolean get() = session?.isOpen == true

    /**
     * Opens `/dev/<portName>` as 8N1 and keeps the port until [disconnect].
     *
     * [onData] is invoked on the read thread, not the main thread. [result] is invoked
     * synchronously on the calling thread, after the session lock is released.
     *
     * Safe to call from multiple threads. A second call while the port is open fails
     * without closing the existing session.
     *
     * @param portName device node name without the `/dev/` prefix
     * @param baudRate serial speed in bits per second
     * @param onData receives each payload with the port-index byte removed
     * @param result called with `true` and `"Connected"` on success, or `false` and an error message
     */
    fun connect(
        portName: String,
        baudRate: Int,
        onData: (ByteArray) -> Unit,
        result: (Boolean, String) -> Unit
    ) {
        val (ok, msg) = synchronized(sessionLock) { openSession(portName, baudRate, onData) }
        result(ok, msg)
    }

    /**
     * Opens a session and stores it in [session] on success.
     *
     * Must be called while holding [sessionLock]. Does not invoke consumer callbacks.
     *
     * @param portName device node name without the `/dev/` prefix
     * @param baudRate serial speed in bits per second
     * @param onData receives each payload with the port-index byte removed
     * @return `true` and a status message on success, or `false` and an error message
     */
    private fun openSession(
        portName: String,
        baudRate: Int,
        onData: (ByteArray) -> Unit
    ): Pair<Boolean, String> {
        if (isConnected) {
            return false to "Port is already open. Call disconnect() first."
        }

        val helper = CallbackSerialHelper(onData)
        var outcome = false to "Connection failed"
        connect(helper, portName, baudRate) { ok, msg -> outcome = ok to msg }

        if (outcome.first) session = helper
        return outcome
    }

    /**
     * Writes raw bytes to the port opened by [connect] with an `onData` callback.
     *
     * Blocking. Concurrent calls are serialized so payloads do not interleave.
     * [result] is invoked on the calling thread.
     *
     * @param data bytes to write
     * @param result called with `true` on success, or `false` if the port is closed or write/flush fails
     */
    fun sendDataBytes(data: ByteArray, result: (Boolean, String) -> Unit) {
        val helper = session
        if (helper == null || !helper.isOpen) {
            result(false, "Port tidak tersedia atau belum terbuka")
            return
        }

        val error = try {
            synchronized(writeLock) { helper.writeBytes(data) }
            null
        } catch (e: IOException) {
            e
        }

        // Invoke result() outside the try so a consumer exception is not swallowed here.
        if (error == null) {
            result(true, "SendData Successfully")
        } else {
            result(false, "SendData Failed  ${error.message}")
        }
    }

    /**
     * Closes the session port.
     *
     * Safe to call repeatedly, including when no port is open. Safe to call from multiple threads.
     */
    fun disconnect() {
        synchronized(sessionLock) {
            session?.close()
            session = null
        }
    }

    /**
     * Opens `/dev/<portName>` as 8N1 on a caller-owned [SerialHelper].
     *
     * Blocking. [result] is invoked synchronously on the calling thread.
     * Prefer the [connect] overload that takes an `onData` callback for new consumers.
     *
     * @param serialControl helper that will own the port; must not already be open
     * @param portName device node name without the `/dev/` prefix
     * @param baudRate serial speed in bits per second
     * @param result called with `true` and `"Connected"` on success, or `false` and an error message
     */
    fun connect(
        serialControl: SerialHelper,
        portName: String,
        baudRate: Int,
        result: (Boolean, String) -> Unit
    ) {
        try {
            if (serialControl.isOpen) {
                result(false, "Port is already open. Call close() first.")
                return
            }

            val port = "/dev/$portName"
            serialControl.setPort(port)
            serialControl.setBaudRate(baudRate)
            serialControl.setParity(0)
            serialControl.open()
            result(true, "Connected") // isConnected
        } catch (e: Exception) {
            val errorMessage = "Connection failed: ${e.toString()}"
            result(false, errorMessage)
        }
    }

    /**
     * Writes [data] as UTF-8 text to a caller-owned [SerialHelper].
     *
     * Blocking. [result] is invoked synchronously on the calling thread.
     * Prefer [sendDataBytes] for binary payloads.
     *
     * @param serialControl helper that owns an open port
     * @param data text to write
     * @param result called with `true` on success, or `false` if the port is closed or the write fails
     */
    fun sendDataSerial(
        serialControl: SerialHelper,
        data: String,
        result: (Boolean, String) -> Unit
    ) {
        try {
            val t: CharSequence = data
            val text = CharArray(t.length)
            for (i in 0..<t.length) {
                text[i] = t[i]
            }
            sendPortData(serialControl, text)
            result(true, "SendData Successfully")
        } catch (e: Exception) {
            val errorMessage = "SendData Failed  ${e.message}"
            result(false, errorMessage)
        }
    }

    /**
     * Writes [sOut] as UTF-8 text to [comPort].
     *
     * @param comPort helper that should own an open port
     * @param sOut text to write
     * @throws Exception if [comPort] is null or not open, or if the write fails
     */
    private fun sendPortData(comPort: SerialHelper?, sOut: CharArray) {
        if (comPort != null && comPort.isOpen) {
            comPort.writeBytes(DataFormatUtils.getBytes(sOut))
        } else {
            throw Exception("Port tidak tersedia atau belum terbuka")
        }
    }

    /**
     * Lists `/dev/tty*` device node names.
     *
     * Blocking: runs a shell command. Call off the main thread.
     * Returns `["unknown"]` when the command fails or no port is found.
     *
     * @return detected port names without the `/dev/` prefix, or `["unknown"]`
     */
    fun getListPort(): MutableList<String?> {
        val commandResult = execCommand(SerialAccess.LIST_PORT_COMMAND_EXEC, false)
        val pattern: Pattern = Pattern.compile(SerialAccess.LIST_PORT_PATTERN)
        val detectedPorts: MutableList<String?> = ArrayList()

        if (commandResult.result == 0) {
            val commandOutput = commandResult.successMsg

            Log.d(TAG, "getListPort commandOutput: $commandOutput")
            // CommandResult is not a data class, so print the remaining fields explicitly
            // (successMsg is already logged on the line above).
            Log.d(
                TAG,
                "getListPort commandResult: result=${commandResult.result}, errorMsg=${commandResult.errorMsg}"
            )

            if (commandOutput == null) {
                return mutableListOf("unknown")
            }

            val matcher: Matcher = pattern.matcher(commandOutput)

            while (matcher.find()) {
                val ttyDeviceName = matcher.group(1)
                detectedPorts.add(ttyDeviceName)
            }
        }

        return if (detectedPorts.isEmpty()) mutableListOf("unknown") else detectedPorts
    }

    /**
     * Finds the `ttyUSB*` node attached to the known USB dock path.
     *
     * Blocking: runs a shell command. Call off the main thread.
     * The USB path is board-specific; see [SerialAccess.USB_DEVICE_PATH].
     *
     * @return the `ttyUSB*` name, or `"unknown"` if none is found
     */
    fun getSerialDeviceTtyUSB(): String {
        val result = execCommand(SerialAccess.LIST_TTY_COMMAND, false)
        if (result.result != 0 || result.successMsg == null) {
            return "unknown"
        }

        val lines =
            result.successMsg!!.split("\n".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        val ttyUSBPattern = Pattern.compile(SerialAccess.TTY_USB_PATTERN)

        for (line in lines) {
            if (!line.contains(SerialAccess.USB_DEVICE_PATH)) {
                continue
            }

            val matcher = ttyUSBPattern.matcher(line)
            if (matcher.find()) {
                return matcher.group()
            }
        }

        return "unknown"
    }
}
