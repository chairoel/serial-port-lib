# Plan Penanganan Bug 6 — `ctrlbits` Tidak Diinisialisasi + ioctl Tidak Dicek

> **File:** `SerialPort.c` line 220-232
> **Severity:** Medium
> **Status:** ✅ Fixed & diuji di A10ST — **aktif terpicu setiap kali port dibuka**
> **Prasyarat:** Tidak ada (bisa dikerjakan mandiri)
> **Catatan:** Jika Bug 7 juga dikerjakan, sebaiknya digabung dalam satu commit.

---

## Daftar Isi

- [Latar Belakang](#latar-belakang)
- [Penjelasan Masalah](#penjelasan-masalah)
  - [Masalah 1: Variable tidak diinisialisasi](#masalah-1-variable-tidak-diinisialisasi)
  - [Masalah 2: Return value ioctl tidak dicek](#masalah-2-return-value-ioctl-tidak-dicek)
- [Apakah Terpicu di Production?](#apakah-terpicu-di-production)
- [Kapan ioctl(TIOCMGET) Gagal?](#kapan-ioctltiocmget-gagal)
- [Penanganan](#penanganan)
- [Alasan Teknis](#alasan-teknis)
- [Perbandingan Behavior](#perbandingan-behavior)
- [Checklist Verifikasi](#checklist-verifikasi)
- [Dampak & Risiko](#dampak--risiko)

---

## Latar Belakang

### Apa itu RTS?

Dalam komunikasi serial, selain jalur data (TX/RX), ada jalur **kontrol
sinyal** fisik. Salah satunya adalah **RTS (Request To Send)**.

- **RTS aktif (high)** — "Saya siap mengirim/menerima data, silakan"
- **RTS mati (low)** — "Tunggu dulu, jangan kirim"

Beberapa perangkat (scanner barcode, printer thermal, modem) memerlukan
sinyal RTS dalam keadaan tertentu agar mau berkomunikasi.

### Apa itu ioctl?

`ioctl` (input/output control) adalah cara program bicara ke kernel Linux
untuk mengontrol device. Seperti **remote control** untuk hardware:

- `ioctl(fd, TIOCMGET, &ctrlbits)` — "Kernel, baca status semua sinyal
  kontrol (RTS, DTR, CTS, DSR, dll) dan simpan ke variabel `ctrlbits`"
- `ioctl(fd, TIOCMSET, &ctrlbits)` — "Kernel, set sinyal kontrol device
  sesuai nilai di `ctrlbits`"

### Alur eksekusi yang memicu bug ini

```
Kotlin: SerialHelper.open()
  └─ Kotlin: SerialPort(File(sPort), iBaudRate, true, iParity)
       └─ C: Java_com_mascill_serialport_SerialPort_open()
            └─ set_serial_port(baudrate, 8, parity, 1, 0, 0)
                                                         ↑ rts_value = 0
                 └─ else if (0 == rts_value) {    ← MASUK SINI setiap open()
                        int ctrlbits;             ← GARBAGE dari stack
                        ioctl(fd, TIOCMGET, &ctrlbits)  ← kalau gagal?
                        ctrlbits |= TIOCM_RTS
                        ioctl(fd, TIOCMSET, &ctrlbits)  ← tulis garbage ke hardware
                    }
```

---

## Penjelasan Masalah

### Kode bermasalah (line 220-232)

```c
//RTS control
int ctrlbits;                               // ← MASALAH 1: tidak diinisialisasi

if (1 == rts_value) {
    //set RTS enable
    ioctl(fd, TIOCMGET, &ctrlbits);         // ← MASALAH 2: return value diabaikan
    ctrlbits &= ~TIOCM_RTS;
    ioctl(fd, TIOCMSET, &ctrlbits);
} else if (0 == rts_value) {
    ioctl(fd, TIOCMGET, &ctrlbits);         // ← MASALAH 2: return value diabaikan
    ctrlbits |= TIOCM_RTS;//send enable
    ioctl(fd, TIOCMSET, &ctrlbits);
}
```

---

### Masalah 1: Variable tidak diinisialisasi

Dalam bahasa C, variabel lokal seperti `int ctrlbits;` **tidak otomatis
bernilai 0**. Ini berbeda dari Kotlin/Java di mana field class selalu
diinisialisasi ke default value.

Di C, variabel lokal menempati **stack memory** — area memori yang dipakai
ulang terus-menerus oleh berbagai fungsi. Nilainya adalah sisa dari operasi
sebelumnya (disebut "garbage value").

```
Contoh isi stack saat ctrlbits dialokasikan:

Alamat Memori    Isi             Sumber
─────────────    ────────────    ──────────────────────────
0x7FFF_1000      0xDEAD_BEEF    ← sisa dari fungsi lain yang baru selesai
0x7FFF_1004      0x0000_0042    ← sisa variable lain
0x7FFF_1008      0xCAFE_BABE    ← sisa return value

Jika ctrlbits kebetulan dialokasikan di 0x7FFF_1000:
int ctrlbits;  → ctrlbits = 0xDEADBEEF (garbage!)
```

Jika `ioctl(TIOCMGET)` berhasil, kernel akan menimpa garbage ini dengan
data benar. Tapi jika gagal, garbage tetap ada.

---

### Masalah 2: Return value ioctl tidak dicek

`ioctl()` mengembalikan `0` jika sukses, `-1` jika gagal. Kode saat ini
tidak memeriksa return value sama sekali.

**Skenario normal (ioctl sukses):**

```
int ctrlbits;              → 0xDEADBEEF (garbage)
ioctl(TIOCMGET, &ctrlbits) → SUKSES: kernel timpa → ctrlbits = 0x0006
                              (DTR=on, RTS=on, sisanya off)
ctrlbits |= TIOCM_RTS      → 0x0006 | 0x0004 = 0x0006 (RTS sudah on)
ioctl(TIOCMSET, &ctrlbits) → Kernel set hardware = 0x0006 ✓ BENAR
```

**Skenario gagal (ioctl error):**

```
int ctrlbits;              → 0xDEADBEEF (garbage)
ioctl(TIOCMGET, &ctrlbits) → GAGAL: return -1, ctrlbits TIDAK diisi!
                              ctrlbits masih = 0xDEADBEEF
ctrlbits |= TIOCM_RTS      → 0xDEADBEEF | 0x0004 = 0xDEADBEEF
ioctl(TIOCMSET, &ctrlbits) → Kernel set hardware = 0xDEADBEEF 💥 BAHAYA
```

### Apa arti bit-bit di `ctrlbits` menurut TIOCMSET

`TIOCMSET` mengatur **semua** modem control lines sekaligus. Setiap bit
punya fungsi spesifik:

```
Bit        Konstanta      Fungsi                        Efek jika salah
─────────  ────────────   ──────────────────────────    ─────────────────────────
bit 0      TIOCM_LE       Line Enable                   -
bit 1      TIOCM_DTR      Data Terminal Ready            Device menganggap "disconnect"
bit 2      TIOCM_RTS      Request To Send                Flow control rusak
bit 3      TIOCM_ST       Secondary Transmit             -
bit 4      TIOCM_SR       Secondary Receive              -
bit 5      TIOCM_CTS      Clear To Send (read-only)      -
bit 6      TIOCM_CAR/CD   Carrier Detect (read-only)     -
bit 7      TIOCM_RNG/RI   Ring Indicator (read-only)     -
bit 14     TIOCM_OUT1     User-defined Output 1          Platform-specific
bit 15     TIOCM_OUT2     User-defined Output 2          Bisa matikan interrupt
bit 16     TIOCM_LOOP     Loopback mode                  Data dikirim ke diri sendiri!
```

Dengan garbage value, bit-bit random aktif. Contoh dampak:
- `TIOCM_LOOP` (bit 16) aktif → serial port masuk **loopback mode**,
  semua data yang dikirim dibalik ke diri sendiri, bukan ke device lawan
- `TIOCM_DTR` (bit 1) mati → device bisa menganggap koneksi terputus
- `TIOCM_OUT2` (bit 15) berubah → pada beberapa hardware bisa mematikan interrupt

---

## Apakah Terpicu di Production?

**Ya.** Pemanggilan dari `open()`:

```c
set_serial_port(baudrate, 8, parity, 1, 0, 0);
//                                         ↑ rts_value = 0
```

`rts_value = 0` → masuk `else if (0 == rts_value)` → kode RTS
**dieksekusi setiap kali port dibuka**.

Pada perangkat embedded Transjakarta dengan port serial fisik bawaan SoC,
`ioctl(TIOCMGET)` kemungkinan besar selalu sukses — sehingga garbage
ditimpa dan tidak berdampak. Tapi jika dipakai dengan USB-to-serial adapter
atau driver yang tidak lengkap, ioctl bisa gagal.

---

## Kapan `ioctl(TIOCMGET)` Gagal?

| Situasi | Kemungkinan | Penjelasan |
|---------|-------------|------------|
| USB adapter dicabut saat `open()` berlangsung | Mungkin | Getaran kendaraan bisa melonggarkan konektor USB. fd masih valid tapi device sudah gone. |
| Driver serial tidak implementasi TIOCMGET | Jarang | CH340/CH341 pada kernel Android lama (4.4-4.9) tidak mengimplementasi TIOCMGET dengan benar. |
| SELinux memblok ioctl tertentu | Mungkin | Custom Android build dengan SELinux policy ketat bisa memblok ioctl tertentu. |
| fd sudah invalid (race condition) | Hanya jika multi-port | Terjadi bersamaan dengan Bug 7 (global fd ditimpa). |
| USB bus suspend/reset saat open | Jarang | Android melakukan USB suspend saat power saving. |
| Device dalam error state | Jarang | Hardware glitch, bus error. |

---

## Penanganan

### Kode sebelum (bermasalah)

```c
//RTS control
int ctrlbits;

if (1 == rts_value) {
    //set RTS enable
    ioctl(fd, TIOCMGET, &ctrlbits);
    ctrlbits &= ~TIOCM_RTS;
    ioctl(fd, TIOCMSET, &ctrlbits);
} else if (0 == rts_value) {
    ioctl(fd, TIOCMGET, &ctrlbits);
    ctrlbits |= TIOCM_RTS;//send enable
    ioctl(fd, TIOCMSET, &ctrlbits);
}
```

### Kode sesudah (diperbaiki)

```c
//RTS control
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

> **Catatan:** Jika Bug 7 juga dikerjakan, `fd` di atas akan diganti
> menjadi `file_fd` (parameter fungsi). Lihat `PLAN_BUG7.md`.

---

## Alasan Teknis

### Kenapa `int ctrlbits = 0;`?

**Defense-in-depth.** Meskipun kita sudah menambahkan pengecekan ioctl
(poin berikutnya yang akan mencegah penggunaan garbage), inisialisasi ke 0
adalah kebiasaan baik di C karena:

1. Jika ada code path yang terlewat di masa depan (misalnya seseorang
   menambahkan `else` branch tanpa `TIOCMGET`), nilainya 0 (semua sinyal
   mati) — jauh lebih aman daripada garbage random.

2. Beberapa static analysis tool (Coverity, clang-tidy) akan memberikan
   warning pada variabel yang tidak diinisialisasi. `= 0` menghilangkan
   warning ini.

3. Zero-cost: inisialisasi `int` ke 0 adalah satu instruksi CPU, tidak
   ada overhead yang terukur.

### Kenapa `if (ioctl(...) == 0)`?

**Prinsip: jangan bertindak berdasarkan data yang mungkin salah.**

`ioctl` mengembalikan 0 jika sukses, -1 jika gagal. Dengan membungkus
modifikasi dan `TIOCMSET` di dalam `if`, kita **hanya menulis ke hardware
jika pembacaan sebelumnya berhasil**. Ini menjamin `ctrlbits` berisi data
valid dari kernel, bukan garbage.

Tanpa pengecekan, kita "buta" — tidak tahu apakah ctrlbits berisi data
valid atau garbage, tapi tetap menulis ke hardware.

### Kenapa `else { LOGE(...) }`?

**Observability.** Jika ioctl gagal dan kita hanya skip tanpa log, kegagalan
bersifat "silent" — tidak ada error, tidak ada crash, tapi RTS tidak di-set.
Ini sangat sulit di-debug karena:

- Gejala: "data kadang tidak terkirim/diterima"
- Tidak ada log yang menunjukkan masalah di RTS
- Developer mungkin mencari bug di tempat lain (buffer, threading, dll.)

Dengan `LOGE`, kegagalan muncul di logcat:
```
E/serial: TIOCMGET failed for RTS enable
```

Bisa dideteksi via: `adb logcat -s serial:E`

---

## Perbandingan Behavior

```
                         Kode Lama                    Kode Baru
                         ─────────                    ─────────
ioctl SUKSES:            ctrlbits diisi kernel        ctrlbits diisi kernel
                         modifikasi RTS               modifikasi RTS
                         tulis ke hardware             tulis ke hardware
                         → IDENTIK ✓                   → IDENTIK ✓

ioctl GAGAL:             ctrlbits = garbage           SKIP modifikasi
                         modifikasi garbage            log error ke logcat
                         tulis garbage ke hardware     → AMAN, tidak ada
                         → BAHAYA 💥                     efek ke hardware ✓
```

**Kesimpulan:** Saat ioctl sukses, behavior 100% identik — zero regression
risk. Perbedaan hanya pada saat gagal, di mana kode baru jauh lebih aman.

---

## Checklist Verifikasi

- [x] `int ctrlbits;` sudah diganti menjadi `int ctrlbits = 0;`
- [x] Kedua `ioctl(fd, TIOCMGET, &ctrlbits)` sudah dibungkus `if (...== 0)`
- [x] Masing-masing punya `else { LOGE(...) }` untuk logging
- [x] Build berhasil tanpa warning terkait uninitialized variable
      (`clang -Wall -fsyntax-only`, NDK 27.1, 4 ABI)
- [~] Test: buka port → kirim data → terima data → tutup port: berfungsi normal
      (buka, `write()`, `flush()`, tutup berhasil di A10ST; sisi terima belum
      diuji karena tidak ada loopback)
- [x] Cek logcat: **tidak ada** pesan "TIOCMGET failed" pada hardware normal
      (0 pesan dari 1500 pemanggilan `open()` di A10ST)
- [ ] (Opsional) Test dengan USB adapter yang tidak support modem control:
      muncul log error tapi **tidak crash**, port tetap bisa digunakan
      (belum diuji, tidak ada adapter)

### Hasil Uji di Perangkat (A10ST)

- **Perangkat:** A10ST, Android 13, kernel 5.10.136, arm64-v8a.
- **Port:** `/dev/ttysWK3` dan `/dev/ttysWK4`, dibuka lewat kelas `SerialPort`
  asli (harness `app_process`, tanpa mengubah repo).
- **Hasil:** `ioctl(TIOCMGET)` selalu sukses pada port ini (0 pesan
  `TIOCMGET failed` dari 1500 `open()`), sehingga jalur error tidak terpicu dan
  jalur sukses berperilaku sama seperti kode lama (tidak ada regresi).
- Log error yang muncul hanya `parity = N` dan `ioctl msm enable clock error`;
  keduanya sudah ada sebelum fix dan tidak terkait Bug 6.
- **Catatan:** jalur gagal (`else { LOGE(...) }`) tidak dapat dipicu di
  perangkat ini, jadi hanya terverifikasi lewat review kode.

---

## Dampak & Risiko

| Aspek | Penilaian | Detail |
|-------|-----------|--------|
| **JNI signature berubah?** | ❌ Tidak | Tidak ada perubahan di level JNI |
| **API publik berubah?** | ❌ Tidak | Kotlin tidak perlu diubah |
| **Backward compatible?** | ✅ Ya | Behavior saat sukses identik |
| **Risiko regresi** | 🟢 Sangat rendah | Hanya menambah inisialisasi + pengecekan |
| **Perlu rebuild?** | Native saja | Hanya `libserial_port.so` |
