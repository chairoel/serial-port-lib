# Plan Penanganan Bug 8 — `setParity()` Native Kosong (TODO)

> **File:** `SerialPort.c` line 328-331  
> **Severity:** Low  
> **Status:** ✅ Fixed & diuji di A10ST  
> **Terpicu di production?** Tidak — tidak ada kode yang memanggil `setParity()` setelah port dibuka

---

## Daftar Isi

- [Latar Belakang](#latar-belakang)
- [Penjelasan Masalah](#penjelasan-masalah)
- [Analisis Dampak](#analisis-dampak)
- [Opsi Penanganan](#opsi-penanganan)
- [Rekomendasi: Implementasi `setParity()`](#rekomendasi-implementasi-setparity)
- [Step-by-Step Implementasi](#step-by-step-implementasi)
- [Kode Akhir Lengkap (Referensi)](#kode-akhir-lengkap-referensi)
- [Checklist Verifikasi](#checklist-verifikasi)
- [Dampak & Risiko](#dampak--risiko)
- [FAQ](#faq)

---

## Latar Belakang

### Apa itu Parity dalam Serial Communication?

Parity adalah mekanisme **deteksi error** sederhana pada komunikasi serial.
Setiap byte data yang dikirim ditambahkan 1 bit ekstra (parity bit) yang
nilainya dihitung dari data yang dikirim.

```
Data byte: 0b01010011
                      ↓ hitung jumlah bit '1' → 4 (genap)

Even parity: bit tambahan = 0  → total bit '1' tetap genap
Odd parity:  bit tambahan = 1  → total bit '1' menjadi ganjil
```

**Jenis-jenis parity:**

| Kode | Nama | Deskripsi |
|------|------|-----------|
| 0 | None | Tidak ada parity bit. Paling umum digunakan. |
| 1 | Even | Parity bit diatur agar total bit '1' genap. |
| 2 | Odd | Parity bit diatur agar total bit '1' ganjil. |
| 3 | Mark | Parity bit selalu '1'. Jarang digunakan. |
| 4 | Space | Parity bit selalu '0'. Jarang digunakan. |

Parity setting **harus sama** di kedua sisi komunikasi (pengirim dan
penerima). Jika berbeda, penerima akan mendeteksi "parity error" dan
data dianggap corrupt.

### Kapan parity perlu diubah saat runtime?

Ada beberapa skenario nyata:

1. **Protokol multi-phase** — Beberapa perangkat embedded menggunakan
   parity berbeda untuk handshake vs data transfer.

2. **Auto-detection** — Aplikasi mencoba beberapa konfigurasi parity
   sampai menemukan yang cocok dengan perangkat.

3. **User setting change** — UI mengizinkan user mengubah setting serial
   tanpa harus disconnect dan reconnect.

Pada konteks Transjakarta, skenario (3) paling relevan — operator bisa
perlu mengubah parity saat troubleshooting perangkat pembayaran.

### Alur data saat ini: bagaimana parity di-set

```
Kotlin: SerialHelper.open()
  │
  ├─ SerialHelper.setParity(0)   ← set iParity field (Kotlin-side only)
  │
  ├─ SerialPort(file, baudrate, flags=true, parity=iParity)
  │    │
  │    └─ open(path, baudrate, flags, parity)  ← JNI call
  │         │
  │         └─ C: Java_..._open()
  │              ├─ open(path, O_RDWR)
  │              ├─ tcgetattr + cfmakeraw + tcsetattr
  │              └─ set_serial_port(baud, 8, parity, 1, 0, 0)
  │                   │
  │                   └─ switch (parity) {       ← Parity di-set DI SINI
  │                        case 0: no parity
  │                        case 1: even
  │                        case 2: odd
  │                        ...
  │                      }
  │
  └─ Port terbuka, parity sudah aktif ✓

---

Kotlin: SerialHelper.setParity(2)   ← SETELAH port dibuka
  │
  └─ iParity = 2                    ← hanya set Kotlin field
     (TIDAK memanggil native)       ← parity di hardware TIDAK berubah!

Kotlin: serialPort.setParity(2)     ← jika user memanggil langsung
  │
  └─ JNI → Java_..._setParity()
       └─ // TODO                   ← KOSONG, tidak melakukan apa-apa
```

---

## Penjelasan Masalah

### Kode bermasalah

**SerialPort.c line 328-331:**

```c
JNIEXPORT void JNICALL Java_com_mascill_serialport_SerialPort_setParity
        (JNIEnv *env, jobject thiz, jint parity) {
    // TODO: implement setParity()
}
```

**SerialPort.kt line 42:**

```kotlin
external fun setParity(parity: Int)
```

**SerialHelper.kt line 182-184:**

```kotlin
fun setParity(parity: Int) {
    iParity = parity
}
```

### Tiga lapisan masalah

#### 1. Native function kosong (C layer)

Fungsi `Java_com_mascill_serialport_SerialPort_setParity` sudah dideklarasikan
dan diexport sebagai JNI function, tapi body-nya hanya berisi komentar TODO.
Memanggil fungsi ini **tidak akan error** (tidak crash), tapi juga **tidak
melakukan apa-apa** — parity di hardware serial tidak berubah.

Ini adalah "silent no-op" — tipe bug yang paling berbahaya karena:
- Tidak ada exception
- Tidak ada log error
- Tidak ada indikasi apapun bahwa operasi gagal
- Caller percaya parity sudah berubah padahal belum

#### 2. Kotlin wrapper hanya set field lokal (Kotlin layer)

Di `SerialHelper.kt`, method `setParity()` hanya menyimpan nilai ke field
`iParity`. Nilai ini **hanya digunakan saat `open()` berikutnya**. Jika
port sudah terbuka, mengubah `iParity` tidak ada efeknya ke hardware.

```kotlin
fun setParity(parity: Int) {
    iParity = parity   // ← hanya simpan di memori Kotlin
    // TIDAK memanggil mSerialPort?.setParity(parity)
    // TIDAK mengubah hardware
}
```

#### 3. Tidak ada bridge antara Kotlin wrapper dan native

Meskipun `SerialPort.kt` mendeklarasikan `external fun setParity(parity: Int)`,
tidak ada kode di `SerialHelper.kt` yang memanggil `mSerialPort?.setParity()`
setelah port dibuka. Jadi ada **dua lapisan "disconnect"**:
- `SerialHelper.setParity()` ← hanya set Kotlin field
- `SerialPort.setParity()` ← declared tapi native kosong

### Bagaimana `close()` melakukannya dengan benar (sebagai referensi)

Fungsi `close()` adalah contoh native function yang diimplementasikan dengan
benar. Kita bisa mempelajari polanya:

```c
// SerialPort.c — close() implementation
JNIEXPORT void JNICALL Java_com_mascill_serialport_SerialPort_close
        (JNIEnv *env, jobject thiz) {
    // Step 1: Ambil class dari object Java
    jclass SerialPortClass = (*env)->GetObjectClass(env, thiz);
    jclass FileDescriptorClass = (*env)->FindClass(env, "java/io/FileDescriptor");

    // Step 2: Ambil field mFd (FileDescriptor) dari object
    jfieldID mFdID = (*env)->GetFieldID(env, SerialPortClass, "mFd",
                                         "Ljava/io/FileDescriptor;");
    jfieldID descriptorID = (*env)->GetFieldID(env, FileDescriptorClass,
                                                "descriptor", "I");

    // Step 3: Baca nilai fd dari Java object
    jobject mFd = (*env)->GetObjectField(env, thiz, mFdID);
    jint descriptor = (*env)->GetIntField(env, mFd, descriptorID);

    // Step 4: Gunakan fd untuk operasi
    LOGD("close(fd = %d)", descriptor);
    close(descriptor);
}
```

Pola yang perlu diikuti:
1. Ambil `mFd` (FileDescriptor) dari Java/Kotlin object via JNI reflection
2. Extract integer `descriptor` dari `FileDescriptor`
3. Gunakan `descriptor` sebagai fd untuk operasi termios

### Bagaimana parity di-set di `set_serial_port()` (referensi logic)

Logic parity sudah ada di `set_serial_port()` line 170-203:

```c
switch (parity) {
    case 0:  // None
        options.c_cflag &= ~PARENB;
        options.c_cflag &= ~CMSPAR;
        options.c_iflag &= ~INPCK;
        break;
    case 1:  // Even
        options.c_cflag |= PARENB;
        options.c_cflag &= ~PARODD;
        options.c_cflag &= ~CMSPAR;
        options.c_iflag |= INPCK;
        break;
    case 2:  // Odd
        options.c_cflag |= (PARODD | PARENB);
        options.c_cflag &= ~CMSPAR;
        options.c_iflag |= INPCK;
        break;
    case 3:  // Mark
        options.c_cflag |= PARENB | CMSPAR | PARODD;
        options.c_iflag |= INPCK;
        break;
    case 4:  // Space
        options.c_cflag |= PARENB | CMSPAR;
        options.c_cflag &= ~PARODD;
        options.c_iflag |= INPCK;
        break;
    default: // None (fallback)
        options.c_cflag &= ~PARENB;
        options.c_cflag &= ~CMSPAR;
        options.c_iflag &= ~INPCK;
        break;
}
```

Kita akan **menggunakan ulang logic ini** di `setParity()`, tapi dalam
konteks yang berbeda:
- `set_serial_port()` → set semua konfigurasi (baud, databits, parity,
  stopbits, flow, RTS) saat `open()`
- `setParity()` → hanya ubah parity di port yang **sudah terbuka**

### Urutan operasi termios untuk mengubah parity runtime

Untuk mengubah satu aspek konfigurasi terminal (seperti parity) pada fd
yang sudah terbuka, langkah standar POSIX adalah:

```
1. tcgetattr(fd, &options)    — Baca konfigurasi LENGKAP saat ini
2. Modifikasi field yang perlu — Ubah flag parity di c_cflag dan c_iflag
3. tcflush(fd, TCIFLUSH)      — Buang data yang tertinggal di input buffer
4. tcsetattr(fd, TCSANOW, &options) — Terapkan konfigurasi baru SEGERA
```

**Kenapa harus `tcgetattr()` dulu?**

Karena `struct termios` berisi BANYAK field — baud rate, databits, stopbits,
flow control, special characters, dll. Jika kita tidak membaca dulu
konfigurasi saat ini, kita bisa **me-reset field lain yang sudah
dikonfigurasi** sebelumnya.

```
SALAH:
struct termios options;              ← semua field = 0 (default)
options.c_cflag |= PARENB;          ← set parity
tcsetattr(fd, TCSANOW, &options);   ← BAUD RATE hilang! DATABITS hilang!

BENAR:
struct termios options;
tcgetattr(fd, &options);             ← baca config saat ini (termasuk baud dll)
options.c_cflag |= PARENB;          ← modifikasi HANYA parity
tcsetattr(fd, TCSANOW, &options);   ← field lain tetap utuh ✓
```

**Kenapa `tcflush()` sebelum `tcsetattr()`?**

Data yang sudah ada di input buffer dibaca menggunakan konfigurasi LAMA.
Jika parity berubah, data lama itu mungkin mengandung parity error menurut
konfigurasi BARU. Membuangnya menghindari false parity errors.

**Kenapa `TCSANOW` bukan `TCSADRAIN`?**

- `TCSANOW` → terapkan segera, data di output buffer mungkin dikirim
  dengan konfigurasi lama dan baru
- `TCSADRAIN` → tunggu output buffer kosong, lalu terapkan
- `TCSAFLUSH` → tunggu output kosong + flush input, lalu terapkan

Untuk parity change, `TCSANOW` cukup karena kita sudah flush input secara
manual dan perubahan parity perlu segera aktif.

---

## Analisis Dampak

### Siapa yang bisa terdampak?

| Caller | Bagaimana memanggilnya | Dampak |
|--------|----------------------|--------|
| `SerialModuleAccess.connect()` | `serialControl.setParity(0)` sebelum `open()` | ❌ **Tidak terdampak** — ini set `iParity` Kotlin field, dipakai saat `open()`. Native `setParity()` tidak dipanggil. |
| User library langsung | `serialPort.setParity(2)` setelah port dibuka | ✅ **Terdampak** — memanggil native function yang kosong. User percaya parity berubah padahal tidak. |
| User library via SerialHelper | `serialHelper.setParity(2)` setelah port dibuka | ⚠️ **Setengah terdampak** — `iParity` berubah di Kotlin, tapi hardware tidak berubah. Jika user kemudian close dan open lagi, parity baru aktif. Tapi jika tidak close, parity tetap lama. |

### Skenario bahaya konkret

```kotlin
// Skenario: operator Transjakarta troubleshooting perangkat EDC

val serial = SerialControl()
serial.connect("ttyS1", 9600) { success, msg -> }  // parity=0 (none)

// EDC tidak merespons... operator ganti ke even parity
serial.setParity(1)  // ← hanya set iParity, BUKAN hardware

// Operator pikir parity sudah even, tapi hardware masih none
// EDC tetap tidak merespons → operator salah diagnosa "perangkat rusak"
```

---

## Opsi Penanganan

### Opsi A: Implementasi `setParity()` native ✅ (Direkomendasikan)

**Deskripsi:** Implementasi fungsi native yang benar-benar mengubah parity
di hardware serial.

| Aspek | Detail |
|-------|--------|
| Effort | Medium — perlu JNI reflection + termios |
| Risk | Low — pola sudah ada di `close()` |
| Benefit | Library feature-complete, user bisa ubah parity runtime |
| Breaking change | Tidak — fungsi yang sebelumnya no-op sekarang berfungsi |

### Opsi B: Hapus `setParity()` dari API

**Deskripsi:** Hapus `external fun setParity(parity: Int)` dari `SerialPort.kt`
dan native function dari `SerialPort.c`.

| Aspek | Detail |
|-------|--------|
| Effort | Low — hapus deklarasi dan implementasi |
| Risk | Medium — **breaking change** jika ada user yang sudah memanggil method ini |
| Benefit | API jujur — tidak ada method yang no-op |
| Downside | Kehilangan kemampuan ubah parity runtime |

### Opsi C: Throw `UnsupportedOperationException`

**Deskripsi:** Implementasi native melempar exception, bukan diam-diam
tidak melakukan apa-apa.

| Aspek | Detail |
|-------|--------|
| Effort | Low |
| Risk | Medium — user yang sudah memanggil ini akan mendapat crash |
| Benefit | Explicit failure lebih baik dari silent no-op |
| Downside | Hanya menunda masalah |

### Kenapa Opsi A direkomendasikan

1. **Logic sudah ada** — parity switch-case sudah ditulis di `set_serial_port()`.
   Kita hanya perlu mengekstraknya ke `setParity()`.

2. **Pola JNI sudah ada** — `close()` sudah menunjukkan cara membaca fd
   dari Java object. Kita tinggal copy pattern-nya.

3. **Library ini publik** (via JitPack). Method `setParity()` sudah ada
   di API surface. Menghapusnya adalah breaking change.

4. **Fitur yang berguna** — runtime parity change adalah fitur yang
   diharapkan pada serial library.

---

## Rekomendasi: Implementasi `setParity()`

### Arsitektur solusi

```
Kotlin Layer                           C/JNI Layer
─────────────                          ───────────

SerialHelper.setParity(parity)         
  ├─ iParity = parity                  
  └─ mSerialPort?.setParity(parity)    
       │                               
       └─ external fun setParity()     → Java_..._setParity(env, thiz, parity)
            │ [JNI bridge]                  │
            │                               ├─ 1. Ambil mFd dari thiz (pola close())
            │                               ├─ 2. tcgetattr(fd, &options)
            │                               ├─ 3. Modifikasi parity flags
            │                               ├─ 4. tcflush(fd, TCIFLUSH)
            │                               └─ 5. tcsetattr(fd, TCSANOW, &options)
```

### Perubahan yang diperlukan

| File | Perubahan | Alasan |
|------|-----------|--------|
| `SerialPort.c` | Implementasi body `setParity()` | Core fix — ubah parity di hardware |
| `SerialHelper.kt` | Tambah panggilan `mSerialPort?.setParity()` di `setParity()` | Bridge — hubungkan Kotlin wrapper ke native |
| `SerialPort.kt` | _(tidak perlu diubah)_ | `external fun setParity(parity: Int)` sudah ada |

---

## Step-by-Step Implementasi

### Step 1: Implementasi native `setParity()` di SerialPort.c

**Lokasi:** Line 328-331 (ganti seluruh body fungsi)

**Kode baru:**

```c
JNIEXPORT void JNICALL Java_com_mascill_serialport_SerialPort_setParity
        (JNIEnv *env, jobject thiz, jint parity) {

    // Step 1: Ambil file descriptor dari Java object (pola sama seperti close())
    jclass SerialPortClass = (*env)->GetObjectClass(env, thiz);
    jclass FileDescriptorClass = (*env)->FindClass(env, "java/io/FileDescriptor");

    jfieldID mFdID = (*env)->GetFieldID(env, SerialPortClass, "mFd",
                                         "Ljava/io/FileDescriptor;");
    jfieldID descriptorID = (*env)->GetFieldID(env, FileDescriptorClass,
                                                "descriptor", "I");

    jobject mFd = (*env)->GetObjectField(env, thiz, mFdID);
    jint fd = (*env)->GetIntField(env, mFd, descriptorID);

    LOGD("setParity(fd = %d, parity = %d)", fd, parity);

    // Step 2: Validasi fd
    if (fd < 0) {
        LOGE("setParity: invalid fd %d", fd);
        return;
    }

    // Step 3: Baca konfigurasi terminal saat ini
    struct termios options;
    if (tcgetattr(fd, &options) != 0) {
        LOGE("setParity: tcgetattr failed");
        return;
    }

    // Step 4: Modifikasi parity flags (logic identik dengan set_serial_port)
    switch (parity) {
        case 0: // None
            options.c_cflag &= ~PARENB;
            options.c_cflag &= ~CMSPAR;
            options.c_iflag &= ~INPCK;
            break;
        case 1: // Even
            options.c_cflag |= PARENB;
            options.c_cflag &= ~PARODD;
            options.c_cflag &= ~CMSPAR;
            options.c_iflag |= INPCK;
            break;
        case 2: // Odd
            options.c_cflag |= (PARODD | PARENB);
            options.c_cflag &= ~CMSPAR;
            options.c_iflag |= INPCK;
            break;
        case 3: // Mark
            options.c_cflag |= PARENB | CMSPAR | PARODD;
            options.c_iflag |= INPCK;
            break;
        case 4: // Space
            options.c_cflag |= PARENB | CMSPAR;
            options.c_cflag &= ~PARODD;
            options.c_iflag |= INPCK;
            break;
        default: // None (fallback)
            LOGE("setParity: unknown parity value %d, defaulting to None", parity);
            options.c_cflag &= ~PARENB;
            options.c_cflag &= ~CMSPAR;
            options.c_iflag &= ~INPCK;
            break;
    }

    // Step 5: Flush input buffer (buang data dengan parity lama)
    tcflush(fd, TCIFLUSH);

    // Step 6: Terapkan konfigurasi baru
    if (tcsetattr(fd, TCSANOW, &options) != 0) {
        LOGE("setParity: tcsetattr failed");
        return;
    }

    LOGD("setParity: parity set to %d successfully", parity);
}
```

**Penjelasan detail setiap bagian:**

| Bagian | Kode | Alasan |
|--------|------|--------|
| Ambil fd | `GetObjectField` → `GetIntField` | **Pola dari `close()`**: membaca fd dari Java object `mFd`, bukan dari global variable. Ini sudah thread-safe dan konsisten dengan fix Bug 7. |
| Validasi fd | `if (fd < 0)` | Jika `mFd` belum di-set atau port sudah di-close, fd bisa -1 atau invalid. Menulis ke fd invalid akan menyebabkan undefined behavior. |
| `tcgetattr()` | Baca config saat ini | **Wajib sebelum modifikasi.** `struct termios` berisi ~15 field. Tanpa baca dulu, kita kehilangan baud rate, databits, stopbits, dll yang sudah di-set saat `open()`. |
| Switch parity | Copy-paste dari `set_serial_port()` | **Logic identik** — tidak ada perubahan interpretasi. `PARENB`, `PARODD`, `CMSPAR`, `INPCK` di-set/clear persis seperti saat `open()`. Ini menjamin konsistensi konfigurasi. |
| `tcflush()` | Flush input buffer | Data di input buffer mungkin mengandung byte dengan parity lama. Jika dibaca setelah parity berubah, kernel bisa melaporkan false parity error. Flush mencegah ini. |
| `tcsetattr()` | Terapkan segera | `TCSANOW` menerapkan perubahan tanpa menunggu output buffer kosong. Untuk parity change, efek segera lebih diinginkan. |
| Log error | `LOGE` di setiap failure point | **Observability** — tanpa log, kegagalan bersifat silent. Dengan log, debugging via `adb logcat -s serial:E` menjadi mungkin. |
| Log sukses | `LOGD` di akhir | **Konfirmasi** — di logcat debug level, berguna saat development. |

### Step 2: Update `SerialHelper.setParity()` di Kotlin

**Lokasi:** `SerialHelper.kt` line 182-184

```kotlin
// SEBELUM:
fun setParity(parity: Int) {
    iParity = parity
}

// SESUDAH:
fun setParity(parity: Int) {
    iParity = parity
    if (_isOpen) {
        mSerialPort?.setParity(parity)
    }
}
```

**Alasan setiap perubahan:**

| Perubahan | Alasan |
|-----------|--------|
| `iParity = parity` tetap ada | Backward compatible — `iParity` masih digunakan saat `open()` berikutnya. Jika user set parity sebelum open, behavior tetap sama. |
| `if (_isOpen)` guard | Hanya panggil native jika port sudah terbuka. Jika port belum buka, `mSerialPort` masih null, dan perubahan parity akan diterapkan saat `open()` nanti (melalui `iParity`). |
| `mSerialPort?.setParity(parity)` | Safe-call operator `?.` — jika `mSerialPort` null (port sudah di-close tapi `_isOpen` belum ter-update), tidak akan crash. |

**Behavior matrix setelah perubahan:**

| Kondisi | `setParity(2)` | Efek |
|---------|----------------|------|
| Port belum dibuka | `iParity = 2`, native TIDAK dipanggil | Parity diterapkan saat `open()` nanti ✓ |
| Port sudah dibuka | `iParity = 2`, native `setParity(2)` dipanggil | Parity langsung berubah di hardware ✓ |
| Port sudah di-close | `iParity = 2`, `mSerialPort?.setParity(2)` = null skip | Parity diterapkan saat `open()` nanti ✓ |

### Step 3 (opsional): Tambah return value untuk feedback

Saat ini `setParity()` di Kotlin dan native keduanya void. Untuk
memberikan feedback ke caller apakah operasi berhasil:

**SerialPort.kt** — tidak perlu diubah karena native function sudah void
dan mengembalikan void dari JNI. Menambah return value memerlukan perubahan
JNI signature — ini bisa dilakukan di improvement terpisah.

**Sebagai alternatif**, kita bisa menambahkan exception throwing:

```kotlin
// Improvement opsional (commit terpisah):
fun setParity(parity: Int) {
    iParity = parity
    if (_isOpen) {
        mSerialPort?.setParity(parity)
        // Note: jika native gagal, saat ini hanya log ke logcat.
        // Untuk proper error handling, native perlu throw exception.
    }
}
```

Karena native function saat ini hanya log error dan return void (tidak
throw exception), ini adalah improvement yang bisa dilakukan nanti. Untuk
fix Bug 8, cukup implementasi yang ada.

---

## Kode Akhir Lengkap (Referensi)

### SerialPort.c — `setParity()` (menggantikan line 328-331)

```c
JNIEXPORT void JNICALL Java_com_mascill_serialport_SerialPort_setParity
        (JNIEnv *env, jobject thiz, jint parity) {

    jclass SerialPortClass = (*env)->GetObjectClass(env, thiz);
    jclass FileDescriptorClass = (*env)->FindClass(env, "java/io/FileDescriptor");

    jfieldID mFdID = (*env)->GetFieldID(env, SerialPortClass, "mFd",
                                         "Ljava/io/FileDescriptor;");
    jfieldID descriptorID = (*env)->GetFieldID(env, FileDescriptorClass,
                                                "descriptor", "I");

    jobject mFd = (*env)->GetObjectField(env, thiz, mFdID);
    jint fd = (*env)->GetIntField(env, mFd, descriptorID);

    LOGD("setParity(fd = %d, parity = %d)", fd, parity);

    if (fd < 0) {
        LOGE("setParity: invalid fd %d", fd);
        return;
    }

    struct termios options;
    if (tcgetattr(fd, &options) != 0) {
        LOGE("setParity: tcgetattr failed");
        return;
    }

    switch (parity) {
        case 0:
            options.c_cflag &= ~PARENB;
            options.c_cflag &= ~CMSPAR;
            options.c_iflag &= ~INPCK;
            break;
        case 1:
            options.c_cflag |= PARENB;
            options.c_cflag &= ~PARODD;
            options.c_cflag &= ~CMSPAR;
            options.c_iflag |= INPCK;
            break;
        case 2:
            options.c_cflag |= (PARODD | PARENB);
            options.c_cflag &= ~CMSPAR;
            options.c_iflag |= INPCK;
            break;
        case 3:
            options.c_cflag |= PARENB | CMSPAR | PARODD;
            options.c_iflag |= INPCK;
            break;
        case 4:
            options.c_cflag |= PARENB | CMSPAR;
            options.c_cflag &= ~PARODD;
            options.c_iflag |= INPCK;
            break;
        default:
            LOGE("setParity: unknown parity value %d, defaulting to None", parity);
            options.c_cflag &= ~PARENB;
            options.c_cflag &= ~CMSPAR;
            options.c_iflag &= ~INPCK;
            break;
    }

    tcflush(fd, TCIFLUSH);

    if (tcsetattr(fd, TCSANOW, &options) != 0) {
        LOGE("setParity: tcsetattr failed");
        return;
    }

    LOGD("setParity: parity set to %d successfully", parity);
}
```

### SerialHelper.kt — `setParity()` (menggantikan line 182-184)

```kotlin
fun setParity(parity: Int) {
    iParity = parity
    if (_isOpen) {
        mSerialPort?.setParity(parity)
    }
}
```

---

## Checklist Verifikasi

### Kompilasi

- [x] `SerialPort.c` kompilasi tanpa error
- [x] Tidak ada warning "implicit declaration" (semua header sudah include)
- [x] `SerialHelper.kt` kompilasi tanpa error
- [x] Build berhasil untuk **semua ABI target** (`clang -Wall -Wextra -fsyntax-only`,
      NDK 27.1; tidak ada warning baru dari `setParity`):
  - [x] `arm64-v8a`
  - [x] `armeabi-v7a`
  - [x] `x86`
  - [x] `x86_64`

### Fungsional — setParity sebelum open (behavior lama, harus tetap bekerja)

Diverifikasi lewat `stty -a` (konfigurasi termios yang diterima kernel), bukan
lewat aliran data.

- [x] `setParity(0)` → `open()` → parity none
- [x] `setParity(1)` → `open()` → even (re-open memakai `iParity` terakhir)
- [x] `setParity(2)` → `open()` → odd

### Fungsional — setParity setelah open (behavior baru)

- [x] `open()` (parity=0) → `setParity(1)` → even
- [x] `open()` (parity=0) → `setParity(2)` → odd
- [x] `open()` (parity=1) → `setParity(0)` → parity dihapus
- [x] Juga lulus: `setParity(3)` → mark, `setParity(4)` → space
- [x] Parity change **tidak mengganggu** baud rate (9600), databits (8), stopbits (1)
- [x] Port lain tidak terpengaruh

### Edge cases

- [x] `setParity(99)` (invalid) → default ke None, log error, **tidak crash**
- [x] `setParity(-1)` → default ke None, log error, **tidak crash**
- [x] `setParity()` pada port yang sudah di-close → **tidak crash**
      (`tcgetattr` gagal → `E/serial: setParity: tcgetattr failed`)
- [x] `SerialHelper.setParity()` sebelum `open()` → hanya set field, hardware
      tidak disentuh, **tidak crash**

### Logcat

- [x] Unknown value: `E/serial: setParity: unknown parity value 99, defaulting to None`
- [x] Port sudah di-close: `E/serial: setParity: tcgetattr failed`
- [ ] `D/serial: setParity(fd = N, parity = M)` dan `setParity: parity set to M successfully`
      (tidak muncul di logcat A10ST; log level debug kemungkinan difilter di
      perangkat ini, begitu juga `LOGD` lain. Perilaku parity sendiri terbukti
      via `stty`.)

### Hasil Uji di Perangkat (A10ST)

**Perangkat:** A10ST, Android 13, kernel 5.10.136, arm64-v8a.
**Port:** `/dev/ttysWK3` (diuji) dan `/dev/ttysWK4` (kontrol, harus tidak berubah).

**Metode:** harness Java dijalankan lewat `app_process` memakai kelas
`SerialPort` dan `SerialHelper` asli (tanpa mengubah repo). `.so` dibangun dari
`SerialPort.c` working tree. Konfigurasi dibaca dengan `stty -F <port> -a` setelah
tiap panggilan (baud, `cs8`, `cstopb`, `parenb`, `parodd`, `cmspar`).

| Skenario | Hasil |
|----------|-------|
| `open(9600, parity 0)` lalu `setParity` 1,2,3,4,0,2,0 | even, odd, mark, space, none, odd, none; baud/`cs8`/1 stop tetap |
| `setParity(99)` dan `setParity(-1)` | fallback none, log error, tidak crash |
| Port kedua (`ttysWK4`) saat port pertama diubah | tidak berubah |
| `SerialPort.setParity` setelah `close()` | tidak crash, log `tcgetattr failed` |
| `SerialHelper.setParity` sebelum `open()` | hardware tidak disentuh; `open()` memakai nilai itu |
| `SerialHelper.setParity` saat terbuka (1, lalu 0) | even, lalu none, langsung di hardware |
| `SerialHelper.setParity` setelah `close()`, lalu `open()` | tidak crash; parity terakhir (odd) diterapkan |

Seluruh 18 pengecekan lulus. **Belum teruji:** kecocokan parity dengan perangkat
lawan nyata (tidak ada loopback/perangkat serial), sehingga parity error di sisi
penerima tidak diamati.

**Catatan:** `setParity()` setelah `close()` pada `SerialPort` langsung (bukan lewat
`SerialHelper`) masih memanggil `tcgetattr` pada angka fd lama. Pada kasus langka
angka itu sudah dipakai ulang oleh fd lain, sehingga parity fd lain bisa berubah.
Lewat `SerialHelper` hal ini tidak terjadi karena ada guard `_isOpen`.

---

## Dampak & Risiko

| Aspek | Penilaian | Detail |
|-------|-----------|--------|
| **JNI signature berubah?** | ❌ Tidak | Method signature `setParity(int)` tetap sama. |
| **API publik berubah?** | ❌ Tidak | Method signature di Kotlin tetap `fun setParity(parity: Int)`. |
| **Backward compatible?** | ✅ Ya | Method yang sebelumnya no-op sekarang berfungsi. Code yang sudah memanggil ini mendapat behavior yang mereka harapkan. |
| **Risiko regresi** | 🟢 Rendah | Caller yang memanggil `setParity()` **mengharapkan** parity berubah. Implementasi ini memenuhi harapan tersebut. |
| **Perlu rebuild native?** | ✅ Ya | `libserial_port.so` di-rebuild. |
| **Perlu rebuild Kotlin?** | ✅ Ya | `SerialHelper.kt` berubah. |
| **Test minimum** | Open → setParity(1) → kirim → verifikasi even parity | Butuh perangkat yang mendukung parity checking. |

### Risiko specific

| Risiko | Mitigasi |
|--------|----------|
| User yang bergantung pada `setParity()` being no-op | Sangat unlikely — kenapa memanggil setParity jika tidak ingin parity berubah? |
| `tcsetattr()` gagal (driver tidak support runtime change) | Log error, return tanpa crash. Parity tetap pada setting sebelumnya. |
| `mFd` null saat `setParity()` dipanggil di Kotlin | `mSerialPort?.setParity()` — safe-call operator mencegah NPE. |
| Data in-flight saat parity change | `tcflush(TCIFLUSH)` membuang data lama. Output buffer dibiarkan drain dengan config lama (acceptable). |

---

## FAQ

### Q: Kenapa tidak extract parity switch ke fungsi helper?

Logic parity switch di-copy dari `set_serial_port()` ke `setParity()`.
Idealnya, bisa diextract ke helper function:

```c
static void apply_parity(struct termios *options, int parity) { ... }
```

Ini valid tapi diluar scope fix Bug 8. Refactoring bisa dilakukan di
commit terpisah. Untuk fix ini, copy-paste lebih aman karena:
1. Tidak mengubah `set_serial_port()` yang sudah berjalan
2. Scope perubahan minimal
3. Jika helper function punya bug, kedua caller terdampak

### Q: Kenapa `setParity()` tidak perlu `MSM_ENABLE_CLOCK`?

Di `set_serial_port()`, ada `ioctl(fd, MSM_ENABLE_CLOCK, 2)` di awal.
Ini khusus untuk Qualcomm MSM chipset — mengaktifkan clock serial port.

Saat `setParity()` dipanggil, port sudah terbuka dan clock sudah aktif
(dari `open()` → `set_serial_port()`). Mengaktifkan clock lagi tidak
diperlukan dan bisa mengganggu ongoing communication.

### Q: Bagaimana jika Bug 7 (global fd) belum di-fix saat Bug 8 diimplementasikan?

`setParity()` **tidak menggunakan global fd**. Ia membaca fd dari Java
object via JNI reflection (pola `close()`). Jadi Bug 8 fix **independen**
dari Bug 7 — bisa di-fix terpisah, dalam urutan apapun.

### Q: Apakah `setParity()` perlu di-synchronize?

Jika dua thread memanggil `setParity()` pada SerialPort yang sama secara
bersamaan, bisa terjadi race condition pada `tcgetattr` → `tcsetattr`.
Tapi ini edge case yang sangat jarang:

1. SerialPort biasanya diakses dari satu thread
2. Kotlin `SerialHelper.setParity()` biasanya dipanggil dari UI thread
3. Synchronization bisa ditambahkan di Kotlin layer jika diperlukan

Untuk fix Bug 8, focus pada implementasi dasar. Thread-safety bisa
ditangani di improvement terpisah.

### Q: Apakah `SerialModuleAccess.connect()` perlu diubah?

Tidak. `connect()` sudah memanggil `serialControl.setParity(0)` sebelum
`open()`. Setelah fix ini, behavior tetap sama:

```kotlin
// SerialModuleAccess.connect()
serialControl.setParity(0)  // ← iParity = 0, port belum buka → no native call
serialControl.open()         // ← open() pakai iParity=0 ✓
```

Tidak ada perubahan behavior di path yang ada.
