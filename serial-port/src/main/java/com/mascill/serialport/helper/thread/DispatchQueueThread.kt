package com.mascill.serialport.helper.thread

import java.util.concurrent.BlockingQueue
import java.util.concurrent.LinkedBlockingQueue
import java.lang.Object

/**
 * Display queue thread that is independent of any Activity.
 *
 * Enqueue with [addQueue], wake with [setResume], and stop with [stopRunning].
 *
 * @param onData callback for each packet popped from the queue, invoked on this thread
 * @param perItemSleepMs short pause between items, in milliseconds (default 5), to keep the UI smooth
 */
class DispatchQueueThread(
    private val onData: (ByteArray) -> Unit,
    private val perItemSleepMs: Long = 5L
) : Thread("DispatchQueue") {

    private val queueList: BlockingQueue<ByteArray> = LinkedBlockingQueue()

    @Volatile
    private var running: Boolean = true

    /**
     * Drains the queue, then waits until [setResume] or [stopRunning].
     *
     * Stops when [running] is `false` or the thread is interrupted.
     */
    override fun run() {
        while (!isInterrupted) {
            if (!running) break

            while (queueList.isNotEmpty()) {
                if (!running) break
                val comData = queueList.poll()
                if (comData != null) {
                    onData(comData)
                }
                try {
                    sleep(perItemSleepMs)
                } catch (_: InterruptedException) {
                    // ignore
                }
            }

            synchronized(this) {
                try {
                    (this as Object).wait()
                } catch (_: InterruptedException) {
                    // ignore
                }
            }
        }
    }

    /**
     * Appends [data] to the queue.
     *
     * Safe to call from another thread. Does not wake the thread; call [setResume] after enqueueing.
     *
     * @param data buffer to deliver later, typically including the port-index byte
     */
    @Synchronized
    fun addQueue(data: ByteArray) {
        queueList.add(data)
    }

    /**
     * Wakes the thread if it is waiting for more items.
     *
     * Safe to call from another thread.
     */
    @Synchronized
    fun setResume() {
        (this as Object).notify()
    }

    /**
     * Stops the loop and wakes the thread if it is waiting.
     *
     * Safe to call repeatedly. Does not wait for the thread to exit.
     */
    fun stopRunning() {
        running = false
        setResume()
        interrupt()
    }
}
