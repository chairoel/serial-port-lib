package com.mascill.serialport.sample

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

/**
 * Persists the sample send form and the last spinner choices.
 *
 * Uses the same SharedPreferences keys as the original XML [ClassicMainActivity]
 * so both screens restore the same payload, interval, baud rate, and port.
 */
class AssistFormStore(context: Context) {

    private val appContext = context.applicationContext

    private val assistPrefs: SharedPreferences
        get() = appContext.getSharedPreferences(ASSIST_FILE, Context.MODE_PRIVATE)

    private val spinnerPrefs: SharedPreferences
        get() = appContext.getSharedPreferences(PREFS_SPINNER, Context.MODE_PRIVATE)

    /**
     * Reads the last saved send form.
     *
     * @return stored [AssistBean], or a default instance if nothing valid is saved
     */
    fun loadAssistData(): AssistBean {
        var data = AssistBean()
        try {
            val personBase64: String = assistPrefs.getString(ASSIST_LINE, "") ?: ""
            val base64Bytes = Base64.decode(personBase64.toByteArray(), 0)
            ByteArrayInputStream(base64Bytes).use { bais ->
                ObjectInputStream(bais).use { ois ->
                    data = ois.readObject() as AssistBean
                    return data
                }
            }
        } catch (_: Exception) {
            // Keep the default bean when the stored blob is missing or corrupt.
        }
        return data
    }

    /**
     * Writes [data] as a Base64-encoded serialized [AssistBean].
     *
     * @param data form snapshot to persist
     */
    fun saveAssistData(data: AssistBean) {
        try {
            val baos = ByteArrayOutputStream()
            ObjectOutputStream(baos).use { oos ->
                oos.writeObject(data)
                val sBase64 = String(Base64.encode(baos.toByteArray(), 0))
                assistPrefs.edit().putString(ASSIST_LINE, sBase64).apply()
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    /**
     * Returns the saved baud-rate spinner index, or [defaultIndex] when unset.
     *
     * @param defaultIndex fallback index, typically 115200 bps
     * @param lastIndex last valid spinner index
     * @return index clamped to `0..lastIndex`
     */
    fun loadBaudIndex(defaultIndex: Int, lastIndex: Int): Int {
        return spinnerPrefs.getInt(KEY_BAUD_IDX, defaultIndex).coerceIn(0, lastIndex)
    }

    /**
     * Stores the selected baud-rate spinner index.
     *
     * @param index index into [com.mascill.serialport.BaudRate.entries]
     */
    fun saveBaudIndex(index: Int) {
        spinnerPrefs.edit().putInt(KEY_BAUD_IDX, index).apply()
    }

    /**
     * Returns the last selected port name, or `null` if none was saved.
     *
     * @return device node name without the `/dev/` prefix
     */
    fun loadPortName(): String? = spinnerPrefs.getString(KEY_PORT_NAME, null)

    /**
     * Stores the selected port name.
     *
     * @param portName device node name without the `/dev/` prefix
     */
    fun savePortName(portName: String) {
        spinnerPrefs.edit().putString(KEY_PORT_NAME, portName).apply()
    }

    private companion object {
        const val PREFS_SPINNER = "spinner_prefs"
        const val KEY_BAUD_IDX = "baud_idx"
        const val KEY_PORT_NAME = "port_name"
        const val ASSIST_FILE = "ComAssistant"
        const val ASSIST_LINE = "AssistData"
    }
}
