package com.mascill.serialport.sample.ui

/**
 * Direction of one serial terminal line.
 */
enum class TerminalDirection {
    /** Bytes written to the open port. */
    TX,

    /** Bytes read from the open port. */
    RX,
}

/**
 * One formatted line in the serial terminal.
 *
 * @property direction whether the payload was sent or received
 * @property text printable text, or uppercase hex when the bytes are not text
 */
data class TerminalLine(
    val direction: TerminalDirection,
    val text: String,
)

/**
 * Formats a serial payload for the terminal.
 *
 * Valid UTF-8 that contains only printable characters, tab, CR, or LF is shown
 * as text. Any other payload is shown as space-separated uppercase hex so the
 * original bytes stay readable.
 *
 * @param payload bytes written or read on the serial port
 * @return display text for one terminal line
 */
fun formatSerialPayload(payload: ByteArray): String {
    if (payload.isEmpty()) return ""
    return if (isPrintableSerialPayload(payload)) {
        payload.toString(Charsets.UTF_8)
    } else {
        payload.joinToString(separator = " ") { byte ->
            "%02X".format(byte.toInt() and BYTE_MASK)
        }
    }
}

/**
 * Returns whether [payload] is valid UTF-8 text with only printable characters,
 * tab, CR, or LF.
 *
 * @param payload bytes written or read on the serial port
 * @return `true` when the terminal can show [payload] as text
 */
fun isPrintableSerialPayload(payload: ByteArray): Boolean {
    if (payload.isEmpty()) return false
    val decoded = payload.toString(Charsets.UTF_8)
    if (decoded.contains('\uFFFD')) return false
    return decoded.all { ch ->
        ch == '\n' || ch == '\r' || ch == '\t' || !ch.isISOControl()
    }
}

/** Mask that keeps the unsigned value of one payload byte. */
private const val BYTE_MASK = 0xFF
