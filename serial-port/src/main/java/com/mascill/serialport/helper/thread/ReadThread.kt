package com.mascill.serialport.helper.thread

/**
 * Background thread that reads from a serial input stream and delivers framed buffers.
 *
 * Each delivered buffer is laid out as `[nPort][payload…]`.
 *
 * @param inputProvider returns the current input stream, or `null` if the port is closed
 * @param nPort port index written as the first byte of each delivered buffer
 * @param onDataReceived invoked on this thread with each framed buffer
 */
internal class ReadThread(
    private val inputProvider: () -> java.io.InputStream?,
    private val nPort: Byte,
    private val onDataReceived: (ByteArray) -> Unit
) : Thread() {

    // 控制线程的执行 (Controlling thread execution)
    /** When `false`, the read loop exits on the next iteration. */
    @Volatile
    var readFlag = true

    /**
     * Reads until [stopReading], interrupt, or a read error.
     *
     * `read` is called only after `available` reports data. A native `read` on a quiet port
     * does not wake on [interrupt] or when the descriptor is closed, so the thread polls
     * instead of blocking there.
     *
     * A missing input stream or any [Throwable] ends the thread.
     */
    override fun run() {
        super.run()
        val buffer = ByteArray(1024)
        try {
            while (readFlag && !isInterrupted) {
                val input = inputProvider() ?: return
                if (input.available() <= 0) {
                    sleep(IDLE_POLL_MS)
                    continue
                }
                val size = input.read(buffer)
                if (size > 0) {
                    val bRec = ByteArray(size + 1)
                    bRec[0] = nPort
                    System.arraycopy(buffer, 0, bRec, 1, size)
                    onDataReceived(bRec)
                }
                sleep(50)
            }
        } catch (_: InterruptedException) {
            // stopReading() interrupted a sleep.
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    // 线程停止 (Thread Stop)
    /**
     * Asks the loop to stop and interrupts this thread.
     *
     * Safe to call repeatedly. Does not wait for the thread to exit.
     */
    fun stopReading() {
        readFlag = false
        interrupt()
    }

    private companion object {
        /** Wait between `available` checks while the port is quiet, in milliseconds. */
        const val IDLE_POLL_MS = 10L
    }
}
