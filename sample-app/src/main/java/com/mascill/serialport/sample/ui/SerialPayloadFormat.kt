package com.mascill.serialport.sample.ui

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
    if (payload.isEmpty()) return EMPTY_TEXT
    return if (isPrintableSerialPayload(payload)) {
        payload.toString(Charsets.UTF_8)
    } else {
        payload.joinToString(separator = HEX_BYTE_SEPARATOR) { byte ->
            HEX_BYTE_FORMAT.format(byte.toInt() and BYTE_MASK)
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
    if (decoded.contains(UTF8_REPLACEMENT_CHAR)) return false
    return decoded.all { ch ->
        ch == LF_CHAR || ch == CR_CHAR || ch == TAB_CHAR || !ch.isISOControl()
    }
}

/**
 * Splits [payload] on CR, LF, or CRLF.
 *
 * A trailing line break produces no empty remainder. Empty segments between
 * consecutive breaks are kept so a blank serial line stays visible.
 *
 * @param payload assembled RX bytes
 * @return complete lines and the unfinished tail
 */
fun splitSerialPayloadLines(payload: ByteArray): SerialLineSplit {
    if (payload.isEmpty()) {
        return SerialLineSplit(completeLines = emptyList(), remainder = EMPTY_BYTES)
    }
    val completeLines = mutableListOf<ByteArray>()
    var start = FIRST_BYTE_INDEX
    var index = FIRST_BYTE_INDEX
    while (index < payload.size) {
        val value = payload[index].toInt() and BYTE_MASK
        if (value == CR || value == LF) {
            completeLines += payload.copyOfRange(start, index)
            val nextIndex = index + BYTE_STEP
            if (value == CR && nextIndex < payload.size &&
                (payload[nextIndex].toInt() and BYTE_MASK) == LF
            ) {
                index = nextIndex
            }
            start = index + BYTE_STEP
        }
        index += BYTE_STEP
    }
    return SerialLineSplit(
        completeLines = completeLines,
        remainder = if (start >= payload.size) {
            EMPTY_BYTES
        } else {
            payload.copyOfRange(start, payload.size)
        },
    )
}

/** Empty display text for a payload with no bytes. */
private const val EMPTY_TEXT = ""

/** Separator between hex bytes in a non-text terminal line. */
private const val HEX_BYTE_SEPARATOR = " "

/** Two-digit uppercase hex for one payload byte. */
private const val HEX_BYTE_FORMAT = "%02X"

/** Unicode replacement character produced by invalid UTF-8. */
private const val UTF8_REPLACEMENT_CHAR = '\uFFFD'

/** Line feed shown as text. */
private const val LF_CHAR = '\n'

/** Carriage return shown as text. */
private const val CR_CHAR = '\r'

/** Horizontal tab shown as text. */
private const val TAB_CHAR = '\t'

/** Mask that keeps the unsigned value of one payload byte. */
private const val BYTE_MASK = 0xFF

/** Carriage return byte. */
private const val CR = 0x0D

/** Line feed byte. */
private const val LF = 0x0A

/** First index in a payload or line buffer. */
private const val FIRST_BYTE_INDEX = 0

/** Step used to walk a payload one byte at a time. */
private const val BYTE_STEP = 1

/** Shared empty remainder for a buffer that ends on a line break. */
private val EMPTY_BYTES = ByteArray(FIRST_BYTE_INDEX)
