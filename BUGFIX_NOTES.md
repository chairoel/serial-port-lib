# Serial Port Library — Bug Report & Fix Notes

> Dokumen ini mencatat semua temuan bug pada library `serial-port`,
> status perbaikan, cara penanganan, dan alasan teknis di baliknya.

---

## Daftar Temuan

| # | Severity | File | Status | Ringkasan |
|---|----------|------|--------|-----------|
| 1 | High | `SerialPort.c` | ✅ Fixed | fd leak saat baudrate invalid |
| 2 | Low | `SerialPort.c` | ✅ Fixed | XON/XOFF di-set ke `c_cflag` bukan `c_iflag` |
| 3 | Medium | `ReadThread.kt` | ✅ Fixed | `stopReading()` tidak bisa unblock thread |
| 4 | High | `SerialHelper.kt` | ✅ Fixed | `open()` dipanggil dua kali → fd leak |
| 5 | Medium | `SerialModuleAccess.kt` | ✅ Fixed | `connect()` abaikan return value |
| 6 | Medium | `SerialPort.c` | ✅ Fixed | `ctrlbits` uninitialized + ioctl tidak dicek |
| 7 | High | `SerialPort.c` | ✅ Fixed | Global `fd` tidak thread-safe |
| 8 | Low | `SerialPort.c` | ✅ Fixed | `setParity()` native kosong (TODO) |
| 9 | Low | `SerialModuleAccess.kt` | ✅ Fixed | Log debug rusak (`"$"`) |
| 10 | Info | `SerialHelper.kt` | ✅ Fixed | `send()` menelan exception + tidak flush |
| 11 | Low | `SerialPort.c` | ✅ Fixed | `case 6` menggunakan `CS5` (seharusnya `CS6`) |
| 12 | Medium | `SerialHelper.kt` | ✅ Fixed | `close()` tidak menghentikan SendThread |

---

## Detail Per Bug

### Bug 1 — fd leak saat baudrate invalid

- **File:** `SerialPort.c` line 265-270
- **Status:** ✅ Fixed
- **Masalah:**
  Saat `getBaudrate()` mengembalikan `-1` (baudrate tidak valid), kode langsung
  `return NULL` tanpa menutup file descriptor yang sudah dibuka di `open()`.
  Ini menyebabkan fd bocor di level OS.
- **Penanganan:**
  Tambahkan `close(fd);` sebelum `return NULL`.
- **Alasan:**
  Setiap `open()` syscall yang berhasil harus dipasangkan dengan `close()`.
  Tanpa itu, fd menumpuk dan akhirnya proses kehabisan file descriptor
  (Linux default limit 1024 per proses).

---

### Bug 2 — XON/XOFF di-set ke field yang salah

- **File:** `SerialPort.c` line 131
- **Status:** ✅ Fixed
- **Masalah:**
  `IXON`, `IXOFF`, `IXANY` di-set ke `options.c_cflag`, padahal flag ini
  didefinisikan oleh POSIX sebagai bit di `c_iflag` (input flags).
  Menulis ke `c_cflag` menyebabkan: (a) software flow control tidak aktif
  karena kernel hanya membaca flag ini dari `c_iflag`, dan (b) bit random
  di `c_cflag` berubah tanpa sengaja.
- **Penanganan:**
  Ganti `options.c_cflag` menjadi `options.c_iflag`.
- **Alasan:**
  Kernel Linux membaca XON/XOFF flag dari `c_iflag`, bukan `c_cflag`.
  `CRTSCTS` (hardware flow control) memang di `c_cflag` karena mengontrol
  hardware pin, tapi `IXON`/`IXOFF` adalah input processing flag.
- **Catatan:** Bug ini dormant — `flow` selalu di-pass `0` sehingga `case 2`
  tidak pernah dieksekusi.

---

### Bug 3 — ReadThread hang saat stopReading()

- **File:** `ReadThread.kt` line 36-38
- **Status:** ✅ Fixed
- **Masalah:**
  `stopReading()` hanya menyetel `readFlag = false`, tapi thread bisa
  sedang terblokir di `input.read(buffer)` (blocking call). Thread tidak
  akan memeriksa `readFlag` sampai `read()` mengembalikan data.
