package com.mascill.serialport.internal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceSerialReaderTest {
    @Test
    fun rejectsEmptyUnknownAndNullText() {
        assertFalse(DeviceSerialReader.isValid(null))
        assertFalse(DeviceSerialReader.isValid(""))
        assertFalse(DeviceSerialReader.isValid(" unknown "))
        assertFalse(DeviceSerialReader.isValid("null"))
        assertTrue(DeviceSerialReader.isValid("A10ST123"))
    }
}
