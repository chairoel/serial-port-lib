package com.mascill.serialport

/**
 * Hardware serial number of the Android device running the app.
 *
 * @property value serial text from [source]
 * @property source reader that produced [value]
 */
data class HardwareSerialInfo(
    val value: String,
    val source: HardwareSerialSource,
)
