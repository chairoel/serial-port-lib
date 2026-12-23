package com.mascill.serialport.access

import android.util.Log
import com.mascill.serialport.helper.SerialHelper

/**
 * Forwards received serial payloads to [onData], without the port-index byte.
 *
 * @param onData invoked on the read thread with a copy of the payload
 */
internal class CallbackSerialHelper(
    private val onData: (ByteArray) -> Unit
) : SerialHelper() {

    /**
     * Strips the port-index byte and forwards the payload to [onData].
     *
     * Exceptions from [onData] are logged and swallowed so they cannot stop the read thread.
     *
     * @param comRecData received buffer laid out as `[nPort][payload…]`
     */
    override fun onDataReceived(comRecData: ByteArray) {
        if (comRecData.size <= 1) return
        try {
            onData(comRecData.copyOfRange(1, comRecData.size))
        } catch (e: Exception) {
            // Without this, a consumer exception would stop the read thread.
            Log.e("SerialModuleAccess", "onData callback failed", e)
        }
    }
}
