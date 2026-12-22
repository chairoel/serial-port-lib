# Plan Pengerjaan — Cek Nomor Seri Hardware

> **Repo:** `serial-port-lib`  
> **Modul library:** `:serial-port` (AAR via JitPack)  
> **Modul demo:** `:sample-app`  
> **Status:** Draft plan — akan di-merge lebih dulu sebagai docs saja  
> **Branch docs:** `docs/check-serial-number`  
> **Tanggal plan:** 2026-12-22  
> **Perangkat uji acuan:** A10ST, Android 13  
> **Tujuan:** Library dan sample-app bisa menampilkan nomor seri perangkat secara andal, dengan sumber yang jelas, tanpa mencampur perubahan yang tidak terkait.

---

## Daftar Isi

- [1. Ringkasan Keputusan](#1-ringkasan-keputusan)
- [2. Kondisi Saat Ini](#2-kondisi-saat-ini)
- [3. Masalah yang Ingin Diselesaikan](#3-masalah-yang-ingin-diselesaikan)
- [4. Tujuan dan Non-Tujuan](#4-tujuan-dan-non-tujuan)
- [5. Apa Itu Nomor Seri Hardware di Android](#5-apa-itu-nomor-seri-hardware-di-android)
- [6. Kode yang Sudah Ada](#6-kode-yang-sudah-ada)
- [7. Gap pada Kode Saat Ini](#7-gap-pada-kode-saat-ini)
- [8. Rekomendasi Desain](#8-rekomendasi-desain)
- [9. Perilaku yang Diharapkan per Skenario](#9-perilaku-yang-diharapkan-per-skenario)
- [10. Step-by-Step Implementasi](#10-step-by-step-implementasi)
- [11. Referensi File Akhir](#11-referensi-file-akhir)
- [12. Aturan Commit](#12-aturan-commit)
- [13. Checklist Verifikasi](#13-checklist-verifikasi)
- [14. Dampak CI, Rilis, dan JitPack](#14-dampak-ci-rilis-dan-jitpack)
- [15. Dampak dan Risiko](#15-dampak-dan-risiko)
- [16. FAQ](#16-faq)
- [17. Di Luar Scope](#17-di-luar-scope)

---

## 1. Ringkasan Keputusan

Fitur ini menampilkan **nomor seri perangkat Android** yang sedang menjalankan aplikasi, lalu memungkinkan operator menyalinnya. Ini berbeda dari nama port serial (`ttyS1`, `ttyUSB0`) dan berbeda dari data yang lewat kabel serial.

Kode garis besar sudah ada di working tree:

- library membaca serial dari beberapa sumber berurutan
- sample-app menampilkan hasil di card, plus tombol salin dan muat ulang

Yang masih perlu diputuskan sebelum fitur ini dianggap selesai:

| Topik | Keputusan |
|------|-----------|
| **Identitas fitur** | Nomor seri **perangkat**, bukan port `/dev/tty*`. |
| **API library** | `SerialModuleAccess.getHardwareSerialNumber(context)` mengembalikan `HardwareSerialInfo(value, source)`. |
| **Urutan sumber** | `ro.serialno` → `ro.boot.serialno` → sysfs USB `iSerial` → `Build.getSerial()` / `Build.SERIAL` → gagal `unknown`. |
| **`ANDROID_ID`** | Jangan dipakai sebagai nomor seri hardware. Itu ID instalasi, bukan serial pabrik. |
| **Permission** | Sample-app boleh deklarasikan `READ_PHONE_STATE`, tetapi harus minta runtime permission. Library tidak memaksa permission di manifest-nya. |
| **Thread** | Pembacaan serial bersifat blocking (shell). Pemanggil wajib menjalankannya di background thread. Sample-app sudah melakukan ini. |
| **UI** | Card di sample-app menampilkan nilai, sumber, salin, dan muat ulang. |
| **Perubahan campur** | Logging `sendDataSerial`, format `ReadThread`, dan activity yang di-comment di manifest **bukan** bagian fitur ini. |
| **Branch** | Merge plan dulu lewat `docs/check-serial-number`. Implementasi kode menyusul di branch fitur terpisah. |

---

## 2. Kondisi Saat Ini

### 2.1 Working tree

Perubahan fitur ini masih uncommitted. File yang terkait:

| File | Status | Peran |
|------|--------|--------|
| `serial-port/src/main/java/com/mascill/serialport/helper/DeviceSerialHelper.kt` | untracked | Pembaca serial + model `HardwareSerialInfo` |
| `serial-port/src/main/java/com/mascill/serialport/constant/SerialAccess.kt` | modified | Konstanta `getprop` dan path sysfs |
| `serial-port/src/main/java/com/mascill/serialport/access/SerialModuleAccess.kt` | modified | API `getHardwareSerialNumber()`; juga berisi logging `sendDataSerial` yang tidak terkait |
| `sample-app/src/main/java/com/mascill/serialport/sample/MainActivity.kt` | modified | Load, tampil, salin, refresh |
| `sample-app/src/main/res/layout/activity_main.xml` | modified | Card nomor seri |
| `sample-app/src/main/res/values/strings.xml` | modified | Teks UI |
| `sample-app/src/main/res/values/colors.xml` | modified | Warna stroke card |
| `sample-app/src/main/res/drawable/ic_copy.xml` | untracked | Ikon salin |
| `sample-app/src/main/res/drawable/ic_refresh.xml` | untracked | Ikon muat ulang |
| `sample-app/src/main/AndroidManifest.xml` | modified | `READ_PHONE_STATE` + activity lama yang di-comment |

Perubahan yang **ikut di working tree** tetapi di luar fitur ini:

| File | Isi |
|------|-----|
| `serial-port/.../helper/thread/ReadThread.kt` | Hanya format `@Volatile` |
| `SerialModuleAccess.sendDataSerial()` | Logging + `data.toCharArray()` |
| `sample-app/.../AndroidManifest.xml` | Blok activity lama di-comment |
| `cursor_explore_serial_port_folder_struc.md` | Catatan eksplorasi, bukan bagian fitur |

### 2.2 Branch lokal

Plan ini dikerjakan di branch `docs/check-serial-number`, dibuat dari `master`. Merge pertama hanya membawa dokumen plan. Kode fitur yang sudah ada di working tree tidak ikut di PR docs.

### 2.3 Library yang sudah ada

`:serial-port` sudah bisa:

- membuka `/dev/tty*`
- listing port
- mencari `ttyUSB` untuk mode dock

Belum ada API resmi di `master` untuk membaca nomor seri perangkat. Sample-app di `master` juga belum menampilkan nomor seri.

`minSdk` library dan sample-app = 24. `targetSdk` sample-app = 36.

---

## 3. Masalah yang Ingin Diselesaikan

Operator atau teknisi perlu tahu **perangkat mana** yang sedang dicek, misalnya saat uji komunikasi serial di lapangan. Saat ini sample-app hanya menampilkan data port, bukan identitas unit.

Tanpa fitur ini:

- sulit mencocokkan log atau hasil uji dengan stiker serial di bodi perangkat
- sulit membedakan dua unit A10ST yang memakai app yang sama
- pengembang harus `adb shell getprop ro.serialno` secara manual

Fitur ini memberi jalur di dalam app: buka sample-app, lihat nomor seri, salin jika perlu.

---

## 4. Tujuan dan Non-Tujuan

### Tujuan

1. Library menyediakan satu API untuk membaca nomor seri perangkat.
2. API mengembalikan nilai **dan** sumber pembacaannya, supaya hasil bisa diaudit.
3. Sample-app menampilkan nomor seri saat dibuka, bisa disalin, dan bisa dimuat ulang.
4. Jika semua sumber hardware gagal, UI menampilkan status tidak tersedia, tanpa mengarang identitas.
5. Pembacaan tidak memblokir UI thread.
6. Perilaku di A10ST diverifikasi dengan `adb`.

### Non-tujuan

1. Membaca serial number perangkat **eksternal** yang terhubung lewat kabel serial.
2. Mengubah protokol komunikasi serial.
3. Menyimpan nomor seri ke server Transjakarta.
4. Mengganti `ANDROID_ID` atau membuat device fingerprint.
5. Menjamin `Build.getSerial()` berhasil di HP konsumen Android 10+.
6. Menambah unit test instrumented di CI pada tahap ini, kecuali nanti diminta.

---

## 5. Apa Itu Nomor Seri Hardware di Android

Ada beberapa identifier yang sering tertukar:

| Identifier | Contoh sumber | Stabil? | Cocok disebut nomor seri hardware? |
|------------|---------------|---------|--------------------------------------|
| Serial pabrik | `ro.serialno`, `ro.boot.serialno`, stiker bodi | Ya, selama board tidak diganti | Ya |
| USB gadget serial | `/sys/class/android_usb/android0/iSerial` | Biasanya sama dengan serial pabrik di board lama | Ya, jika path-nya ada |
| `Build.getSerial()` | Framework Android | Ya, jika permission cukup | Ya |
| `Build.SERIAL` | API lama, deprecated | Sering `unknown` di Android modern | Cadangan saja |
| `ANDROID_ID` | `Settings.Secure.ANDROID_ID` | Unik per app-signing + user; berubah setelah factory reset | Tidak |
| Nama port | `ttyS1`, `ttysWK3` | Nama node, bukan identitas unit | Tidak |

Untuk perangkat industri seperti A10ST, sumber yang paling berguna biasanya `getprop ro.serialno`, karena nilainya bisa dicocokkan dengan `adb` dan sering sama dengan label perangkat.

Di HP konsumen Android 10+, `Build.getSerial()` umumnya melempar `SecurityException` untuk app biasa, meskipun `READ_PHONE_STATE` sudah diberikan. Karena itu library tidak boleh bergantung hanya pada API itu.

---

## 6. Kode yang Sudah Ada

### 6.1 Urutan baca di `DeviceSerialHelper`

```
getHardwareSerial(context)
    │
    ├─ getprop ro.serialno
    ├─ getprop ro.boot.serialno
    ├─ cat /sys/class/android_usb/android0/iSerial
    ├─ Build.getSerial()  (API 26+) atau Build.SERIAL
    ├─ Settings.Secure.ANDROID_ID
    └─ "unknown" / source "none"
```

Nilai dianggap valid jika tidak kosong, bukan `unknown`, dan bukan `null`.

Shell dijalankan tanpa root:

```kotlin
execCommand(command, false)
```

`Build.getSerial()` dibungkus `try/catch SecurityException`.

### 6.2 API library

```kotlin
fun getHardwareSerialNumber(context: Context): HardwareSerialInfo {
    return DeviceSerialHelper.getHardwareSerial(context)
}
```

`HardwareSerialInfo` saat ini tinggal di package `helper`:

```kotlin
data class HardwareSerialInfo(
    val value: String,
    val source: String
)
```

### 6.3 Sample-app

Saat `onCreate`:

1. pasang listener salin dan muat ulang
2. panggil `loadHardwareSerial()`
3. set teks `Memuat…`
4. baca serial di `Thread`
5. update UI di main thread
6. aktifkan tombol salin jika `source != "none"`

Salin memakai `ClipboardManager`. Refresh mengulang pembacaan.

### 6.4 UI

Card di bawah title berisi:

- label `Nomor Seri Hardware`
- nilai monospace, selectable, ellipsize middle
- teks `Sumber: …`
- tombol salin
- tombol muat ulang

---

## 7. Gap pada Kode Saat Ini

Kode sudah bisa dipakai sebagai kerangka, tetapi belum siap dianggap selesai.

### 7.1 `ANDROID_ID` ditampilkan sebagai nomor seri hardware

Fallback terakhir sebelum `unknown` adalah `ANDROID_ID`. UI tetap berjudul **Nomor Seri Hardware**. Operator bisa menyalin nilai yang **bukan** serial pabrik, lalu mengira itu identitas unit.

Rekomendasi: hapus fallback `ANDROID_ID`. Jika semua sumber hardware gagal, kembalikan `unknown` / `none`.

### 7.2 Permission hanya dideklarasikan

`sample-app` menambah:

```xml
<uses-permission android:name="android.permission.READ_PHONE_STATE" />
```

Tidak ada permintaan runtime. Di Android 6+, permission berbahaya tidak aktif hanya karena ada di manifest. Akibatnya `Build.getSerial()` bisa gagal meskipun sumber `getprop` masih bisa berhasil.

Library manifest saat ini kosong. Itu benar: permission adalah tanggung jawab app pemakai. Yang kurang adalah dokumentasi dan permintaan runtime di sample-app.

### 7.3 Tidak ada KDoc / README

Pemakai JitPack belum melihat:

- fungsi baru
- bahwa pemanggilan bersifat blocking
- permission yang mungkin dibutuhkan
- arti field `source`

### 7.4 `HardwareSerialInfo` bocor dari package helper

Sample-app mengimpor:

```kotlin
import com.mascill.serialport.helper.HardwareSerialInfo
```

API publik lebih rapi jika model hasil ada di package `access`, atau minimal terdokumentasi sebagai bagian dari kontrak `SerialModuleAccess`.

### 7.5 Path sysfs bersifat perangkat-lama

`/sys/class/android_usb/android0/iSerial` tidak ada di banyak perangkat modern yang memakai configfs. Di A10ST path ini harus dicek langsung. Jika tidak ada, helper harus lanjut ke sumber berikutnya tanpa error UI.

### 7.6 `getprop` lewat shell, bukan `android.os.SystemProperties`

Pendekatan shell konsisten dengan `getListPort()` yang sudah ada. Risikonya:

- SELinux bisa menolak `getprop` dari proses app
- `ShellUtils` menggabungkan stdout tanpa newline; untuk `getprop` satu baris ini masih aman
- command gagal hanya menghasilkan `successMsg` kosong, lalu helper lanjut ke sumber berikutnya

Ini diterima untuk board industri, asalkan diverifikasi di A10ST.

### 7.7 Sample-app tidak minta permission sebelum baca

`loadHardwareSerial()` langsung jalan di `onCreate`. Jika nanti `Build.getSerial()` menjadi sumber penting, permission harus diminta dulu. Untuk A10ST, `ro.serialno` kemungkinan cukup, tetapi sample-app tetap harus benar secara Android.

### 7.8 Perubahan tidak terkait ikut di file yang sama

`SerialModuleAccess.kt` juga mengubah logging kirim data. `ReadThread.kt` hanya merapikan format. Manifest sample-app menyimpan activity lama yang di-comment. Semua itu harus dipisah dari commit fitur nomor seri.

### 7.9 File resource belum rapi

- `colors.xml` dan `SerialAccess.kt` tidak diakhiri newline
- `READ_PHONE_STATE` belum tentu cukup di `targetSdk` 36

### 7.10 Belum ada bukti uji perangkat

Plan bug sebelumnya diuji di A10ST. Fitur ini belum punya catatan:

- output `adb shell getprop ro.serialno`
- nilai yang tampil di app
- sumber yang terpilih
- hasil salin clipboard

---

## 8. Rekomendasi Desain

### 8.1 Kontrak API

Tetap pakai satu fungsi di `SerialModuleAccess`:

```kotlin
fun getHardwareSerialNumber(context: Context): HardwareSerialInfo
```

Aturan hasil:

| Kondisi | `value` | `source` |
|---------|---------|----------|
| Berhasil dari properti | serial sebenarnya | `ro.serialno` atau `ro.boot.serialno` |
| Berhasil dari sysfs | serial sebenarnya | `android_usb` |
| Berhasil dari framework | serial sebenarnya | `Build.getSerial` |
| Semua gagal | `unknown` | `none` |

Jangan kembalikan `ANDROID_ID` dengan judul nomor seri hardware.

### 8.2 Urutan sumber yang disarankan

1. `getprop ro.serialno`  
   Paling umum di board Android, mudah dicek dengan `adb`.
2. `getprop ro.boot.serialno`  
   Cadangan jika `ro.serialno` kosong.
3. `cat /sys/class/android_usb/android0/iSerial`  
   Cadangan board lama. Jika file tidak ada, lanjut.
4. `Build.getSerial()` pada API 26+, atau `Build.SERIAL` di bawahnya.  
   Cadangan jika shell ditolak tetapi permission framework ada.
5. Gagal: `unknown`.

Tidak memakai root. Library ini sudah memakai shell non-root untuk listing port; fitur serial mengikuti pola yang sama.

### 8.3 Threading

`getHardwareSerialNumber()` tetap sinkron dan blocking, sama seperti `getListPort()`. Dokumentasikan bahwa pemanggil harus memakai background thread.

Sample-app sudah benar:

```kotlin
Thread {
    val info = serialAccess.getHardwareSerialNumber(applicationContext)
    mainHandler.post { displayHardwareSerial(info) }
}.start()
```

Jangan pindahkan shell ke main thread.

### 8.4 Permission

Library:

- tidak menambah `READ_PHONE_STATE` ke `serial-port/src/main/AndroidManifest.xml`
- menangkap `SecurityException`
- menjelaskan di KDoc/README bahwa `Build.getSerial()` mungkin butuh permission app

Sample-app:

- deklarasikan `READ_PHONE_STATE`
- minta runtime permission jika belum diberikan
- tetap coba `getprop` lebih dulu, karena di A10ST itu sumber utama dan tidak bergantung pada dialog permission
- jika user menolak permission, sumber framework dilewati, sumber shell tetap dicoba

### 8.5 UI sample-app

Pertahankan card yang sudah ada. Penyesuaian kecil:

- jika `source == "none"`, tampilkan `unknown` atau string `Nomor seri tidak tersedia`
- tombol salin nonaktif saat tidak ada serial hardware
- teks sumber tetap tampil, supaya teknisi tahu nilai itu dari `ro.serialno` atau sumber lain
- refresh boleh dipanggil berulang; tidak perlu cache permanen

### 8.6 Penempatan model

Opsi yang disarankan: pindahkan `HardwareSerialInfo` ke package `access`, atau biarkan di `helper` tetapi ekspor lewat API yang sama. Untuk perubahan kecil, membiarkan di `helper` masih diterima **jika** KDoc `getHardwareSerialNumber()` menjelaskan tipe kembaliannya. Jangan biarkan sample-app menjadi satu-satunya dokumentasi.

### 8.7 Yang tidak diubah

- JNI / `SerialPort.c`
- alur buka/tutup port
- `getListPort()` dan mode dock
- `minSdk` 24

---

## 9. Perilaku yang Diharapkan per Skenario

| Skenario | Hasil library | Hasil sample-app |
|----------|---------------|------------------|
| A10ST, `ro.serialno` terisi | `value=<serial>`, `source=ro.serialno` | Card menampilkan serial itu; salin aktif |
| `ro.serialno` kosong, `ro.boot.serialno` terisi | pakai boot serial | Sumber tertulis `ro.boot.serialno` |
| Properti kosong, sysfs `iSerial` ada | pakai sysfs | Sumber `android_usb` |
| Shell gagal, `Build.getSerial()` berhasil | pakai framework | Sumber `Build.getSerial` |
| Semua sumber hardware gagal | `unknown` / `none` | Tombol salin nonaktif; toast jika tetap ditekan |
| User menekan muat ulang | baca ulang dari awal | UI kembali ke `Memuat…` lalu hasil baru |
| User menekan salin saat serial valid | — | Clipboard berisi serial; toast konfirmasi |
| Port serial sedang terbuka | pembacaan serial perangkat tetap jalan | Tidak menutup port |
| Dipanggil di main thread | tetap mengembalikan hasil, tetapi bisa jank | Sample-app tidak boleh melakukan ini |

Nilai di app harus sama dengan:

```bash
adb shell getprop ro.serialno
```

jika sumber yang terpilih adalah `ro.serialno`.

---

## 10. Step-by-Step Implementasi

Kerjakan setelah plan ini di-merge. Implementasi kode tidak dilakukan di branch docs.

### Langkah 0 — Merge docs dulu, lalu siapkan branch fitur

1. Di `docs/check-serial-number`, commit dan PR hanya `docs/dev/PLAN_HARDWARE_SERIAL_NUMBER.md`.
2. Jangan ikutkan kode library, sample-app, atau file eksplorasi.
3. Setelah plan masuk `master`, buat branch fitur terpisah untuk implementasi.
4. Bawa hanya file fitur nomor seri.
5. Tinggalkan `ReadThread.kt`, logging `sendDataSerial`, comment manifest, dan file eksplorasi.

### Langkah 1 — Kunci kontrak library

1. Hapus fallback `ANDROID_ID` dari `DeviceSerialHelper`.
2. Pertahankan validasi `unknown` / kosong / `null`.
3. Pastikan setiap sumber gagal secara diam-diam lalu lanjut, tanpa crash.
4. Tambah KDoc pada `DeviceSerialHelper.getHardwareSerial()` dan `SerialModuleAccess.getHardwareSerialNumber()`.
5. Jelaskan bahwa fungsi blocking.

Contoh KDoc yang dituju:

```kotlin
/**
 * Membaca nomor seri perangkat Android.
 *
 * Fungsi ini blocking karena memakai shell `getprop` / `cat`.
 * Panggil dari background thread.
 *
 * Urutan sumber: ro.serialno, ro.boot.serialno, sysfs iSerial,
 * lalu Build.getSerial()/Build.SERIAL.
 *
 * @return nilai serial dan nama sumber. Jika gagal, value `unknown` dan source `none`.
 */
```

### Langkah 2 — Rapikan konstanta

Di `SerialAccess.kt`:

- pertahankan tiga konstanta yang sudah ada
- akhiri file dengan newline
- jangan ubah konstanta listing port / dock

### Langkah 3 — Permission sample-app

1. Pertahankan `READ_PHONE_STATE` di manifest sample-app.
2. Hapus blok activity yang di-comment.
3. Di `MainActivity`, cek permission sebelum mengandalkan `Build.getSerial()`.
4. Jika permission belum ada, minta runtime permission.
5. Setelah user menjawab, panggil `loadHardwareSerial()` lagi.
6. Penolakan permission tidak boleh membuat app crash.

Karena `getprop` dicoba lebih dulu, A10ST tetap bisa menampilkan serial meskipun dialog permission belum muncul. Tetap implementasikan permintaan runtime agar jalur `Build.getSerial()` benar.

### Langkah 4 — UI sample-app

1. Pertahankan card, ikon, string, dan warna yang sudah ada.
2. Pastikan `tvSerialSource` terisi setelah load.
3. Nonaktifkan salin saat `source == "none"`.
4. Refresh harus aman ditekan berkali-kali.
5. Jangan ubah alur connect/send/receive kecuali constraint layout yang sudah bergeser karena card.

### Langkah 5 — Dokumentasi pemakaian

Update `README.md`:

- fitur baru: baca nomor seri perangkat
- contoh panggilan dari background thread
- arti `HardwareSerialInfo.source`
- catatan permission
- bedakan nomor seri perangkat vs nama port `/dev/tty*`

Tambahkan juga di bagian Sample App bahwa demo menampilkan nomor seri.

### Langkah 6 — Build lokal

```bash
./gradlew :serial-port:assembleRelease :sample-app:assembleDebug
```

Keduanya harus sukses. Fitur ini menyentuh library, jadi CI library dan sample-app akan jalan.

### Langkah 7 — Uji di A10ST

Ikuti [checklist verifikasi](#13-checklist-verifikasi). Catat nilai `adb` dan nilai di app.

### Langkah 8 — Update plan ini

Setelah implementasi, ubah status plan, isi hasil uji, dan daftar file akhir yang benar-benar berubah.

---

## 11. Referensi File Akhir

| File | Tindakan |
|------|----------|
| `serial-port/.../helper/DeviceSerialHelper.kt` | Rapikan fallback, validasi, KDoc |
| `serial-port/.../constant/SerialAccess.kt` | Pertahankan konstanta serial; rapikan newline |
| `serial-port/.../access/SerialModuleAccess.kt` | Pertahankan `getHardwareSerialNumber()`; jangan bawa logging kirim data |
| `serial-port/src/main/AndroidManifest.xml` | Tidak menambah permission |
| `sample-app/.../MainActivity.kt` | Load/copy/refresh + runtime permission |
| `sample-app/.../activity_main.xml` | Pertahankan card |
| `sample-app/.../strings.xml` | Pertahankan teks fitur |
| `sample-app/.../colors.xml` | Pertahankan warna; tambah newline |
| `sample-app/.../ic_copy.xml` | Pertahankan |
| `sample-app/.../ic_refresh.xml` | Pertahankan |
| `sample-app/.../AndroidManifest.xml` | Permission saja; hapus comment activity lama |
| `README.md` | Tambah cara pakai API nomor seri |
| `docs/dev/PLAN_HARDWARE_SERIAL_NUMBER.md` | Merge dulu sebagai docs; update status setelah implementasi |

File yang tidak disentuh oleh fitur ini: `ReadThread.kt`, `SerialPort.c`, `jitpack.yml`, workflow CI.

---

## 12. Aturan Commit

Pakai conventional commits. Saran pemisahan:

1. `docs: add plan for checking device serial number`  
   Hanya plan ini. Ini yang di-merge lebih dulu dari `docs/check-serial-number`.
2. `feat(serial-port): read device hardware serial number`  
   Library: helper, konstanta, API. Branch fitur terpisah setelah plan masuk `master`.
3. `feat(sample-app): show device hardware serial number`  
   UI, permission, copy/refresh.
4. `docs: document hardware serial number API`  
   README pemakaian, setelah kodenya ada.

Jangan gabungkan:

- format `ReadThread`
- logging `sendDataSerial`
- sisa uji CI
- bump versi manual

Merge docs-only tidak merakit library dan tidak menaikkan versi JitPack. Merge kode library nanti akan membuka Release PR. Jangan merge hanya untuk uji UI.

Contoh pesan commit library:

```text
feat(serial-port): read device hardware serial number

Expose a blocking API that returns the Android device serial and the
source used to read it, so sample-app and consumers can identify the unit.
```

---

## 13. Checklist Verifikasi

### 13.1 Build

- [ ] `./gradlew :serial-port:assembleRelease` sukses
- [ ] `./gradlew :sample-app:assembleDebug` sukses
- [ ] Tidak ada file fitur yang tertinggal untracked

### 13.2 A10ST — sumber kebenaran

Jalankan:

```bash
adb shell getprop ro.serialno
adb shell getprop ro.boot.serialno
adb shell cat /sys/class/android_usb/android0/iSerial
adb shell getprop ro.build.version.sdk
```

Catat hasilnya di bagian hasil implementasi plan ini.

### 13.3 Sample-app

- [ ] App terbuka tanpa crash
- [ ] Card nomor seri tampil di bawah title
- [ ] Nilai awal `Memuat…`, lalu terisi
- [ ] Nilai sama dengan `adb shell getprop ro.serialno` jika sumbernya `ro.serialno`
- [ ] Teks sumber sesuai pembaca yang berhasil
- [ ] Tombol salin mengisi clipboard dengan nilai yang tampil
- [ ] Tombol muat ulang membaca ulang tanpa freeze UI
- [ ] Connect/send/receive serial tetap berfungsi setelah card ditambahkan
- [ ] Mode dock tetap berfungsi
- [ ] Jika serial tidak tersedia, salin nonaktif dan app tidak crash

### 13.4 Permission

- [ ] Jika `READ_PHONE_STATE` ditolak, app tetap hidup
- [ ] Jika `getprop` berhasil, serial tetap tampil meskipun permission ditolak
- [ ] Tidak ada `SecurityException` yang tidak tertangkap di logcat

### 13.5 Negatif

- [ ] `ANDROID_ID` tidak tampil sebagai nomor seri hardware
- [ ] Nilai `unknown` tidak bisa disalin sebagai identitas unit
- [ ] Rotasi layar tidak membuat app crash; pembacaan boleh diulang

### 13.6 Library API

- [ ] Pemanggil di luar sample-app bisa memakai `SerialModuleAccess.getHardwareSerialNumber(context)`
- [ ] Hasil membawa `value` dan `source`
- [ ] Fungsi aman dipanggil berulang

---

## 14. Dampak CI, Rilis, dan JitPack

PR pertama hanya mengubah `docs/**`.

| Alur | PR docs `docs/check-serial-number` | PR kode fitur nanti |
|------|-------------------------------------|---------------------|
| CI `library` | Skip | Jalan |
| CI `sample-app` | Skip | Jalan |
| `ci-ok` | Hijau jika skip sukses | Hijau hanya jika kedua build lulus |
| release-please | Tidak membuka rilis | Commit `feat` library membuka Release PR setelah merge |
| JitPack | Tidak berubah | Versi baru hanya setelah tag rilis |

Jangan uji fitur ini dengan commit docs-only. KDoc di file `.kt` library tetap dihitung sebagai perubahan `serial-port/**`.

---

## 15. Dampak dan Risiko

| Risiko | Dampak | Mitigasi |
|--------|--------|----------|
| `getprop` ditolak SELinux | Serial kosong di app konsumen | Fallback ke sumber berikutnya; uji di A10ST |
| `Build.getSerial()` ditolak di Android 10+ | Sumber framework gagal | Jangan andalkan sumber ini sebagai satu-satunya jalur |
| `ANDROID_ID` tampil sebagai serial | Salah identifikasi unit | Hapus fallback itu |
| Shell di main thread | UI freeze | Sample-app sudah pakai background thread; dokumentasikan untuk consumer |
| Permission tidak diminta | Cadangan framework gagal | Runtime request di sample-app |
| Path sysfs tidak ada | Helper harus lanjut | Anggap gagal biasa, bukan error fatal |
| Perubahan campur ikut ter-commit | Review sulit, regresi tersembunyi | Branch dan commit terpisah |
| Merge `feat` library | Release PR terbuka | Merge hanya jika siap rilis |

Privasi: nomor seri hardware adalah identifier perangkat. Sample-app hanya menampilkan dan menyalin di perangkat lokal. Jangan kirim nilai itu ke log produksi atau server tanpa kebutuhan yang jelas. `Log.d` berisi serial sebaiknya dihindari.

---

## 16. FAQ

**Apakah ini membaca serial number alat yang dicolok ke port serial?**  
Tidak. Ini nomor seri **perangkat Android** yang menjalankan app.

**Kenapa tidak cukup `Build.getSerial()`?**  
Karena di Android modern API itu sering ditolak untuk app biasa. Board industri lebih sering masih mengizinkan `ro.serialno`.

**Kenapa hasilnya membawa `source`?**  
Supaya teknisi tahu angka itu dari properti, sysfs, atau framework. Jika nilainya meragukan, sumbernya bisa dicek ulang dengan `adb`.

**Apakah library perlu root?**  
Tidak untuk desain saat ini. Sama seperti listing port, perintah dijalankan lewat `sh`. Jika suatu board menolak `getprop` tanpa root, itu batasan perangkat, bukan alasan menambah `su` secara default.

**Apakah sample-app wajib untuk consumer JitPack?**  
Tidak. Consumer cukup memanggil API library. Sample-app hanya demo.

**Apakah `READ_PHONE_STATE` harus ada di library?**  
Tidak. Library menangkap kegagalan permission. App pemakai yang memakai jalur `Build.getSerial()` perlu deklarasi dan runtime grant sendiri.

**Kenapa plan ini tidak dilanjutkan dari tes CI docs-only?**  
Karena yang sedang dikerjakan adalah fitur nomor seri. Tes CI path filter bisa dilanjutkan terpisah.

---

## 17. Di Luar Scope

1. Membaca serial perangkat eksternal via protokol serial
2. Upload nomor seri ke backend
3. QR code / barcode scanner untuk stiker serial
4. Root helper atau `su` default
5. Mengganti `ANDROID_ID` sebagai identitas app
6. Perubahan baud rate, parity, atau JNI
7. Publish JitPack
8. Melanjutkan tes CI path filter

---

## Lampiran A — Peta file ke tanggung jawab

```
Sample-app UI
    │  load / copy / refresh
    ▼
SerialModuleAccess.getHardwareSerialNumber(context)
    │
    ▼
DeviceSerialHelper.getHardwareSerial(context)
    ├─ ShellUtils.execCommand("getprop ro.serialno")
    ├─ ShellUtils.execCommand("getprop ro.boot.serialno")
    ├─ ShellUtils.execCommand("cat …/iSerial")
    ├─ Build.getSerial() / Build.SERIAL
    └─ unknown
```

## Lampiran B — Perintah cek cepat di perangkat

```bash
adb shell getprop ro.serialno
adb shell getprop ro.boot.serialno
adb shell cat /sys/class/android_usb/android0/iSerial
adb shell dumpsys package com.mascill.serialport.sample | grep READ_PHONE_STATE
```

## Lampiran C — Kriteria selesai

Pekerjaan dianggap selesai jika:

1. Library mengembalikan serial hardware beserta sumbernya.
2. `ANDROID_ID` tidak dipakai sebagai nomor seri hardware.
3. Sample-app menampilkan, menyalin, dan memuat ulang nomor seri.
4. Nilai di A10ST cocok dengan `adb` untuk sumber yang terpilih.
5. Port serial sample-app tetap bisa connect/send/receive.
6. README menjelaskan API dan permission.
7. Commit fitur tidak membawa perubahan yang tidak terkait.
8. Hasil uji dicatat di plan ini.
