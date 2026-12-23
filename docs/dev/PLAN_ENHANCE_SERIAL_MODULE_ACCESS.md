# Plan: komunikasi serial BX-5 hanya lewat `SerialModuleAccess`

> **Tanggal:** 22 Desember 2026
> **Library:** [chairoel/serial-port-lib](https://github.com/chairoel/serial-port-lib), baseline `master` `71de689` (`v0.2.17`)
> **Consumer:** `led-display-poc`
> **Aturan:** project yang memakai `serial-port-lib` hanya boleh mengaksesnya lewat `SerialModuleAccess`.

## 1. Masalah

LED POC belum mengikuti aturan itu:

| File di `app` | Pelanggaran |
|---|---|
| `serial/BidirectionalSerialController.kt` | Mewarisi `SerialHelper` langsung |
| `serial/SerialPortManager.kt` | Memanggil `controller.send()`, `isOpen`, `destroySend()`, `close()` |

Yang sudah benar hanya `getListPort()` dan `connect()`.

Aturan ini **belum bisa dipenuhi** dengan `v0.2.17`, karena `SerialModuleAccess` di sana belum lengkap:

| Kebutuhan BX-5 | Di `v0.2.17` |
|---|---|
| Buka port | `connect()` meminta objek `SerialHelper` dari pemanggil |
| Kirim byte biner | Tidak ada. `sendDataSerial()` hanya menerima `String` |
| Tahu kirim gagal | Tidak bisa. `SerialHelper.send()` menelan `IOException` |
| Terima byte | Tidak ada. Harus mewarisi `SerialHelper` atau memakai `SerialControl` |
| Tutup port | Tidak ada |
| Status terbuka | Tidak ada |

Jadi urutannya: lengkapi `SerialModuleAccess` di library, rilis, baru pindahkan LED POC.

## 2. Pembagian tanggung jawab

```text
bx-communication   protokol BX-5, hanya mengenal BxTransport      (tidak berubah)
        │
SerialPortManager  turnaround 20 ms, idle 200 ms, timeout, antrian RX, log
        │
SerialModuleAccess buka, kirim byte, terima byte, tutup            (ditambah)
        │
SerialHelper, ReadThread, JNI                                      (internal library)
```

Library tetap tidak tahu apa pun tentang BX-5. Framing, `A5`, `BodyLen`, dan timing RS-485 tetap di app.

## 3. API baru

Semua bersifat tambahan. API lama tidak diubah tanda tangannya, jadi sample-app tetap jalan.

| API | Arti |
|---|---|
| `connect(portName, baudRate, onData, result)` | Buka `/dev/<portName>`, 8N1. `onData` menerima payload tanpa byte indeks port |
| `sendDataBytes(data, result)` | Kirim byte mentah. `ok = false` jika port tertutup atau write/flush gagal |
| `disconnect()` | Tutup port. Aman dipanggil berulang |
| `isConnected` | Status port |

Satu instance `SerialModuleAccess` memegang satu port.

`onData` dipanggil di `ReadThread`, bukan main thread. `result` dipanggil sinkron di thread pemanggil.

---

## 4. Langkah A — library `serial-port-lib`

Branch: `feat/serial-module-access-bytes`, dari `master` terbaru.

Path di bawah relatif terhadap `serial-port/src/main/java/com/mascill/serialport/`.

### 4.1 `helper/SerialHelper.kt` — jalur tulis yang melempar error

Tambahkan di bawah `send()`. `send()` sendiri **tidak diubah**.

```kotlin
/** Seperti [send], tetapi kegagalan diteruskan ke pemanggil. */
@Throws(IOException::class)
internal fun writeBytes(data: ByteArray) {
    val out = mOutputStream ?: throw IOException("Serial output stream is null")
    out.write(data)
    out.flush()
}
```

Karena `send()` tetap sama, tidak ada breaking change.

### 4.2 File baru `access/CallbackSerialHelper.kt`

```kotlin
package com.mascill.serialport.access

import android.util.Log
import com.mascill.serialport.helper.SerialHelper

/** Meneruskan data RX ke callback, tanpa byte indeks port. */
internal class CallbackSerialHelper(
    private val onData: (ByteArray) -> Unit
) : SerialHelper() {

    override fun onDataReceived(comRecData: ByteArray) {
        if (comRecData.size <= 1) return
        try {
            onData(comRecData.copyOfRange(1, comRecData.size))
        } catch (e: Exception) {
            // Tanpa ini, exception dari consumer menghentikan ReadThread.
            Log.e("SerialModuleAccess", "onData callback failed", e)
        }
    }
}
```

### 4.3 `access/SerialModuleAccess.kt` — tambahkan di dalam class

Import baru:

```kotlin
import java.io.IOException
```

Isi:

```kotlin
@Volatile
private var session: CallbackSerialHelper? = null

val isConnected: Boolean get() = session?.isOpen == true

@Synchronized
fun connect(
    portName: String,
    baudRate: Int,
    onData: (ByteArray) -> Unit,
    result: (Boolean, String) -> Unit
) {
    if (isConnected) {
        result(false, "Port is already open. Call disconnect() first.")
        return
    }

    val helper = CallbackSerialHelper(onData)
    var outcome = false to "Connection failed"
    connect(helper, portName, baudRate) { ok, msg -> outcome = ok to msg }

    if (outcome.first) session = helper
    result(outcome.first, outcome.second)
}

fun sendDataBytes(data: ByteArray, result: (Boolean, String) -> Unit) {
    val helper = session
    if (helper == null || !helper.isOpen) {
        result(false, "Port tidak tersedia atau belum terbuka")
        return
    }

    val error = try {
        helper.writeBytes(data)
        null
    } catch (e: IOException) {
        e
    }

    // result() sengaja di luar try, supaya exception dari consumer tidak tertangkap di sini.
    if (error == null) {
        result(true, "SendData Successfully")
    } else {
        result(false, "SendData Failed  ${error.message}")
    }
}

@Synchronized
fun disconnect() {
    session?.close()
    session = null
}
```

### 4.4 Perbaiki `sendDataSerial()` yang melaporkan sukses palsu

Di `sendPortData()`, ganti:

```kotlin
comPort.sendData(sOut, true)
```

menjadi:

```kotlin
comPort.writeBytes(DataFormatUtils.getBytes(sOut))
```

Tambahkan `import com.mascill.serialport.helper.DataFormatUtils`. `catch (e: Exception)` di `sendDataSerial()` sudah menangani sisanya.

### 4.5 README

Ganti contoh utama di bagian Usage Example dengan jalur `SerialModuleAccess`:

```kotlin
val serial = SerialModuleAccess()

serial.connect("ttyS1", 57600, onData = { bytes -> /* RX */ }) { ok, msg -> }
serial.sendDataBytes(byteArrayOf(0x01, 0x02)) { ok, msg -> }
serial.disconnect()
```

`portName` ditulis tanpa `/dev/`.

### 4.6 Commit

```text
feat(serial-port): add byte-level session API to SerialModuleAccess
fix(serial-port): report write failures from sendDataSerial
docs: show SerialModuleAccess usage in README
```

Rilis berikutnya menjadi `0.3.0`. Ikuti [CONTRIBUTING.md](https://github.com/chairoel/serial-port-lib/blob/master/docs/CONTRIBUTING.md), jangan bump versi manual.

---

## 5. Langkah B — uji dari LED POC sebelum rilis

Di clone library:

```bash
./gradlew :serial-port:assembleRelease :sample-app:assembleDebug
./gradlew :serial-port:publishToMavenLocal -PVERSION_NAME=0.3.0-SNAPSHOT
```

Di `led-display-poc/settings.gradle.kts`, sementara:

```kotlin
repositories {
    mavenLocal()
    google()
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
}
```

Lalu kerjakan langkah C memakai versi `0.3.0-SNAPSHOT`, dan jalankan checklist di bagian 7. Kalau lolos, merge PR dan Release PR.

---

## 6. Langkah C — pindahkan LED POC

### 6.1 Dependency

`app/build.gradle.kts`:

```kotlin
// implementation(project(":serial-port"))
implementation("com.github.chairoel:serial-port-lib:v0.3.0")
```

Pakai nomor tag yang benar-benar terbit. Hapus `include(":serial-port")` di `settings.gradle.kts`, dan `mavenLocal()` setelah rilis.

Versi AGP (`8.11.1`) dan Kotlin (`2.0.21`) kedua project sama.

### 6.2 Hapus `BidirectionalSerialController.kt`

Antrian RX pindah ke `SerialPortManager`. `responseFlow` tidak dipakai di mana pun, jadi tidak perlu dipindah.

### 6.3 Ubah `SerialPortManager.kt`

Ganti properti `controller` dengan:

```kotlin
private val incoming = Channel<ByteArray>(capacity = Channel.UNLIMITED)

private fun onSerialData(payload: ByteArray) {
    logRx(payload)
    incoming.trySend(payload)
}
```

`connect()`, hanya baris pemanggilannya:

```kotlin
serialModuleAccess.connect(portName, baudRate, ::onSerialData) { ok, msg ->
```

Fungsi lain:

```kotlin
override fun disconnect() {
    if (serialModuleAccess.isConnected) {
        serialModuleAccess.disconnect()
        val line = "Disconnected"
        _logFlow.tryEmit(LogEntry.status(line))
        Log.i(TAG, line)
    }
}

val isConnected: Boolean get() = serialModuleAccess.isConnected

override fun drainIncoming() {
    var drained = 0
    while (incoming.tryReceive().isSuccess) drained++
    if (drained > 0) Log.d(TAG, "drainIncoming: discarded $drained stale chunk(s)")
}

override suspend fun receiveChunk(): ByteArray = incoming.receive()

private fun writeOrThrow(data: ByteArray) {
    serialModuleAccess.sendDataBytes(data) { ok, msg ->
        if (!ok) throw IOException(msg)
    }
}
```

Di `sendAndReceive()`:

- `controller.isOpen` menjadi `isConnected`
- `controller.drainIncoming()` menjadi `drainIncoming()`
- di `collectResponse()`, `controller.receiveChunk()` menjadi `receiveChunk()`

Import: tambah `java.io.IOException` dan `kotlinx.coroutines.channels.Channel`.

`bx-communication`, `SimpleTextAdapter`, `MainViewModel`, dan `App` tidak berubah.

### 6.4 Cek aturan

```bash
rg "import com\.mascill\.serialport" app bx-communication
```

Semua hasil harus `com.mascill.serialport.access.SerialModuleAccess`.

---

## 7. Checklist uji di perangkat dan panel

Pindah ke JitPack juga mengganti kode native: LED POC selama ini memakai `SerialPort.c` yang lebih lama (`fd` global, `ioctl` RTS tanpa cek). Uji ulang di panel, jangan hanya build.

- [ ] Daftar port muncul
- [ ] CONNECT BX-5 di 57600, Ping dibalas
- [ ] Tulis program teks sampai tampil di panel
- [ ] Simple Text di 2400 tampil
- [ ] Baud sweep menemukan baud yang benar
- [ ] Passive listen selesai tanpa crash
- [ ] Disconnect lalu connect lagi 10 kali, Ping tetap dibalas setiap kali
- [ ] Kirim saat port tertutup muncul sebagai error di tab Log
- [ ] Sample-app library masih bisa connect, kirim, dan terima

Perhatikan uji connect berulang. `ReadThread` diblok di `read()`, dan `interrupt()` belum tentu membangunkannya. Thread lama bisa mengambil byte pertama sesi baru. Ini belum terbukti, dan kodenya sama dengan yang dipakai hari ini. Kalau Ping pertama setelah reconnect sering hilang, buat issue terpisah.

---

## 8. Hubungan dengan plan 10

[10-plan-port-serial-port-ke-repo-asli.md](10-plan-port-serial-port-ke-repo-asli.md) berubah sebagai berikut:

| Bagian plan 10 | Status |
|---|---|
| Langkah 1, `send()` melempar `IOException` | **Diganti** `writeBytes()` di plan ini. Tidak perlu breaking change |
| Pengaman `SendThread` | Tidak diperlukan, karena `send()` tidak berubah |
| Langkah 2, nomor seri hardware | Tetap berlaku, PR terpisah. `app` belum memakainya, jadi tidak menghambat migrasi |
| Langkah 3, rapikan `sendDataSerial()` | Opsional |
| Bagian 12, kembalikan ke LED POC | **Diganti** bagian 6 plan ini |

Hapus folder `led-display-poc/serial-port` setelah checklist lolos. Kalau langkah 2 plan 10 belum dikerjakan, kodenya masih ada di riwayat git dan di snippet plan 10.

## 9. Di luar scope

- Membuat `SerialHelper` dan `SerialControl` menjadi `internal`. Ini yang akan memaksa aturan lewat compiler, tetapi breaking change dan sample-app harus dimigrasi dulu. Sampai itu dikerjakan, aturan dijaga dengan cek di 6.4.
- Memindahkan framing atau timing BX-5 ke library
- Lebih dari satu port per instance
- Pilihan parity, data bit, atau stop bit di API baru (BX-5 memakai 8N1)

## Kriteria selesai

1. `app` hanya meng-import `SerialModuleAccess` dari library.
2. LED POC memakai dependency JitPack, bukan modul lokal.
3. BX-5 Ping dan tulis program jalan di panel.
4. Gagal kirim terlihat sebagai error.
