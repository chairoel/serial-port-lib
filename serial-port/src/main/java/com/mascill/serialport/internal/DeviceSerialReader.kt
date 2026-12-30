package com.mascill.serialport.internal

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import com.mascill.serialport.HardwareSerialInfo
import com.mascill.serialport.HardwareSerialSource
import com.mascill.serialport.constant.SerialAccess
import com.mascill.serialport.helper.ShellUtils.execCommand

/**
 * Reads the Android hardware serial from shell properties, sysfs, then the framework.
 *
 * Blocking. Does not use `ANDROID_ID`.
 */
internal class DeviceSerialReader {
    /**
     * @param context used only for the framework fallback
     * @return serial and source, or `null` if every source failed
     */
    fun read(context: Context): HardwareSerialInfo? {
        readFromProperty(SerialAccess.SERIAL_PROP_RO_SERIALNO)?.let {
            return HardwareSerialInfo(it, HardwareSerialSource.RO_SERIALNO)
        }
        readFromProperty(SerialAccess.SERIAL_PROP_RO_BOOT_SERIALNO)?.let {
            return HardwareSerialInfo(it, HardwareSerialSource.RO_BOOT_SERIALNO)
        }
        readFromSysfs(SerialAccess.SERIAL_SYSFS_ANDROID_USB)?.let {
            return HardwareSerialInfo(it, HardwareSerialSource.ANDROID_USB)
        }
        val fromBuild = readFromBuild()
        if (isValid(fromBuild)) {
            return HardwareSerialInfo(fromBuild!!.trim(), HardwareSerialSource.BUILD_GET_SERIAL)
        }
        return null
    }

    private fun readFromProperty(command: String): String? {
        val result = execCommand(command, false)
        return result.successMsg?.trim()?.takeIf { isValid(it) }
    }

    private fun readFromSysfs(path: String): String? {
        val result = execCommand("cat $path", false)
        return result.successMsg?.trim()?.takeIf { isValid(it) }
    }

    @SuppressLint("HardwareIds")
    private fun readFromBuild(): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Build.getSerial()
            } else {
                @Suppress("DEPRECATION")
                Build.SERIAL
            }
        } catch (_: SecurityException) {
            null
        }
    }

    companion object {
        /**
         * @param value candidate serial
         * @return `true` when [value] can be treated as a hardware serial
         */
        fun isValid(value: String?): Boolean {
            val serial = value?.trim().orEmpty()
            return serial.isNotEmpty() &&
                !serial.equals("unknown", ignoreCase = true) &&
                !serial.equals("null", ignoreCase = true)
        }
    }
}
