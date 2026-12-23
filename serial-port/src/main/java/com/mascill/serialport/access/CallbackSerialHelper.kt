package com.mascill.serialport.access

import android.util.Log
import com.mascill.serialport.helper.SerialHelper

/** Meneruskan data RX ke callback, tanpa byte indeks port. */
internal class CallbackSerialHelper(
    private val onData: (ByteArray) -> Unit
) : SerialHelper() {

    override fun onDataReceived(comRecData: ByteArray) {
        if (comRecData.size <= 1) return
        try {
            onData(comRecData.copyOfRange(1, comRecData.size))
        } catch (e: Exception) {
            // Tanpa ini, exception dari consumer menghentikan ReadThread.
            Log.e("SerialModuleAccess", "onData callback failed", e)
        }
    }
}
