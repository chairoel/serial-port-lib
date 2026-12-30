package com.mascill.serialport.constant

/**
 * Shell commands and path patterns used to discover serial device nodes
 * and read the device hardware serial.
 */
internal object SerialAccess {
    /**
     * Sysfs path of the USB device expected on the known dock board.
     *
     * Board-specific. Dock lookup matches this substring in `ls -la /sys/class/tty/` output.
     */
    const val USB_DEVICE_PATH =
        "devices/platform/soc/4e00000.ssusb/4e00000.dwc3/xhci-hcd.2.auto/usb1/1-1/1-1.5/1-1.5:1.0"

    /** Shell command that lists tty class symlinks, used to find the dock `ttyUSB*` node. */
    const val LIST_TTY_COMMAND = "ls -la /sys/class/tty/"

    /** Regex that captures a `ttyUSB` node name, for example `ttyUSB0`. */
    const val TTY_USB_PATTERN = "ttyUSB(\\d+)"

    /** Shell command that lists `/dev/tty*` nodes through sysfs. */
    const val LIST_PORT_COMMAND_EXEC = "ls -l /sys/class/tty/tty*"

    /**
     * Regex over [LIST_PORT_COMMAND_EXEC] output.
     *
     * Group 1 is the tty device name without the `/dev/` prefix.
     */
    const val LIST_PORT_PATTERN = "/sys/class/tty/(\\w+) -> .*?/tty/(\\w+)"

    /** Shell command that reads the factory serial property. */
    const val SERIAL_PROP_RO_SERIALNO = "getprop ro.serialno"

    /** Shell command that reads the boot serial property. */
    const val SERIAL_PROP_RO_BOOT_SERIALNO = "getprop ro.boot.serialno"

    /** Sysfs path of the USB gadget serial on older boards. */
    const val SERIAL_SYSFS_ANDROID_USB = "/sys/class/android_usb/android0/iSerial"
}