- **Penanganan:**
  Tambahkan `interrupt()` di `stopReading()`.
- **Alasan:**
  `interrupt()` akan menyebabkan `sleep(50)` melempar
  `InterruptedException`, yang ditangkap oleh `catch (e: Throwable)` dan
  thread keluar. Untuk `read()` yang sedang blocking, penutupan fd oleh
  `SerialHelper.close()` akan memaksa `read()` throw IOException.

---

### Bug 4 — open() dipanggil dua kali menyebabkan resource leak

- **File:** `SerialHelper.kt` line 45-47
- **Status:** ✅ Fixed
- **Masalah:**
  Jika `open()` dipanggil saat port sudah terbuka, `mSerialPort` di-overwrite
  dengan instance baru tanpa menutup yang lama. File descriptor lama bocor.
- **Penanganan:**
  Tambahkan guard di awal `open()`:
  ```kotlin
  if (_isOpen) {
      throw IllegalStateException("Port already open. Call close() first.")
  }
  ```
- **Alasan:**
  Explicit error lebih baik daripada silent resource leak. User mendapat
  pesan jelas bahwa mereka harus `close()` dulu.

---

### Bug 5 — connect() mengabaikan return value

- **File:** `SerialModuleAccess.kt` line 27-29
- **Status:** ✅ Fixed
- **Masalah:**
  `setPort()` dan `setBaudRate()` mengembalikan `false` jika port sudah
  terbuka (parameter tidak berubah). Tapi `connect()` tidak memeriksa ini.
  User bisa mendapat callback `result(true, "Connected")` padahal parameter
  yang aktif bukan yang baru diminta.
- **Penanganan:**
  Tambahkan guard `serialControl.isOpen` di awal `connect()`.
- **Alasan:**
  Mencegah reconnect tanpa close, menghindari state yang "diam-diam salah".
  Sekarang user mendapat pesan error yang jelas.

---

### Bug 6 — ctrlbits tidak diinisialisasi + ioctl tidak dicek

- **File:** `SerialPort.c` line 220-238 (blok "RTS control" di `set_serial_port()`)
- **Status:** ✅ Fixed
- **Terpicu di production?** Ya — setiap kali `open()` dipanggil
  (`set_serial_port(..., 0, 0)` → `rts_value = 0`)
- **Kapan benar-benar berdampak?** Hanya jika `ioctl(TIOCMGET)` gagal,
  misalnya USB-to-serial adapter yang tidak mendukung modem control
  (CH340/CH341 di kernel Android lama), adapter tercabut saat `open()`,
  atau SELinux yang memblok ioctl. Pada port serial bawaan SoC biasanya
  sukses sehingga bug ini jarang terlihat.
- **Masalah (sebelumnya):**
  `int ctrlbits;` tidak diinisialisasi (garbage value dari stack). Jika
  `ioctl(fd, TIOCMGET, &ctrlbits)` gagal, `ctrlbits` tetap garbage.
  Kemudian garbage ini dimodifikasi dan ditulis ke hardware via `TIOCMSET`,
  yang bisa menyetel modem control lines (DTR, RTS, loopback, dll.) ke
  state random.
- **Penanganan (sudah diterapkan):**
  ```c
  int ctrlbits = 0;
  if (1 == rts_value) {
      if (ioctl(fd, TIOCMGET, &ctrlbits) == 0) {
          ctrlbits &= ~TIOCM_RTS;
          ioctl(fd, TIOCMSET, &ctrlbits);
      } else {
          LOGE("TIOCMGET failed for RTS disable");
      }
  } else if (0 == rts_value) {
      if (ioctl(fd, TIOCMGET, &ctrlbits) == 0) {
          ctrlbits |= TIOCM_RTS;
          ioctl(fd, TIOCMSET, &ctrlbits);
      } else {
          LOGE("TIOCMGET failed for RTS enable");
      }
  }
  ```
