package com.mascill.serialport.access

import android.util.Log
import java.io.File
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * JNI wrapper around a Linux serial device node.
 *
 * Opening the node is blocking. Close the port with [close] when finished.
 *
 * @param device device node, for example `File("/dev/ttyS1")`
 * @param baudrate serial speed in bits per second
 * @param flags when `true`, applies 8 data bits, 1 stop bit, and [parity]
 * @param parity `0` none, `1` even, `2` odd, `3` mark, `4` space
 * @throws java.io.IOException if the device node cannot be opened
 *
 * @author
 *  <p>
 *  <li><a>1. benjaminwan</a></li>
 *  <li><a href ="https://github.com/chairoel">2. Chairul Amri (Translator)</a> 2015-09-01</li>
 */

internal class SerialPort(
    device: File,
    baudrate: Int,
    flags: Boolean,
    parity: Int
) {
    /*
     * Do not remove or rename the field mFd: it is used by native method close();
     */
    private var mFd: FileDescriptor? = null
    private val mFileInputStream: FileInputStream
    private val mFileOutputStream: FileOutputStream

    /** Stream that reads bytes from the open device. */
    val inputStream: InputStream
        get() = mFileInputStream

    /** Stream that writes bytes to the open device. */
    val outputStream: OutputStream
        get() = mFileOutputStream

    /**
     * Closes the native file descriptor stored in [mFd].
     *
     * Maps to `Java_com_mascill_serialport_access_SerialPort_close`.
     * Safe to call only after a successful constructor. Does not throw.
     */
    external fun close()

    /**
     * Applies [parity] to the already-open device.
     *
     * Maps to `Java_com_mascill_serialport_access_SerialPort_setParity`.
     * Does not throw; native failures are logged.
     *
     * @param parity `0` none, `1` even, `2` odd, `3` mark, `4` space
     */
    external fun setParity(parity: Int)

    init {
        mFd = open(device.absolutePath, baudrate, flags, parity)
        if (mFd == null) {
            Log.e(TAG, "native open returns null")
            throw IOException("Cannot open serial port: ${device.absolutePath}")
        }
        mFileInputStream = FileInputStream(mFd)
        mFileOutputStream = FileOutputStream(mFd)
    }

    companion object {
        private var TAG = SerialPort::class.java.simpleName

        /**
         * Opens the device node and returns a [FileDescriptor], or `null` on failure.
         *
         * Maps to `Java_com_mascill_serialport_access_SerialPort_open`.
         * Must stay `@JvmStatic` so the JNI signature matches the C function.
         * Blocking. The native side releases the UTF path chars before returning.
         *
         * @param path absolute device path
         * @param baudrate serial speed in bits per second
         * @param flags when `true`, applies 8N1-style termios setup including [parity]
         * @param parity `0` none, `1` even, `2` odd, `3` mark, `4` space
         * @return an open file descriptor, or `null` if open or configuration fails
         */
        @JvmStatic
        private external fun open(
            path: String,
            baudrate: Int,
            flags: Boolean,
            parity: Int
        ): FileDescriptor?

        init {
            System.loadLibrary("serial_port") // must match the .so name in CMakeLists
        }
    }
}