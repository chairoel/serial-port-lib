package com.mascill.serialport.constant

import android.content.Context
import android.widget.ArrayAdapter

/**
 * Baud-rate labels and integer values for a spinner.
 *
 * [names] and [values] share the same index.
 */
object BaudRates {
    /** Labels shown in a spinner, matching [values] by index. */
    val names: List<String> = listOf(
        "50", "75", "110", "134", "150", "200", "300", "600",
        "1200", "1800", "2400", "4800", "9600", "19200", "38400",
        "57600", "115200", "230400", "460800", "921600"
    )

    /** Integer baud rates used when opening a port, matching [names] by index. */
    val values: IntArray = intArrayOf(
        50, 75, 110, 134, 150, 200, 300, 600,
        1200, 1800, 2400, 4800, 9600, 19200, 38400,
        57600, 115200, 230400, 460800, 921600
    )

    /** Spinner index of `115200`, or `0` if that rate is missing. */
    val defaultIndex: Int = values.indexOf(115200).let { if (it >= 0) it else 0 }

    /**
     * Returns the baud rate at [index], or the default rate if [index] is out of range.
     *
     * @param index spinner position
     * @return baud rate in bits per second
     */
    fun valueAt(index: Int): Int = values.getOrElse(index) { values[defaultIndex] }

    /**
     * Builds a spinner adapter over [names].
     *
     * @param context context used to inflate spinner rows
     * @return adapter ready to attach to a spinner
     */
    fun adapter(context: Context): ArrayAdapter<String> =
        ArrayAdapter(context, android.R.layout.simple_spinner_item, names).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
}
