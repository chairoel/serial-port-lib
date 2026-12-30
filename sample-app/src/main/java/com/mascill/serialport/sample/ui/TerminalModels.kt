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
 * Which serial-monitor rows are currently visible.
 */
enum class TerminalFilter {
    /** Show sent and received rows. */
    ALL,

    /** Show only rows written to the open port. */
    TX,

    /** Show only rows read from the open port. */
    RX,
}

/**
 * Returns the rows that match [filter], keeping the original order.
 *
 * @param filter visible direction, or [TerminalFilter.ALL] for every row
 * @return a new list containing only the matching rows
 */
fun List<TerminalLine>.matching(filter: TerminalFilter): List<TerminalLine> = when (filter) {
    TerminalFilter.ALL -> this
    TerminalFilter.TX -> filter { it.direction == TerminalDirection.TX }
    TerminalFilter.RX -> filter { it.direction == TerminalDirection.RX }
}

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
