package com.mascill.serialport.constant

import android.content.Context
import android.widget.ArrayAdapter

/**
 * Parity labels for a spinner and the matching JNI codes:
 * `0` none, `1` even, `2` odd, `3` mark, `4` space.
 */
object ParityOptions {
    /** Labels shown in the UI, matching [values] by index. */
    val names: List<String> = listOf("none", "even", "odd", "mark", "space")

    /** Integer codes passed to native code, matching [names] by index. */
    val values: IntArray = intArrayOf(0, 1, 2, 3, 4)

    /** Default spinner index, which is `none`. */
    val defaultIndex: Int = 0

    /**
     * Returns the parity code at [index], or the default code if [index] is out of range.
     *
     * @param index spinner position
     * @return JNI parity code
     */
    fun valueAt(index: Int): Int = values.getOrElse(index) { values[defaultIndex] }

    /**
     * Returns the spinner index for [value], or [defaultIndex] if [value] is unknown.
     *
     * @param value JNI parity code
     * @return spinner index
     */
    fun indexOfValue(value: Int): Int =
        values.indexOf(value).let { if (it >= 0) it else defaultIndex }

    /**
     * Builds a spinner adapter over [names].
     *
     * @param ctx context used to inflate spinner rows
     * @return adapter ready to attach to a spinner
     */
    fun adapter(ctx: Context): ArrayAdapter<String> =
        ArrayAdapter(ctx, android.R.layout.simple_spinner_item, names).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
}