- **Alasan:**
  - `int ctrlbits = 0` → safety net, jika ada code path yang terlewat,
    minimal nilainya 0 bukan garbage dari stack.
  - `if (ioctl(...) == 0)` → hanya lanjutkan modifikasi jika `TIOCMGET`
    berhasil. Saat gagal, skip lebih aman daripada menulis garbage ke
    hardware yang bisa mengganggu sinyal DTR/RTS/loopback.
  - `else { LOGE(...) }` → kegagalan tidak silent, muncul di logcat
    (`adb logcat -s serial:E`).
  - Behavior saat ioctl sukses **identik** dengan kode lama (zero-risk fix).
- **Catatan:** Pada fix ini kode masih memakai global `fd`; sudah diganti
  menjadi `file_fd` (parameter fungsi) oleh fix Bug 7.
- **Hasil uji di A10ST:** 0 pesan `TIOCMGET failed` dari 1500 `open()`
  (`ioctl(TIOCMGET)` selalu sukses di port ini, perilaku sama seperti kode
  lama). Jalur gagal tidak bisa dipicu di perangkat ini, hanya terverifikasi
  via review kode. Adapter USB tanpa modem control belum diuji.
- **Detail lengkap:** lihat `PLAN_BUG6.md`.

---

### Bug 7 — Global fd tidak thread-safe untuk multi-port

- **File:** `SerialPort.c` line 34, 105, 255, 299
- **Status:** ✅ Fixed
- **Terpicu di production?** Tidak (single-port, selalu close sebelum re-open)
- **Masalah:**
  `int fd;` adalah global variable. Jika dua `SerialPort` dibuka bersamaan
  (atau berurutan tanpa close), `fd` global tertimpa. `set_serial_port()`
  menggunakan `fd` global, sehingga konfigurasi bisa diterapkan ke port
  yang salah.
- **Penanganan (sudah diterapkan):**
  1. Ubah `set_serial_port()` agar menerima fd sebagai parameter:
     ```c
     static int set_serial_port(int file_fd, int baud, int databits,
                                int parity, int stopbits, int flow,
                                int rts_value) {
         // gunakan file_fd di semua tempat, bukan fd global
     }
     ```
  2. Di `open()`, jadikan `fd` sebagai local variable:
     ```c
     int fd = open(path_utf, O_RDWR);  // lokal, bukan global
     ```
  3. Pass fd saat pemanggilan:
     ```c
     set_serial_port(fd, baudrate, 8, parity, 1, 0, 0);
     ```
  4. Hapus `int fd;` global.
  5. `set_serial_port()` dijadikan `static` (hanya dipakai di file ini).
- **Alasan:**
  Setiap pemanggilan `open()` punya fd sendiri di stack, sepenuhnya
  thread-safe. Tidak ada shared mutable state antar instance.
- **Verifikasi:** `clang -Wall -fsyntax-only` (NDK 27.1) bersih tanpa
  warning untuk arm64-v8a, armeabi-v7a, x86, dan x86_64.
- **Hasil uji di A10ST** (`/dev/ttysWK3` 9600/none dan `/dev/ttysWK4`
  115200/odd, dibuka bersamaan dari 2 thread, konfigurasi dibaca via
  `stty -a`):

  | | Iterasi | Konfigurasi salah |
  |---|---|---|
  | Kode lama (global `fd`) | 900 (300 + 600) | **5** (baud/parity tertukar antar port) |
  | Kode baru (`file_fd`) | 1800 (300 + 1500) | **0** |

  Bug terbukti nyata dan fix menghilangkannya. Tes buka-tutup 200×, baudrate
  invalid 50×, dan pengecekan fd leak juga lulus di kedua versi. Belum teruji:
  aliran data TX/RX nyata (tidak ada loopback).
- **Detail lengkap:** lihat `PLAN_BUG7.md`.

---

### Bug 8 — setParity() native kosong (TODO)

- **File:** `SerialPort.c` (`Java_..._SerialPort_setParity`),
  `SerialHelper.kt` (`setParity()`)
- **Status:** ✅ Fixed
- **Terpicu di production?** Tidak — tidak ada kode yang memanggil native
  `SerialPort.setParity()` setelah port dibuka
