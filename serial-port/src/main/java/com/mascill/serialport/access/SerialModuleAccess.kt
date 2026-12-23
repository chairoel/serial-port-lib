package com.mascill.serialport.access

import android.util.Log
import com.mascill.serialport.constant.SerialAccess
import com.mascill.serialport.helper.DataFormatUtils
import com.mascill.serialport.helper.SerialHelper
import com.mascill.serialport.helper.ShellUtils.execCommand
import java.io.IOException
import java.util.regex.Matcher
import java.util.regex.Pattern


class SerialModuleAccess {

    companion object {
        private const val TAG = "SerialModuleAccess"
    }

    @Volatile
    private var session: CallbackSerialHelper? = null

    /** Menjaga buka dan tutup [session]. Tidak pernah dipegang saat memanggil kode consumer. */
    private val sessionLock = Any()

    /** Terpisah dari [sessionLock], supaya [disconnect] tidak menunggu write yang macet. */
    private val writeLock = Any()

    /** Status port yang dibuka lewat [connect] dengan callback `onData`. */
    val isConnected: Boolean get() = session?.isOpen == true

    /**
     * Membuka `/dev/<portName>` (8N1) dan memegang port sampai [disconnect].
     *
     * [onData] dipanggil di ReadThread, bukan main thread.
     * [result] dipanggil sinkron di thread pemanggil.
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

    /** Harus dipanggil di dalam [sessionLock]. */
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
     * Mengirim byte mentah ke port yang dibuka lewat [connect].
     * `ok = false` jika port tertutup atau write/flush gagal.
     *
     * Aman dipanggil dari beberapa thread, byte antar panggilan tidak bercampur.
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

        // result() sengaja di luar try, supaya exception dari consumer tidak tertangkap di sini.
        if (error == null) {
            result(true, "SendData Successfully")
        } else {
            result(false, "SendData Failed  ${error.message}")
        }
    }

    /** Menutup port. Aman dipanggil berulang. */
    fun disconnect() {
        synchronized(sessionLock) {
            session?.close()
            session = null
        }
    }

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

    // sendData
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

    private fun sendPortData(comPort: SerialHelper?, sOut: CharArray) {
        if (comPort != null && comPort.isOpen) {
            comPort.writeBytes(DataFormatUtils.getBytes(sOut))
        } else {
            throw Exception("Port tidak tersedia atau belum terbuka")
        }
    }

    // getListPort
    fun getListPort(): MutableList<String?> {
        val commandResult = execCommand(SerialAccess.LIST_PORT_COMMAND_EXEC, false)
        val pattern: Pattern = Pattern.compile(SerialAccess.LIST_PORT_PATTERN)
        val detectedPorts: MutableList<String?> = ArrayList()

        if (commandResult.result == 0) {
            val commandOutput = commandResult.successMsg

            Log.d(TAG, "getListPort commandOutput: $commandOutput")
            // CommandResult bukan data class, jadi field dicetak eksplisit
            // (successMsg sudah dicetak di baris di atas).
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

