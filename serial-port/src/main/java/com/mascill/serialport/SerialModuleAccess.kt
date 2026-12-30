package com.mascill.serialport

import com.mascill.serialport.internal.DefaultSerialModuleAccess
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow

/**
 * Public entry point for serial-port communication.
 *
 * One instance holds at most one open port. Create it with [SerialModuleAccess].
 */
interface SerialModuleAccess {
    /** `true` after a successful [connect] and before [disconnect]. */
    val isConnected: Boolean

    /**
     * Received payloads, without the internal port-index byte.
     *
     * Collect from one coroutine at a time. A second collector splits the stream.
     * Bytes are copied before they are offered. The buffer holds 256 chunks and drops
     * the oldest chunk when full. A successful [connect] clears leftover chunks.
     *
     * Reply bytes consumed by [sendAndReceive] are not emitted here.
     */
    val incoming: Flow<ByteArray>

    /**
     * Opens `/dev/<portName>` with 8 data bits, 1 stop bit, and [parity].
     *
     * Suspends while the native open runs on [kotlinx.coroutines.Dispatchers.IO].
     * Cancelling the coroutine does not abort a native open already in progress.
     * If the port opens after cancellation, the implementation closes it again.
     *
     * Safe to call from multiple threads. A second call while the port is open fails
     * and leaves the existing session open. After [disconnect], suspends until the
     * previous port has been closed.
     *
     * @param portName device node name without the `/dev/` prefix
     * @param baudRate serial speed
     * @param parity parity bit mode; default [Parity.NONE]
     * @return success when the port is open
     */
    suspend fun connect(
        portName: String,
        baudRate: BaudRate,
        parity: Parity = Parity.NONE,
    ): Result<Unit>

    /**
     * Writes [data] to the open port.
     *
     * Suspends on [kotlinx.coroutines.Dispatchers.IO]. Concurrent writes are serialized.
     * Cancelling the coroutine does not abort a native write already in progress.
     *
     * @param data bytes to write
     * @return success when write and flush succeed
     */
    suspend fun sendDataBytes(data: ByteArray): Result<Unit>

    /**
     * Writes [text] as UTF-8, with no extra CR or LF.
     *
     * Same threading and cancellation rules as [sendDataBytes].
     *
     * @param text text to encode and write
     * @return success when write and flush succeed
     */
    suspend fun sendDataText(text: String): Result<Unit>

    /**
     * Writes [data] and waits for a reply.
     *
     * Only one send or [sendAndReceive] runs at a time; later calls wait.
     * Reply bytes go to this call, not to [incoming].
     *
     * [timeout] limits how long to wait for reply bytes after the write finishes.
     * It does not abort a native write already in progress. [idleTimeout] ends the
     * wait when no new byte arrives after [hasFrameStart] is true.
     *
     * If any reply byte arrived, the collected bytes are returned even when
     * [isComplete] is still false. If no byte arrived, the result is a failure.
     * [disconnect] ends the wait immediately and returns a failure.
     *
     * @param data bytes to write
     * @param timeout total wait for reply bytes after the write
     * @param idleTimeout quiet period that ends collection after a frame has started
     * @param hasFrameStart `true` when the bytes so far already contain a frame start
     * @param isComplete `true` when the bytes so far are one complete frame
     * @return collected reply bytes, or a failure on write error, timeout with no data,
     * [disconnect], or a closed port
     */
    suspend fun sendAndReceive(
        data: ByteArray,
        timeout: Duration = 2.seconds,
        idleTimeout: Duration = 200.milliseconds,
        hasFrameStart: (ByteArray) -> Boolean = { true },
        isComplete: (ByteArray) -> Boolean,
    ): Result<ByteArray>

    /**
     * Disconnects the session and stops work that is waiting on that port.
     *
     * Safe to call repeatedly, including when no port is open, and from `onDestroy`.
     * Does not wait for [sendAndReceive] to reach [timeout][sendAndReceive]. A waiting
     * [sendAndReceive] returns a failure. [isConnected] becomes `false` at once.
     *
     * A native open or write that is already running is not aborted in the kernel,
     * so a send that is already writing may still report success.
     * If [connect] is still opening, this call marks the session closed; [connect] then
     * closes the port and returns a failure.
     *
     * Does not block, so it is safe on the main thread. The device node is closed on
     * [kotlinx.coroutines.Dispatchers.IO] and may still be open when this call returns,
     * because some serial drivers are slow to close. The next [connect] on this instance
     * waits for that close. Another instance or process does not.
     */
    fun disconnect()

    /**
     * Drops unread [incoming] chunks.
     *
     * Use this in listen-only flows. [sendAndReceive] does not require the caller to
     * drain first. Safe to call when no port is open.
     */
    fun clearIncoming()

    /**
     * Lists `/dev/tty*` device node names.
     *
     * Suspends while a shell command runs on [kotlinx.coroutines.Dispatchers.IO].
     * Does not need root.
     *
     * @return detected port names without the `/dev/` prefix, or an empty list
     */
    suspend fun getListPort(): List<String>

    /**
     * Finds the `ttyUSB*` node attached to the known USB dock path.
     *
     * Suspends while a shell command runs on [kotlinx.coroutines.Dispatchers.IO].
     * The USB path is board-specific.
     *
     * @return the `ttyUSB*` name, or `null` if none is found
     */
    suspend fun getSerialDeviceTtyUSB(): String?
}

/**
 * Creates a [SerialModuleAccess] that talks to one serial port.
 *
 * @return a new session holder
 */
fun SerialModuleAccess(): SerialModuleAccess = DefaultSerialModuleAccess()