- **Masalah (sebelumnya):**
  `Java_com_mascill_serialport_SerialPort_setParity` dideklarasikan di
  Kotlin sebagai `external fun setParity(parity: Int)` tapi implementasi
  native-nya kosong (`// TODO`). Memanggil method ini tidak akan error
  tapi juga tidak melakukan apa-apa. Selain itu `SerialHelper.setParity()`
  hanya menyimpan field `iParity`, sehingga mengubah parity saat port
  terbuka tidak berpengaruh ke hardware.
- **Penanganan (sudah diterapkan, Opsi A):**
  1. Native `setParity()`: baca fd dari field `mFd` (pola `close()`), cek
     `mFd == NULL` dan `fd < 0`, `tcgetattr`, ubah flag parity (logic sama
     dengan `set_serial_port()`; nilai tidak dikenal → None + `LOGE`),
     `tcflush(TCIFLUSH)`, lalu `tcsetattr(TCSANOW)`.
  2. `SerialHelper.setParity()`: tetap set `iParity`, dan jika `_isOpen`
     panggil `mSerialPort?.setParity(parity)`.
  ```kotlin
  fun setParity(parity: Int) {
      iParity = parity
      if (_isOpen) {
          mSerialPort?.setParity(parity)
      }
  }
  ```
- **Alasan:**
  Method publik yang no-op bisa menjebak user library — mereka percaya
  parity berubah padahal tidak. Opsi hapus API adalah breaking change untuk
  library publik, sedangkan logic parity dan pola JNI sudah ada.
- **Hasil uji di A10ST** (`/dev/ttysWK3`, dibaca via `stty -a`): 18 dari 18
  pengecekan lulus — parity none/even/odd/mark/space berpindah dengan benar
  saat port terbuka, baud (9600), databits (8), dan stopbits (1) tidak
  berubah, port lain tidak terpengaruh, nilai invalid (99, -1) fallback ke
  none tanpa crash, `setParity()` setelah `close()` tidak crash, dan
  `SerialHelper` berperilaku sesuai matriks (sebelum open hanya field,
  saat open langsung ke hardware). Belum teruji: kecocokan dengan perangkat
  lawan nyata (tidak ada loopback). Log `LOGD` tidak muncul di logcat
  perangkat ini (kemungkinan level debug difilter).
- **Catatan:** `SerialPort.setParity()` yang dipanggil langsung setelah
  `close()` memakai angka fd lama; lewat `SerialHelper` ini aman karena ada
  guard `_isOpen`.
- **Detail lengkap:** lihat `PLAN_BUG8.md`.

---

### Bug 9 — Log debug rusak di SerialModuleAccess

- **File:** `SerialModuleAccess.kt` line 79 (`getListPort()`)
- **Status:** ✅ Fixed
- **Masalah (sebelumnya):**
  ```kotlin
  Log.d("TAG", "getListPort commandResult: $")
  ```
  Dua masalah: (a) tag pakai string literal `"TAG"` bukan constant `TAG`
  dari companion object, dan (b) `$` di akhir string — string template
  yang belum selesai, hanya mencetak tanda `$` literal. Baris di atasnya
  (`commandOutput`) juga memakai tag `"TAG"`.
- **Penanganan (sudah diterapkan, Opsi B):**
  Kedua baris memakai constant `TAG`, dan baris `commandResult` mencetak
  field-nya secara eksplisit:
  ```kotlin
  Log.d(TAG, "getListPort commandOutput: $commandOutput")
  Log.d(
      TAG,
      "getListPort commandResult: result=${commandResult.result}, errorMsg=${commandResult.errorMsg}"
  )
  ```
- **Alasan:**
  Plan awal menulis `$commandResult`, tapi `ShellUtils.CommandResult`
  bukan `data class`, sehingga hasilnya hanya `ShellUtils$CommandResult@hash`.
  Mencetak field eksplisit memberi informasi yang berguna (exit code dan
  pesan error). `successMsg` tidak diulang karena sudah ada di baris
  `commandOutput`.
