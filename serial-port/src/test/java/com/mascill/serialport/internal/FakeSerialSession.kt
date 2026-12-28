package com.mascill.serialport.internal

import java.io.IOException

/**
 * In-memory [SerialSession] for unit tests.
 */
internal class FakeSerialSession : SerialSession {
    var openShouldFail: Boolean = false
    var writeShouldFail: Boolean = false
    var replyOnWrite: ByteArray? = null

    private var opened: Boolean = false
    private var onData: ((ByteArray) -> Unit)? = null

    val writes: MutableList<ByteArray> = mutableListOf()

    override val isOpen: Boolean
        get() = opened

    override fun open(
        path: String,
        baudRate: Int,
        parity: Int,
        onData: (ByteArray) -> Unit,
    ) {
        if (openShouldFail) throw IOException("open failed")
        opened = true
        this.onData = onData
    }

    override fun write(data: ByteArray) {
        if (!opened) throw IOException("closed")
        if (writeShouldFail) throw IOException("write failed")
        writes += data.copyOf()
        replyOnWrite?.let { payload -> onData?.invoke(payload.copyOf()) }
    }

    override fun close() {
        opened = false
        onData = null
    }

    fun emit(payload: ByteArray) {
        onData?.invoke(payload.copyOf())
    }
}
