package com.mascill.serialport

/**
 * Parity applied when opening a port.
 *
 * @property code JNI parity code: `0` none, `1` even, `2` odd, `3` mark, `4` space
 */
enum class Parity(internal val code: Int) {
    /** No parity bit. */
    NONE(0),

    /** Even parity. */
    EVEN(1),

    /** Odd parity. */
    ODD(2),

    /** Mark parity. */
    MARK(3),

    /** Space parity. */
    SPACE(4),
}
