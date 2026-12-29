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
 * Finished terminal rows and the unfinished tail of a serial buffer.
 *
 * @property completeLines payloads that already form a full row
 * @property remainder bytes after the last finished row, or the whole buffer if none
 */
class SerialLineSplit(
    val completeLines: List<ByteArray>,
    val remainder: ByteArray,
)
