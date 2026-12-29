package com.mascill.serialport

/**
 * Hardware source that produced a [HardwareSerialInfo] value.
 */
enum class HardwareSerialSource {
    /** `getprop ro.serialno`. */
    RO_SERIALNO,

    /** `getprop ro.boot.serialno`. */
    RO_BOOT_SERIALNO,

    /** USB gadget serial from `/sys/class/android_usb/android0/iSerial`. */
    ANDROID_USB,

    /** `Build.getSerial()` on API 26+, or `Build.SERIAL` below that. */
    BUILD_GET_SERIAL,
}
