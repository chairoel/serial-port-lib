package com.mascill.serialport

import android.content.Context
import com.mascill.serialport.internal.DefaultDeviceInfo

/**
 * Reads identity of the Android device running the app.
 *
 * This is not a serial-port API. Use [SerialModuleAccess] to open `/dev/tty*` nodes.
 */
public interface DeviceInfo {
    /**
     * Reads the Android device hardware serial.
     *
     * Runs shell commands on [kotlinx.coroutines.Dispatchers.IO]. Safe to call from the
     * main thread inside a coroutine. Does not need root. Does not store [context].
     *
     * Tries, in order: `ro.serialno`, `ro.boot.serialno`, USB sysfs `iSerial`, then
     * `Build.getSerial()` / `Build.SERIAL`. Skips a source that is empty, `unknown`,
     * or `null`. Does not use `ANDROID_ID`.
     *
     * `Build.getSerial()` may fail with `SecurityException` unless the app declares
     * and is granted `READ_PHONE_STATE`. The library does not declare that permission.
     *
     * @param context used only for the `Build.getSerial()` fallback; prefer
     * `applicationContext`
     * @return the serial and the source that produced it, or `null` if every source failed
     */
    suspend fun getHardwareSerialNumber(context: Context): HardwareSerialInfo?
}

/**
 * Creates a [DeviceInfo] that reads the current device serial.
 *
 * @return a new reader; instances do not hold a [Context]
 */
fun DeviceInfo(): DeviceInfo = DefaultDeviceInfo()
