package com.mascill.serialport.helper

import java.io.Serializable

/**
 * Serializable snapshot of the sample-app send form: text or hex payloads and loop delays.
 *
 * @author
 * <p>
 * <li><a>1. benjaminwan</a></li>
 * <li><a href ="https://github.com/chairoel">2. Chairul Amri (Translator)</a> 2015-09-01</li>
 */
class AssistBean : Serializable {
    companion object {
        private const val serialVersionUID = -5620661009186692227L
    }

    /** `true` when [getSendA] and [getSendB] return text; `false` when they return hex. */
    var isTxt: Boolean = true

    /** Channel A payload when [isTxt] is `true`. */
    var sendTxtA: String = "$000~TEST%$100~TEST%$200~TEST%"

    /** Channel B payload when [isTxt] is `true`. */
    var sendTxtB: String = "$000~TEST%$100~TEST%"

    /** Channel A payload when [isTxt] is `false`. */
    var sendHexA: String = "AA"

    /** Channel B payload when [isTxt] is `false`. */
    var sendHexB: String = "BB"

    /** Channel A loop delay, in milliseconds, stored as text. */
    var sTimeA: String = "500"

    /** Channel B loop delay, in milliseconds, stored as text. */
    var sTimeB: String = "500"

    /**
     * Selects text or hex mode.
     *
     * @param isTxt `true` for text payloads, `false` for hex payloads
     */
    fun setTxtMode(isTxt: Boolean) {
        this.isTxt = isTxt
    }

    /**
     * Returns the channel A payload for the current mode.
     *
     * @return [sendTxtA] in text mode, otherwise [sendHexA]
     */
    fun getSendA(): String {
        return if (isTxt) sendTxtA else sendHexA
    }

    /**
     * Returns the channel B payload for the current mode.
     *
     * @return [sendTxtB] in text mode, otherwise [sendHexB]
     */
    fun getSendB(): String {
        return if (isTxt) sendTxtB else sendHexB
    }

    /**
     * Stores [sendA] in the channel A field for the current mode.
     *
     * @param sendA text or hex payload
     */
    fun setSendA(sendA: String) {
        if (isTxt) {
            sendTxtA = sendA
        } else {
            sendHexA = sendA
        }
    }

    /**
     * Stores [sendB] in the channel B field for the current mode.
     *
     * @param sendB text or hex payload
     */
    fun setSendB(sendB: String) {
        if (isTxt) {
            sendTxtB = sendB
        } else {
            sendHexB = sendB
        }
    }
}
