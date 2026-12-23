# Plan: pindahkan sisa perubahan `led-display-poc/serial-port` ke `serial-port-lib`

> **Sumber:** `led-display-poc/serial-port`  
> **Tujuan:** [https://github.com/chairoel/serial-port-lib](https://github.com/chairoel/serial-port-lib)  
> **Baseline repo asli saat plan ini ditulis:** `master` `71de689`, rilis JitPack **`v0.2.17`**  
> **Tanggal:** 22 Desember 2026  
> **Cara pakai:** kerjakan di clone `serial-port-lib`. Salin snippet di bawah ke file yang disebut. Jangan menimpa seluruh modul POC ke repo asli.

---

## Daftar isi

- [1. Ringkasan](#1-ringkasan)
- [2. Kondisi hari ini](#2-kondisi-hari-ini)
- [3. Yang sudah ada di repo asli — jangan dikerjakan ulang](#3-yang-sudah-ada-di-repo-asli--jangan-dikerjakan-ulang)
- [4. Yang tidak boleh disalin dari POC](#4-yang-tidak-boleh-disalin-dari-poc)
- [5. Pekerjaan yang masih perlu dipindah](#5-pekerjaan-yang-masih-perlu-dipindah)
- [6. Langkah 1 — `SerialHelper.send()` melempar error](#6-langkah-1--serialhelpersend-melempar-error)
- [7. Langkah 2 — API nomor seri hardware](#7-langkah-2--api-nomor-seri-hardware)
- [8. Langkah 3 — rapikan `sendDataSerial()`](#8-langkah-3--rapikansenddataserial)
- [9. Langkah 4 — dokumentasi README](#9-langkah-4--dokumentasi-readme)
- [10. Urutan branch, commit, dan rilis](#10-urutan-branch-commit-dan-rilis)
- [11. Checklist uji](#11-checklist-uji)
- [12. Setelah rilis: kembalikan hasilnya ke LED POC](#12-setelah-rilis-kembalikan-hasilnya-ke-led-poc)
- [13. Di luar scope](#13-di-luar-scope)

---

## 1. Ringkasan

Modul `led-display-poc/serial-port` pernah menjadi salinan kerja library. Sebagian perbaikannya sudah masuk `serial-port-lib` dan terbit sebagai **`v0.2.17`**.

Yang masih hanya ada di POC, dan masih perlu masuk repo asli:

| No | Perubahan | Jenis | Kenapa perlu |
|---|---|---|---|
| 1 | `SerialHelper.send()` melempar `IOException` | perbaikan perilaku | Pemanggil, termasuk LED POC, harus tahu kiriman gagal. Versi sekarang menelan error. |
| 2 | API nomor seri hardware | fitur baru | Teknisi perlu identitas unit Android, lengkap dengan sumber pembacaannya. |
| 3 | `sendDataSerial()` memakai `data.toCharArray()` | rapikan kode | Hasil sama dengan loop manual. Lebih pendek dan tidak mengubah perilaku kirim. |

Jangan menyalin seluruh folder POC. File native dan beberapa fungsi Kotlin di repo asli **sudah lebih maju** daripada salinan di LED POC.

Setelah dua perubahan library di langkah 1 dan 2 masuk `master`, rilis berikutnya kira-kira:

- langkah 1 saja → patch, misalnya `0.2.18`
- langkah 2 ikut → minor, misalnya `0.3.0`, karena ada `feat`

Jangan bump versi manual. Ikuti [docs/CONTRIBUTING.md](https://github.com/chairoel/serial-port-lib/blob/master/docs/CONTRIBUTING.md).

---

## 2. Kondisi hari ini

### 2.1 Repo asli

| Item | Nilai |
|---|---|
| Branch | `master` = `origin/master` |
| Commit | `71de689` Merge pull request #49 |
| Tag terakhir | `v0.2.17` |
| JitPack | `v0.2.17` dan `0.2.17` status `ok` |
| Versi manifest | `0.2.17` |

`v0.2.17` sudah membawa perbaikan yang kemarin masih hanya ada di branch `bug-fix/temp-fixed`, plus perbaikan native tambahan.

### 2.2 LED POC

`led-display-poc` masih memakai modul lokal:

```kotlin
implementation(project(":serial-port"))
```

Salinan itu **tertinggal** dari `v0.2.17` pada JNI/`SerialPort.c` dan `SerialHelper.setParity()`. Salinan itu **lebih maju** pada `send()` dan API nomor seri.

### 2.3 Dokumen yang sudah ada di repo asli

Fitur nomor seri sudah punya plan terpisah:

- `docs/dev/PLAN_HARDWARE_SERIAL_NUMBER.md`

Plan itu sudah di-merge sebagai docs. Implementasi kodenya belum ada di `master`. Langkah 2 di file ini mengikuti keputusan plan tersebut, terutama: **jangan pakai `ANDROID_ID` sebagai nomor seri hardware**.

---

## 3. Yang sudah ada di repo asli — jangan dikerjakan ulang

Perubahan berikut sudah ada di `v0.2.17`. Kalau file POC ditempel utuh, sebagian perbaikan ini justru hilang.

| Area | Sudah beres di `v0.2.17` |
|---|---|
| Native baudrate invalid | `close(fd)` sebelum return |
| Native XON/XOFF | flag ditulis ke `c_iflag` |
| Native data bit 6 | memakai `CS6` |
| Native `fd` | `fd` lokal, diteruskan ke `set_serial_port()` |
| Native RTS | `ctrlbits` diinisialisasi, hasil `TIOCMGET` dicek |
| Native `setParity()` | sudah diimplementasi |
| `SerialHelper.open()` | menolak double-open |
| `SerialHelper.close()` | `destroySend()` + stream di-null-kan |
| `SerialHelper.send()` | sudah `flush()`, tetapi masih menelan `IOException` |
| `SerialHelper.setParity()` | jika port terbuka, memanggil native `setParity()` |
| `ReadThread.stopReading()` | `interrupt()` |
| `SerialModuleAccess.connect()` | menolak jika port sudah terbuka |
| `getListPort()` log | memakai konstanta `TAG` dan field `CommandResult` yang benar |

Cukup verifikasi file-file itu tetap utuh setelah langkah di plan ini.

---

## 4. Yang tidak boleh disalin dari POC

### 4.1 Jangan timpa `serial-port/src/main/cpp/SerialPort.c`

Salinan POC masih memakai `int fd` global, `setParity()` kosong, dan `ioctl` RTS tanpa cek. Repo asli sudah memperbaiki itu.

Kalau file POC ditimpa, `v0.2.17` mundur.

### 4.2 Jangan timpa `SerialHelper.setParity()`

POC:

```kotlin
fun setParity(parity: Int) {
    iParity = parity
}
```

Repo asli:

```kotlin
fun setParity(parity: Int) {
    iParity = parity
    if (_isOpen) {
        mSerialPort?.setParity(parity)
    }
}
```

Biarkan versi repo asli.

### 4.3 Jangan salin log `getListPort()` dari POC

POC masih berisi log rusak:

```kotlin
Log.d("TAG", "getListPort commandOutput: $commandOutput")
Log.d("TAG", "getListPort commandResult: $")
```

Repo asli sudah benar. Biarkan.

### 4.4 Jangan salin terjemahan komentar sebagai pekerjaan utama

File berikut di POC hanya beda bahasa komentar:

- `SerialPort.kt`
- `BaudRates.kt`
- `ParityOptions.kt`
- `DataFormatUtils.kt`
- `DispatchQueueThread.kt`
- sebagian komentar `SerialHelper.kt`
- format `@Volatile` di `ReadThread.kt`

Itu tidak mengubah perilaku library. Lewati, kecuali memang ingin merapikan komentar di PR terpisah bertipe `docs` atau `chore`.

### 4.5 Jangan bawa fallback `ANDROID_ID` dari `DeviceSerialHelper` POC

Kode POC masih memakai:

```kotlin
val androidId = Settings.Secure.getString(
    context.contentResolver,
    Settings.Secure.ANDROID_ID
)
if (isValid(androidId)) {
    return HardwareSerialInfo(androidId, "ANDROID_ID")
}
```

`ANDROID_ID` adalah ID instalasi, bukan serial pabrik. Plan resmi di repo asli sudah menolak fallback itu. Snippet di langkah 2 sudah menghapusnya.

---

## 5. Pekerjaan yang masih perlu dipindah

Kerjakan di clone `serial-port-lib`, dari `master` terbaru.

Urutan yang disarankan: dua PR library terpisah.

1. **PR A — perbaikan kirim:** `SerialHelper.send()` dan pengaman `SendThread`
2. **PR B — fitur nomor seri:** konstanta, helper, API, README

Langkah 3 (`sendDataSerial`) boleh ikut PR A sebagai `refactor`, atau dilewati. Sample-app tidak wajib diubah untuk langkah 1. Sample-app untuk nomor seri mengikuti plan `PLAN_HARDWARE_SERIAL_NUMBER.md` dan boleh jadi PR terpisah karena tidak menaikkan versi library.

---

## 6. Langkah 1 — `SerialHelper.send()` melempar error

**File tujuan:** `serial-port/src/main/java/com/mascill/serialport/helper/SerialHelper.kt`  
**File pendamping:** `serial-port/src/main/java/com/mascill/serialport/helper/thread/SendThread.kt`

### 6.1 Kondisi sekarang di repo asli

```kotlin
fun send(bOutArray: ByteArray) {
    try {
        mOutputStream?.write(bOutArray)
        mOutputStream?.flush()
    } catch (e: IOException) {
        e.printStackTrace()
    }
}
```

`flush()` sudah ada sejak `v0.2.17`. Yang belum: error masih ditelan.

### 6.2 Kenapa perlu diubah

1. **Gagal kirim terlihat seperti sukses.** Jika stream `null`, atau `write()`/`flush()` gagal, fungsi tetap kembali normal. Pemanggil tidak bisa membedakan data yang benar-benar keluar dari data yang hilang.

2. **LED POC bergantung pada exception.** `SerialPortManager.writeOrThrow()` memanggil `controller.send(data)` di dalam `try/catch`. Kalau `send()` menelan error, UI bisa mencatat TX sukses padahal kabel atau port sudah putus. Protokol BX-5 lalu menunggu jawaban yang tidak akan datang, dan gejalanya terlihat seperti timeout RX.

3. **`sendHex()`, `sendTxt()`, dan `sendData()` ikut diam.** Ketiganya hanya membungkus `send()`. Sample-app memakai `sendDataSerial()`, yang sudah menangkap `Exception`. Setelah `send()` melempar, jalur itu akhirnya bisa melaporkan `SendData Failed`.

4. **Flush saja tidak cukup.** `v0.2.17` sudah mendorong data keluar dari buffer Java. Tanpa exception, pemanggil tetap tidak tahu flush itu gagal.

Ini perubahan perilaku. Pemanggil lama yang tidak menangkap error akan melihat exception. Tandai sebagai breaking change.

### 6.3 Snippet: ganti fungsi `send()`

Cari fungsi `send()` di `SerialHelper.kt`, ganti seluruh fungsinya menjadi:

```kotlin
@Throws(IOException::class)
fun send(bOutArray: ByteArray) {
    val out = mOutputStream ?: throw IOException("Serial output stream is null")
    out.write(bOutArray)
    out.flush()
}
```

Jangan ubah fungsi lain di file itu. Khususnya biarkan `setParity()` versi repo asli.

Hasil akhir di sekitar fungsi itu:

```kotlin
fun close() {
    mReadThread?.stopReading()
    mReadThread = null

    destroySend()

    mOutputStream = null
    mInputStream = null

    mSerialPort?.close()
    mSerialPort = null

    _isOpen = false
}

@Throws(IOException::class)
fun send(bOutArray: ByteArray) {
    val out = mOutputStream ?: throw IOException("Serial output stream is null")
    out.write(bOutArray)
    out.flush()
}

fun sendHex(sHex: String) {
    val bOutArray = DataFormatUtils.hexToByteArr(sHex)
    send(bOutArray)
}
```

`sendHex()`, `sendTxt()`, dan `sendData()` tidak perlu diubah. Mereka akan meneruskan `IOException` dari `send()`.

### 6.4 Kenapa `SendThread` ikut disentuh

`SerialHelper.open()` membuat:

```kotlin
sendProvider = { send(bLoopData) }
```

`SendThread.run()` memanggil `sendProvider()` tanpa `try/catch`:

```kotlin
if (killThread) break
sendProvider()
```

Setelah `send()` melempar, kegagalan kirim loop akan mematikan `SendThread`. Itu lebih jujur daripada diam, tetapi thread yang mati tanpa jejak menyulitkan sample-app. Tangkap error di dalam thread, catat, lalu lanjut atau berhenti dengan rapi.

### 6.5 Snippet: pengaman `SendThread`

**File:** `serial-port/src/main/java/com/mascill/serialport/helper/thread/SendThread.kt`

Ganti seluruh file menjadi:

```kotlin
package com.mascill.serialport.helper.thread

import java.lang.Object

class SendThread(
    private val sendProvider: () -> Unit,
    private val delayProvider: () -> Int
) : Thread() {

    @Volatile private var suspendFlag = true    // 控制线程的执行 (Control thread execution)
    @Volatile private var killThread = false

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
            try {
                sendProvider()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                sleep(delayProvider().toLong())
            } catch (e: InterruptedException) {
                e.printStackTrace()
            }
        }
    }

    // 线程暂停 (Thread pause)
    fun pauseThread() {
        suspendFlag = true
    }

    // 唤醒线程 (Wake up the thread)
    @Synchronized
    fun resumeThread() {
        suspendFlag = false
        (this as Object).notify()
    }

    // 终止线程 (Terminate a thread)
    fun killThread() {
        killThread = true
    }
}
```

Pemanggil langsung `serial.send(...)` tetap menerima exception. Hanya kirim loop di background yang ditahan supaya thread-nya tidak mati diam-diam.

### 6.6 Commit langkah 1

```text
fix(serial-port)!: throw IOException from SerialHelper.send()

BREAKING CHANGE: send(), sendHex(), sendTxt(), and sendData() now throw
IOException when the output stream is missing or the write/flush fails.
Callers must catch the error instead of assuming the bytes were written.
```

---

## 7. Langkah 2 — API nomor seri hardware

**Kenapa perlu**

Library sudah bisa membuka port dan mendaftar `/dev/tty*`. Itu nama node, bukan identitas unit. Di lapangan, dua papan bisa memakai app yang sama. Tanpa API ini, teknisi harus `adb shell getprop ro.serialno` secara manual, lalu mencocokkan stiker bodi.

API ini membaca **nomor seri perangkat Android yang menjalankan app**. Bukan serial alat yang dicolok ke kabel serial.

`HardwareSerialInfo.source` ikut dikembalikan supaya hasil bisa diaudit: nilai dari `ro.serialno`, sysfs, atau framework.

Panggilan ini blocking karena memakai shell. Pemanggil wajib memakai background thread, sama seperti `getListPort()`.

### 7.1 Tambah konstanta

**File:** `serial-port/src/main/java/com/mascill/serialport/constant/SerialAccess.kt`

Ganti seluruh file menjadi:

```kotlin
package com.mascill.serialport.constant

object SerialAccess {
   const val USB_DEVICE_PATH =
        "devices/platform/soc/4e00000.ssusb/4e00000.dwc3/xhci-hcd.2.auto/usb1/1-1/1-1.5/1-1.5:1.0"
    const val LIST_TTY_COMMAND = "ls -la /sys/class/tty/"
    const val TTY_USB_PATTERN = "ttyUSB(\\d+)"
    const val LIST_PORT_COMMAND_EXEC = "ls -l /sys/class/tty/tty*"
    const val LIST_PORT_PATTERN = "/sys/class/tty/(\\w+) -> .*?/tty/(\\w+)"
    const val SERIAL_PROP_RO_SERIALNO = "getprop ro.serialno"
    const val SERIAL_PROP_RO_BOOT_SERIALNO = "getprop ro.boot.serialno"
    const val SERIAL_SYSFS_ANDROID_USB = "/sys/class/android_usb/android0/iSerial"
}
```

Jangan ubah konstanta listing port dan dock. Path USB di atas khusus board yang sudah dipakai library.

Akhiri file dengan newline.

### 7.2 Buat file baru `DeviceSerialHelper.kt`

**File baru:** `serial-port/src/main/java/com/mascill/serialport/helper/DeviceSerialHelper.kt`

Salin utuh:

```kotlin
package com.mascill.serialport.helper

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import com.mascill.serialport.constant.SerialAccess
import com.mascill.serialport.helper.ShellUtils.execCommand

/**
 * Hasil baca nomor seri perangkat Android.
 *
 * @property value nomor seri, atau `unknown` jika semua sumber hardware gagal
 * @property source nama sumber yang berhasil, atau `none` jika gagal
 */
data class HardwareSerialInfo(
    val value: String,
    val source: String
)

/**
 * Membaca nomor seri perangkat Android yang menjalankan proses ini.
 *
 * Ini identitas unit Android, bukan nama port `/dev/tty*` dan bukan serial
 * alat eksternal di kabel serial.
 *
 * Fungsi ini blocking karena memakai shell `getprop` / `cat`.
 * Panggil dari background thread.
 *
 * Urutan sumber:
 * 1. `ro.serialno`
 * 2. `ro.boot.serialno`
 * 3. `/sys/class/android_usb/android0/iSerial`
 * 4. `Build.getSerial()` pada API 26+, atau `Build.SERIAL` di bawahnya
 *
 * `ANDROID_ID` tidak dipakai. Jika semua sumber gagal, hasilnya
 * `unknown` / `none`.
 */
object DeviceSerialHelper {

    private const val UNKNOWN = "unknown"

    fun getHardwareSerial(context: Context): HardwareSerialInfo {
        readFromProperty(SerialAccess.SERIAL_PROP_RO_SERIALNO)?.let {
            return HardwareSerialInfo(it, "ro.serialno")
        }
        readFromProperty(SerialAccess.SERIAL_PROP_RO_BOOT_SERIALNO)?.let {
            return HardwareSerialInfo(it, "ro.boot.serialno")
        }
        readFromSysfs(SerialAccess.SERIAL_SYSFS_ANDROID_USB)?.let {
            return HardwareSerialInfo(it, "android_usb")
        }
        val fromBuild = readFromBuild()
        if (isValid(fromBuild)) {
            return HardwareSerialInfo(fromBuild, "Build.getSerial")
        }
        return HardwareSerialInfo(UNKNOWN, "none")
    }

    private fun readFromProperty(command: String): String? {
        val result = execCommand(command, false)
        return result.successMsg?.trim()?.takeIf { isValid(it) }
    }

    private fun readFromSysfs(path: String): String? {
        val result = execCommand("cat $path", false)
        return result.successMsg?.trim()?.takeIf { isValid(it) }
    }

    @SuppressLint("HardwareIds")
    private fun readFromBuild(): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Build.getSerial()
            } else {
                @Suppress("DEPRECATION")
                Build.SERIAL
            }
        } catch (_: SecurityException) {
            UNKNOWN
        }
    }

    private fun isValid(value: String?): Boolean {
        val serial = value?.trim().orEmpty()
        return serial.isNotEmpty() &&
            !serial.equals(UNKNOWN, ignoreCase = true) &&
            !serial.equals("null", ignoreCase = true)
    }
}
```

`context` tetap ada di tanda tangan supaya API pemanggil tidak pecah jika nanti permission atau sumber lain membutuhkan `Context`. Saat ini pembacaan tidak memakai `ANDROID_ID`, jadi `context` belum dibaca. Itu disengaja.

Kenapa urutan ini:

1. **`ro.serialno`** — paling umum di board industri, mudah dicek dengan `adb`.
2. **`ro.boot.serialno`** — cadangan jika properti pertama kosong.
3. **sysfs `iSerial`** — cadangan board lama. Banyak perangkat modern tidak punya path ini; helper harus lanjut, bukan crash.
4. **`Build.getSerial()` / `Build.SERIAL`** — cadangan framework. Di Android 10+ sering ditolak untuk app biasa, jadi tidak boleh menjadi satu-satunya jalur.
5. **`unknown` / `none`** — lebih aman daripada mengarang identitas.

Library **tidak** menambah `READ_PHONE_STATE` ke `serial-port/src/main/AndroidManifest.xml`. Permission adalah tanggung jawab app pemakai. Helper sudah menangkap `SecurityException`.

Shell dijalankan tanpa root, sama seperti `getListPort()`:

```kotlin
execCommand(command, false)
```

### 7.3 Tambah API di `SerialModuleAccess`

**File:** `serial-port/src/main/java/com/mascill/serialport/access/SerialModuleAccess.kt`

Tambah import:

```kotlin
import android.content.Context
import com.mascill.serialport.helper.DeviceSerialHelper
import com.mascill.serialport.helper.HardwareSerialInfo
```

Import `android.util.Log` dan konstanta `TAG` yang sudah ada **dipertahankan**.

Tambah fungsi ini di dalam class, setelah `getSerialDeviceTtyUSB()`:

```kotlin
/**
 * Membaca nomor seri perangkat Android.
 *
 * Fungsi ini blocking karena memakai shell. Panggil dari background thread.
 *
 * Ini identitas unit Android, bukan nama port serial.
 *
 * @return [HardwareSerialInfo] berisi nilai dan sumber pembacaan.
 * Jika semua sumber hardware gagal, value `unknown` dan source `none`.
 */
fun getHardwareSerialNumber(context: Context): HardwareSerialInfo {
    return DeviceSerialHelper.getHardwareSerial(context)
}
```

Jangan ganti log `getListPort()` yang sudah benar di repo asli.

### 7.4 File `SerialModuleAccess.kt` utuh setelah langkah 2 dan 3

Jika langkah 3 juga dikerjakan, file akhirnya:

```kotlin
package com.mascill.serialport.access

import android.content.Context
import android.util.Log
import com.mascill.serialport.constant.SerialAccess
import com.mascill.serialport.helper.DeviceSerialHelper
import com.mascill.serialport.helper.HardwareSerialInfo
import com.mascill.serialport.helper.SerialHelper
import com.mascill.serialport.helper.ShellUtils.execCommand
import java.util.regex.Matcher
import java.util.regex.Pattern


class SerialModuleAccess {

    companion object {
        private const val TAG = "SerialModuleAccess"
    }

    fun connect(
        serialControl: SerialHelper,
        portName: String,
        baudRate: Int,
        result: (Boolean, String) -> Unit
    ) {
        try {
            if (serialControl.isOpen) {
                result(false, "Port is already open. Call close() first.")
                return
            }

            val port = "/dev/$portName"
            serialControl.setPort(port)
            serialControl.setBaudRate(baudRate)
            serialControl.setParity(0)
            serialControl.open()
            result(true, "Connected") // isConnected
        } catch (e: Exception) {
            val errorMessage = "Connection failed: ${e.toString()}"
            result(false, errorMessage)
        }
    }

    // sendData
    fun sendDataSerial(
        serialControl: SerialHelper,
        data: String,
        result: (Boolean, String) -> Unit
    ) {
        try {
            sendPortData(serialControl, data.toCharArray())
            result(true, "SendData Successfully")
        } catch (e: Exception) {
            val errorMessage = "SendData Failed  ${e.message}"
            result(false, errorMessage)
        }
    }

    private fun sendPortData(comPort: SerialHelper?, sOut: CharArray) {
        if (comPort != null && comPort.isOpen) {
            comPort.sendData(sOut, true)
        } else {
            throw Exception("Port tidak tersedia atau belum terbuka")
        }
    }

    // getListPort
    fun getListPort(): MutableList<String?> {
        val commandResult = execCommand(SerialAccess.LIST_PORT_COMMAND_EXEC, false)
        val pattern: Pattern = Pattern.compile(SerialAccess.LIST_PORT_PATTERN)
        val detectedPorts: MutableList<String?> = ArrayList()

        if (commandResult.result == 0) {
            val commandOutput = commandResult.successMsg

            Log.d(TAG, "getListPort commandOutput: $commandOutput")
            // CommandResult bukan data class, jadi field dicetak eksplisit
            // (successMsg sudah dicetak di baris di atas).
            Log.d(
                TAG,
                "getListPort commandResult: result=${commandResult.result}, errorMsg=${commandResult.errorMsg}"
            )

            if (commandOutput == null) {
                return mutableListOf("unknown")
            }

            val matcher: Matcher = pattern.matcher(commandOutput)

            while (matcher.find()) {
                val ttyDeviceName = matcher.group(1)
                detectedPorts.add(ttyDeviceName)
            }
        }

        return if (detectedPorts.isEmpty()) mutableListOf("unknown") else detectedPorts
    }

    fun getSerialDeviceTtyUSB(): String {
        val result = execCommand(SerialAccess.LIST_TTY_COMMAND, false)
        if (result.result != 0 || result.successMsg == null) {
            return "unknown"
        }

        val lines =
            result.successMsg!!.split("\n".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        val ttyUSBPattern = Pattern.compile(SerialAccess.TTY_USB_PATTERN)

        for (line in lines) {
            if (!line.contains(SerialAccess.USB_DEVICE_PATH)) {
                continue
            }

            val matcher = ttyUSBPattern.matcher(line)
            if (matcher.find()) {
                return matcher.group()
            }
        }

        return "unknown"
    }

    /**
     * Membaca nomor seri perangkat Android.
     *
     * Fungsi ini blocking karena memakai shell. Panggil dari background thread.
     *
     * Ini identitas unit Android, bukan nama port serial.
     *
     * @return [HardwareSerialInfo] berisi nilai dan sumber pembacaan.
     * Jika semua sumber hardware gagal, value `unknown` dan source `none`.
     */
    fun getHardwareSerialNumber(context: Context): HardwareSerialInfo {
        return DeviceSerialHelper.getHardwareSerial(context)
    }
}
```

Kalau langkah 3 dilewati, pakai file yang sama, tetapi kembalikan isi `sendDataSerial()` ke loop manual yang sekarang ada di `master`.

### 7.5 Contoh pemakaian untuk consumer

```kotlin
thread {
    val info = SerialModuleAccess().getHardwareSerialNumber(applicationContext)
    Log.i("SerialNo", "value=${info.value} source=${info.source}")
}
```

Jangan panggil di main thread.

### 7.6 Commit langkah 2

```text
feat(serial-port): read device hardware serial number

Expose a blocking API that returns the Android device serial and the
source used to read it, so consumers can identify the unit.
```

---

## 8. Langkah 3 — rapikan `sendDataSerial()`

**File:** `serial-port/src/main/java/com/mascill/serialport/access/SerialModuleAccess.kt`  
**Sifat:** refactor. Perilaku kirim sama.

### 8.1 Kode sekarang di repo asli

```kotlin
val t: CharSequence = data
val text = CharArray(t.length)
for (i in 0..<t.length) {
    text[i] = t[i]
}
sendPortData(serialControl, text)
```

### 8.2 Kenapa boleh dirapikan

Loop itu hanya menyalin `String` ke `CharArray`. `data.toCharArray()` melakukan hal yang sama. LED POC sudah memakai bentuk pendek itu.

Jangan tambahkan log debug kirim data. Plan nomor seri di repo asli sudah meminta logging itu tidak ikut.

### 8.3 Snippet

```kotlin
fun sendDataSerial(
    serialControl: SerialHelper,
    data: String,
    result: (Boolean, String) -> Unit
) {
    try {
        sendPortData(serialControl, data.toCharArray())
        result(true, "SendData Successfully")
    } catch (e: Exception) {
        val errorMessage = "SendData Failed  ${e.message}"
        result(false, errorMessage)
    }
}
```

Setelah langkah 1, `sendData()` bisa melempar `IOException`. Blok `catch (e: Exception)` di atas sudah menangkapnya, lalu callback menerima `ok = false`. Sample-app yang memakai `sendDataSerial()` tidak perlu diubah untuk langkah ini.

### 8.4 Commit langkah 3

```text
refactor(serial-port): copy sendDataSerial payload with toCharArray
```

Boleh digabung ke PR langkah 1. Jangan digabung ke PR nomor seri.

---

## 9. Langkah 4 — dokumentasi README

**File:** `README.md`  
**Commit:** `docs: document send errors and hardware serial API`

Tambahkan setelah bagian Usage Example.

### 9.1 Error kirim

```markdown
### Send errors

`SerialHelper.send()`, `sendHex()`, `sendTxt()`, and `sendData()` throw
`IOException` if the port is not open or the write/flush fails.

```kotlin
try {
    serial.send(byteArrayOf(0x01, 0x02))
} catch (e: IOException) {
    // The bytes were not written. Do not treat this as a successful TX.
}
```
```

### 9.2 Nomor seri

```markdown
### Device hardware serial number

This API reads the serial number of the **Android device running the app**.
It does not read the name of `/dev/tty*` and it does not read the serial
number of an external device on the serial cable.

The call is blocking because it uses shell commands. Run it on a background thread.

```kotlin
thread {
    val info = SerialModuleAccess().getHardwareSerialNumber(applicationContext)
    // info.value  = serial, or "unknown"
    // info.source = "ro.serialno", "ro.boot.serialno", "android_usb",
    //               "Build.getSerial", or "none"
}
```

Read order: `ro.serialno`, `ro.boot.serialno`, USB sysfs `iSerial`, then
`Build.getSerial()` / `Build.SERIAL`. `ANDROID_ID` is not used.

The library does not declare `READ_PHONE_STATE`. If the consumer wants the
`Build.getSerial()` fallback on Android 8+, the app must declare and request
that permission. If `getprop` already succeeds, the framework fallback is
not needed.
```

README tidak menaikkan versi library. Pakai commit `docs`.

---

## 10. Urutan branch, commit, dan rilis

Ikuti contributing guide repo asli.

### 10.1 Branch

```text
master
  ├─ fix/serial-helper-send-throws
  └─ feat/check-serial-number
```

Jangan campur keduanya dalam satu PR.

### 10.2 Perintah awal

```bash
cd /path/to/serial-port-lib
git checkout master
git pull origin master
git checkout -b fix/serial-helper-send-throws
```

Setelah PR A merge:

```bash
git checkout master
git pull origin master
git checkout -b feat/check-serial-number
```

### 10.3 Build lokal sebelum PR

```bash
./gradlew :serial-port:assembleRelease :sample-app:assembleDebug
```

Keduanya harus sukses. Perubahan `serial-port/**` menjalankan CI library dan sample-app.

### 10.4 Dampak versi

Versi sekarang: `0.2.17`.

| PR yang di-merge ke master | Isi rilis berikutnya |
|---|---|
| hanya langkah 1 (`fix!`) | MAJOR `1.0.0`, karena breaking change |
| langkah 1 tanpa menandai breaking, hanya `fix` | PATCH `0.2.18` |
| langkah 2 (`feat`) | MINOR `0.3.0` |
| langkah 1 breaking + langkah 2 | MAJOR `1.0.0` |

Pilih satu kebijakan sebelum merge langkah 1:

- **Disarankan:** tandai breaking, karena pemanggil lama bisa crash jika tidak menangkap `IOException`.
- Jika semua consumer internal sudah siap dan ingin tetap `0.x`, tulis di PR bahwa perilaku berubah, lalu putuskan sadar apakah memakai `!`.

Jangan merge Release PR hanya untuk mencoba CI. JitPack baru berubah setelah tag rilis.

### 10.5 Contoh deskripsi PR A

```markdown
## Summary
- Make SerialHelper.send() throw IOException instead of swallowing write/flush errors.
- Catch send failures inside SendThread so loop-send does not kill the thread silently.

## Test plan
- [ ] `./gradlew :serial-port:assembleRelease`
- [ ] `./gradlew :sample-app:assembleDebug`
- [ ] Connect sample-app, send text, confirm RX still works
- [ ] Close the port, call send(), confirm IOException
```

### 10.6 Contoh deskripsi PR B

```markdown
## Summary
- Add SerialModuleAccess.getHardwareSerialNumber(context).
- Return both the serial value and the source used to read it.
- Do not use ANDROID_ID as a hardware serial number.

## Test plan
- [ ] `./gradlew :serial-port:assembleRelease`
- [ ] Compare result with `adb shell getprop ro.serialno`
- [ ] Confirm a missing sysfs path does not crash
```

---

## 11. Checklist uji

### 11.1 Build

- [ ] `./gradlew :serial-port:assembleRelease` sukses
- [ ] `./gradlew :sample-app:assembleDebug` sukses
- [ ] `SerialPort.c` di repo asli tidak berubah oleh pekerjaan ini
- [ ] `SerialHelper.setParity()` masih memanggil native jika port terbuka

### 11.2 Kirim data

- [ ] Sample-app connect, kirim teks, data tampil di sisi terima
- [ ] Setelah `close()`, `send()` melempar `IOException`
- [ ] `sendDataSerial()` pada port tertutup mengembalikan `ok = false`
- [ ] Loop send sample-app tidak membuat proses crash jika write gagal

Uji cepat dari app consumer:

```kotlin
serial.close()
try {
    serial.send(byteArrayOf(0x00))
    error("send() should have thrown")
} catch (e: IOException) {
    // expected
}
```

### 11.3 Nomor seri di perangkat

```bash
adb shell getprop ro.serialno
adb shell getprop ro.boot.serialno
adb shell cat /sys/class/android_usb/android0/iSerial
```

- [ ] Jika `ro.serialno` terisi, API mengembalikan nilai itu dengan `source = ro.serialno`
- [ ] Path sysfs yang tidak ada tidak membuat crash
- [ ] Jika semua sumber hardware gagal, hasil `unknown` / `none`
- [ ] `ANDROID_ID` tidak muncul sebagai nomor seri
- [ ] Pemanggilan diulang menghasilkan nilai yang sama selama board tidak diganti

### 11.4 Yang tidak boleh regresi

- [ ] Listing port tetap jalan
- [ ] Mode dock `getSerialDeviceTtyUSB()` tetap jalan
- [ ] Double-open tetap ditolak
- [ ] `close()` tetap membereskan `SendThread` dan stream
- [ ] Native `setParity()` tetap ada

---

## 12. Setelah rilis: kembalikan hasilnya ke LED POC

Setelah tag baru terbit di JitPack, LED POC sebaiknya berhenti memakai salinan modul yang tertinggal.

Urutan yang aman:

1. Selesaikan PR di `serial-port-lib` dan merge Release PR.
2. Tunggu JitPack membangun tag baru.
3. Di `led-display-poc`, ganti `implementation(project(":serial-port"))` menjadi dependency JitPack, **atau** salin balik modul dari tag baru ke `led-display-poc/serial-port`.
4. Pastikan salinan POC mendapat perbaikan native `v0.2.17` yang saat ini belum ada di modul lokal: `fd` lokal, `setParity()` native, cek `TIOCMGET`.
5. Pastikan `SerialPortManager` tetap menangkap exception dari `send()`.

Jangan menyalin modul POC saat ini ke repo asli sebagai jalan pintas. Arah yang benar: repo asli menjadi sumber, LED POC menjadi pemakai.

Koordinat JitPack:

```kotlin
implementation("com.github.chairoel:serial-port-lib:v0.2.17")
```

Ganti versinya setelah rilis baru terbit. Tambahkan `maven { url = uri("https://jitpack.io") }` jika LED POC nanti tidak lagi memakai modul lokal.

---

## 13. Di luar scope

1. Menyalin terjemahan komentar POC
2. Menimpa `SerialPort.c` dari POC
3. UI nomor seri di sample-app — ikuti `docs/dev/PLAN_HARDWARE_SERIAL_NUMBER.md` di PR sample-app terpisah
4. Membaca serial alat eksternal di kabel serial
5. Mengunggah nomor seri ke backend
6. Mengganti LED POC ke JitPack di dalam plan ini
7. Bump versi atau membuat tag manual

---

## Lampiran A — peta file

| File di `serial-port-lib` | Tindakan |
|---|---|
| `serial-port/.../helper/SerialHelper.kt` | Ganti hanya `send()` |
| `serial-port/.../helper/thread/SendThread.kt` | Tangkap exception dari `sendProvider()` |
| `serial-port/.../constant/SerialAccess.kt` | Tambah 3 konstanta serial |
| `serial-port/.../helper/DeviceSerialHelper.kt` | File baru |
| `serial-port/.../access/SerialModuleAccess.kt` | Tambah API; opsional rapikan `sendDataSerial()` |
| `serial-port/.../cpp/SerialPort.c` | Jangan diubah |
| `serial-port/.../SerialPort.kt` | Jangan diubah |
| `serial-port/.../helper/thread/ReadThread.kt` | Jangan diubah |
| `README.md` | Dokumentasikan error kirim dan API nomor seri |

## Lampiran B — cuplikan sumber POC untuk `send()`

Ini kode yang sedang dipakai LED POC, dan yang menjadi dasar langkah 1:

```kotlin
fun send(bOutArray: ByteArray) {
    val out = mOutputStream ?: throw IOException("Serial output stream is null")
    out.write(bOutArray)
    out.flush()
}
```

`SendThread` di POC belum menangkap exception itu. Plan ini menambah pengaman tersebut di repo asli.

## Lampiran C — kriteria selesai

Pekerjaan dianggap selesai jika:

1. `send()` di repo asli melempar `IOException` saat gagal.
2. `SendThread` tidak mati tanpa jejak karena error kirim loop.
3. API nomor seri ada, mengembalikan `value` + `source`, tanpa `ANDROID_ID`.
4. File native `v0.2.17` tetap utuh.
5. README menjelaskan kedua perilaku baru.
6. CI library dan sample-app hijau.
7. Hasil `ro.serialno` di perangkat cocok dengan `adb`.
