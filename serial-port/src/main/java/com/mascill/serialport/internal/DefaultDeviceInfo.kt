package com.mascill.serialport.internal

import android.content.Context
import com.mascill.serialport.DeviceInfo
import com.mascill.serialport.HardwareSerialInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Default [DeviceInfo] that reads the serial on [Dispatchers.IO].
 *
 * @param reader blocking hardware-serial reader
 * @param ioDispatcher dispatcher used for the blocking read
 */
internal class DefaultDeviceInfo(
    private val reader: DeviceSerialReader = DeviceSerialReader(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : DeviceInfo {
    override suspend fun getHardwareSerialNumber(context: Context): HardwareSerialInfo? {
        return withContext(ioDispatcher) { reader.read(context) }
    }
}
