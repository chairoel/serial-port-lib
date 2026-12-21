# Plan Penanganan Bug 9 — Log Debug Rusak di `SerialModuleAccess`

> **File:** `SerialModuleAccess.kt` line 78-79  
> **Severity:** Low  
> **Status:** ✅ Fixed & diuji di A10ST (dengan penyesuaian, lihat "Hasil Implementasi")  
> **Terpicu di production?** Ya — setiap kali `getListPort()` dipanggil

---

## Daftar Isi

- [Latar Belakang](#latar-belakang)
- [Penjelasan Masalah](#penjelasan-masalah)
- [Analisis Dampak](#analisis-dampak)
- [Opsi Penanganan](#opsi-penanganan)
- [Rekomendasi: Perbaiki Log + Tambah TAG Constant](#rekomendasi-perbaiki-log--tambah-tag-constant)
- [Step-by-Step Implementasi](#step-by-step-implementasi)
- [Kode Akhir Lengkap (Referensi)](#kode-akhir-lengkap-referensi)
- [Checklist Verifikasi](#checklist-verifikasi)
- [Dampak & Risiko](#dampak--risiko)
- [FAQ](#faq)

---

## Latar Belakang

### Bagaimana Android Logging bekerja

Android menggunakan sistem logging terpusat yang disebut **logcat**. Semua
aplikasi dan service menulis log ke buffer kernel yang bisa dibaca via
`adb logcat`.

```
Aplikasi → Log.d(tag, message) → Kernel log buffer → adb logcat
                │        │
                │        └─ Pesan yang ingin ditulis
                └─ Tag: identifier untuk memfilter log
```

**Log levels:**

| Method | Level | Tujuan |
|--------|-------|--------|
| `Log.v()` | Verbose | Detail development, sangat banyak output |
| `Log.d()` | Debug | Informasi debugging, dimatikan di production |
| `Log.i()` | Info | Informasi penting tapi normal |
| `Log.w()` | Warn | Situasi yang tidak ideal tapi bukan error |
| `Log.e()` | Error | Kesalahan yang perlu ditindaklanjuti |

**Tag digunakan untuk filtering:**

```bash
# Filter hanya log dari SerialModuleAccess:
adb logcat -s SerialModuleAccess

# Filter hanya log dari "TAG" (literal):
adb logcat -s TAG
# ↑ Ini yang terjadi jika tag salah — developer memfilter "SerialModuleAccess"
#   tapi lognya ditulis dengan tag "TAG" sehingga tidak muncul!
```

### Bagaimana Kotlin string template bekerja

Kotlin memiliki fitur **string template** yang mengizinkan interpolasi
variable langsung di dalam string literal menggunakan tanda `$`:

```kotlin
val name = "Chairul"
val age = 30

// String template sederhana:
"Hello $name"          → "Hello Chairul"

// String template dengan ekspresi:
"Age: ${age + 1}"     → "Age: 31"

// String template dengan property:
"Length: ${name.length}"  → "Length: 7"
```

**Yang penting:** tanda `$` di akhir string tanpa nama variable adalah
**valid syntax** di Kotlin — compiler tidak error. Tapi hasilnya bukan
interpolasi, melainkan literal karakter `$`:

```kotlin
"Hello $"              → "Hello $"     ← literal, bukan template
"Hello $name"          → "Hello Chairul"  ← template
"Result: $"            → "Result: $"   ← literal
"Result: $result"      → "Result: <isi variable result>"
```

Ini karena Kotlin spec mengatakan: `$` di akhir string (atau diikuti oleh
karakter yang bukan identifier start) di-treat sebagai literal `$`.

### Context: fungsi `getListPort()`

```kotlin
fun getListPort(): MutableList<String?> {
    val commandResult = execCommand(SerialAccess.LIST_PORT_COMMAND_EXEC, false)
    val pattern: Pattern = Pattern.compile(SerialAccess.LIST_PORT_PATTERN)
    val detectedPorts: MutableList<String?> = ArrayList()

    if (commandResult.result == 0) {
        val commandOutput = commandResult.successMsg

        Log.d("TAG", "getListPort commandOutput: $commandOutput")  // ← line 78
        Log.d("TAG", "getListPort commandResult: $")               // ← line 79 BUG

        if (commandOutput == null) {
            return mutableListOf("unknown")
        }
        // ... matcher logic ...
    }
    return if (detectedPorts.isEmpty()) mutableListOf("unknown") else detectedPorts
}
```

Fungsi ini digunakan untuk **mendeteksi port serial yang tersedia** di
perangkat Android dengan menjalankan shell command dan mem-parsing output.

---

## Penjelasan Masalah

### Kode bermasalah (line 78-79)

```kotlin
Log.d("TAG", "getListPort commandOutput: $commandOutput")  // line 78
Log.d("TAG", "getListPort commandResult: $")               // line 79
```

### Masalah 1: Tag literal `"TAG"` bukan constant `TAG`

**Di companion object sudah didefinisikan:**

```kotlin
companion object {
    private const val TAG = "SerialModuleAccess"
}
```

**Tapi di line 78-79, tag ditulis sebagai string literal `"TAG"`.**

Perbedaannya:

```kotlin
// Menggunakan constant TAG (BENAR):
Log.d(TAG, "message")
// ↑ TAG = "SerialModuleAccess"
// Output logcat: D/SerialModuleAccess: message

// Menggunakan string literal "TAG" (SALAH):
Log.d("TAG", "message")
// ↑ "TAG" = literal karakter T-A-G
// Output logcat: D/TAG: message
```

**Dampak:**

| Aspek | Dengan `TAG` constant | Dengan `"TAG"` literal |
|-------|----------------------|----------------------|
| Output logcat tag | `D/SerialModuleAccess:` | `D/TAG:` |
| Filter `adb logcat -s SerialModuleAccess` | ✅ Muncul | ❌ Tidak muncul |
| Filter `adb logcat -s TAG` | ❌ Tidak muncul | ✅ Muncul (tapi bercampur dengan semua log lain yang juga pakai "TAG") |
| Identifikasi sumber log | Jelas dari mana | Ambiguous — bisa dari class manapun |

**Kenapa ini masalah serius untuk debugging:**

Di proyek Android yang besar, banyak developer (terutama pemula) menulis
`Log.d("TAG", ...)` alih-alih mendefinisikan constant yang proper. Jika
Anda filter logcat dengan tag `"TAG"`, Anda akan mendapat **campuran log
dari puluhan class yang berbeda** — noise yang sangat tinggi.

```
# Contoh output adb logcat -s TAG:
D/TAG: getListPort commandResult: $       ← dari SerialModuleAccess
D/TAG: onClick button                     ← dari Activity lain
D/TAG: network response                   ← dari class lain
D/TAG: some random debug                  ← dari library lain
```

Mustahil mengisolasi log dari `SerialModuleAccess` di tengah noise ini.

### Masalah 2: String template kosong `$`

```kotlin
Log.d("TAG", "getListPort commandResult: $")
```

**Analisis:**

Tanda `$` di akhir string Kotlin **bukan** error syntax. Compiler
menginterpretasikannya sebagai literal karakter `$`. Jadi:

```
Expected output (niat developer):
  "getListPort commandResult: CommandResult(result=0, successMsg=...)"

Actual output:
  "getListPort commandResult: $"
  ↑ Literal tanda dollar, bukan isi variable
```

**Hipotesis bagaimana ini terjadi:**

Kemungkinan besar developer ingin menulis:

```kotlin
Log.d(TAG, "getListPort commandResult: $commandResult")
//                                      ↑ variable commandResult
```

Tapi yang tertinggal di kode hanya `$` tanpa nama variable — mungkin
karena:
1. Auto-complete terganggu
2. Copy-paste dari line sebelumnya yang belum selesai di-edit
3. Refactoring yang belum lengkap
4. Developer lupa melanjutkan setelah mengetik `$`

**Bukti dari line sebelumnya (line 78):**

```kotlin
Log.d("TAG", "getListPort commandOutput: $commandOutput")  // ← benar
Log.d("TAG", "getListPort commandResult: $")               // ← rusak
```

Pola yang sama: `commandOutput` di line 78, seharusnya `commandResult`
di line 79. Developer kemungkinan copy line 78, ganti "Output" menjadi
"Result", tapi lupa mengganti `$commandOutput` menjadi `$commandResult`.

### Visual: perbandingan output logcat

```
=== SEKARANG (BUGGY) ===

D/TAG: getListPort commandOutput: success: ls /dev/ttyS*
D/TAG: getListPort commandResult: $
       ↑                          ↑
       Tag salah                  Literal "$", bukan isi variable

=== SEHARUSNYA ===

D/SerialModuleAccess: getListPort commandOutput: success: ls /dev/ttyS*
D/SerialModuleAccess: getListPort commandResult: CommandResult(result=0, successMsg=...)
```

---

## Analisis Dampak

### Siapa yang terdampak?

| Pihak | Dampak |
|-------|--------|
| **Developer saat debugging** | Tag `"TAG"` membuat log sulit difilter. String template `$` membuat log tidak informatif. Developer kehilangan visibilitas ke `commandResult`. |
| **End user / Operator** | Tidak terdampak langsung — log debug tidak terlihat oleh end user. |
| **Fungsionalitas aplikasi** | Tidak terdampak — ini hanya logging, tidak mempengaruhi logic `getListPort()`. |
| **Performance** | Dampak sangat kecil — `Log.d()` pada Android sudah sangat optimal. Tapi log yang tidak berguna tetap menambah noise dan mengonsumsi sedikit CPU + I/O. |

### Kapan ini terpicu?

**Setiap kali `getListPort()` dipanggil**, yang biasanya terjadi saat:
1. Aplikasi startup — scanning port yang tersedia
2. User memilih port di UI settings
3. Auto-reconnect logic yang mencari port

Jadi log rusak ini **muncul secara rutin** di logcat perangkat Transjakarta.

### Apakah ini blocking?

**Tidak.** Bug ini bersifat **cosmetic/diagnostic** — tidak menyebabkan
crash, data loss, atau malfunction. Tapi dalam konteks debugging di
lapangan (operator kendaraan Transjakarta, remote debugging), log yang
benar bisa mempercepat diagnosis masalah dari menit menjadi detik.

---

## Opsi Penanganan

### Opsi A: Hapus kedua baris log ✅ (Sebagian direkomendasikan)

**Deskripsi:** Hapus line 78-79 sepenuhnya.

| Aspek | Detail |
|-------|--------|
| Effort | Very low — hapus 2 baris |
| Risk | None — menghapus code yang tidak mempengaruhi logic |
| Benefit | Bersih, tidak ada log noise |
| Downside | Kehilangan diagnostic info saat debugging port detection |

### Opsi B: Perbaiki tag dan string template ✅ (Direkomendasikan)

**Deskripsi:** Perbaiki `"TAG"` → `TAG` dan `$` → `$commandResult`.

| Aspek | Detail |
|-------|--------|
| Effort | Very low — edit 2 baris |
| Risk | None |
| Benefit | Log menjadi berguna untuk debugging, tag filterable |
| Downside | Sedikit menambah noise di logcat (tapi ini debug level, bisa difilter) |

### Opsi C: Perbaiki + ubah level

**Deskripsi:** Perbaiki tag dan template, lalu ubah `Log.d` ke `Log.v`
(verbose) agar tidak muncul di default logcat filter.

| Aspek | Detail |
|-------|--------|
| Effort | Low |
| Risk | None |
| Benefit | Log berguna tapi tidak noisy |
| Downside | Perlu `-v` flag di logcat untuk melihatnya |

### Rekomendasi: Opsi B — Perbaiki tag dan string template

**Alasan:**

1. **Diagnostic value** — `commandResult` berisi informasi penting saat
   debugging port detection failure. Menghapusnya menghilangkan visibilitas.

2. **Consistency** — file lain di project sudah menggunakan `Log.d(TAG, ...)`
   dengan tag constant. Memperbaiki ini membuat konsisten.

3. **Minimal change** — 2 baris berubah, 0 logic change.

4. **Debug level sudah tepat** — `Log.d()` untuk diagnostic info adalah
   level yang sesuai. Tidak perlu diubah ke verbose.

---

## Rekomendasi: Perbaiki Log + Tambah TAG Constant

### Ringkasan perubahan

| Line | Sebelum | Sesudah | Alasan |
|------|---------|---------|--------|
| 78 | `Log.d("TAG", "getListPort commandOutput: $commandOutput")` | `Log.d(TAG, "getListPort commandOutput: $commandOutput")` | Gunakan constant `TAG` yang sudah didefinisikan di companion object |
| 79 | `Log.d("TAG", "getListPort commandResult: $")` | `Log.d(TAG, "getListPort commandResult: $commandResult")` | (1) Gunakan constant `TAG`, (2) perbaiki string template |

**File yang berubah:** hanya `SerialModuleAccess.kt` (1 file)
**Tidak ada perubahan logic** — hanya logging.

---

## Step-by-Step Implementasi

### Step 1: Perbaiki tag dari string literal ke constant

**Lokasi:** `SerialModuleAccess.kt` line 78-79

**Companion object yang sudah ada:**

```kotlin
companion object {
    private const val TAG = "SerialModuleAccess"  // ← sudah ada!
}
```

**Perubahan:**

```kotlin
// SEBELUM (line 78):
Log.d("TAG", "getListPort commandOutput: $commandOutput")
//     ↑ string literal "TAG"

// SESUDAH (line 78):
Log.d(TAG, "getListPort commandOutput: $commandOutput")
//     ↑ constant reference TAG → "SerialModuleAccess"
```

**Alasan detail:**

Tag constant `TAG` didefinisikan di companion object sebagai
`"SerialModuleAccess"`. Menggunakannya memiliki keuntungan:

1. **Filterable** — `adb logcat -s SerialModuleAccess` hanya menampilkan
   log dari class ini.

2. **Single source of truth** — jika class di-rename, cukup ubah satu
   tempat (companion object). Jika pakai literal `"TAG"`, setiap tempat
   harus diubah manual.

3. **Compile-time reference** — `const val TAG` di-inline oleh compiler
   Kotlin. Tidak ada overhead runtime dibanding string literal. Tapi
   jika TAG salah ketik, compiler akan error — lebih aman.

4. **Convention** — Android developer convention: setiap class punya
   companion object dengan `TAG` constant. Contoh dari `SerialHelper.kt`:

   ```kotlin
   // Pattern yang sama dipakai di file lain:
   Log.d(TAG, "sendDataSerial: data='$data', length=${data.length}")
   ```

### Step 2: Perbaiki string template yang rusak

**Lokasi:** `SerialModuleAccess.kt` line 79

**Perubahan:**

```kotlin
// SEBELUM (line 79):
Log.d("TAG", "getListPort commandResult: $")
//                                        ↑ literal "$"

// SESUDAH (line 79):
Log.d(TAG, "getListPort commandResult: $commandResult")
//                                      ↑ interpolasi variable commandResult
```

**Analisis variable yang tersedia di scope:**

```kotlin
fun getListPort(): MutableList<String?> {
    val commandResult = execCommand(...)  // ← TERSEDIA di scope
    val pattern = Pattern.compile(...)
    val detectedPorts = ArrayList()

    if (commandResult.result == 0) {
        val commandOutput = commandResult.successMsg  // ← TERSEDIA di scope

        Log.d(TAG, "getListPort commandOutput: $commandOutput")  // ← log commandOutput ✓
        Log.d(TAG, "getListPort commandResult: $commandResult")  // ← log commandResult ✓
```

Variable `commandResult` ada di scope dan merupakan return value dari
`execCommand()`. Berdasarkan pola line 78 yang log `commandOutput`,
line 79 jelas dimaksudkan untuk log `commandResult`.

**Apa isi `commandResult`?**

`execCommand()` mengembalikan object `CommandResult` (dari `ShellUtils`).
Ketika di-print via string template, Kotlin memanggil `toString()`:

```kotlin
// ShellUtils.CommandResult biasanya berisi:
data class CommandResult(
    val result: Int,       // exit code (0 = sukses)
    val successMsg: String?, // stdout
    val errorMsg: String?    // stderr
)

// toString() output:
// "CommandResult(result=0, successMsg=ttyS0 ttyS1 ttyS2, errorMsg=null)"
```

Ini adalah **informasi diagnostic yang sangat berguna** — developer bisa
melihat exit code, output command, dan error message sekaligus.

**Perbandingan output logcat:**

```
=== SEBELUM ===
D/TAG: getListPort commandResult: $
↑       Tidak berguna: hanya literal "$"

=== SESUDAH ===
D/SerialModuleAccess: getListPort commandResult: CommandResult(result=0, successMsg=ttyS0 ttyS1, errorMsg=null)
↑                     Berguna: lihat exit code, output, dan error
```

### Step 3 (Opsional): Audit log lain di file yang sama

Sebagai bagian dari fix ini, mari periksa apakah ada log bermasalah lain
di `SerialModuleAccess.kt`:

| Line | Kode | Status |
|------|------|--------|
| 51 | `Log.d(TAG, "sendDataSerial: data='$data'...")` | ✅ Benar — pakai `TAG` constant |
| 56 | `Log.e(TAG, errorMessage, e)` | ✅ Benar — pakai `TAG` constant |
| 78 | `Log.d("TAG", "...commandOutput: $commandOutput")` | ❌ Tag salah |
| 79 | `Log.d("TAG", "...commandResult: $")` | ❌ Tag salah + template rusak |

Hanya line 78-79 yang bermasalah. Semua log lain sudah benar.

---

## Kode Akhir Lengkap (Referensi)

### SerialModuleAccess.kt — fungsi `getListPort()` setelah fix

```kotlin
fun getListPort(): MutableList<String?> {
    val commandResult = execCommand(SerialAccess.LIST_PORT_COMMAND_EXEC, false)
    val pattern: Pattern = Pattern.compile(SerialAccess.LIST_PORT_PATTERN)
    val detectedPorts: MutableList<String?> = ArrayList()

    if (commandResult.result == 0) {
        val commandOutput = commandResult.successMsg

        Log.d(TAG, "getListPort commandOutput: $commandOutput")
        Log.d(TAG, "getListPort commandResult: $commandResult")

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
```

**Diff visual:**

```diff
-        Log.d("TAG", "getListPort commandOutput: $commandOutput")
-        Log.d("TAG", "getListPort commandResult: $")
+        Log.d(TAG, "getListPort commandOutput: $commandOutput")
+        Log.d(TAG, "getListPort commandResult: $commandResult")
```

**Total perubahan: 2 baris dimodifikasi, 0 baris ditambah/dihapus.**

---

## Checklist Verifikasi

### Kompilasi

- [x] `SerialModuleAccess.kt` kompilasi tanpa error (`:serial-port:compileDebugKotlin`)
- [x] Tidak ada warning terkait unused variable
- [x] Tidak ada warning terkait string template

### Fungsional

- [x] `getListPort()` mengembalikan list port yang benar (behavior tidak berubah)
      (A10ST: `[tty, ttyGS0..3, ttyS0..3, ttysWK1..4]`)
- [ ] `connect()` masih berfungsi normal (tidak disentuh perubahan ini; tidak diuji ulang)
- [ ] `sendDataSerial()` masih berfungsi normal (tidak disentuh perubahan ini; tidak diuji ulang)

### Logcat

- [x] `adb logcat -s SerialModuleAccess` menampilkan log dari `getListPort()`
- [x] Log `commandOutput` menampilkan output shell command
- [x] Log `commandResult` menampilkan `result=0, errorMsg=null` (lihat penyesuaian di bawah)
- [x] `adb logcat -s TAG` **tidak lagi** menampilkan log dari `getListPort()` (0 baris)

### Regresi

- [ ] Flow utama: scan port → connect → kirim data → terima data → disconnect (tidak diuji)
- [ ] Flow error: scan port saat tidak ada port → return "unknown" (tidak diuji)

### Hasil Implementasi (penyesuaian dari plan)

**Penyesuaian 1 — `$commandResult` tidak dipakai.** Plan mengasumsikan
`CommandResult` adalah `data class` sehingga `toString()` mencetak isinya.
Kenyataannya di `ShellUtils.kt`:

```kotlin
class CommandResult @JvmOverloads constructor(
    var result: Int,
    var successMsg: String? = null,
    var errorMsg: String? = null
)
```

adalah class biasa, jadi `"$commandResult"` hanya akan mencetak
`ShellUtils$CommandResult@1a2b3c`. Karena itu field dicetak eksplisit:

```kotlin
Log.d(TAG, "getListPort commandOutput: $commandOutput")
Log.d(
    TAG,
    "getListPort commandResult: result=${commandResult.result}, errorMsg=${commandResult.errorMsg}"
)
```

`successMsg` sengaja tidak diulang di baris kedua karena sudah dicetak di
baris `commandOutput` (outputnya panjang).

**Penyesuaian 2 — konteks commit.** Pada `HEAD` baris log ini belum ada: kedua
`Log.d("TAG", ...)`, `import android.util.Log`, dan `companion object { TAG }`
berasal dari perubahan `SerialModuleAccess.kt` yang belum di-commit (bersama
`sendDataSerial` logging dan `getHardwareSerialNumber()` yang bergantung pada
`DeviceSerialHelper.kt` yang masih untracked). Agar commit Bug 9 tidak membawa
fitur lain, hanya bagian yang dibutuhkan Bug 9 yang di-stage: `import Log`,
`TAG`, dan dua baris log di `getListPort()`. Perubahan lain di file yang sama
tetap unstaged.

**Hasil uji di A10ST:** `getListPort()` dipanggil lewat harness `app_process`.
Log level global perangkat ini `I` (`getprop log.tag` = `I`), sehingga `Log.d`
tidak tampil; level debug diaktifkan sementara hanya untuk tag ini
(`setprop log.tag.SerialModuleAccess D`) lalu dikembalikan. Hasil:

```
D SerialModuleAccess: getListPort commandOutput: lrwxrwxrwx 1 root root 0 ... /sys/class/tty/tty -> ...
D SerialModuleAccess: getListPort commandResult: result=0, errorMsg=null
```

Tag sudah `SerialModuleAccess` dan `logcat -s TAG` tidak lagi memuat log
`getListPort`.

---

## Dampak & Risiko

| Aspek | Penilaian | Detail |
|-------|-----------|--------|
| **Logic berubah?** | ❌ Tidak | Hanya logging berubah, zero logic change. |
| **API publik berubah?** | ❌ Tidak | `getListPort()` signature dan return value identik. |
| **Backward compatible?** | ✅ Ya | Callers tidak terpengaruh — mereka tidak bergantung pada log output. |
| **Risiko regresi** | 🟢 Sangat rendah | Perubahan hanya pada 2 baris `Log.d()`. Tidak mungkin menyebabkan regresi logic. |
| **Perlu rebuild native?** | ❌ Tidak | Hanya Kotlin yang berubah. |
| **Perlu rebuild Kotlin?** | ✅ Ya | `SerialModuleAccess.kt` berubah. |
| **Test minimum** | Panggil `getListPort()`, cek logcat | 30 detik test via `adb logcat`. |

### Risiko specific

| Risiko | Kemungkinan | Mitigasi |
|--------|-------------|----------|
| `commandResult.toString()` menghasilkan string sangat panjang | Rendah — command output biasanya <1KB | Logcat Android sudah handle truncation untuk message >4KB |
| Developer lain mengandalkan filter `adb logcat -s TAG` | Sangat rendah — ini bukan convention yang sengaja | Jika ada, mereka mendapat log dari class lain juga — fix ini justru membuat filtering lebih precise |
| `commandResult` null | Tidak mungkin — `execCommand()` selalu return non-null `CommandResult` | Safe karena Kotlin string template handle null: `"$null"` → `"null"` |

---

## FAQ

### Q: Kenapa tidak hapus saja log-nya?

Meskipun ini "hanya" debug log, ia punya diagnostic value saat
troubleshooting port detection di lapangan:

1. **`commandOutput`** menunjukkan output mentah dari shell command
   `ls /dev/ttyS*` — berguna untuk melihat port apa saja yang terdeteksi
   oleh OS.

2. **`commandResult`** menunjukkan exit code — jika `result != 0`, berarti
   command gagal (permission denied, SELinux, dll). Tanpa log ini,
   developer harus menambahkannya lagi saat debugging.

Prinsip: **fix the log, don't remove it.**

### Q: Apakah perlu ubah `Log.d` ke `Log.v` untuk mengurangi noise?

`Log.d` (Debug) sudah merupakan level yang tepat untuk informasi diagnostic
yang berguna saat development tapi tidak kritis di production:

- `Log.v` (Verbose) biasanya di-strip oleh ProGuard/R8 di release build
- `Log.d` biasanya juga di-strip, tapi bisa diaktifkan via build config
- Di debug build, `Log.d` muncul di logcat — ini yang diinginkan

Jika project menggunakan ProGuard/R8 dengan aturan strip `Log.d`, log
ini otomatis hilang di production APK. Jadi tidak perlu ubah level.

### Q: Kenapa `commandResult` bukan `commandResult.toString()`?

Kotlin string template secara otomatis memanggil `toString()` pada object
yang di-interpolasi:

```kotlin
"getListPort commandResult: $commandResult"
// ↑ sama dengan:
"getListPort commandResult: ${commandResult.toString()}"
```

Menulis `$commandResult` lebih ringkas dan idiomatic Kotlin. Tidak ada
perbedaan behavior.

### Q: Apakah ada implikasi security dari logging `commandResult`?

`commandResult` berisi output dari `ls /dev/ttyS*` — daftar port serial.
Ini bukan informasi sensitif (tidak berisi password, token, atau data
pribadi). Logging ini aman dari perspektif security.

Jika di masa depan `execCommand` digunakan untuk command yang berisi
data sensitif, **saat itulah** log perlu di-review. Tapi untuk use case
saat ini, tidak ada risiko.

### Q: Apakah ada log rusak serupa di file lain?

Berdasarkan analisis codebase:

| File | Log calls | Status |
|------|-----------|--------|
| `SerialModuleAccess.kt` | 4 calls | 2 rusak (line 78-79), 2 benar |
| `SerialHelper.kt` | Tidak ada `Log.*` call | N/A |
| `SerialPort.kt` | 1 call: `Log.e(TAG, ...)` | ✅ Benar |
| `SerialControl.kt` | Tidak ada `Log.*` call | N/A |
| `SerialPort.c` | Multiple `LOGD`/`LOGE` | ✅ Benar (C macro, bukan Android Log) |

Hanya `SerialModuleAccess.kt` line 78-79 yang bermasalah. Fix ini sudah
mencakup semua log rusak di codebase.

### Q: Apakah fix ini bisa di-commit bersamaan dengan fix bug lain?

Ya. Fix ini **sepenuhnya independen** dari bug lain:

- **Tidak terkait Bug 8** (native `setParity`) — file berbeda, concern berbeda
- **Tidak terkait Bug 6/7** (C code) — ini Kotlin, bukan C
- **Tidak terkait Bug 1-5** (sudah fixed) — scope terpisah

Namun, mengikuti convention **conventional commits** dan **focused MR**:

```
git commit -m "fix: correct debug log tag and string template in SerialModuleAccess

Fixes two issues in getListPort() logging:
- Replace string literal \"TAG\" with TAG companion constant
- Complete broken string template \"\$\" → \"\$commandResult\"

#9"
```

Satu commit, satu concern, satu MR — sesuai GitLab workflow convention.
