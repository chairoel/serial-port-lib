package com.mascill.serialport.internal

import com.mascill.serialport.BaudRate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSerialModuleAccessTest {

    @Test
    fun sendAndReceiveReturnsCompleteReply() = runTest {
        val session = FakeSerialSession().apply {
            replyOnWrite = byteArrayOf(0x01, 0x02, 0x03)
        }
        val serial = access(session)

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)
        val result = serial.sendAndReceive(
            data = byteArrayOf(0x10),
            timeout = 500.milliseconds,
            idleTimeout = 50.milliseconds,
            isComplete = { it.size >= 3 },
        )

        assertTrue(result.isSuccess)
        assertArrayEquals(byteArrayOf(0x01, 0x02, 0x03), result.getOrThrow())
        serial.disconnect()
    }

    @Test
    fun sendAndReceiveFailsWhenNoReplyArrives() = runTest {
        val serial = access(FakeSerialSession())

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)
        val result = serial.sendAndReceive(
            data = byteArrayOf(0x10),
            timeout = 80.milliseconds,
            idleTimeout = 20.milliseconds,
            isComplete = { false },
        )

        assertTrue(result.isFailure)
        serial.disconnect()
    }

    @Test
    fun sendAndReceiveReturnsPartialBytesAfterIdle() = runTest {
        val session = FakeSerialSession().apply {
            replyOnWrite = byteArrayOf(0x55)
        }
        val serial = access(session)

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)
        val result = serial.sendAndReceive(
            data = byteArrayOf(0x10),
            timeout = 400.milliseconds,
            idleTimeout = 40.milliseconds,
            hasFrameStart = { it.isNotEmpty() },
            isComplete = { false },
        )

        assertTrue(result.isSuccess)
        assertArrayEquals(byteArrayOf(0x55), result.getOrThrow())
        serial.disconnect()
    }

    @Test
    fun incomingDoesNotReceiveRequestReply() = runTest {
        val session = FakeSerialSession().apply {
            replyOnWrite = byteArrayOf(0x0A)
        }
        val serial = access(session)
        val incoming = mutableListOf<ByteArray>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            serial.incoming.collect { incoming += it }
        }

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)
        val result = serial.sendAndReceive(
            data = byteArrayOf(0x10),
            timeout = 300.milliseconds,
            idleTimeout = 40.milliseconds,
            isComplete = { it.isNotEmpty() },
        )

        assertTrue(result.isSuccess)
        assertTrue(incoming.isEmpty())
        collector.cancel()
        serial.disconnect()
    }

    @Test
    fun sequentialRequestsDoNotMixReplies() = runTest {
        val session = FakeSerialSession()
        val serial = access(session)

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)

        session.replyOnWrite = byteArrayOf(0x01)
        val first = serial.sendAndReceive(
            data = byteArrayOf(0x11),
            timeout = 300.milliseconds,
            idleTimeout = 40.milliseconds,
            isComplete = { it.isNotEmpty() },
        )

        session.replyOnWrite = byteArrayOf(0x02)
        val second = serial.sendAndReceive(
            data = byteArrayOf(0x22),
            timeout = 300.milliseconds,
            idleTimeout = 40.milliseconds,
            isComplete = { it.isNotEmpty() },
        )

        assertArrayEquals(byteArrayOf(0x01), first.getOrThrow())
        assertArrayEquals(byteArrayOf(0x02), second.getOrThrow())
        serial.disconnect()
    }

    @Test
    fun sendAndReceiveFailsWhenConnectFailed() = runTest {
        val session = FakeSerialSession().apply { openShouldFail = true }
        val serial = access(session)

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isFailure)
        val result = serial.sendAndReceive(
            data = byteArrayOf(0x10),
            timeout = 50.milliseconds,
            isComplete = { true },
        )

        assertTrue(result.isFailure)
        assertFalse(serial.isConnected)
    }

    @Test
    fun incomingReceivesPayloadOutsideRequest() = runTest {
        val session = FakeSerialSession()
        val serial = access(session)
        val received = async(UnconfinedTestDispatcher(testScheduler)) {
            serial.incoming.first()
        }

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)
        session.emit(byteArrayOf(0x42))

        assertArrayEquals(byteArrayOf(0x42), received.await())
        serial.disconnect()
    }

    @Test
    fun baudRateFromBpsRejectsUnknownValues() {
        assertEquals(BaudRate.B2400, BaudRate.fromBps(2400))
        assertEquals(null, BaudRate.fromBps(12345))
    }

    @Test
    fun disconnectStopsSendAndReceiveBeforeTimeout() = runTest {
        val serial = access(FakeSerialSession())

        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)
        val pending = async(UnconfinedTestDispatcher(testScheduler)) {
            serial.sendAndReceive(
                data = byteArrayOf(0x10),
                timeout = 5.seconds,
                idleTimeout = 5.seconds,
                isComplete = { false },
            )
        }

        serial.disconnect()
        val result = pending.await()

        assertTrue(result.isFailure)
        assertFalse(serial.isConnected)
    }

    @Test
    fun disconnectDuringConnectLeavesPortClosed() = runTest {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val session = FakeSerialSession().apply {
            onOpen = {
                started.countDown()
                release.await(2, TimeUnit.SECONDS)
            }
        }
        val serial = DefaultSerialModuleAccess(
            sessionFactory = { session },
            ioDispatcher = Dispatchers.IO,
        )

        val pending = async(Dispatchers.IO) {
            serial.connect("ttyS1", BaudRate.B9600)
        }
        assertTrue(withContext(Dispatchers.IO) { started.await(2, TimeUnit.SECONDS) })

        serial.disconnect()
        release.countDown()
        val result = pending.await()

        assertTrue(result.isFailure)
        assertFalse(serial.isConnected)
        assertFalse(session.isOpen)
    }

    @Test
    fun disconnectReturnsWhileCloseIsStillRunning() = runTest {
        val release = CountDownLatch(1)
        val session = FakeSerialSession().apply {
            onClose = { release.await(2, TimeUnit.SECONDS) }
        }
        val serial = DefaultSerialModuleAccess(
            sessionFactory = { session },
            ioDispatcher = Dispatchers.IO,
        )
        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)

        val startNs = System.nanoTime()
        serial.disconnect()
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        release.countDown()

        assertTrue("disconnect() blocked for $elapsedMs ms", elapsedMs < 500)
        assertFalse(serial.isConnected)
    }

    @Test
    fun connectWaitsForPreviousCloseBeforeOpening() = runTest {
        val release = CountDownLatch(1)
        val opened = CountDownLatch(1)
        val first = FakeSerialSession().apply {
            onClose = { release.await(2, TimeUnit.SECONDS) }
        }
        val second = FakeSerialSession().apply {
            onOpen = { opened.countDown() }
        }
        val sessions = ArrayDeque(listOf(first, second))
        val serial = DefaultSerialModuleAccess(
            sessionFactory = { sessions.removeFirst() },
            ioDispatcher = Dispatchers.IO,
        )
        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)

        val disconnecting = launch(Dispatchers.IO) { serial.disconnect() }
        withContext(Dispatchers.IO) { Thread.sleep(100) }
        val pending = async(Dispatchers.IO) { serial.connect("ttyS1", BaudRate.B9600) }

        assertFalse(withContext(Dispatchers.IO) { opened.await(300, TimeUnit.MILLISECONDS) })
        release.countDown()

        assertTrue(pending.await().isSuccess)
        disconnecting.join()
        serial.disconnect()
    }

    @Test
    fun payloadArrivingAfterDisconnectIsDropped() = runTest {
        val release = CountDownLatch(1)
        val session = FakeSerialSession().apply {
            onClose = { release.await(2, TimeUnit.SECONDS) }
        }
        val serial = DefaultSerialModuleAccess(
            sessionFactory = { session },
            ioDispatcher = Dispatchers.IO,
        )
        assertTrue(serial.connect("ttyS1", BaudRate.B9600).isSuccess)

        val disconnecting = launch(Dispatchers.IO) { serial.disconnect() }
        withContext(Dispatchers.IO) { Thread.sleep(100) }
        session.emit(byteArrayOf(0x42))
        release.countDown()
        disconnecting.join()

        val late = withContext(Dispatchers.IO) {
            withTimeoutOrNull(200) { serial.incoming.first() }
        }
        assertEquals(null, late)
    }

    private fun kotlinx.coroutines.test.TestScope.access(
        session: FakeSerialSession,
    ): DefaultSerialModuleAccess {
        return DefaultSerialModuleAccess(
            sessionFactory = { session },
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        )
    }
}
