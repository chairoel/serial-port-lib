# Plan Penanganan Bug 7 — Global `fd` Tidak Thread-Safe

> **File:** `SerialPort.c` line 35, 106, 254, 293
> **Severity:** High
> **Status:** ✅ Fixed & diuji di A10ST — dormant di production (single-port), tapi berbahaya untuk multi-port
> **Prasyarat:** Tidak ada (bisa dikerjakan mandiri)
> **Catatan:** Jika Bug 6 juga dikerjakan, sebaiknya digabung dalam satu commit
> karena keduanya ada di fungsi yang sama (`set_serial_port`).

---

## Daftar Isi

- [Latar Belakang](#latar-belakang)
- [Penjelasan Masalah](#penjelasan-masalah)
  - [Apa itu file descriptor?](#apa-itu-file-descriptor)
  - [Kenapa global variable berbahaya?](#kenapa-global-variable-berbahaya)
  - [Skenario masalah: multi-port bersamaan](#skenario-masalah-multi-port-bersamaan)
  - [Skenario masalah: sequential tanpa close](#skenario-masalah-sequential-tanpa-close)
- [Kenapa close() Tidak Terkena Bug Ini?](#kenapa-close-tidak-terkena-bug-ini)
- [Apakah Terpicu di Production?](#apakah-terpicu-di-production)
- [Penanganan](#penanganan)
  - [Step 1: Hapus global fd](#step-1-hapus-global-fd)
  - [Step 2: Jadikan fd di open() sebagai local variable](#step-2-jadikan-fd-di-open-sebagai-local-variable)
  - [Step 3: Ubah signature set_serial_port()](#step-3-ubah-signature-set_serial_port)
  - [Step 4: Ganti semua fd di set_serial_port()](#step-4-ganti-semua-fd-di-set_serial_port-menjadi-file_fd)
  - [Step 5: Update pemanggilan di open()](#step-5-update-pemanggilan-di-open)
- [Kode Akhir Lengkap (Referensi)](#kode-akhir-lengkap-referensi)
- [Alasan Teknis](#alasan-teknis)
- [Checklist Verifikasi](#checklist-verifikasi)
- [Dampak & Risiko](#dampak--risiko)
- [FAQ](#faq)

---

## Latar Belakang

### Apa itu file descriptor?

Saat program membuka file atau device di Linux, kernel mengembalikan
sebuah integer yang disebut **file descriptor (fd)**. Ini seperti
"nomor tiket" di loket pelayanan:

```
open("/dev/ttyS1", O_RDWR) → kernel mengembalikan fd = 3
open("/dev/ttyS2", O_RDWR) → kernel mengembalikan fd = 4

Semua operasi selanjutnya pakai nomor ini:
  read(3, buffer, size)      → baca dari ttyS1
  write(4, data, size)       → tulis ke ttyS2
  ioctl(3, TIOCMGET, &bits)  → baca status kontrol ttyS1
  close(3)                   → tutup ttyS1
```

Jika Anda menggunakan nomor yang salah (misalnya pakai fd=4 padahal mau
akses ttyS1), operasi akan mengenai **device yang salah**.

### Alur di mana fd digunakan

```
Kotlin: SerialHelper.open()
  └─ C: Java_com_mascill_serialport_SerialPort_open()
       │
       ├─ fd = open(path, O_RDWR)         ← fd ditimpa ke GLOBAL (sumber bug)
       ├─ getBaudrate(baudrate)
       ├─ tcgetattr(fd, &cfg)              ← pakai fd global
       ├─ cfmakeraw(&cfg)
       ├─ tcsetattr(fd, &cfg)              ← pakai fd global
       ├─ set_serial_port(baud, 8, ...)
       │    ├─ ioctl(fd, ...)              ← pakai fd global (8 tempat)
       │    ├─ tcgetattr(fd, ...)          ← pakai fd global
       │    ├─ tcsetattr(fd, ...)          ← pakai fd global
       │    └─ tcflush(fd, ...)            ← pakai fd global
       └─ return FileDescriptor(fd)        ← pakai fd global
```

---

## Penjelasan Masalah

### Kode bermasalah

```c
// Line 35: global variable — SATU untuk semua pemanggilan
int fd;

// Line 254: di dalam open(), menulis ke global
fd = open(path_utf, O_RDWR);

// Line 106-234: set_serial_port() membaca dari global
int set_serial_port(int baud, int databits, ...) {
    ioctl(fd, ...);        // line 110
    tcgetattr(fd, ...);    // line 114
    tcflush(fd, ...);      // line 213
    tcsetattr(fd, ...);    // line 215
    ioctl(fd, ...);        // line 225, 227, 229, 231
}
```

### Kenapa global variable berbahaya?

Variable global di C adalah **satu lokasi memori** yang bisa diakses oleh
semua fungsi, semua thread, tanpa proteksi apapun.

**Analoginya:** Bayangkan ada **satu papan tulis** di kantor yang dipakai
oleh semua karyawan untuk menulis nomor telepon pelanggan mereka saat ini.

```
1. Karyawan A menulis: "08123456789" (pelanggan A)
2. Karyawan B datang dan menulis: "08987654321" (pelanggan B)
   → Nomor pelanggan A TERHAPUS dari papan
3. Karyawan A kembali untuk menelepon "pelanggannya"
   → Tapi yang tertulis di papan sudah nomor pelanggan B
4. Karyawan A menelepon orang yang salah!
```

Ini persis yang terjadi dengan `int fd;` global:
- **Papan tulis** = variable `fd` global
- **Karyawan A** = Thread/pemanggilan yang membuka port pertama
- **Karyawan B** = Thread/pemanggilan yang membuka port kedua
- **Nomor telepon** = file descriptor (nomor tiket device)

---

### Skenario masalah: Multi-port bersamaan

Jika dua thread membuka port berbeda secara bersamaan:

```
Waktu   Thread A (port ttyS1)                 Thread B (port ttyS2)         fd global
─────   ─────────────────────────────         ─────────────────────────     ─────────
  1     fd = open("/dev/ttyS1", O_RDWR)                                     fd = 3
  2     getBaudrate(9600) → OK                                              fd = 3
  3     tcgetattr(fd=3, &cfg) → OK                                          fd = 3
  4     cfmakeraw + tcsetattr(fd=3) → OK                                    fd = 3
  5                                           fd = open("/dev/ttyS2")       fd = 4 ⚠️
  6     set_serial_port(...)                                                fd = 4
        └─ ioctl(fd=4, MSM_ENABLE_CLOCK)   ← SALAH! Harusnya fd=3
        └─ tcgetattr(fd=4, &options)        ← SALAH! Baca config ttyS2
        └─ tcsetattr(fd=4, &options)        ← SALAH! Tulis config ke ttyS2
        └─ ioctl(fd=4, TIOCMSET, ...)       ← SALAH! Set RTS di ttyS2

  Hasil:
  ┌─────────────────────────────────────────────────────────────────────┐
  │ ttyS1 (Thread A):                                                   │
  │   FileDescriptor = 3 (benar)                                        │
  │   Tapi set_serial_port() mengkonfigurasi fd=4 (ttyS2!)              │
  │   → ttyS1 hanya punya config raw mode + baud rate                   │
  │   → Tidak ada parity, databits, RTS yang benar                      │
  │   → Data mungkin corrupt                                            │
  ├─────────────────────────────────────────────────────────────────────┤
  │ ttyS2 (Thread B):                                                   │
  │   FileDescriptor = 4 (benar)                                        │
  │   Tapi menerima konfigurasi DUA KALI:                               │
  │   → Dari Thread A (config untuk ttyS1) + dari Thread B sendiri      │
  │   → Config akhir mungkin salah (tergantung timing)                  │
  └─────────────────────────────────────────────────────────────────────┘
```

---

### Skenario masalah: Sequential tanpa close

Meskipun bukan multi-thread, jika user buat dua SerialPort berurutan
(sebelum fix Bug 4 diterapkan):

```kotlin
val portA = SerialPort(File("/dev/ttyS1"), 9600, true, 0)
// fd global = 3
// set_serial_port() pakai fd=3 ✓ (kebetulan benar, karena sequential)

val portB = SerialPort(File("/dev/ttyS2"), 115200, true, 1)
// fd global = 4
// set_serial_port() pakai fd=4 ✓ (kebetulan benar)

// Tapi:
// - portA masih memegang FileDescriptor(3)
// - fd global sekarang = 4
// - Jika ada fungsi lain yang membaca fd global → pakai fd=4, bukan fd=3
```

Setelah Bug 4 diperbaiki (guard `_isOpen`), skenario sequential ini tidak
lagi terjadi di level `SerialHelper`. Tapi jika user mengakses class
`SerialPort` langsung (bukan via `SerialHelper`), masalah tetap ada.

---

## Kenapa `close()` Tidak Terkena Bug Ini?

Fungsi `close()` sudah benar — ia membaca fd langsung dari **Java object**,
bukan dari global:

```c
// close() — BENAR: baca fd dari Java object
jfieldID mFdID = (*env)->GetFieldID(env, SerialPortClass, "mFd", "Ljava/io/FileDescriptor;");
jfieldID descriptorID = (*env)->GetFieldID(env, FileDescriptorClass, "descriptor", "I");

jobject mFd = (*env)->GetObjectField(env, thiz, mFdID);
jint descriptor = (*env)->GetIntField(env, mFd, descriptorID);

LOGD("close(fd = %d)", descriptor);
close(descriptor);  // pakai fd dari object, BUKAN global
```

Ini membuktikan bahwa pendekatan "baca fd dari parameter/object" sudah
pernah dipakai di codebase ini dan bekerja dengan benar. Kita hanya perlu
menerapkan pendekatan yang sama ke `set_serial_port()`.

---

## Apakah Terpicu di Production?

**Tidak saat ini** — karena:

1. Production hanya pakai **satu port** dalam satu waktu
2. Selalu **close sebelum re-open**
3. Bug 4 sudah diperbaiki (guard `_isOpen` di `SerialHelper.open()`)

Tapi untuk **library publik** (didistribusikan via JitPack), user lain
mungkin membuka multi-port. Bug ini tetap harus diperbaiki karena:

- Anda tidak bisa mengontrol bagaimana user menggunakan library
- Jika di masa depan armada Transjakarta butuh multi-port (misalnya
  pembaca kartu + printer struk di port berbeda), bug langsung aktif
- Bug multi-threading seperti ini sangat sulit di-debug karena terjadi
  secara intermittent (tergantung timing)

---

## Penanganan

### Step 1: Hapus global `fd`

**Lokasi:** Line 35
**Aksi:** Hapus seluruh baris

```c
// HAPUS baris ini:
int fd;
```

**Alasan:**

1. **Memaksa compiler mendeteksi masalah.** Setelah dihapus, semua tempat
   yang masih mereferensi `fd` global akan menjadi compile error:
   ```
   error: use of undeclared identifier 'fd'
   ```
   Ini memastikan kita tidak melewatkan satu pun penggunaan yang perlu diubah.
   Compiler menjadi "safety net" kita.

2. **Menghilangkan shared mutable state.** Tanpa global, tidak ada lagi
   satu variable yang bisa ditimpa oleh pemanggilan lain. Setiap
   pemanggilan akan punya fd sendiri.

---

### Step 2: Jadikan `fd` di `open()` sebagai local variable

**Lokasi:** Line 250-254 (di dalam `Java_com_mascill_serialport_SerialPort_open`)
**Aksi:** Deklarasi `int fd;` di awal scope, sebelum block opening device

```c
// SEBELUM:
/* Opening device */
{
    jboolean iscopy;
    const char *path_utf = (*env)->GetStringUTFChars(env, path, &iscopy);
    fd = open(path_utf, O_RDWR);
    ...
}

// SESUDAH:
/* Opening device */
int fd;
{
    jboolean iscopy;
    const char *path_utf = (*env)->GetStringUTFChars(env, path, &iscopy);
    fd = open(path_utf, O_RDWR);
    ...
}
```

**Alasan:**

Dengan `int fd;` dideklarasikan di scope fungsi (bukan global), variable
`fd` menjadi **local** — setiap pemanggilan fungsi mendapat copy sendiri
di stack. Dua pemanggilan bersamaan tidak akan saling menimpa:

```
Thread A: open("/dev/ttyS1")           Thread B: open("/dev/ttyS2")
├─ int fd = 3  (di stack Thread A)     ├─ int fd = 4  (di stack Thread B)
│  Alamat: 0x7FFF_A000                 │  Alamat: 0x7FFF_B000
│  Masing-masing punya lokasi          │  memori terpisah.
│  memori sendiri.                     │
├─ tcgetattr(fd=3) ✓                   ├─ tcgetattr(fd=4) ✓
├─ set_serial_port(fd=3, ...) ✓        ├─ set_serial_port(fd=4, ...) ✓
└─ return FileDescriptor(fd=3)         └─ return FileDescriptor(fd=4)

Tidak ada konflik. Masing-masing thread pakai fd sendiri.
```

**Kenapa dideklarasikan di luar block `{ ... }`?**

Karena `fd` perlu diakses di seluruh fungsi `open()` — bukan hanya di
dalam block "Opening device". Jika dideklarasikan di dalam block `{ }`,
fd hanya visible di block itu dan tidak bisa dipakai oleh
`tcgetattr(fd, ...)`, `set_serial_port(fd, ...)`, dll. yang ada di luar
block tersebut.

**Semua referensi `fd` lain di fungsi `open()` tidak perlu diubah**
karena semuanya otomatis mereferensi local variable yang baru:
- Line 255: `LOGD("fd = %d, ...")`
- Line 257: `if (fd < 0)`
- Line 269: `close(fd);` (saat baudrate invalid)
- Line 274: `tcgetattr(fd, &cfg)`
- Line 276: `close(fd);`
- Line 285: `tcsetattr(fd, ...)`
- Line 287: `close(fd);`
- Line 302: `(*env)->SetIntField(..., (jint) fd)`

---

### Step 3: Ubah signature `set_serial_port()`

**Lokasi:** Line 106
**Aksi:** Tambahkan parameter `int file_fd` dan keyword `static`

```c
// SEBELUM:
int set_serial_port(int baud, int databits, int parity, int stopbits, int flow, int rts_value) {

// SESUDAH:
static int set_serial_port(int file_fd, int baud, int databits, int parity, int stopbits, int flow, int rts_value) {
```

**Alasan menambahkan parameter `int file_fd`:**

Fungsi ini membutuhkan fd untuk semua operasi (ioctl, tcgetattr, tcsetattr,
dll). Sebelumnya ia membaca dari global. Sekarang ia menerima dari pemanggil
melalui parameter — pendekatan yang sudah digunakan di fungsi `close()`.

Memakai nama `file_fd` (bukan `fd`) untuk menghindari kebingungan dengan
local variable `fd` di fungsi `open()`.

**Alasan menambahkan `static`:**

`static` pada fungsi C berarti fungsi ini **hanya bisa dipanggil dari
dalam file ini** (internal linkage). Manfaatnya:

1. **Enkapsulasi** — `set_serial_port` adalah detail implementasi internal,
   bukan API publik. User library hanya perlu tahu tentang fungsi JNI
   (`open`, `close`, `setParity`). Menandai `static` membuat niat ini
   eksplisit.

2. **Mencegah konflik nama** — jika library lain yang di-link bersamaan
   juga punya fungsi bernama `set_serial_port`, tanpa `static` akan
   terjadi linker error "multiple definition". Dengan `static`, setiap
   file punya "versi sendiri" yang tidak terlihat dari luar.

3. **Potensi optimisasi** — compiler tahu fungsi ini hanya dipanggil dari
   satu tempat (di dalam `open()`), sehingga bisa melakukan **inlining**
   (menyisipkan body fungsi langsung ke pemanggil, menghilangkan overhead
   function call).

---

### Step 4: Ganti semua `fd` di `set_serial_port()` menjadi `file_fd`

**Lokasi:** 8 tempat di dalam body fungsi `set_serial_port()`
**Aksi:** Find-and-replace `fd` → `file_fd`

| Line | Kode Sebelum | Kode Sesudah |
|------|-------------|-------------|
| 110 | `ioctl(fd, MSM_ENABLE_CLOCK, 2)` | `ioctl(file_fd, MSM_ENABLE_CLOCK, 2)` |
| 114 | `tcgetattr(fd, &options)` | `tcgetattr(file_fd, &options)` |
| 213 | `tcflush(fd, TCIFLUSH)` | `tcflush(file_fd, TCIFLUSH)` |
| 215 | `tcsetattr(fd, TCSANOW, &options)` | `tcsetattr(file_fd, TCSANOW, &options)` |
| 225 | `ioctl(fd, TIOCMGET, &ctrlbits)` | `ioctl(file_fd, TIOCMGET, &ctrlbits)` |
| 227 | `ioctl(fd, TIOCMSET, &ctrlbits)` | `ioctl(file_fd, TIOCMSET, &ctrlbits)` |
| 229 | `ioctl(fd, TIOCMGET, &ctrlbits)` | `ioctl(file_fd, TIOCMGET, &ctrlbits)` |
| 231 | `ioctl(fd, TIOCMSET, &ctrlbits)` | `ioctl(file_fd, TIOCMSET, &ctrlbits)` |

**Alasan:** Semua operasi di `set_serial_port()` harus menggunakan fd yang
diterima dari pemanggil, bukan dari variable lain.

**Safety net:** Karena global `fd` sudah dihapus (Step 1), jika ada
penggunaan `fd` yang terlewat, compiler akan memberikan error:
```
error: use of undeclared identifier 'fd'
```
Ini menjamin kita tidak melewatkan satu pun.

---

### Step 5: Update pemanggilan di `open()`

**Lokasi:** Line 293
**Aksi:** Tambahkan `fd` sebagai parameter pertama

```c
// SEBELUM:
if (flags) {
    set_serial_port(baudrate, 8, parity, 1, 0, 0);
}

// SESUDAH:
if (flags) {
    set_serial_port(fd, baudrate, 8, parity, 1, 0, 0);
}
```

**Alasan:** `fd` di sini adalah local variable (dari Step 2). Kita
meneruskannya sebagai parameter pertama agar `set_serial_port()` tahu
device mana yang harus dikonfigurasi.

**Kenapa `fd` di sini pasti benar:**
- `fd` di-assign di line 254: `fd = open(path_utf, O_RDWR);`
- Sebelum sampai ke line 293, ada pengecekan `fd < 0` yang return NULL
- Jadi di line 293, `fd` dijamin ≥ 0 (valid) dan milik pemanggilan ini

---

## Kode Akhir Lengkap (Referensi)

Berikut tampilan bagian-bagian `SerialPort.c` yang berubah:

```c
// ==============================
// Line 35: DIHAPUS
// ==============================
// int fd;    ← HAPUS BARIS INI


// ==============================
// Line 106: Signature baru + static
// ==============================
static int set_serial_port(int file_fd, int baud, int databits, int parity, int stopbits, int flow, int rts_value) {
    struct termios options;

    if (ioctl(file_fd, MSM_ENABLE_CLOCK, 2) < 0) {           // fd → file_fd
        LOGE("ioctl msm enable clock error \n");
    }

    if (tcgetattr(file_fd, &options) != 0) {                   // fd → file_fd
        LOGE("SetupSerial 1");
        return -1;
    }

    // ... (switch flow, databits, stopbits, parity — tidak berubah) ...

    tcflush(file_fd, TCIFLUSH);                                // fd → file_fd

    if (tcsetattr(file_fd, TCSANOW, &options) != 0) {          // fd → file_fd
        LOGE("com set error!\n");
        return -1;
    }

    //RTS control
    int ctrlbits = 0;                                          // (Bug 6 fix jika digabung)

    if (1 == rts_value) {
        if (ioctl(file_fd, TIOCMGET, &ctrlbits) == 0) {        // fd → file_fd
            ctrlbits &= ~TIOCM_RTS;
            ioctl(file_fd, TIOCMSET, &ctrlbits);                // fd → file_fd
        } else {
            LOGE("TIOCMGET failed for RTS disable");
        }
    } else if (0 == rts_value) {
        if (ioctl(file_fd, TIOCMGET, &ctrlbits) == 0) {        // fd → file_fd
            ctrlbits |= TIOCM_RTS;
            ioctl(file_fd, TIOCMSET, &ctrlbits);                // fd → file_fd
        } else {
            LOGE("TIOCMGET failed for RTS enable");
        }
    }

    return 0;
}


// ==============================
// Di dalam open(): fd menjadi lokal
// ==============================
JNIEXPORT jobject JNICALL Java_com_mascill_serialport_SerialPort_open
        (JNIEnv *env, jclass clazz, jstring path, jint baudrate, jboolean flags, jint parity) {

    speed_t speed;
    jobject mFileDescriptor;

    /* Opening device */
    int fd;                                                     // LOCAL, bukan global
    {
        jboolean iscopy;
        const char *path_utf = (*env)->GetStringUTFChars(env, path, &iscopy);
        fd = open(path_utf, O_RDWR);
        LOGD("fd = %d, path = %s\n", fd, path_utf);
        (*env)->ReleaseStringUTFChars(env, path, path_utf);
        if (fd < 0) {
            LOGE("Cannot open port");
            return NULL;
        }
    }

    // ... (getBaudrate, tcgetattr, cfmakeraw, tcsetattr — semua pakai fd lokal) ...

    if (flags) {
        set_serial_port(fd, baudrate, 8, parity, 1, 0, 0);     // pass fd lokal
    }

    // ... (create FileDescriptor — pakai fd lokal) ...
}
```

---

## Alasan Teknis

### Kenapa local variable lebih aman daripada global?

| Aspek | Global `int fd;` | Local `int fd;` |
|-------|------------------|-----------------|
| **Lokasi memori** | Satu alamat tetap di data segment | Alamat berbeda di stack per pemanggilan |
| **Lifetime** | Sepanjang program berjalan | Hanya selama fungsi berjalan |
| **Thread safety** | ❌ Tidak — semua thread akses alamat sama | ✅ Ya — setiap thread punya stack sendiri |
| **Bisa ditimpa?** | ✅ Ya — siapapun bisa menulis | ❌ Tidak — hanya fungsi ini yang akses |
| **Debugging** | Sulit — nilainya bisa berubah dari mana saja | Mudah — nilainya hanya berubah di fungsi ini |

### Kenapa parameter fungsi lebih baik daripada global?

```c
// Global: "siapa saja bisa membaca dan menulis"
int fd;
void set_serial_port() {
    tcgetattr(fd, ...);  // fd dari mana? Siapa yang set? Kapan di-set?
}

// Parameter: "nilainya jelas dari pemanggil"
void set_serial_port(int file_fd) {
    tcgetattr(file_fd, ...);  // jelas: file_fd dari pemanggil
}
```

Dengan parameter, **dependency menjadi eksplisit** — saat membaca
signature fungsi, langsung terlihat bahwa fungsi ini membutuhkan fd.
Dengan global, dependency tersembunyi — harus membaca body fungsi
untuk tahu bahwa ia bergantung pada `fd` global.

### Kenapa `close()` sudah benar tapi `set_serial_port()` tidak?

Ini kemungkinan karena `close()` ditulis belakangan atau oleh developer
berbeda yang sudah menyadari bahwa fd harus dibaca dari object, bukan
global. `set_serial_port()` adalah kode yang lebih tua (berdasarkan
komentar Cedric Priscal 2009-2011) yang belum di-refactor.

---

## Checklist Verifikasi

### Kompilasi

- [x] `int fd;` global di line 35 sudah **dihapus**
- [x] `int fd;` lokal ada di dalam fungsi `open()` (sebelum block `{ }`)
- [x] `set_serial_port()` signature sudah ada `int file_fd` dan `static`
- [x] Semua 8 penggunaan `fd` di `set_serial_port()` sudah diganti `file_fd`
- [x] Pemanggilan di line 293 sudah `set_serial_port(fd, ...)`
- [x] Tidak ada compile error "undeclared identifier"
- [x] Build berhasil untuk **semua ABI target** (`clang -Wall -fsyntax-only`, NDK 27.1, tanpa warning):
  - [x] `arm64-v8a`
  - [x] `armeabi-v7a`
  - [x] `x86`
  - [x] `x86_64`

### Fungsional (single-port)

- [~] Buka port → kirim data → terima data → tutup port: **berfungsi normal**
      (buka, `write()`, `flush()`, tutup berhasil tanpa error; sisi terima
      belum diuji karena tidak ada loopback)
- [x] Buka port → tutup → buka lagi → kirim data: **berfungsi normal**
      (200 siklus, jumlah fd proses stabil 50 → 50)
- [ ] Cek logcat: `LOGD("fd = %d, path = %s")` menunjukkan fd yang benar
      (belum diperiksa; yang dicek hanya log level error)

### Fungsional (multi-port, jika hardware tersedia)

- [x] Buka dua port bersamaan → keduanya berfungsi independen
      (`/dev/ttysWK3` 9600/none dan `/dev/ttysWK4` 115200/odd, diverifikasi
      via `stty -a`; lihat [Hasil Uji di Perangkat](#hasil-uji-di-perangkat-a10st))
- [ ] Kirim data ke port pertama → data tidak bocor ke port kedua
      (belum diuji, butuh loopback)
- [ ] Tutup port pertama → port kedua masih berfungsi (belum diuji)
- [ ] Cek logcat: fd berbeda untuk setiap port (belum diperiksa)

### Hasil Uji di Perangkat (A10ST)

**Perangkat:** A10ST, Android 13, kernel 5.10.136, arm64-v8a, SELinux permissive.
**Port:** `/dev/ttysWK3` dan `/dev/ttysWK4` (world-writable). `ttysWK2` dihindari
karena dipakai aplikasi lain.

**Metode:** harness Java kecil dijalankan lewat `app_process` memakai kelas
`SerialPort` asli (tanpa mengubah repo/sample-app). Dua build `libserial_port.so`
dibandingkan: **lama** (global `fd`, dari `HEAD` sebelum fix) dan **baru**
(`file_fd`). Konfigurasi akhir tiap port dibaca dengan `stty -F <port> -a`,
sehingga yang diukur adalah termios yang benar-benar diterima kernel.

**Skenario race:** dua thread membuka port berbeda pada saat yang sama
(`CyclicBarrier`), P1 = 9600 parity none, P2 = 115200 parity odd. Port di-reset
sebelum tiap iterasi, lalu dicek apakah baud dan parity masing-masing sesuai.

| Tes | Kode lama (global `fd`) | Kode baru (`file_fd`) |
|-----|--------------------------|------------------------|
| Buka 2 port berurutan tanpa close | lulus | lulus |
| 200× buka-tulis-tutup, cek fd | lulus (50 → 50) | lulus (50 → 50) |
| Baudrate invalid 50× (harus throw, tanpa fd leak) | lulus 50/50 | lulus 50/50 |
| **Race 2 thread** | **gagal: 1/300 dan 4/600** | **lulus: 0/300 dan 0/1500** |

Contoh kegagalan pada kode lama (konfigurasi tertukar antar port):

```
iter 0   MISMATCH P1[baud=9600 parity=odd]  P2[baud=115200 parity=none]
iter 470 MISMATCH P1[baud=9600 parity=none] P2[baud=115200 parity=none]
```

Kode lama: 5 kegagalan dari 900 iterasi. Kode baru: 0 kegagalan dari 1800
iterasi. Bug ini terbukti nyata (bukan hanya teori) dan fix terbukti
menghilangkannya.

**Belum teruji:** aliran data TX/RX nyata (tidak ada kabel loopback), dan
pengecekan log `LOGD` fd per port.

---

## Dampak & Risiko

| Aspek | Penilaian | Detail |
|-------|-----------|--------|
| **JNI signature berubah?** | ❌ Tidak | `open`, `close`, `setParity` signature tetap sama |
| **API publik berubah?** | ❌ Tidak | `SerialPort.kt`, `SerialHelper.kt`, `SerialControl.kt` tidak berubah |
| **Backward compatible?** | ✅ Ya | Behavior 100% identik untuk single-port. Multi-port yang sebelumnya salah sekarang benar. |
| **Risiko regresi** | 🟢 Rendah | Logic flow tidak berubah. Yang berubah hanya sumber data fd (dari global ke parameter). |
| **Perlu rebuild?** | Native saja | Hanya `libserial_port.so` di-rebuild |
| **Test minimum** | Buka → kirim → terima → tutup | Jika ini bekerja, fix aman |

---

## FAQ

### Q: Kenapa nama parameternya `file_fd` bukan `fd`?

Karena di dalam fungsi `open()` sudah ada local variable bernama `fd`
(dari Step 2). Jika `set_serial_port` juga pakai nama `fd` untuk
parameternya, secara teknis tidak masalah (scope berbeda), tapi bisa
membingungkan saat baca kode. `file_fd` lebih eksplisit menunjukkan
bahwa ini adalah "file descriptor yang diterima dari luar".

### Q: Kenapa `set_serial_port` dijadikan `static`?

Fungsi ini hanya dipanggil dari `Java_com_mascill_serialport_SerialPort_open`
di file yang sama. `static` pada fungsi C berarti "internal linkage" —
hanya visible di dalam file ini. Ini best practice C untuk fungsi helper.

### Q: Apakah `close()` dan `setParity()` perlu diubah?

Tidak. `close()` sudah benar (baca fd dari Java object). `setParity()`
belum diimplementasikan (Bug 8), dan saat diimplementasikan nanti,
sebaiknya juga baca fd dari Java object seperti `close()`.

### Q: Bagaimana jika `set_serial_port()` return -1?

Saat ini return value-nya diabaikan di `open()`. Ini bisa jadi improvement
terpisah di masa depan, tapi bukan bagian dari scope Bug 7.

### Q: Kalau Bug 6 dan 7 dikerjakan bersamaan, urutan step-nya bagaimana?

Gabungkan step dari kedua plan:
1. Hapus global `fd` (Bug 7 Step 1)
2. `int fd;` lokal di `open()` (Bug 7 Step 2)
3. Ubah signature `set_serial_port()` + `static` (Bug 7 Step 3)
4. Ganti semua `fd` → `file_fd` di `set_serial_port()` (Bug 7 Step 4)
5. Fix `ctrlbits = 0` + cek ioctl (Bug 6)
6. Update pemanggilan di `open()` (Bug 7 Step 5)
