# Plan: `DeviceInfo`, lalu API publik hanya untuk komunikasi serial

> **Tanggal:** 28 Desember 2026
> **Library:** [chairoel/serial-port-lib](https://github.com/chairoel/serial-port-lib), baseline `master` `f2b7e22` (`v0.3.0`)
> **Status:** keputusan desain sudah disepakati. Belum ada kode yang diubah untuk plan ini.
> **Menggantikan:** `PLAN_HARDWARE_SERIAL_NUMBER.md` (file itu dihapus; isi yang masih berlaku dipindah ke bagian 5) dan bagian 9 di [PLAN_ENHANCE_SERIAL_MODULE_ACCESS.md](PLAN_ENHANCE_SERIAL_MODULE_ACCESS.md) (menunda `internal`).
> **Perangkat uji acuan nomor seri:** A10ST, Android 13.

## Daftar isi

- [1. Ringkasan keputusan](#1-ringkasan-keputusan)
- [2. Kondisi saat ini](#2-kondisi-saat-ini)
- [3. Konsumen](#3-konsumen)
- [4. Urutan rilis](#4-urutan-rilis)
- [5. Rilis 0.4.0](#5-rilis-040)
- [5.7 Nomor seri perangkat](#57-nomor-seri-perangkat)
- [6. Antara 0.4.0 dan 0.5.0](#6-antara-040-dan-050)
- [7. Rilis 0.5.0](#7-rilis-050)
- [8. Struktur project 0.5.0](#8-struktur-project-050)
- [9. API publik 0.5.0](#9-api-publik-050)
- [10. Perilaku `sendAndReceive`](#10-perilaku-sendandreceive)
- [11. Migrasi sample-app](#11-migrasi-sample-app)
- [12. Migrasi konsumen](#12-migrasi-konsumen)
- [13. Branch, commit, dan rilis](#13-branch-commit-dan-rilis)
- [14. Checklist uji](#14-checklist-uji)
- [15. Risiko](#15-risiko)
- [16. Di luar scope](#16-di-luar-scope)
- [Kriteria selesai](#kriteria-selesai)

---

## 1. Ringkasan keputusan

Dua rilis, sengaja dipisah.

| Rilis | Isi | Breaking? |
|---|---|---|
| **0.4.0** | Nomor seri perangkat lewat `DeviceInfo`, plus consumer ProGuard rules | Tidak. Class lama tetap public |
| **0.5.0** | User hanya melihat API komunikasi serial. `suspend` + `Flow`, enum baud/parity, `sendAndReceive` | Ya. Tetap di 0.x |

Keputusan yang sudah disepakati:

| Topik | Keputusan |
|---|---|
| Nomor seri | API terpisah: `DeviceInfo`. Bukan bagian `SerialModuleAccess` |
| Hasil serial | `HardwareSerialInfo?`. `null` jika tidak ketemu. Tanpa `ANDROID_ID`, tanpa `"unknown"` |
| Sumber serial | enum `HardwareSerialSource` |
| Thread serial di 0.4.0 | `suspend`, jadi coroutines masuk library sejak 0.4.0 |
| Versi | Tetap 0.x. Breaking change menaikkan MINOR, bukan MAJOR ke `1.0.0` |
| `obu-mikrotrans` | Belum migrasi dalam waktu dekat. Tetap di `v0.2.17` sampai siap. 0.4.0 masih bisa dipakai tanpa ubah kode |
| Parity hari ini | `obu-mikrotrans` memakai none. 0.5.0 tetap menyediakan enum, default `NONE` |
| `connect()` | Hanya `BaudRate`, bukan `Int` |
| Kirim | `ByteArray` dan teks UTF-8 |
| `getListPort()` | `List<String>`, kosong jika tidak ada port |
| `getSerialDeviceTtyUSB()` | Tetap public, `String?` |
| `SerialPort` | `internal`, **tetap** di package `com.mascill.serialport` supaya nama JNI tidak berubah |
| Gaya API 0.5.0 | `suspend` + `Flow` |
| Pola kirim–balas | Masuk library sebagai `sendAndReceive()`, termasuk untuk `led-display-poc` |
| `led-display-poc` | Masuk scope 0.5.0 |

---

## 2. Kondisi saat ini

`master` `v0.3.0` sudah punya sesi byte di `SerialModuleAccess`:

- `connect(portName, baudRate, onData, result)`
- `sendDataBytes`
- `disconnect`
- `isConnected`

Hampir semua class lain masih public: `SerialPort`, `SerialHelper`, `SerialControl`, thread, `ShellUtils`, `DataFormatUtils`, `AssistBean`, `BaudRates`, `ParityOptions`, `SerialAccess`.

`consumer-rules.pro` kosong. Kode native mencari field `mFd` berdasarkan nama. `obu-mikrotrans` menambal ini sendiri dengan `-keep class com.mascill.serialport.** { *; }`.

Working tree saat plan ini ditulis masih berisi draf nomor seri yang **belum** mengikuti keputusan di atas:

| File | Isi yang belum sesuai |
|---|---|
| `helper/DeviceSerialHelper.kt` | Masih memakai `ANDROID_ID`, hasil `"unknown"`, `source` berupa `String`, class public |
| `access/SerialModuleAccess.kt` | Menambah `getHardwareSerialNumber()` |
| `constant/SerialAccess.kt` | Konstanta `getprop` / sysfs, tanpa KDoc |
| sample-app | Card nomor seri, memanggil `SerialModuleAccess` |

Jangan `git stash pop`. Ambil hanya bagian nomor seri, lalu sesuaikan dengan bagian 5. Jangan ikutkan catatan eksplorasi atau perubahan yang tidak terkait.

Library belum punya unit test. CI hanya `assembleRelease` dan `assembleDebug`.

---

## 3. Konsumen

| Project | Versi | Yang dipakai | Dampak |
|---|---|---|---|
| `obu-mikrotrans` | `v0.2.17` | `SerialModuleAccess` lama + subclass `SerialHelper` | 0.4.0 aman tanpa ubah kode. 0.5.0 baru setelah migrasi |
| `led-display-poc` | `0.3.0-SNAPSHOT` | `SerialModuleAccess` sesi byte | 0.5.0: ganti ke API baru, `sendAndReceive` pindah ke library |
| `SerialTest` | `v0.2.16` | Banyak class internal | Sama seperti sample-app lama |
| sample-app di repo ini | modul lokal | `SerialControl`, `SerialHelper`, spinner | Dimigrasi di PR library |

Versi dependency konsumen dipatok. Mereka tidak terdampak sampai menaikkan versi.

---

## 4. Urutan rilis

```text
0.4.0  DeviceInfo + consumer rules
         │
         ▼
       merge Release PR 0.4.0     ← wajib sebelum commit 0.5.0 masuk master
         │
         ▼
       chore: bump-minor-pre-major
         │
         ▼
0.5.0  API publik dibatasi, suspend + Flow, sendAndReceive
```

Alasan 0.4.0 lebih dulu: `obu-mikrotrans` bisa memakai nomor seri tanpa migrasi. Kalau nomor seri baru masuk di 0.5.0, project itu harus migrasi dulu.

Alasan Release PR 0.4.0 harus di-merge dulu: kalau commit 0.5.0 sudah ada di `master` sebelum rilis, release-please mencampur semuanya. Karena 0.5.0 breaking, hasilnya bisa meloncat dan 0.4.0 tidak pernah terbit sendiri.

`bump-minor-pre-major` di-merge **setelah** 0.4.0 terbit dan **sebelum** commit breaking 0.5.0. Tanpa itu, breaking change menjadi `1.0.0`.

Tahan merge Release PR 0.5.0 sampai checklist perangkat di bagian 14 lolos.

---

## 5. Rilis 0.4.0

Tidak mengubah API komunikasi yang sudah ada. `SerialModuleAccess` tetap class dengan callback.

### 5.1 API publik baru

Package: `com.mascill.serialport`.

```kotlin
interface DeviceInfo {
    /**
     * Reads the Android device hardware serial.
     *
     * Runs shell commands on [Dispatchers.IO]. Safe to call from the main thread
     * inside a coroutine. Does not need root.
     *
     * Tries, in order: `ro.serialno`, `ro.boot.serialno`, USB sysfs `iSerial`,
     * then `Build.getSerial()` / `Build.SERIAL`. Skips a source that is empty,
     * `unknown`, or `null`. Does not use `ANDROID_ID`.
     *
     * @param context used only for the `Build.getSerial()` fallback
     * @return the serial and the source that produced it, or `null` if every source failed
     */
    suspend fun getHardwareSerialNumber(context: Context): HardwareSerialInfo?
}

fun DeviceInfo(): DeviceInfo = DefaultDeviceInfo()

data class HardwareSerialInfo(
    val value: String,
    val source: HardwareSerialSource,
)

enum class HardwareSerialSource {
    RO_SERIALNO,
    RO_BOOT_SERIALNO,
    ANDROID_USB,
    BUILD_GET_SERIAL,
}
```

`DefaultDeviceInfo` dan pembaca shell bersifat `internal`.

`Context` tidak disimpan di instance. Pakai `applicationContext` di sisi app.

### 5.2 Yang diambil dari draf, lalu diubah

- Hapus fallback `ANDROID_ID`.
- Gagal total → `null`, bukan `HardwareSerialInfo("unknown", "none")`.
- `source` menjadi enum.
- Fungsi menjadi `suspend`, kerja shell di `Dispatchers.IO`.
- Jangan taruh fungsi ini di `SerialModuleAccess`. Kalau draf sudah menambahkannya di working tree, hapus lagi sebelum commit 0.4.0.
- `DeviceSerialHelper` tidak menjadi API publik.

Urutan sumber, tanpa root:

1. `getprop ro.serialno`
2. `getprop ro.boot.serialno`
3. `cat /sys/class/android_usb/android0/iSerial`
4. `Build.getSerial()` pada API 26+, atau `Build.SERIAL` di bawahnya
5. Gagal → `null`

Nilai dianggap valid jika tidak kosong, bukan `unknown`, dan bukan `null`. Path sysfs boleh tidak ada di perangkat modern; lanjut ke sumber berikutnya tanpa error UI. `getprop` lewat `sh`, sama seperti listing port. Jika SELinux menolak shell, sumber berikutnya tetap dicoba.

### 5.3 Dependency

Tambah `kotlinx-coroutines-android` sebagai `api`, karena `suspend` muncul di API publik. Pin versinya di `gradle/libs.versions.toml`.

### 5.4 Consumer rules

Isi `serial-port/consumer-rules.pro`:

```proguard
# JNI looks up this class and field by name.
-keep class com.mascill.serialport.SerialPort { *; }
-keepclassmembers class com.mascill.serialport.SerialPort {
    java.io.FileDescriptor mFd;
}
```

Jangan keep seluruh `com.mascill.serialport.**`. Setelah 0.5.0, class `internal` tetap harus lolos JNI, tetapi tidak perlu diekspos sebagai API.

`obu-mikrotrans` boleh menghapus keep rule lokalnya setelah naik ke 0.4.0. Itu opsional.

### 5.5 Sample-app dan README

- Panggil `DeviceInfo().getHardwareSerialNumber(applicationContext)` dari coroutine.
- `null` → teks tidak tersedia, tombol salin nonaktif.
- Tampilkan `source.name` atau label yang dipetakan dari enum.
- Minta `READ_PHONE_STATE` saat runtime jika ingin jalur `Build.getSerial()`. Library tidak menambah permission itu ke manifest-nya.
- README: contoh `DeviceInfo`, arti `null`, dan bahwa ini serial **perangkat Android**, bukan alat di kabel serial.

### 5.6 Commit 0.4.0

```text
fix(serial-port): keep JNI field names in consumer rules
feat(serial-port): add DeviceInfo hardware serial API
docs: document DeviceInfo in README
```

Sample-app boleh ikut di commit fitur atau commit terpisah `feat(sample-app)`. Perubahan sample-app tidak menaikkan versi.

Jangan ikutkan logging `sendDataSerial`, format `ReadThread`, comment activity di manifest, atau catatan eksplorasi.

### 5.7 Nomor seri perangkat

Ini nomor seri **perangkat Android** yang menjalankan app. Bukan nama port (`ttyS1`, `ttyUSB0`) dan bukan serial alat di kabel serial.

| Identifier | Cocok disebut nomor seri hardware? |
|---|---|
| `ro.serialno`, `ro.boot.serialno` | Ya |
| USB sysfs `iSerial` | Ya, jika path-nya ada |
| `Build.getSerial()` / `Build.SERIAL` | Ya, jika permission cukup |
| `ANDROID_ID` | Tidak. Itu ID instalasi, berubah setelah factory reset |
| Nama port | Tidak |

`Build.getSerial()` saja tidak cukup. Di HP konsumen Android 10+ API itu sering melempar `SecurityException` untuk app biasa. Board industri seperti A10ST biasanya masih mengizinkan `getprop ro.serialno`, dan nilainya bisa dicocokkan dengan `adb` serta label perangkat.

`source` dikembalikan supaya teknisi tahu angka itu dari properti, sysfs, atau framework.

#### Permission

Library:

- tidak menambah `READ_PHONE_STATE` ke manifest-nya
- menangkap `SecurityException` pada `Build.getSerial()`
- menjelaskan di KDoc dan README bahwa jalur framework mungkin butuh permission app

Sample-app:

- deklarasikan `READ_PHONE_STATE`
- minta runtime permission jika belum diberikan
- tetap coba `getprop` lebih dulu; sumber itu tidak bergantung pada dialog permission
- jika user menolak permission, lewati sumber framework, jangan crash

`getprop` dicoba lebih dulu, jadi A10ST tetap bisa menampilkan serial meskipun dialog belum muncul.

#### Sample-app

Card di bawah title: nilai, sumber, salin, muat ulang.

- awal: `Memuat…`
- `null`: teks tidak tersedia, tombol salin nonaktif
- salin mengisi clipboard dengan nilai yang tampil
- muat ulang boleh dipanggil berulang, tanpa cache permanen
- pembacaan dari coroutine, bukan main thread
- jangan `Log.d` berisi nomor seri

Nomor seri hardware adalah identifier perangkat. Sample-app hanya menampilkan dan menyalin di perangkat lokal. Jangan kirim nilai itu ke log produksi atau server tanpa kebutuhan yang jelas.

#### Perilaku per skenario

| Skenario | Hasil library | Sample-app |
|---|---|---|
| A10ST, `ro.serialno` terisi | `value` = serial, `source` = `RO_SERIALNO` | Card menampilkan serial itu; salin aktif |
| `ro.serialno` kosong, `ro.boot.serialno` terisi | pakai boot serial | Sumber `RO_BOOT_SERIALNO` |
| Properti kosong, sysfs `iSerial` ada | pakai sysfs | Sumber `ANDROID_USB` |
| Shell gagal, `Build.getSerial()` berhasil | pakai framework | Sumber `BUILD_GET_SERIAL` |
| Semua sumber hardware gagal | `null` | Salin nonaktif; bukan `ANDROID_ID` |
| User menolak `READ_PHONE_STATE`, `getprop` berhasil | serial dari shell | Tetap tampil |
| Port serial sedang terbuka | pembacaan serial perangkat tetap jalan | Tidak menutup port |

Jika sumber yang terpilih `RO_SERIALNO`, nilai di app harus sama dengan `adb shell getprop ro.serialno`.

Perintah cek di perangkat:

```bash
adb shell getprop ro.serialno
adb shell getprop ro.boot.serialno
adb shell cat /sys/class/android_usb/android0/iSerial
adb shell getprop ro.build.version.sdk
adb shell dumpsys package com.mascill.serialport.sample | grep READ_PHONE_STATE
```

Catat hasil `adb`, nilai di app, sumber yang terpilih, dan hasil salin.

---

## 6. Antara 0.4.0 dan 0.5.0

Setelah tag `v0.4.0` ada:

1. `release-please-config.json`: tambah `"bump-minor-pre-major": true`.
2. `docs/CONTRIBUTING.md`: breaking change pada 0.x menaikkan MINOR. Hapus kalimat bahwa breaking selalu menjadi `1.0.0`.
3. Commit: `chore: keep breaking changes on 0.x releases`.

`chore` tidak memicu rilis. Itu yang diinginkan.

---

## 7. Rilis 0.5.0

Breaking. User Kotlin hanya mengimpor API di bagian 9.

### 7.1 Yang tetap public

- `SerialModuleAccess` sebagai **interface**, plus fungsi pabrik `SerialModuleAccess()`
- `BaudRate`, `Parity`
- `DeviceInfo`, `HardwareSerialInfo`, `HardwareSerialSource` (dari 0.4.0, tidak diubah)

### 7.2 Yang ditutup atau dihapus

| Sekarang | 0.5.0 |
|---|---|
| `SerialPort` | `internal`, package tidak pindah |
| `SerialHelper`, `CallbackSerialHelper` | `internal` |
| `ReadThread`, `SendThread` | `internal` |
| `ShellUtils`, `DataFormatUtils`, `SerialAccess` | `internal` |
| `SerialControl`, `DispatchQueueThread`, `ParityOptions`, `BaudRates`, `AssistBean` | dihapus dari library. Yang masih dibutuhkan sample-app pindah ke sample-app |
| `connect(serialControl, …)`, `sendDataSerial(serialControl, …)` | dihapus |
| callback `onData` / `result` | diganti `suspend` + `Flow` |

`internal` hanya batas API Kotlin. Dari Java class itu masih terlihat. Ini bukan pengaman.

Pasang `internal` di **class**, jangan di fungsi `external`. Nama JNI harus tetap:

- `Java_com_mascill_serialport_SerialPort_open`
- `Java_com_mascill_serialport_SerialPort_close`
- `Java_com_mascill_serialport_SerialPort_setParity`

Jangan pindahkan `SerialPort.kt` ke package `internal`.

Aktifkan `explicitApi()` di modul library.

### 7.3 Enum

`BaudRate` mengikuti daftar yang diterima kode native, dari 50 sampai 4000000. Jangan masukkan `0`.

```kotlin
enum class BaudRate(val bps: Int) {
    B50(50),
    B75(75),
    B110(110),
    B134(134),
    B150(150),
    B200(200),
    B300(300),
    B600(600),
    B1200(1200),
    B1800(1800),
    B2400(2400),
    B4800(4800),
    B9600(9600),
    B19200(19200),
    B38400(38400),
    B57600(57600),
    B115200(115200),
    B230400(230400),
    B460800(460800),
    B500000(500000),
    B576000(576000),
    B921600(921600),
    B1000000(1000000),
    B1152000(1152000),
    B1500000(1500000),
    B2000000(2000000),
    B2500000(2500000),
    B3000000(3000000),
    B3500000(3500000),
    B4000000(4000000);

    companion object {
        fun fromBps(bps: Int): BaudRate? = entries.firstOrNull { it.bps == bps }
    }
}

enum class Parity(internal val code: Int) {
    NONE(0),
    EVEN(1),
    ODD(2),
    MARK(3),
    SPACE(4),
}
```

`fromBps` untuk app yang menyimpan baud sebagai angka. Nilai yang tidak didukung → `null`.

`Parity.code` boleh `internal` karena hanya dipakai di dalam library. Kalau `explicitApi()` memaksa, dokumentasikan bahwa itu kode JNI.

Spinner/`adapter()` tidak masuk library. Sample-app membuat adapter sendiri dari `BaudRate.entries` dan `Parity.entries`.

### 7.4 Threading

- `connect`, `sendDataBytes`, `sendDataText`, `sendAndReceive`, `getListPort`, `getSerialDeviceTtyUSB` adalah `suspend` dan memindahkan kerja blocking ke `Dispatchers.IO`.
- `disconnect()` dan `clearIncoming()` tidak `suspend`, supaya bisa dipanggil dari `onDestroy`.
- `incoming` dikumpulkan dari coroutine pemanggil. Library tidak memaksa main thread.
- Membatalkan coroutine **tidak** memutus `open`/`write` native yang sedang berjalan. Tulis ini di KDoc. `withTimeout` pada `sendAndReceive` hanya membatasi **menunggu balasan**, setelah write selesai.
- Jika `connect()` dibatalkan setelah port terbuka, implementasi harus menutup port itu.

### 7.5 Buffer `incoming`

```kotlin
Channel<ByteArray>(
    capacity = 256,
    onBufferOverflow = BufferOverflow.DROP_OLDEST,
)
```

- Setiap `connect()` yang berhasil mengosongkan buffer.
- Satu pemakai `collect` pada satu waktu. Dua collector membagi data; itu tidak didukung.
- `obu-mikrotrans` yang tidak membaca RX tetap aman: buffer tidak tumbuh tanpa batas.
- Salinan `ByteArray` diberikan ke buffer, supaya pembaca berikutnya tidak melihat array yang dipakai ulang.

### 7.6 Commit 0.5.0

Pisah supaya regresi ketahuan di tahap mana:

```text
feat(serial-port)!: hide internal serial classes
feat(serial-port)!: replace callbacks with suspend and Flow
feat(serial-port): add sendAndReceive for request-reply
docs: document the 0.5.0 serial API
```

Ketiganya breaking atau bergantung pada breaking. Tandai `!` pada commit yang mengubah API publik. Sample-app dimigrasi di PR yang sama dengan perubahan library yang membuatnya tidak bisa compile.

---

## 8. Struktur project 0.5.0

User hanya perlu mengenal file di tingkat atas package.

```text
serial-port/src/main/java/com/mascill/serialport/
├── SerialModuleAccess.kt         public: interface + factory
├── BaudRate.kt                   public
├── Parity.kt                     public
├── DeviceInfo.kt                 public: interface + factory (dari 0.4.0)
├── HardwareSerialInfo.kt         public
├── HardwareSerialSource.kt       public
├── SerialPort.kt                 internal, package tidak berubah
└── internal/
    ├── DefaultSerialModuleAccess.kt
    ├── DefaultDeviceInfo.kt
    ├── SerialSession.kt          buka, tulis, tutup satu port
    ├── ReadThread.kt
    ├── PortScanner.kt
    ├── DeviceSerialReader.kt
    └── Shell.kt
```

`SerialPort.kt` dan `SerialPort.c` tetap berpasangan di package/nama yang sekarang.

Implementasi boleh memakai `SerialHelper` di dalam `internal` selama 0.5.0, atau menggantinya dengan `SerialSession`. Yang penting: tidak ada tipe internal yang muncul di signature publik.

---

## 9. API publik 0.5.0

```kotlin
interface SerialModuleAccess {
    val isConnected: Boolean

    /** RX payload without the port-index byte. One collector at a time. */
    val incoming: Flow<ByteArray>

    suspend fun connect(
        portName: String,
        baudRate: BaudRate,
        parity: Parity = Parity.NONE,
    ): Result<Unit>

    suspend fun sendDataBytes(data: ByteArray): Result<Unit>

    /** UTF-8, no extra CR/LF. */
    suspend fun sendDataText(text: String): Result<Unit>

    suspend fun sendAndReceive(
        data: ByteArray,
        timeout: Duration = 2.seconds,
        idleTimeout: Duration = 200.milliseconds,
        hasFrameStart: (ByteArray) -> Boolean = { true },
        isComplete: (ByteArray) -> Boolean,
    ): Result<ByteArray>

    fun disconnect()

    fun clearIncoming()

    suspend fun getListPort(): List<String>

    /** Dock `ttyUSB*` name, or `null` if not found. */
    suspend fun getSerialDeviceTtyUSB(): String?
}

fun SerialModuleAccess(): SerialModuleAccess = DefaultSerialModuleAccess()
```

Pemakaian:

```kotlin
val serial = SerialModuleAccess()

launch {
    serial.incoming.collect { bytes ->
        // data masuk, bukan di main thread kecuali pemanggil memindahkannya
    }
}

serial.connect("ttyS1", BaudRate.B9600)
    .onSuccess { serial.sendDataText("Halo") }
    .onFailure { /* port gagal dibuka */ }

serial.disconnect()
```

`obu-mikrotrans` nanti: `BaudRate.B2400`, parity default `NONE`, `sendDataText`.

`portName` tanpa prefix `/dev/`. Frame 8 data bit, 1 stop bit. Parity dari parameter.

Satu instance memegang satu port. `connect()` saat sudah terbuka → `Result` gagal, sesi lama tetap terbuka.

`getListPort()` tidak mengembalikan `"unknown"` dan tidak mengembalikan elemen null.

Import berubah dari `com.mascill.serialport.access.SerialModuleAccess` menjadi `com.mascill.serialport.SerialModuleAccess`.

`kotlin.time.Duration` dipakai di API publik. KDoc wajib menyebut satuan lewat tipe itu, dan bahwa `timeout` tidak memutus write native.

---

## 10. Perilaku `sendAndReceive`

Library tidak mengenal BX-5. App memberi aturan frame lewat `isComplete` dan `hasFrameStart`.

Urutan:

1. Ambil kunci kirim. Kirim atau `sendAndReceive` lain menunggu.
2. Kosongkan buffer request. Data di `incoming` tidak dipakai sebagai balasan.
3. Tulis `data`. Gagal tulis → `Result` gagal, kunci dilepas.
4. Alihkan RX ke buffer request, bukan ke `incoming`.
5. Kumpulkan potongan sampai `isComplete` true, atau tidak ada byte baru selama `idleTimeout` setelah `hasFrameStart` true, atau `timeout` habis.
6. Jika ada byte: `Result` sukses, meskipun frame belum lengkap. Jika tidak ada byte sama sekali: `Result` gagal.
7. Kembalikan RX ke `incoming`. Byte yang datang setelah request selesai masuk `incoming`.
8. Lepas kunci.

`hasFrameStart` default `{ true }` berarti idle timeout langsung aktif. `led-display-poc` mengirim predikatnya sendiri, default `BxTransport` saat ini `{ it.isNotEmpty() }`.

Jeda RS-485 20 ms **tidak** masuk library. Di kode LED POC, jeda itu terjadi setelah write, sebelum menunggu. Buktikan di panel apakah masih perlu di app. Kalau ya, app yang `delay` sebelum `sendAndReceive`, atau kirim lalu panggil fungsi tunggu terpisah. Jangan menaruh konstanta 20 ms di library sebelum bukti itu.

`clearIncoming()` untuk mode dengar tanpa kirim, seperti diagnosa pasif. `sendAndReceive` tidak bergantung pada pemanggil untuk drain.

Balasan request tidak muncul di `incoming`. App yang perlu log RX mencatat hasil `sendAndReceive`.

Balasan terlambat dari perintah sebelumnya masih bisa masuk request berikutnya. Hanya protokol di app yang bisa menolak frame itu.

Uji `sendAndReceive` dengan port palsu, tanpa perangkat:

- balasan utuh sebelum timeout
- tidak ada balasan → gagal
- data parsial lalu idle → sukses dengan byte yang ada
- `incoming` tidak menerima byte request
- dua request berurutan tidak tercampur
- `connect` gagal, lalu `sendAndReceive` gagal

Tambah job unit test di CI untuk `:serial-port`. Hari ini CI tidak menjalankan test.

---

## 11. Migrasi sample-app

**0.4.0:** hanya jalur nomor seri ke `DeviceInfo`. Komunikasi serial sample-app tetap seperti `master`.

**0.5.0:**

- Buat `SerialModuleAccess()` dan kumpulkan `incoming` di `lifecycleScope`.
- Spinner baud/parity dari enum, tanpa `BaudRates.adapter()`.
- `getListPort()` langsung diisi; list kosong berarti tidak ada port.
- Mode dock: `getSerialDeviceTtyUSB()`; `null` berarti tidak ketemu.
- Kirim teks lewat `sendDataText`.
- `AssistBean` pindah ke package sample-app jika UI masih menyimpan form.
- Hapus `SerialControl`, `DispatchQueueThread`, dan subclass `SerialHelper`.

README: ganti contoh utama ke API 0.5.0. Hapus contoh `SerialControl` dan `BaudRates.B9600` yang memang tidak ada.

---

## 12. Migrasi konsumen

Dikerjakan di repo masing-masing, setelah tag yang sesuai terbit. Tidak menahan rilis library, kecuali uji perangkat 0.5.0 memakai sample-app dan, jika tersedia, panel LED.

### `obu-mikrotrans` — boleh 0.4.0 dulu

Naik ke `v0.4.0` tanpa ubah kode serial. Keep rule lokal boleh tetap.

Migrasi 0.5.0, saat siap:

- Hapus `SerialController : SerialHelper`.
- Simpan nama port yang sedang terbuka di repository, karena `SerialHelper.port` tidak ada lagi.
- `connect` + `sendDataText` + `disconnect` lewat `SerialModuleAccess`.
- `getListPort()` tidak perlu filter `"unknown"`.

### `led-display-poc` — setelah 0.5.0

`SerialPortManager` tetap mengimplementasi `BxTransport`. Isinya menipis:

- `connect` memanggil `serial.connect(portName, BaudRate.fromBps(baudRate) ?: …)`.
- `sendAndReceive` meneruskan ke `serial.sendAndReceive`, dengan timeout/`isComplete`/`hasFrameStart` dari BX.
- `drainIncoming` → `clearIncoming`.
- `receiveChunk` mengambil dari `serial.incoming` (satu collector).
- Channel RX lokal dan pembungkus callback dihapus.
- Log TX/RX tetap di app.

`bx-communication` tidak berubah.

### `SerialTest`

Ikuti sample-app 0.5.0 saat project itu di-upgrade.

---

## 13. Branch, commit, dan rilis

Satu tujuan per PR, sesuai [CONTRIBUTING.md](../CONTRIBUTING.md). Jangan bump versi manual.

| Urutan | Branch | PR | Rilis |
|---|---|---|---|
| 1 | `docs/device-info-and-public-api` | plan ini | tidak |
| 2 | `fix/consumer-jni-keep-rules` | consumer rules | masuk 0.4.0 |
| 3 | `feat/device-info` | `DeviceInfo` + sample-app + README | Release PR **0.4.0**, merge, baru lanjut |
| 4 | `chore/bump-minor-pre-major` | config + CONTRIBUTING | tidak |
| 5 | `feat/hide-internal-serial-api` | tutup class, enum, hapus API `SerialHelper` | belum rilis |
| 6 | `feat/suspend-flow-serial-api` | `suspend` + `Flow` | belum rilis |
| 7 | `feat/send-and-receive` | request-reply + unit test | Release PR **0.5.0** setelah uji perangkat |

PR 5 membuat sample-app tidak compile jika sample-app belum dimigrasi. Kerjakan migrasi sample-app di PR 5, atau gabungkan PR 5–7 jika review lebih jelas dalam satu PR. Jangan merge PR 5 ke `master` dalam keadaan sample-app rusak.

Judul PR library mengikuti conventional commit. Breaking: `feat(serial-port)!: …` plus footer `BREAKING CHANGE`.

---

## 14. Checklist uji

### 0.4.0

- [ ] `./gradlew :serial-port:assembleRelease :sample-app:assembleDebug`
- [ ] Card nomor seri tampil; awal `Memuat…`, lalu terisi
- [ ] Di A10ST, nilai card sama dengan `adb shell getprop ro.serialno` jika sumber itu yang terpilih
- [ ] Teks sumber sesuai pembaca yang berhasil
- [ ] Tombol salin mengisi clipboard dengan nilai yang tampil
- [ ] Tombol muat ulang membaca ulang tanpa freeze UI
- [ ] Semua sumber gagal → UI tidak tersedia, bukan `ANDROID_ID`, salin nonaktif
- [ ] Tolak `READ_PHONE_STATE` → app tetap hidup; jika `getprop` berhasil, serial tetap tampil
- [ ] Tidak ada `SecurityException` yang tidak tertangkap
- [ ] Rotasi layar tidak membuat app crash
- [ ] Connect / kirim / terima dan mode dock sample-app tidak berubah
- [ ] Pemanggil di luar sample-app bisa memakai `DeviceInfo().getHardwareSerialNumber(context)`
- [ ] App minify yang memakai AAR 0.4.0 tetap bisa buka port (JNI `mFd`)

### 0.5.0, sebelum merge Release PR

- [ ] `./gradlew :serial-port:assembleRelease :serial-port:testDebugUnitTest :sample-app:assembleDebug`
- [ ] Sample-app: daftar port, connect, kirim teks, terima
- [ ] TX dihubung ke RX: kirim byte, `incoming` menerima payload yang sama
- [ ] Sambung dan putus 10 kali; data pertama sesi baru tidak hilang
- [ ] `sendAndReceive` tanpa balasan berakhir gagal, tidak menggantung
- [ ] `sendAndReceive` dengan balasan: hasil tidak muncul lagi di `incoming`
- [ ] Parity `EVEN` diuji di perangkat jika ada alat yang memakainya; `NONE` wajib lolos
- [ ] Build release sample-app dengan minify
- [ ] `led-display-poc`: Ping BX-5 dan tulis program di panel, setelah app itu dimigrasi

`ReadThread` masih bisa tertahan di `read()` saat `close`. Kalau Ping pertama setelah reconnect sering hilang, itu bug terpisah, dicatat, tidak disembunyikan di dalam PR API.

---

## 15. Risiko

| Risiko | Tingkat | Penanganan |
|---|---|---|
| 0.5.0 tercampur ke rilis 0.4.0 | Tinggi jika urutan merge salah | Jangan merge fitur 0.5.0 sebelum tag 0.4.0 |
| Breaking menjadi 1.0.0 | Tinggi jika config belum diubah | PR `bump-minor-pre-major` sebelum commit `!` |
| JNI putus karena pindah package / rename | Tinggi jika `SerialPort` dipindah | Package dan nama field tidak diubah; consumer rules |
| `sendAndReceive` salah alur | Sedang | Unit test port palsu + uji panel |
| Cancel disangka memutus I/O | Sedang | KDoc; tutup port jika `connect` dibatalkan setelah open |
| `obu-mikrotrans` naik ke 0.5.0 tanpa migrasi | Sedang | Jangan naikkan versinya sampai kode siap. 0.4.0 aman |
| Tidak ada uji perangkat | Tinggi untuk 0.5.0 | Checklist bagian 14 sebelum Release PR |
| `getprop` ditolak SELinux | Serial kosong di app konsumen | Fallback ke sumber berikutnya; uji di A10ST |
| `Build.getSerial()` ditolak di Android 10+ | Sumber framework gagal | Jangan andalkan sumber ini sebagai satu-satunya jalur |
| `ANDROID_ID` tampil sebagai serial | Salah identifikasi unit | Hapus fallback itu |
| Path sysfs tidak ada | Helper harus lanjut | Anggap gagal biasa, bukan error fatal |

---

## 16. Di luar scope

- Protokol BX-5, framing, dan log UI
- Lebih dari satu port per instance `SerialModuleAccess`
- Data bit / stop bit selain 8N1
- Membuat `internal` tidak terlihat dari Java
- Migrasi `obu-mikrotrans` ke 0.5.0
- Backport perbaikan ke `v0.2.17`
- Root / `su` untuk membaca serial atau daftar port
- Memakai `ANDROID_ID` sebagai nomor seri
- Membaca serial perangkat eksternal lewat kabel serial
- Upload nomor seri ke backend
- QR / barcode scanner untuk stiker serial

---

## Kriteria selesai

**0.4.0**

1. Pemakai memanggil `DeviceInfo().getHardwareSerialNumber(context)` dan mendapat `HardwareSerialInfo?`.
2. `SerialModuleAccess` tidak punya fungsi nomor seri.
3. Consumer rules menjaga `SerialPort` / `mFd`.
4. Tag `v0.4.0` terbit sebelum pekerjaan 0.5.0 masuk `master`.

**0.5.0**

1. Dari modul lain, import yang diizinkan hanya API di bagian 9.
2. `SerialPort` `internal` dan JNI tetap jalan di build minify.
3. Komunikasi memakai `suspend` + `Flow`; kirim teks dan byte tersedia.
4. `sendAndReceive` lolos unit test dan uji perangkat.
5. Sample-app dan README memakai API baru.
6. Tag `v0.5.0` terbit, bukan `v1.0.0`.
