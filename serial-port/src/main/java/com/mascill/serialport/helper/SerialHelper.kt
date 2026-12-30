package com.mascill.serialport.helper

import com.mascill.serialport.access.SerialPort
import com.mascill.serialport.helper.thread.ReadThread
import com.mascill.serialport.helper.thread.SendThread
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.InvalidParameterException


/**
 * Base class for a serial port session.
 *
 * 串口辅助工具类 (Serial port auxiliary tools)
 *
 * Subclasses implement [onDataReceived]. Prefer [com.mascill.serialport.SerialModuleAccess]
 * for new consumers.
 *
 * @param sPort absolute device path, for example `/dev/ttyS1`
 * @param iBaudRate serial speed in bits per second
 *
 * @author
 * <p>
 * <li><a>1. benjaminwan</a></li>
 * <li><a href ="https://github.com/chairoel">2. Chairul Amri (Translator)</a> 2015-09-01</li>
 */

internal abstract class SerialHelper @JvmOverloads constructor(
    private var sPort: String = "/dev/tty",
    private var iBaudRate: Int = 115200
) {
    private var mSerialPort: SerialPort? = null
    private var mOutputStream: OutputStream? = null
    private var mInputStream: InputStream? = null

    private var mReadThread: ReadThread? = null
    private var mSendThread: SendThread? = null

    private var nPort: Byte = 0
    private var iParity: Int = 0

    private var _isOpen = false
    private var _bLoopData: ByteArray = byteArrayOf(0x30)
    private var iDelay = 500

    /**
     * Opens [port] and starts the read and loop-send threads.
     *
     * Blocking. Not safe to call while the port is already open.
     *
     * @throws IllegalStateException if the port is already open
     * @throws SecurityException if the process cannot access the device node
     * @throws IOException if the device node cannot be opened
     * @throws InvalidParameterException if the baud rate or other parameters are invalid
     */
    @Throws(SecurityException::class, IOException::class, InvalidParameterException::class)
    fun open() {

        if (_isOpen) {
            throw IllegalStateException("Port already open. Call close() first.")
        }

        mSerialPort = SerialPort(File(sPort), iBaudRate, true, iParity)
        mOutputStream = mSerialPort?.outputStream
        mInputStream = mSerialPort?.inputStream

        if (mReadThread == null) {
            mReadThread = ReadThread(
                inputProvider = { mInputStream },
                nPort = nPort,
                onDataReceived = { data -> onDataReceived(data) }
            ).apply { name = "mReadThread" }
            mReadThread?.start()
        }

        if (mSendThread == null) {
            mSendThread = SendThread(
                sendProvider = { send(bLoopData) },
                delayProvider = { iDelay }
            ).apply {
                name = "mSendThread"
                pauseThread()
            }
            mSendThread?.start()
        }

        _isOpen = true
    }

    /**
     * Stops the read and send threads and closes the native port.
     *
     * Waits up to [READ_JOIN_TIMEOUT_MS] milliseconds for the read thread to exit before
     * the descriptor is closed. Does not wait when called from the read thread itself.
     *
     * Safe to call when the port is already closed, and from multiple threads.
     */
    @Synchronized
    fun close() {
        mReadThread?.let { reader ->
            reader.stopReading()
            if (reader !== Thread.currentThread()) reader.join(READ_JOIN_TIMEOUT_MS)
        }
        mReadThread = null

        destroySend()

        mOutputStream = null
        mInputStream = null

        mSerialPort?.close()
        mSerialPort = null

        _isOpen = false
    }

    /**
     * Writes [bOutArray] and flushes the output stream.
     *
     * Blocking. Write and flush failures are swallowed and printed; the caller cannot
     * tell whether the bytes left the process. Prefer [writeBytes] when the caller
     * must know about failure.
     *
     * @param bOutArray bytes to write
     */
    fun send(bOutArray: ByteArray) {
        try {
            mOutputStream?.write(bOutArray)
            mOutputStream?.flush()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    /**
     * Writes [data] like [send], but propagates write and flush failures.
     *
     * Blocking.
     *
     * @param data bytes to write
     * @throws IOException if the output stream is missing or write/flush fails
     */
    @Throws(IOException::class)
    internal fun writeBytes(data: ByteArray) {
        val out = mOutputStream ?: throw IOException("Serial output stream is null")
        out.write(data)
        out.flush()
    }

    /**
     * Parses [sHex] as hexadecimal bytes and writes them with [send].
     *
     * @param sHex hex string; whitespace is ignored
     */
    fun sendHex(sHex: String) {
        val bOutArray = DataFormatUtils.hexToByteArr(sHex)
        send(bOutArray)
    }

    /**
     * Writes [sTxt] using the platform default charset, via [send].
     *
     * @param sTxt text to write
     */
    fun sendTxt(sTxt: String) {
        send(sTxt.toByteArray())
    }

    /**
     * Writes [sTxt] as text or as a hex string, via [send].
     *
     * @param sTxt payload characters
     * @param isTxt `true` to encode [sTxt] as UTF-8 text; `false` to parse it as hex
     */
    fun sendData(sTxt: CharArray, isTxt: Boolean) {
        val bOutArray = if (isTxt) {
            DataFormatUtils.getBytes(sTxt)
        } else {
            DataFormatUtils.hexToByteArr(String(sTxt))
        }
        send(bOutArray)
    }

    /** Serial speed currently configured, in bits per second. */
    val baudRate: Int get() = iBaudRate

    /**
     * Sets the baud rate used by the next [open].
     *
     * @param iBaud serial speed in bits per second
     * @return `false` if the port is already open; otherwise `true`
     */
    fun setBaudRate(iBaud: Int): Boolean {
        return if (_isOpen) false else {
            iBaudRate = iBaud
            true
        }
    }

    /**
     * Sets the baud rate from a decimal string.
     *
     * @param sBaud serial speed in bits per second, as text
     * @return `false` if the port is already open; otherwise `true`
     * @throws NumberFormatException if [sBaud] is not an integer
     */
    fun setBaudRate(sBaud: String): Boolean = setBaudRate(sBaud.toInt())

    /** Absolute device path, for example `/dev/ttyS1`. */
    val port: String get() = sPort

    /**
     * Sets the device path used by the next [open].
     *
     * @param sPort absolute device path
     * @return `false` if the port is already open; otherwise `true`
     */
    fun setPort(sPort: String): Boolean {
        return if (_isOpen) false else {
            this.sPort = sPort
            true
        }
    }

    /**
     * Port index prepended to each received buffer.
     *
     * Stored as a [Byte], so values outside `0..255` wrap.
     */
    val portIndex: Int get() = nPort.toInt()

    /**
     * Sets the port index prepended to each received buffer.
     *
     * @param nPort index stored as a byte
     * @return `false` if the port is already open; otherwise `true`
     */
    fun setPortIndex(nPort: Int): Boolean {
        return if (_isOpen) false else {
            this.nPort = nPort.toByte()
            true
        }
    }

    /** `true` after a successful [open] and before [close]. */
    val isOpen: Boolean get() = _isOpen

    /** Bytes written by the loop-send thread while it is running. */
    var bLoopData: ByteArray
        get() = _bLoopData
        set(value) {
            _bLoopData = value
        }

    /**
     * Sets [bLoopData] from UTF-8 text.
     *
     * @param sTxt text to encode
     */
    fun setTxtLoopData(sTxt: CharArray) {
        _bLoopData = DataFormatUtils.getBytes(sTxt)
    }

    /**
     * Sets [bLoopData] from a hex string.
     *
     * @param sHex hex characters; whitespace is ignored
     */
    fun setHexLoopData(sHex: CharArray) {
        _bLoopData = DataFormatUtils.hexToByteArr(String(sHex))
    }

    /** Delay between loop-send writes, in milliseconds. */
    var delay: Int
        get() = iDelay
        set(value) {
            iDelay = value
        }

    /** Resumes the loop-send thread so it writes [bLoopData] every [delay] milliseconds. */
    fun startSend() {
        mSendThread?.resumeThread()
    }

    /** Pauses the loop-send thread without closing the port. */
    fun stopSend() {
        mSendThread?.pauseThread()
    }

    /**
     * Stops and joins the loop-send thread.
     *
     * Safe to call when the thread is already gone.
     */
    fun destroySend() {
        mSendThread?.apply {
            killThread()
            // Wake the thread so the loop can exit.
            resumeThread()
        }
        mSendThread = null
    }

    /**
     * Sets parity for the next [open], and applies it immediately if the port is already open.
     *
     * @param parity `0` none, `1` even, `2` odd, `3` mark, `4` space
     */
    fun setParity(parity: Int) {
        iParity = parity
        if (_isOpen) {
            mSerialPort?.setParity(parity)
        }
    }

    // ------------------------------------------------------------------------
    /**
     * Called on the read thread when bytes arrive.
     *
     * Layout of [comRecData]: `[nPort][payload…]`. The first byte is [portIndex],
     * not part of the serial payload.
     *
     * @param comRecData received buffer including the port-index byte
     */
    protected abstract fun onDataReceived(comRecData: ByteArray)

    private companion object {
        /** Longest [close] waits for the read thread, in milliseconds. */
        const val READ_JOIN_TIMEOUT_MS = 500L
    }
}
