package com.mascill.serialport.helper.thread

import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Tests [ReadThread] against streams that behave like a serial device node.
 */
class ReadThreadTest {

    @Test
    fun stopReadingEndsThreadWhilePortIsIdle() {
        val never = CountDownLatch(1)
        // A quiet tty: nothing is available, and read() blocks without reacting to interrupt.
        val idlePort = object : InputStream() {
            override fun available(): Int = 0

            override fun read(): Int {
                while (true) {
                    try {
                        never.await()
                    } catch (_: InterruptedException) {
                        // A native read is not woken by Thread.interrupt().
                    }
                }
            }

            override fun read(b: ByteArray): Int = read()
        }
        val reader = ReadThread({ idlePort }, 0) {}.apply { isDaemon = true }

        reader.start()
        Thread.sleep(100)
        reader.stopReading()
        reader.join(1_000)

        assertFalse(reader.isAlive)
    }

    @Test
    fun availableBytesAreDeliveredWithPortIndex() {
        val data = byteArrayOf('H'.code.toByte(), 'I'.code.toByte())
        val port = data.inputStream()
        val received = LinkedBlockingQueue<ByteArray>()
        val reader = ReadThread({ port }, 3) { received.add(it) }.apply { isDaemon = true }

        reader.start()
        val frame = received.poll(1, TimeUnit.SECONDS)
        reader.stopReading()
        reader.join(1_000)

        assertArrayEquals(byteArrayOf(3, data[0], data[1]), frame)
        assertFalse(reader.isAlive)
    }
}
