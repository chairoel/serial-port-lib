package com.mascill.serialport.internal

import com.mascill.serialport.constant.SerialAccess
import com.mascill.serialport.helper.ShellUtils.execCommand
import java.util.regex.Pattern

/**
 * Finds serial device nodes through non-root shell commands.
 */
internal interface PortScanner {
    /** @return tty names without `/dev/`, or an empty list */
    fun listPorts(): List<String>

    /** @return dock `ttyUSB*` name, or `null` */
    fun findDockTtyUsb(): String?
}

/**
 * [PortScanner] that parses `ls` output from sysfs.
 */
internal class ShellPortScanner : PortScanner {
    override fun listPorts(): List<String> {
        val commandResult = execCommand(SerialAccess.LIST_PORT_COMMAND_EXEC, false)
        if (commandResult.result != 0) return emptyList()
        val commandOutput = commandResult.successMsg ?: return emptyList()
        val matcher = Pattern.compile(SerialAccess.LIST_PORT_PATTERN).matcher(commandOutput)
        val detected = linkedSetOf<String>()
        while (matcher.find()) {
            matcher.group(1)?.takeIf { it.isNotBlank() }?.let(detected::add)
        }
        return detected.toList()
    }

    override fun findDockTtyUsb(): String? {
        val result = execCommand(SerialAccess.LIST_TTY_COMMAND, false)
        if (result.result != 0) return null
        val output = result.successMsg ?: return null
        val ttyUSBPattern = Pattern.compile(SerialAccess.TTY_USB_PATTERN)
        for (line in output.split("\n")) {
            if (!line.contains(SerialAccess.USB_DEVICE_PATH)) continue
            val matcher = ttyUSBPattern.matcher(line)
            if (matcher.find()) return matcher.group()
        }
        return null
    }
}
