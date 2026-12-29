package com.mascill.serialport.helper

/**
 * Hex and byte conversion helpers.
 *
 * @author
 * <p>
 * <li><a>1. benjaminwan</a></li>
 * <li><a href ="https://github.com/chairoel">2. Chairul Amri (Translator)</a> 2015-09-01</li>
 */
internal object DataFormatUtils {

    // -------------------------------------------------------
    /**
     * Returns the least-significant bit of [num].
     *
     * @param num value to inspect
     * @return `1` if [num] is odd, `0` if even
     */
    @JvmStatic
    fun isOdd(num: Int): Int = num and 0x1

    // -------------------------------------------------------
    /**
     * Parses [inHex] as a hexadecimal integer.
     *
     * @param inHex hex digits, without a `0x` prefix
     * @return the parsed value
     * @throws NumberFormatException if [inHex] is not valid hex
     */
    @JvmStatic
    fun hexToInt(inHex: String): Int = inHex.toInt(16)

    // -------------------------------------------------------
    /**
     * Parses a two-digit hex string as a [Byte].
     *
     * @param inHex hex digits
     * @return the parsed byte
     * @throws NumberFormatException if [inHex] is not valid hex
     */
    @JvmStatic
    fun hexToByte(inHex: String): Byte = inHex.toInt(16).toByte()

    // -------------------------------------------------------
    /**
     * Formats one byte as two uppercase hex digits, for example `"0A"`.
     *
     * @param inByte byte to format
     * @return two hex characters
     */
    @JvmStatic
    fun byte2Hex(inByte: Byte): String = "%02X".format(inByte)

    // -------------------------------------------------------
    /**
     * Formats [inBytArr] as uppercase hex with a space after each byte, for example `"0A FF 12 "`.
     *
     * @param inBytArr bytes to format
     * @return hex text, empty when [inBytArr] is empty
     */
    @JvmStatic
    fun byteArrToHex(inBytArr: ByteArray): String {
        val sb = StringBuilder(inBytArr.size * 3)
        for (b in inBytArr) {
            sb.append(byte2Hex(b)).append(' ')
        }
        return sb.toString()
    }

    // -------------------------------------------------------
    /**
     * Formats a slice of [inBytArr] as uppercase hex with no separators, for example `"0AFF12"`.
     *
     * The slice is clipped to the array bounds.
     *
     * @param inBytArr source bytes
     * @param offset start index, inclusive
     * @param byteCount number of bytes to format
     * @return hex text for the available slice
     */
    @JvmStatic
    fun byteArrToHex(inBytArr: ByteArray, offset: Int, byteCount: Int): String {
        val end = (offset + byteCount).coerceAtMost(inBytArr.size)
        val sb = StringBuilder((end - offset) * 2)
        for (i in offset until end) {
            sb.append(byte2Hex(inBytArr[i]))
        }
        return sb.toString()
    }

    // -------------------------------------------------------
    /**
     * Parses [inHexRaw] as bytes. Whitespace is ignored. An odd length is padded with a leading `0`.
     *
     * @param inHexRaw hex text, optionally containing whitespace
     * @return decoded bytes
     * @throws NumberFormatException if a pair of characters is not valid hex
     */
    @JvmStatic
    fun hexToByteArr(inHexRaw: String): ByteArray {
        var inHex = inHexRaw.replace("\\s".toRegex(), "")
        var hexLen = inHex.length

        // Pad an odd length so each byte is two hex digits.
        if (isOdd(hexLen) == 1) {
            inHex = "0$inHex"
            hexLen++
        }

        val result = ByteArray(hexLen / 2)
        var j = 0
        var i = 0
        while (i < hexLen) {
            result[j] = hexToByte(inHex.substring(i, i + 2))
            j++
            i += 2
        }
        return result
    }

    // -------------------------------------------------------
    /**
     * Encodes [chars] as UTF-8 bytes.
     *
     * The byte length can exceed the character count when a character needs more than one byte.
     *
     * @param chars characters to encode
     * @return UTF-8 bytes
     */
    @JvmStatic
    fun getBytes(chars: CharArray): ByteArray {
        return String(chars).toByteArray(Charsets.UTF_8)
    }
}
