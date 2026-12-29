package com.mascill.serialport.helper.thread

import java.lang.Object

/**
 * Background thread that repeatedly invokes [sendProvider] while not paused.
 *
 * Starts paused. Call [resumeThread] to begin sending and [pauseThread] to wait again.
 *
 * @param sendProvider write invoked on this thread for each loop iteration
 * @param delayProvider delay in milliseconds between writes, read on this thread
 */
internal class SendThread(
    private val sendProvider: () -> Unit,
    private val delayProvider: () -> Int
) : Thread() {

    /** When `true`, the loop waits until [resumeThread]. */
    @Volatile
    private var suspendFlag = true    // 控制线程的执行 (Control thread execution)

    /** When `true`, the loop exits after the current wait. */
    @Volatile
    private var killThread = false

    /**
     * Waits while paused, then calls [sendProvider] and sleeps for [delayProvider] milliseconds.
     *
     * Exceptions from [sendProvider] are not caught and will stop this thread.
     */
    override fun run() {
        super.run()
        while (!isInterrupted) {
            synchronized(this) {
                if (suspendFlag) {
                    try {
                        (this as Object).wait()
                    } catch (e: InterruptedException) {
                        e.printStackTrace()
                    }
                }
            }
            if (killThread) break
            sendProvider()
            try {
                sleep(delayProvider().toLong())
            } catch (e: InterruptedException) {
                e.printStackTrace()
            }
        }
    }

    // 线程暂停 (Thread pause)
    /**
     * Pauses the loop. The thread stays alive until [killThread] or interrupt.
     *
     * Safe to call from another thread.
     */
    fun pauseThread() {
        suspendFlag = true
    }

    // 唤醒线程 (Wake up the thread)
    /**
     * Clears the pause flag and wakes the thread if it is waiting.
     *
     * Safe to call from another thread. Also used to unblock a paused loop during shutdown.
     */
    @Synchronized
    fun resumeThread() {
        suspendFlag = false
        (this as Object).notify()
    }

    // 终止线程 (Terminate a thread)
    /**
     * Asks the loop to exit after the current wait.
     *
     * Does not wake a paused thread by itself; pair with [resumeThread].
     */
    fun killThread() {
        killThread = true
    }
}
