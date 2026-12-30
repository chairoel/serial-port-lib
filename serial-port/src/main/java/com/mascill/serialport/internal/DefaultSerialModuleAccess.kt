package com.mascill.serialport.internal

import com.mascill.serialport.BaudRate
import com.mascill.serialport.Parity
import com.mascill.serialport.SerialModuleAccess
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeoutException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Default [SerialModuleAccess] backed by one [SerialSession].
 *
 * @param sessionFactory creates the session used by [connect]
 * @param portScanner lists device nodes
 * @param ioDispatcher dispatcher for blocking open, write, close, and shell work
 */
internal class DefaultSerialModuleAccess(
    private val sessionFactory: () -> SerialSession = { HelperSerialSession() },
    private val portScanner: PortScanner = ShellPortScanner(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SerialModuleAccess {

    private val incomingChannel = Channel<ByteArray>(
        capacity = INCOMING_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    override val incoming: Flow<ByteArray> = incomingChannel.receiveAsFlow()

    private val sessionLock = Mutex()
    private val writeMutex = Mutex()
    private val stateLock = Any()

    @Volatile
    private var session: SerialSession? = null

    @Volatile
    private var opening: SerialSession? = null

    @Volatile
    private var requestSink: Channel<ByteArray>? = null

    @Volatile
    private var connectGeneration: Int = 0

    /** Runs native close off the caller thread, so a slow driver cannot freeze it. */
    private val closeScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    /** Latest close started by [disconnect]; [connect] waits for it. Guarded by [stateLock]. */
    private var closing: Job? = null

    override val isConnected: Boolean
        get() = session?.isOpen == true

    override suspend fun connect(
        portName: String,
        baudRate: BaudRate,
        parity: Parity,
    ): Result<Unit> {
        return sessionLock.withLock {
            if (isConnected) {
                return@withLock Result.failure(
                    IllegalStateException("Port is already open. Call disconnect() first."),
                )
            }

            val generation: Int
            val previousClose: Job?
            synchronized(stateLock) {
                generation = connectGeneration
                previousClose = closing
            }
            // The device node must be released before it is opened again.
            previousClose?.join()

            val next = sessionFactory()
            synchronized(stateLock) {
                if (connectGeneration != generation) {
                    return@withLock Result.failure(IOException("Port disconnected"))
                }
                opening = next
            }
            try {
                withContext(ioDispatcher) {
                    next.open(
                        path = "/dev/$portName",
                        baudRate = baudRate.bps,
                        parity = parity.code,
                        // Drop bytes that arrive while this session is being closed.
                        onData = { if (connectGeneration == generation) onPayload(it) },
                    )
                }
                if (!currentCoroutineContext().isActive) {
                    // The catch block below closes the port on the IO dispatcher.
                    throw CancellationException("Connect cancelled after the port opened")
                }
                val published = synchronized(stateLock) {
                    if (connectGeneration == generation) {
                        clearIncoming()
                        session = next
                        opening = null
                        true
                    } else {
                        false
                    }
                }
                if (published) {
                    Result.success(Unit)
                } else {
                    // Close outside stateLock: disconnect() takes that lock on the caller thread.
                    withContext(NonCancellable + ioDispatcher) { closeQuietly(next) }
                    clearOpening(next)
                    Result.failure(IOException("Port disconnected"))
                }
            } catch (e: CancellationException) {
                withContext(NonCancellable + ioDispatcher) { closeQuietly(next) }
                clearOpening(next)
                throw e
            } catch (e: Exception) {
                withContext(NonCancellable + ioDispatcher) { closeQuietly(next) }
                clearOpening(next)
                Result.failure(e)
            }
        }
    }

    override suspend fun sendDataBytes(data: ByteArray): Result<Unit> {
        return writeMutex.withLock { writeOrFail(data) }
    }

    override suspend fun sendDataText(text: String): Result<Unit> {
        return sendDataBytes(text.toByteArray(Charsets.UTF_8))
    }

    override suspend fun sendAndReceive(
        data: ByteArray,
        timeout: Duration,
        idleTimeout: Duration,
        hasFrameStart: (ByteArray) -> Boolean,
        isComplete: (ByteArray) -> Boolean,
    ): Result<ByteArray> {
        return writeMutex.withLock {
            if (!isConnected) {
                return@withLock Result.failure(IOException("Port is not open"))
            }

            val request = Channel<ByteArray>(Channel.UNLIMITED)
            requestSink = request
            try {
                val writeResult = writeOrFail(data)
                if (writeResult.isFailure) {
                    return@withLock Result.failure(
                        writeResult.exceptionOrNull() ?: IOException("Write failed"),
                    )
                }
                collectReply(request, timeout, idleTimeout, hasFrameStart, isComplete)
            } finally {
                requestSink = null
                request.close()
            }
        }
    }

    override fun disconnect() {
        val sink: Channel<ByteArray>?
        synchronized(stateLock) {
            connectGeneration += 1
            val toClose = listOfNotNull(session, opening)
            session = null
            opening = null
            sink = requestSink
            requestSink = null
            if (toClose.isNotEmpty()) {
                val previous = closing
                closing = closeScope.launch {
                    previous?.join()
                    toClose.forEach(::closeQuietly)
                }
            }
        }
        sink?.close()
    }

    override fun clearIncoming() {
        while (incomingChannel.tryReceive().isSuccess) {
            // Drop leftover chunks.
        }
    }

    override suspend fun getListPort(): List<String> {
        return withContext(ioDispatcher) { portScanner.listPorts() }
    }

    override suspend fun getSerialDeviceTtyUSB(): String? {
        return withContext(ioDispatcher) { portScanner.findDockTtyUsb() }
    }

    private fun onPayload(payload: ByteArray) {
        val copy = payload.copyOf()
        val sink = requestSink
        if (sink != null) {
            sink.trySend(copy)
        } else {
            incomingChannel.trySend(copy)
        }
    }

    private suspend fun writeOrFail(data: ByteArray): Result<Unit> {
        val current = session
        if (current == null || !current.isOpen) {
            return Result.failure(IOException("Port is not open"))
        }
        return try {
            withContext(ioDispatcher) { current.write(data) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun collectReply(
        request: Channel<ByteArray>,
        timeout: Duration,
        idleTimeout: Duration,
        hasFrameStart: (ByteArray) -> Boolean,
        isComplete: (ByteArray) -> Boolean,
    ): Result<ByteArray> {
        val buffer = ByteArrayOutputStream()
        var frameStarted = false
        val deadlineNs = System.nanoTime() + timeout.inWholeNanoseconds

        while (true) {
            val remainingMs = (deadlineNs - System.nanoTime()) / 1_000_000L
            if (remainingMs <= 0L) break
            val waitMs = if (frameStarted) minOf(remainingMs, idleTimeout.inWholeMilliseconds) else remainingMs
            val chunk = try {
                withTimeoutOrNull(waitMs) { request.receive() } ?: break
            } catch (_: ClosedReceiveChannelException) {
                return Result.failure(IOException("Port disconnected"))
            }
            if (!isConnected) {
                return Result.failure(IOException("Port disconnected"))
            }
            buffer.write(chunk)
            val snapshot = buffer.toByteArray()
            if (isComplete(snapshot)) break
            if (!frameStarted) {
                frameStarted = hasFrameStart(snapshot)
            }
        }

        val bytes = buffer.toByteArray()
        return if (bytes.isEmpty()) {
            Result.failure(TimeoutException("No serial reply within $timeout"))
        } else {
            Result.success(bytes)
        }
    }

    private fun clearOpening(target: SerialSession) {
        synchronized(stateLock) {
            if (opening === target) {
                opening = null
            }
            if (session === target) {
                session = null
            }
        }
    }

    private fun closeQuietly(target: SerialSession?) {
        try {
            target?.close()
        } catch (_: Exception) {
        }
    }

    private companion object {
        const val INCOMING_CAPACITY = 256
    }
}