- **Hasil uji di A10ST:** log muncul dengan tag `SerialModuleAccess`
  (`result=0, errorMsg=null`), dan `logcat -s TAG` tidak lagi memuat log
  `getListPort`. Catatan: log level global perangkat ini `I`, jadi level debug
  diaktifkan sementara dengan `setprop log.tag.SerialModuleAccess D` lalu
  dikembalikan.
- **Catatan commit:** pada `HEAD` baris log ini, `import Log`, dan `TAG` belum
  ada; semuanya berasal dari perubahan `SerialModuleAccess.kt` yang belum
  di-commit. Hanya bagian yang dibutuhkan Bug 9 (`import Log`, `TAG`, dua baris
  log di `getListPort()`) yang di-stage; logging `sendDataSerial` dan
  `getHardwareSerialNumber()` (butuh `DeviceSerialHelper.kt` yang untracked)
  tetap unstaged.
- **Detail lengkap:** lihat `PLAN_BUG9.md`.

---

### Bug 10 — send() menelan exception + tidak flush

- **File:** `SerialHelper.kt` line 91-97
- **Status:** ✅ Fixed
- **Masalah (sebelumnya):**
  `catch (_: IOException)` — exception sepenuhnya ditelan tanpa logging.
  Dan tidak ada `flush()` setelah `write()`.
- **Penanganan:**
  Ditambahkan `mOutputStream?.flush()` dan `e.printStackTrace()` untuk
  logging minimal.
- **Saran tambahan:**
  Ganti `e.printStackTrace()` dengan `Log.e(TAG, "send failed", e)` agar
  muncul di logcat dengan tag yang bisa difilter.

---

### Bug 11 — case 6 menggunakan CS5 (seharusnya CS6)

- **File:** `SerialPort.c` line 141-142
- **Status:** ✅ Fixed
- **Terpicu di production?** Tidak — `databits` selalu di-pass `8` dari
  `set_serial_port(baudrate, 8, parity, 1, 0, 0)` sehingga `case 6`
  tidak pernah dieksekusi.
- **Masalah (sebelumnya):**
  ```c
  case 6:
      options.c_cflag |= CS5;  // ← salah, harusnya CS6
  ```
  Pola switch: `case N` seharusnya menggunakan `CSN`. Semua case lain benar
  (`case 5` → `CS5`, `case 7` → `CS7`, `case 8` → `CS8`), hanya `case 6`
  yang salah.
- **Penanganan:**
  Ganti `CS5` menjadi `CS6`:
  ```c
  case 6:
      options.c_cflag |= CS6;
  ```
- **Alasan:**
  `CS5`, `CS6`, `CS7`, `CS8` adalah bitmask yang menentukan jumlah data
  bits per karakter. Jika user memilih 6 data bits tapi `CS5` yang di-set,
  hardware akan dikonfigurasi untuk 5 data bits — menyebabkan data corrupt
  karena 1 bit dari setiap byte terpotong.

---

### Bug 12 — close() tidak menghentikan SendThread

- **File:** `SerialHelper.kt` line 80
- **Status:** ✅ Fixed
- **Masalah (sebelumnya):**
  Saat `close()` dipanggil, `ReadThread` dihentikan via `stopReading()`
  tapi `SendThread` tidak di-destroy. Thread tetap hidup di background,
  menyebabkan thread leak dan potensi crash saat mencoba menulis ke
  stream yang sudah ditutup.
- **Penanganan:**
  Tambahkan `destroySend()` di `close()` sebelum membersihkan stream:
  ```kotlin
  fun close() {
      mReadThread?.stopReading()
      mReadThread = null

      destroySend()           // ← ditambahkan

      mOutputStream = null
      mInputStream = null
      ...
  }
  ```
- **Alasan:**
  `destroySend()` memanggil `killThread()` lalu `resumeThread()` untuk
  membangunkan thread dari `wait()`, sehingga loop bisa keluar. Tanpa ini,
  SendThread yang sedang `wait()` (dalam mode pause) tidak akan pernah
  berhenti — bahkan setelah port ditutup.
