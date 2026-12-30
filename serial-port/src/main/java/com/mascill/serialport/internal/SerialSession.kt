package com.mascill.serialport.internal

import java.io.IOException

/**
 * Opens, writes, and closes one serial port.
 *
 * Implementations are blocking. [open] delivers payload bytes without a port-index prefix.
 */
internal interface SerialSession {
    /** `true` after a successful [open] and before [close]. */
    val isOpen: Boolean

    /**
     * Opens [path] and starts reading.
     *
     * @param path absolute device path
     * @param baudRate speed in bits per second
     * @param parity JNI parity code
     * @param onData invoked on the read thread with a payload copy
     * @throws IOException if the device node cannot be opened
     */
    fun open(
        path: String,
        baudRate: Int,
        parity: Int,
        onData: (ByteArray) -> Unit,
    )

    /**
     * Writes [data] and flushes.
     *
     * @param data bytes to write
     * @throws IOException if the port is closed or write/flush fails
     */
    fun write(data: ByteArray)

    /** Closes the port. Safe to call when already closed. */
    fun close()
}
