package com.mascill.serialport.access

import com.mascill.serialport.helper.SerialHelper
import com.mascill.serialport.helper.thread.DispatchQueueThread

/**
 * [SerialHelper] that queues received buffers onto an optional [DispatchQueueThread].
 *
 * Used by the sample app. Prefer [SerialModuleAccess] for new consumers.
 */
class SerialControl : SerialHelper {

    private var dispatchQueue: DispatchQueueThread? = null

    /** Creates a helper with the default port `/dev/tty` and no dispatch queue. */
    constructor() : super()

    /**
     * Creates a helper bound to [sPort] that forwards received buffers to [dispatchQueue].
     *
     * @param sPort absolute device path, for example `/dev/ttyS1`
     * @param dispatchQueue queue that delivers buffers to the UI thread
     */
    constructor(sPort: String, dispatchQueue: DispatchQueueThread) : super(sPort) {
        this.dispatchQueue = dispatchQueue
    }

    /**
     * Creates a helper bound to [sPort] with no dispatch queue.
     *
     * Received data is dropped unless a subclass or a later assignment handles it.
     *
     * @param sPort absolute device path, for example `/dev/ttyS1`
     */
    constructor(sPort: String) : super(sPort)

    /**
     * Enqueues [comRecData] on the dispatch queue when one is set.
     *
     * Called on the read thread. The buffer still includes the port-index byte.
     *
     * @param comRecData received buffer laid out as `[nPort][payload…]`
     */
    override fun onDataReceived(comRecData: ByteArray) {
        dispatchQueue?.apply {
            addQueue(comRecData)
            setResume()
        }
    }
}
