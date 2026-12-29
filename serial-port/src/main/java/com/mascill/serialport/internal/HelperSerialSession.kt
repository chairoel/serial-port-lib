package com.mascill.serialport.internal

import com.mascill.serialport.access.CallbackSerialHelper
import java.io.IOException

/**
 * [SerialSession] backed by [CallbackSerialHelper].
 */
internal class HelperSerialSession : SerialSession {
    @Volatile
    private var helper: CallbackSerialHelper? = null

    override val isOpen: Boolean
        get() = helper?.isOpen == true

    override fun open(
        path: String,
        baudRate: Int,
        parity: Int,
        onData: (ByteArray) -> Unit,
    ) {
        close()
        val next = CallbackSerialHelper(onData)
        next.setPort(path)
        next.setBaudRate(baudRate)
        next.setParity(parity)
        next.open()
        helper = next
    }

    override fun write(data: ByteArray) {
        val current = helper ?: throw IOException("Serial port is not open")
        current.writeBytes(data)
    }

    override fun close() {
        helper?.close()
        helper = null
    }
}
