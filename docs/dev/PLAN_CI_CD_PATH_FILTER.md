# Plan Pengerjaan — CI/CD Path Filter untuk Library `serial-port`

> **Repo:** `serial-port-lib`  
> **Modul yang di-publish:** `:serial-port` saja (AAR via JitPack)  
> **Modul yang tidak di-publish:** `:sample-app`  
> **Status:** Diimplementasikan di branch `chore/ci-path-filter` — verifikasi GitHub Actions masih menunggu PR  
> **Tanggal plan:** 2026-12-21  
> **Tanggal implementasi:** 2026-12-21  
> **Tujuan:** CI dan rilis library hanya bereaksi pada perubahan yang memengaruhi artefak `serial-port`, tanpa mengabaikan file build bersama dan tanpa membuat sample-app rusak tanpa ketahuan.

---

## Daftar Isi

- [1. Ringkasan Keputusan](#1-ringkasan-keputusan)
- [2. Kondisi Saat Ini](#2-kondisi-saat-ini)
- [3. Masalah yang Ingin Diselesaikan](#3-masalah-yang-ingin-diselesaikan)
- [4. Tujuan dan Non-Tujuan](#4-tujuan-dan-non-tujuan)
- [5. Model Tiga Alur](#5-model-tiga-alur)
- [6. Klasifikasi Path di Repo](#6-klasifikasi-path-di-repo)
- [7. Opsi Desain](#7-opsi-desain)
- [8. Rekomendasi](#8-rekomendasi)
- [9. Perilaku yang Diharapkan per Skenario](#9-perilaku-yang-diharapkan-per-skenario)
- [10. Step-by-Step Implementasi](#10-step-by-step-implementasi)
- [11. Referensi File Akhir](#11-referensi-file-akhir)
- [12. Aturan Commit](#12-aturan-commit)
- [13. Checklist Verifikasi](#13-checklist-verifikasi)
- [14. Urutan Merge dan Rollback](#14-urutan-merge-dan-rollback)
- [15. Dampak dan Risiko](#15-dampak-dan-risiko)
- [16. FAQ](#16-faq)
- [17. Di Luar Scope](#17-di-luar-scope)

---

## 1. Ringkasan Keputusan

Yang di-publish ke JitPack hanya modul library:

```yaml
# jitpack.yml
./gradlew --no-daemon --no-configuration-cache :serial-port:clean :serial-port:publishToMavenLocal
```

Karena itu, perubahan yang **hanya** menyentuh `sample-app` tidak boleh menaikkan versi library dan tidak perlu merakit ulang AAR.

Namun CI/CD **tidak boleh** difilter hanya ke folder `serial-port/**`. File bersama seperti `gradle/libs.versions.toml`, `settings.gradle.kts`, `gradle.properties`, `jitpack.yml`, dan workflow CI sendiri tetap bisa merusak build atau publish library.

Keputusan yang direkomendasikan:

| Alur | Keputusan |
|------|-----------|
| **CI library** | Jalan jika berubah kode/build yang masuk ke AAR, atau file yang dipakai untuk merakit AAR. |
| **CI sample-app** | Job terpisah. Jalan jika berubah `sample-app` atau library yang dipakai sample-app. Tidak menaikkan versi. |
| **release-please** | Tetap jalan di setiap push ke `master`, tetapi commit yang seluruh filenya ada di path yang dikecualikan tidak boleh membuka rilis baru. |
| **JitPack** | Tidak diubah. JitPack tetap publish `:serial-port` saat ada tag/versi yang diminta. |
| **Filter workflow GitHub `paths:`** | Jangan dipakai sebagai satu-satunya gerbang di `pull_request`, karena required check bisa menggantung. Workflow CI tetap selalu start; keputusan skip dilakukan di dalam job. |

---

## 2. Kondisi Saat Ini

### 2.1 Struktur repo yang relevan

```
serial-port-lib/
├── .github/workflows/
│   ├── ci.yml
│   └── release-please.yml
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
├── serial-port/                  ← library, satu-satunya artefak JitPack
├── sample-app/                   ← contoh pemakaian, tidak di-publish
├── docs/                         ← dokumentasi internal
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── jitpack.yml
├── release-please-config.json
├── .release-please-manifest.json
├── CHANGELOG.md
├── README.md
└── LICENSE
```

`settings.gradle.kts` memasukkan dua modul:

```kotlin
include(":serial-port")
include(":sample-app")
```

`sample-app` memakai library secara lokal:

```kotlin
implementation(project(":serial-port"))
```

### 2.2 CI saat ini

File: `.github/workflows/ci.yml`

Trigger:

```yaml
on:
  pull_request:
  push:
    branches: [master]
```

Tidak ada `paths` atau `paths-ignore`. Artinya:

- setiap pull request memicu CI
- setiap push ke `master` memicu CI
- perubahan yang hanya ada di `sample-app`, `README.md`, atau `docs/` tetap memicu CI

Job yang dijalankan hanya merakit library:

```yaml
./gradlew :serial-port:clean :serial-port:assembleRelease
```

Komentar di workflow secara eksplisit menghindari sample-app:

```yaml
# Build LIBRARY module only (avoid building the sample app)
```

Akibatnya ada dua celah sekaligus:

1. CI terlalu sering jalan untuk perubahan yang tidak menyentuh library.
2. CI terlalu sempit isinya: sample-app bisa rusak, tetapi check tetap hijau.

Tidak ada unit test atau instrumented test di repo ini. CI saat ini murni compile/assemble.

### 2.3 release-please saat ini

File: `.github/workflows/release-please.yml`

Trigger:

```yaml
on:
  push:
    branches: [master]
  workflow_dispatch: {}
```

Tidak ada path filter. Setiap push ke `master` menjalankan release-please.

Konfigurasi saat ini ada di `release-please-config.json`:

```json
{
  "release-type": "simple",
  "include-component-in-tag": false,
  "extra-files": ["gradle.properties"],
  "changelog-sections": [
    { "type": "feat", "section": "Features", "hidden": false },
    { "type": "fix", "section": "Bug Fixes", "hidden": false },
    { "type": "refactor", "section": "Refactors", "hidden": false },
    { "type": "perf", "section": "Performance", "hidden": false },
    { "type": "docs", "section": "Docs", "hidden": false },
    { "type": "chore", "section": "Chores", "hidden": false }
  ]
}
```

Versi dilacak di `.release-please-manifest.json`:

```json
{
  ".": "0.2.17"
}
```

Package root `"."` melihat **seluruh commit di repo**. Commit conventional apa pun yang tidak di-exclude akan masuk perhitungan rilis.

Contoh dampak yang sudah terlihat di `CHANGELOG.md`:

- rilis `0.2.2` berisi perbaikan README
- rilis `0.2.16` berisi perubahan library **dan** integrasi sample-app dalam commit yang sama

Selama commit sample-app memakai `feat:` atau `fix:`, release-please saat ini akan menganggap itu sebagai bahan rilis library.

### 2.4 JitPack saat ini

File: `jitpack.yml`

JitPack **tidak** terpicu oleh setiap push. Build JitPack terjadi saat seseorang meminta versi, biasanya setelah ada Git tag / GitHub Release.

Saat diminta, JitPack:

1. checkout tag tersebut
2. menjalankan `jitpack.yml`
3. publish hasil `:serial-port:publishToMavenLocal`

Jadi:

- sample-app tidak pernah menjadi artefak JitPack
- tag baru tetap membuat versi library baru, meskipun isi AAR identik dengan versi sebelumnya
- karena itu, gerbang yang paling penting ada di **pembuatan tag**, yaitu release-please

### 2.5 Hubungan ketiga alur

```
push / PR
   │
   ├─ CI GitHub Actions
   │     saat ini: selalu jalan
   │     saat ini: hanya assembleRelease library
   │
   └─ jika merge ke master
         │
         ├─ release-please
         │     saat ini: melihat semua commit conventional
         │     jika ada feat/fix → buka/update Release PR
         │     jika Release PR di-merge → buat tag + GitHub Release
         │
         └─ JitPack
               tidak otomatis dari push
               build saat versi/tag diminta
               publish hanya :serial-port
```

---

## 3. Masalah yang Ingin Diselesaikan

### Masalah 1 — CI terpicu oleh perubahan yang tidak memengaruhi AAR

Jika developer hanya mengubah UI `sample-app`, CI tetap memasang SDK/NDK/CMake lalu merakit library. Hasil rakitannya sama, tetapi waktu runner terpakai.

### Masalah 2 — sample-app tidak pernah dicek CI

Komentar di `ci.yml` sengaja menghindari sample-app. Itu masuk akal jika tujuan CI hanya menjaga AAR. Itu tidak cukup jika sample-app adalah contoh resmi di README.

Perubahan API library bisa membuat `sample-app` gagal compile, sementara CI library tetap hijau.

### Masalah 3 — rilis library bisa naik karena sample-app atau docs

Karena package release-please adalah root `"."`, commit seperti ini bisa menaikkan versi:

```text
fix(sample-app): perbaiki spinner port
docs: update README sample section
```

Konsumen JitPack lalu melihat versi baru, padahal AAR tidak berubah.

### Masalah 4 — filter naif `serial-port/**` terlalu sempit

Jika CI dan rilis hanya melihat folder `serial-port/`, perubahan berikut bisa lolos tanpa dicek:

| File | Mengapa tetap penting |
|------|------------------------|
| `gradle/libs.versions.toml` | Versi AGP, Kotlin, AndroidX yang dipakai library |
| `settings.gradle.kts` | Daftar modul dan repository Gradle |
| `build.gradle.kts` | Plugin Android/Kotlin di root |
| `gradle.properties` | Flag AndroidX dan properti build |
| `gradle/wrapper/*`, `gradlew` | Versi Gradle yang dipakai CI dan JitPack |
| `jitpack.yml` | Perintah publish JitPack |
| `.github/workflows/ci.yml` | Cara CI merakit library |
| `serial-port/consumer-rules.pro` jika nanti ditambah | Ikut terkirim di AAR |

### Masalah 5 — path filter di trigger workflow bisa mengunci PR

Dokumentasi GitHub Actions menyatakan: jika workflow di-skip karena `paths` / `paths-ignore`, check workflow itu tetap **Pending**. Jika check tersebut required di branch protection, PR tidak bisa di-merge.

Jadi solusi “tambah `paths: serial-port/**` di `on.pull_request`” berbahaya jika CI dijadikan required check.

Pola yang lebih aman:

1. workflow CI selalu start pada setiap PR
2. job di dalam workflow yang di-skip dengan `if:`
3. job aggregator terakhir yang selalu memberi hasil success/failure
4. hanya aggregator itu yang dijadikan required check

Job yang di-skip karena `if:` dilaporkan **Success**, sehingga merge tidak menggantung.

---

## 4. Tujuan dan Non-Tujuan

### Tujuan

1. Perubahan yang hanya menyentuh `sample-app` tidak menaikkan versi library.
2. Perubahan yang hanya menyentuh `sample-app` tidak merakit ulang AAR di CI library.
3. Perubahan library, native code, atau file build yang memengaruhi AAR tetap memicu CI library.
4. Perubahan file publish (`jitpack.yml`, Gradle wrapper, versi dependency) tetap memicu CI library.
5. Sample-app tetap bisa dicek oleh job terpisah, tanpa ikut menentukan versi JitPack.
6. Pull request sample-app-only tetap bisa di-merge jika CI dijadikan required check.
7. JitPack tetap hanya publish `:serial-port`.
8. Perilaku baru terdokumentasi dan bisa diverifikasi dengan skenario PR yang jelas.

### Non-tujuan

Pekerjaan ini **tidak** mencakup:

- menambah keystore atau signing
- mengaktifkan R8 / membuat `consumer-rules.pro`
- menambah unit test atau instrumented test
- mengubah API library
- mengubah koordinat JitPack
- memindahkan sample-app ke repo terpisah
- memperbaiki ketidaksesuaian `VERSION_NAME=0.2.1` di `gradle.properties` versus manifest `0.2.17`, kecuali ternyata `extra-files` rusak saat konfigurasi release-please diubah

---

## 5. Model Tiga Alur

Pisahkan tanggung jawab menjadi tiga alur. Jangan satukan “CI jalan” dengan “versi naik”.

```
Perubahan file
      │
      ▼
┌─────────────────────────────────────────────┐
│ CI GitHub Actions  (selalu start di PR)     │
│                                             │
│  job changes  → deteksi path                │
│  job library  → assembleRelease :serial-port│
│  job sample   → assembleDebug :sample-app   │
│  job ci-ok    → gerbang required check      │
└─────────────────────────────────────────────┘
      │
      │ merge ke master
      ▼
┌─────────────────────────────────────────────┐
│ release-please                              │
│  exclude-paths membuang commit sample/docs  │
│  jika masih ada commit library → Release PR │
│  merge Release PR → tag vX.Y.Z              │
└─────────────────────────────────────────────┘
      │
      │ konsumen meminta versi / tag
      ▼
┌─────────────────────────────────────────────┐
│ JitPack                                     │
│  hanya :serial-port:publishToMavenLocal     │
└─────────────────────────────────────────────┘
```

Aturan emas:

- **CI library** menjaga agar AAR bisa dirakit.
- **CI sample-app** menjaga agar contoh pemakaian tetap compile.
- **release-please** menjaga agar versi library hanya naik jika ada perubahan yang layak dirilis.
- **JitPack** hanya menerbitkan tag yang sudah dibuat.

---

## 6. Klasifikasi Path di Repo

Setiap path dimasukkan ke satu kelompok. Kelompok ini menjadi dasar filter CI dan `exclude-paths` release-please.

### 6.1 Kelompok A — wajib memicu CI library dan boleh menaikkan versi

Ini file yang masuk AAR atau menentukan cara AAR dirakit/di-publish.

| Path | Alasan |
|------|--------|
| `serial-port/**` | Sumber library, JNI, CMake, manifest library, Gradle library, ProGuard library |
| `gradle/libs.versions.toml` | Versi plugin dan dependency library |
| `gradle/wrapper/gradle-wrapper.properties` | Versi Gradle |
| `gradle/wrapper/gradle-wrapper.jar` | Wrapper binary |
| `gradlew` | Entry point build Unix, dipakai CI dan JitPack |
| `gradlew.bat` | Entry point Windows; ikut dijaga agar wrapper tetap konsisten |
| `settings.gradle.kts` | Modul dan repository |
| `build.gradle.kts` | Plugin root |
| `gradle.properties` | Properti build Android/Kotlin |
| `jitpack.yml` | Perintah publish |
| `.github/workflows/ci.yml` | Definisi CI library |

### 6.2 Kelompok B — memicu CI sample-app, tidak menaikkan versi library

| Path | Alasan |
|------|--------|
| `sample-app/**` | Contoh aplikasi. Tidak masuk AAR. |

Catatan: jika `serial-port/**` berubah, CI sample-app **juga** harus jalan, karena sample-app meng-compile library lokal.

### 6.3 Kelompok C — tidak memicu CI library, tidak menaikkan versi

| Path | Alasan |
|------|--------|
| `docs/**` | Dokumentasi internal, termasuk plan ini |
| `README.md` | Dokumentasi publik. Tidak mengubah AAR. |
| `LICENSE` | Tidak mengubah AAR |
| `.gitignore` | Tidak mengubah AAR |
| `sample-app/.gitignore` | Tidak mengubah AAR |
| `serial-port/.gitignore` | Tidak mengubah isi AAR. Jika ingin sangat ketat, boleh dimasukkan kelompok A; rekomendasi plan ini: tidak perlu CI library. |

### 6.4 Kelompok D — file rilis

| Path | CI library? | Naikkan versi? | Catatan |
|------|-------------|----------------|---------|
| `.github/workflows/release-please.yml` | Tidak | Tidak oleh file ini sendiri | Perubahan workflow rilis diuji saat merge ke master |
| `release-please-config.json` | Tidak | Tidak otomatis | Jangan biarkan perubahan config sendiri membuat rilis kosong |
| `.release-please-manifest.json` | Tidak | Tidak | File ini diubah oleh Release PR |
| `CHANGELOG.md` | Tidak | Tidak | File ini diubah oleh Release PR |

Release PR release-please biasanya mengubah `CHANGELOG.md`, `.release-please-manifest.json`, dan `gradle.properties` karena `extra-files`. Merge Release PR **memang** harus membuat tag. Itu perilaku yang diinginkan, dan terjadi karena commit rilis, bukan karena path filter CI.

### 6.5 Path yang tidak perlu masuk filter

File lokal yang sudah di-ignore Git tidak perlu disebut:

- `local.properties`
- `.idea/`
- `**/build/`
- `.gradle/`
- `.cxx/`

---

## 7. Opsi Desain

### Opsi A — Path filter di trigger workflow

Contoh:

```yaml
on:
  pull_request:
    paths:
      - "serial-port/**"
      - "gradle/**"
      - "jitpack.yml"
```

**Kelebihan**

- Paling sederhana
- Runner tidak start jika path tidak cocok

**Kekurangan**

- Required check bisa Pending selamanya pada PR sample-app-only
- Sample-app tetap tidak dicek
- release-please tidak selesai hanya dengan path filter workflow, karena release-please membaca commit, bukan trigger GitHub Actions
- Perubahan `README.md` atau `docs/` tidak tertangani secara terpisah jika nanti ingin job docs

**Kesimpulan:** ditolak sebagai solusi utama.

### Opsi B — Dua workflow: library dan sample-app, masing-masing dengan `paths`

**Kelebihan**

- Pemisahan file jelas
- Sample-app bisa punya CI sendiri

**Kekurangan**

- Masalah required check tetap ada, kecuali dibuat workflow dummy kebalikan untuk setiap check
- Dua workflow dummy membuat konfigurasi branch protection rapuh
- release-please tetap perlu `exclude-paths`

**Kesimpulan:** bisa dipakai hanya jika CI **bukan** required check. Tidak direkomendasikan sebagai desain jangka panjang.

### Opsi C — Satu workflow CI selalu start, skip job di dalam, plus `exclude-paths` di release-please

**Kelebihan**

- Required check aman
- Library dan sample-app bisa punya job berbeda
- Sample-app-only tidak merakit AAR
- Library change tetap merakit AAR dan sample-app
- Versi library tidak naik karena sample-app/docs
- JitPack tidak perlu diubah

**Kekurangan**

- Workflow CI lebih panjang
- Perlu job deteksi path
- Perlu kehati-hatian pada `if: always()` di aggregator

**Kesimpulan:** ini opsi yang direkomendasikan.

### Opsi D — Andalkan disiplin commit saja, tanpa ubah CI/CD

Contoh aturan: perubahan sample-app wajib `chore(sample-app):`.

**Kekurangan**

- `chore` saat ini masuk changelog dan tetap terlihat di rilis
- Scope commit **tidak** dipakai release-please untuk menentukan package. Yang dipakai adalah path file.
- Satu commit `fix:` di sample-app tetap menaikkan versi
- CI tetap merakit library untuk perubahan yang tidak relevan

**Kesimpulan:** tidak cukup. Disiplin commit tetap berguna sebagai pelengkap, bukan pengganti.

---

## 8. Rekomendasi

Kerjakan **Opsi C**.

### 8.1 CI

Ubah `.github/workflows/ci.yml` menjadi:

1. Trigger tetap `pull_request` dan `push` ke `master`, tanpa `paths`.
2. Job `changes` mendeteksi kelompok path.
3. Job `library` hanya jalan jika kelompok A berubah.
4. Job `sample-app` jalan jika kelompok B berubah **atau** kelompok A berubah.
5. Job `ci-ok` selalu jalan dan menjadi satu-satunya check yang perlu diwajibkan.

Untuk `push` ke `master`, perilaku yang sama dipakai agar badge CI tetap merepresentasikan commit terakhir. Jika hanya `docs/` yang berubah, kedua job build di-skip dan `ci-ok` tetap hijau.

### 8.2 Sample-app build type

Gunakan:

```bash
./gradlew :sample-app:assembleDebug
```

Alasan:

- sample-app belum punya `signingConfig`
- `assembleRelease` sample-app tidak diperlukan untuk membuktikan contoh masih compile
- debug memakai debug keystore otomatis

Job sample-app tetap perlu SDK/NDK/CMake karena sample-app meng-compile modul native `serial-port`.

### 8.3 release-please

Jangan filter trigger `release-please.yml` dengan `paths`. Biarkan workflow tetap jalan di setiap push ke `master`. Biaya runner-nya kecil, dan Release PR tidak boleh terlewat hanya karena path filter.

Yang diubah adalah `release-please-config.json`:

- pindahkan konfigurasi ke format `packages` agar `exclude-paths` jelas menempel ke package `"."`
- exclude path yang tidak boleh menaikkan versi library

`exclude-paths` bekerja begini:

- commit dibuang hanya jika **semua** file di commit itu masuk path yang dikecualikan
- commit campuran, misalnya `serial-port/Foo.kt` + `sample-app/MainActivity.kt`, **tetap dihitung**
- scope commit seperti `fix(sample-app)` tidak menentukan exclude; path file yang menentukan

### 8.4 Path yang di-exclude dari rilis

Minimum wajib:

```json
"exclude-paths": [
  "sample-app",
  "docs"
]
```

Rekomendasi tambahan agar versi hanya naik saat artefak atau cara publish berubah:

```json
"exclude-paths": [
  "sample-app",
  "docs",
  "README.md",
  "LICENSE"
]
```

Catatan teknis: pada beberapa versi release-please, `exclude-paths` secara historis hanya cocok untuk direktori. PR perbaikan kemudian menambahkan exact file match. Karena action di repo ini memakai `googleapis/release-please-action@v4`, implementasi harus **menguji** apakah `README.md` benar-benar ter-exclude. Jika file root tidak ter-exclude, fallback-nya:

1. tetap exclude `sample-app` dan `docs` (keduanya direktori, pasti didukung)
2. untuk README/LICENSE, andalkan aturan commit: jangan pakai `feat`/`fix` untuk docs-only, atau terima bahwa docs-only masih bisa membuka rilis sampai exclude file terbukti jalan

Plan ini memilih target akhir: sample-app dan docs wajib ter-exclude. README/LICENSE diuji; jika tidak jalan, dicatat sebagai penyesuaian implementasi, bukan alasan menunda exclude direktori.

### 8.5 Yang tidak diubah

- `jitpack.yml`
- koordinat `com.github.chairoel:serial-port-lib`
- perintah `:serial-port:publishToMavenLocal`
- `include-component-in-tag: false`
- tag tetap berbentuk `vX.Y.Z`

---

## 9. Perilaku yang Diharapkan per Skenario

| # | Perubahan | CI library | CI sample-app | Release PR / versi | JitPack |
|---|-----------|------------|---------------|--------------------|---------|
| 1 | Hanya `sample-app/src/...` | Skip | Jalan | Tidak naik | Tidak ada tag baru |
| 2 | Hanya `serial-port/src/...` | Jalan | Jalan | Naik jika commit conventional | Tag baru setelah rilis |
| 3 | `serial-port` + `sample-app` dalam satu PR/commit | Jalan | Jalan | Naik | Tag baru setelah rilis |
| 4 | Hanya `gradle/libs.versions.toml` | Jalan | Jalan | Naik jika commit conventional | Tag baru setelah rilis |
| 5 | Hanya `jitpack.yml` | Jalan | Boleh skip atau jalan; rekomendasi: jalankan library saja sudah cukup, sample-app tidak wajib | Naik jika commit conventional | Tag baru setelah rilis |
| 6 | Hanya `docs/plan/...` | Skip | Skip | Tidak naik | Tidak ada tag baru |
| 7 | Hanya `README.md` | Skip | Skip | Target: tidak naik. Jika exclude file gagal, catat penyesuaian | Tergantung hasil exclude |
| 8 | Hanya `.github/workflows/ci.yml` | Jalan | Boleh skip | Tidak perlu naik hanya karena CI, kecuali commit-nya `feat`/`fix` yang menyentuh file rilis | Tidak otomatis |
| 9 | Merge Release PR | Tergantung file yang diubah Release PR; biasanya `CHANGELOG.md`, manifest, `gradle.properties` | Skip jika sample-app tidak berubah | Tag dibuat oleh release-please | Konsumen bisa meminta versi baru |
| 10 | PR sample-app-only, CI required | `ci-ok` hijau setelah job build di-skip | Sample-app hijau | Tidak relevan di PR | Tidak relevan |

Untuk skenario 5, `jitpack.yml` tidak memengaruhi compile sample-app. Job sample-app boleh di-skip. Plan implementasi memakai aturan praktis:

- kelompok A yang memengaruhi compile (`serial-port`, Gradle, wrapper) → library + sample-app
- `jitpack.yml` dan `ci.yml` → library saja
- `sample-app` → sample-app saja

Jika ingin implementasi lebih sederhana pada tahap pertama, boleh memakai aturan kasar:

- library berubah atau Gradle berubah → kedua job jalan
- sample-app saja → sample-app saja
- docs saja → tidak ada assemble

Aturan kasar itu masih benar, hanya sedikit lebih boros.

---

## 10. Step-by-Step Implementasi

Kerjakan di branch terpisah, misalnya `chore/ci-path-filter`. Jangan campur dengan perubahan API library.

### Step 0 — Catat baseline

Sebelum mengubah apa pun:

1. Pastikan `master` hijau di CI saat ini.
2. Catat versi manifest: `0.2.17`.
3. Catat bahwa CI saat ini tidak merakit sample-app.
4. Cek apakah branch protection mewajibkan check `build` dari workflow CI. Nama check saat ini mengikuti job `build`. Setelah refactor, nama itu akan berubah menjadi `ci-ok`. Jika required check aktif, update branch protection **setelah** workflow baru ada di `master`, atau PR berikutnya bisa tertahan.

Perintah bantu lokal:

```bash
./gradlew :serial-port:assembleRelease
./gradlew :sample-app:assembleDebug
```

Keduanya harus sukses sebelum CI baru diandalkan. Jika `sample-app` saat ini sudah gagal compile, perbaiki itu dulu atau catat sebagai blocker. Jangan nyalakan job sample-app di CI jika baseline-nya sudah merah.

### Step 1 — Pastikan sample-app bisa di-assemble di lingkungan CI

Job baru akan menjalankan `:sample-app:assembleDebug`.

Yang perlu dipastikan:

- `sample-app` memakai `compileSdk = 36`, sama dengan library
- native library butuh NDK dan CMake yang sudah dipasang CI
- `sample-app` tidak butuh keystore untuk debug
- `sample-app/build.gradle.kts` mereferensikan `proguard-rules.pro`; file itu ada

Jika assembleDebug lokal sukses, lanjut.

### Step 2 — Tulis ulang `ci.yml`

Ganti job tunggal `build` dengan empat job:

1. `changes`
2. `library`
3. `sample-app`
4. `ci-ok`

Gunakan `dorny/paths-filter` untuk deteksi path. Action ini umum dipakai dan mendukung `pull_request` maupun `push`.

Aturan `if` yang harus dijaga:

- job build hanya jalan jika filter terkait `true`
- `ci-ok` memakai `if: always()`
- `ci-ok` gagal hanya jika ada job yang `failure` atau `cancelled`
- `ci-ok` menerima `skipped` sebagai hasil sah

Jangan memakai `needs` tanpa `if: always()` pada aggregator. Jika dependency di-skip, aggregator ikut skip, dan required check bisa tidak memberi hasil yang diharapkan.

### Step 3 — Pertahankan langkah setup Android di job yang membutuhkan

Job `library` dan `sample-app` masing-masing perlu:

- checkout
- setup Java 17
- cache Gradle
- accept SDK licenses
- install `platforms;android-36`, `build-tools;34.0.0`, `cmake;3.22.1`, `ndk;28.0.12433566`

Boleh diduplikasi dulu agar lebih mudah di-debug. Composite action bisa dibuat belakangan; itu bukan syarat plan ini.

Job `changes` dan `ci-ok` tidak perlu Android SDK.

### Step 4 — Ubah `release-please-config.json` ke format packages

Konfigurasi lama berbentuk flat. Untuk `exclude-paths` yang menempel ke package root, ubah ke:

```json
{
  "packages": {
    ".": {
      "release-type": "simple",
      "include-component-in-tag": false,
      "extra-files": ["gradle.properties"],
      "exclude-paths": [
        "sample-app",
        "docs",
        "README.md",
        "LICENSE"
      ]
    }
  },
  "changelog-sections": [ ... tetap sama ... ]
}
```

Yang harus tetap:

- package path `"."` karena manifest saat ini `{ ".": "0.2.17" }`
- `release-type: simple`
- `include-component-in-tag: false`
- `extra-files: ["gradle.properties"]`
- changelog sections yang sudah dipakai

Jangan ubah `.release-please-manifest.json` pada langkah ini.

Setelah merge ke `master`, push berikutnya akan menjalankan release-please dengan config baru. Jika masih ada commit library yang belum dirilis, Release PR boleh muncul. Jika sejak rilis terakhir hanya ada commit sample-app/docs, Release PR tidak boleh muncul.

### Step 5 — Biarkan `release-please.yml` tetap tanpa path filter

Tidak perlu menambah `paths` di workflow rilis.

Opsional yang boleh ditambah, tetapi tidak wajib:

- `workflow_dispatch` sudah ada, biarkan
- permissions yang sudah ada, biarkan

### Step 6 — Jangan ubah `jitpack.yml`

Publish tetap:

```bash
./gradlew --no-daemon --no-configuration-cache :serial-port:clean :serial-port:publishToMavenLocal
```

Tidak perlu menambah sample-app ke JitPack.

### Step 7 — Update dokumentasi singkat

Setelah implementasi, update bagian yang menyebut CI jika ada. README saat ini menampilkan badge CI, tetapi tidak menjelaskan path filter. Tambahkan catatan pendek di README atau di dokumen contributing jika nanti ada:

- CI library menjaga AAR
- CI sample-app menjaga contoh
- perubahan sample-app tidak menaikkan versi JitPack

Jika README di-exclude dari rilis, update README tidak akan menaikkan versi. Itu sesuai tujuan.

### Step 8 — Update required check jika branch protection aktif

Nama check lama kemungkinan `build`. Nama check baru yang harus diwajibkan: `ci-ok`.

Jangan wajibkan `library` atau `sample-app` secara terpisah. Kedua job itu bisa skip, dan required check yang skip di level job memang Success, tetapi aggregator lebih stabil sebagai satu gerbang.

Jika branch protection belum dipakai, langkah ini cukup dicatat.

### Step 9 — Verifikasi dengan PR percobaan

Buat PR kecil, atau commit di branch uji, untuk setiap skenario di [bagian 13](#13-checklist-verifikasi). Jangan uji hanya happy path library.

Skenario yang paling penting:

1. PR hanya mengubah `sample-app`
2. PR hanya mengubah `docs/plan`
3. PR hanya mengubah `serial-port`
4. PR mengubah `gradle/libs.versions.toml`
5. setelah merge sample-app-only ke `master`, release-please tidak membuka Release PR

Skenario 5 hanya bisa dibuktikan setelah merge ke `master`. Lakukan di akhir, dan pastikan commit sample-app uji memakai pesan yang biasanya memicu rilis, misalnya `fix(sample-app): ...`. Jika exclude-paths benar, Release PR tetap tidak muncul.

### Step 10 — Catat hasil di bagian implementasi plan ini

Setelah dikerjakan, isi bagian hasil:

- file yang benar-benar diubah
- apakah `README.md` berhasil di-exclude
- nama check final
- skenario yang lulus/gagal
- penyesuaian dari plan

---

## 11. Referensi File Akhir

Bagian ini adalah acuan implementasi. Boleh disesuaikan saat coding jika nama job atau versi action perlu dikunci, tetapi perilakunya harus tetap sama.

### 11.1 `.github/workflows/ci.yml` (acuan)

```yaml
name: CI

on:
  pull_request:
  push:
    branches: [master]

jobs:
  changes:
    runs-on: ubuntu-latest
    outputs:
      library: ${{ steps.filter.outputs.library }}
      sample: ${{ steps.filter.outputs.sample }}
      shared_build: ${{ steps.filter.outputs.shared_build }}
    steps:
      - uses: actions/checkout@v4
      - uses: dorny/paths-filter@v3
        id: filter
        with:
          filters: |
            library:
              - "serial-port/**"
              - "jitpack.yml"
              - ".github/workflows/ci.yml"
            shared_build:
              - "gradle/**"
              - "gradlew"
              - "gradlew.bat"
              - "settings.gradle.kts"
              - "build.gradle.kts"
              - "gradle.properties"
              - "gradle/libs.versions.toml"
            sample:
              - "sample-app/**"

  library:
    needs: changes
    if: needs.changes.outputs.library == 'true' || needs.changes.outputs.shared_build == 'true'
    runs-on: ubuntu-latest
    env:
      ANDROID_HOME: /usr/local/lib/android/sdk
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"
          cache: gradle

      - name: Accept Android SDK licenses
        run: yes | "${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager" --licenses

      - name: Install Android SDK components
        run: |
          "${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager" \
            "platforms;android-36" \
            "build-tools;34.0.0" \
            "cmake;3.22.1" \
            "ndk;28.0.12433566"

      - name: Build library (release)
        run: ./gradlew :serial-port:clean :serial-port:assembleRelease

  sample-app:
    needs: changes
    if: needs.changes.outputs.sample == 'true' || needs.changes.outputs.library == 'true' || needs.changes.outputs.shared_build == 'true'
    runs-on: ubuntu-latest
    env:
      ANDROID_HOME: /usr/local/lib/android/sdk
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"
          cache: gradle

      - name: Accept Android SDK licenses
        run: yes | "${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager" --licenses

      - name: Install Android SDK components
        run: |
          "${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager" \
            "platforms;android-36" \
            "build-tools;34.0.0" \
            "cmake;3.22.1" \
            "ndk;28.0.12433566"

      - name: Build sample app (debug)
        run: ./gradlew :sample-app:assembleDebug

  ci-ok:
    needs: [changes, library, sample-app]
    if: always()
    runs-on: ubuntu-latest
    steps:
      - name: Evaluate CI result
        run: |
          echo "changes=${{ needs.changes.result }}"
          echo "library=${{ needs.library.result }}"
          echo "sample-app=${{ needs.sample-app.result }}"

          if [ "${{ needs.changes.result }}" != "success" ]; then
            echo "Path detection failed"
            exit 1
          fi

          if [ "${{ needs.library.result }}" = "failure" ] || [ "${{ needs.library.result }}" = "cancelled" ]; then
            echo "Library job failed"
            exit 1
          fi

          if [ "${{ needs.sample-app.result }}" = "failure" ] || [ "${{ needs.sample-app.result }}" = "cancelled" ]; then
            echo "Sample app job failed"
            exit 1
          fi

          echo "CI finished without failed build jobs"
```

Catatan implementasi:

- `dorny/paths-filter@v3` adalah acuan; pin versi patch jika ingin lebih ketat.
- Pada `pull_request`, paths-filter dapat memakai API GitHub. Jika hasil filter kosong secara tidak terduga, cek permission `contents: read` dan event payload.
- `gradle/libs.versions.toml` sudah tercakup `gradle/**`. Baris eksplisit di atas hanya untuk kejelasan; salah satu cukup.
- Job `sample-app` ikut jalan saat library berubah, supaya contoh resmi tidak putus diam-diam.

### 11.2 `release-please-config.json` (acuan)

```json
{
  "packages": {
    ".": {
      "release-type": "simple",
      "include-component-in-tag": false,
      "extra-files": ["gradle.properties"],
      "exclude-paths": [
        "sample-app",
        "docs",
        "README.md",
        "LICENSE"
      ]
    }
  },
  "changelog-sections": [
    { "type": "feat", "section": "Features", "hidden": false },
    { "type": "fix", "section": "Bug Fixes", "hidden": false },
    { "type": "refactor", "section": "Refactors", "hidden": false },
    { "type": "perf", "section": "Performance", "hidden": false },
    { "type": "docs", "section": "Docs", "hidden": false },
    { "type": "chore", "section": "Chores", "hidden": false }
  ]
}
```

`.release-please-manifest.json` tetap:

```json
{
  ".": "0.2.17"
}
```

Jangan ganti key manifest menjadi `serial-port`. Package root tetap `"."` karena versi library saat ini dirilis dari root repo, dan tag tidak memakai nama komponen.

### 11.3 File yang tidak diubah

- `jitpack.yml`
- `.github/workflows/release-please.yml`
- `serial-port/build.gradle.kts`
- `sample-app/build.gradle.kts`
- `settings.gradle.kts`

---

## 12. Aturan Commit

Path filter adalah gerbang utama. Aturan commit tetap diperlukan agar changelog library tetap bersih.

### 12.1 Commit library

Pakai conventional commit dengan scope `serial-port` jika memungkinkan:

```text
fix(serial-port): close fd when baudrate is invalid
feat(serial-port): add consumer R8 rules
chore(serial-port): bump compileSdk
```

### 12.2 Commit sample-app

Boleh tetap conventional, tetapi jangan mengandalkan scope untuk mencegah rilis:

```text
fix(sample-app): restore selected port after rotation
chore(sample-app): tidy layout spacing
```

Setelah `exclude-paths` aktif, commit yang hanya menyentuh `sample-app/**` tidak masuk perhitungan rilis, apa pun tipenya.

### 12.3 Commit campuran

Hindari satu commit yang mengubah library dan sample-app sekaligus, kecuali memang satu perbaikan yang tidak bisa dipisah.

Jika terpaksa digabung, commit itu **akan** menaikkan versi. Itu benar, karena AAR berubah.

Lebih rapi:

1. commit library dulu
2. commit sample-app menyusul

### 12.4 Commit docs

```text
docs: add CI path filter plan
```

Setelah `docs` di-exclude, commit ini tidak menaikkan versi.

### 12.5 Jangan pakai scope sebagai filter rilis

release-please menetapkan commit ke package berdasarkan **path file**, bukan scope. `feat(sample-app): ...` yang ternyata mengubah `serial-port/src/...` tetap dihitung sebagai perubahan library.

---

## 13. Checklist Verifikasi

### 13.1 Baseline lokal

- [x] `./gradlew :serial-port:assembleRelease` sukses
- [x] `./gradlew :sample-app:assembleDebug` sukses
- [x] Tidak ada perubahan API yang tidak disengaja

### 13.2 CI — deteksi path

- [ ] PR hanya `sample-app/**`: job `library` skipped, job `sample-app` jalan, `ci-ok` hijau
- [ ] PR hanya `docs/**`: kedua job build skipped, `ci-ok` hijau
- [ ] PR hanya `serial-port/**`: kedua job build jalan
- [ ] PR hanya `gradle/libs.versions.toml`: job `library` jalan
- [ ] PR hanya `jitpack.yml`: job `library` jalan
- [ ] PR hanya `.github/workflows/ci.yml`: job `library` jalan
- [ ] PR `serial-port` + `sample-app`: kedua job build jalan
- [ ] Push `master` yang hanya docs: CI tidak gagal hanya karena job build di-skip

### 13.3 CI — kegagalan harus tetap merah

- [ ] Jika library sengaja dibuat gagal compile, `library` failure dan `ci-ok` failure
- [ ] Jika sample-app sengaja dibuat gagal compile, `sample-app` failure dan `ci-ok` failure
- [ ] Job yang skipped tidak membuat `ci-ok` merah

### 13.4 Required check

- [x] Branch `master` saat ini tidak mewajibkan status check (`required_status_checks.enforcement_level = off`)
- [ ] Jika branch protection nanti diaktifkan, required check harus `ci-ok`
- [ ] PR sample-app-only bisa di-merge setelah `ci-ok` hijau
- [ ] PR docs-only bisa di-merge setelah `ci-ok` hijau
- [ ] Tidak ada check lama `build` yang tertinggal sebagai required

### 13.5 release-please

- [ ] Merge commit `fix(sample-app): ...` yang hanya menyentuh `sample-app/**` tidak membuka Release PR
- [ ] Merge commit `docs: ...` yang hanya menyentuh `docs/**` tidak membuka Release PR
- [ ] Merge commit `fix(serial-port): ...` tetap membuka/memperbarui Release PR
- [ ] Merge commit campuran library + sample-app tetap membuka Release PR
- [ ] Changelog rilis berikutnya tidak berisi commit sample-app-only
- [ ] Tag tetap `vX.Y.Z`
- [ ] `include-component-in-tag` tetap false
- [ ] Manifest tetap memakai key `"."`

### 13.6 JitPack

- [x] `jitpack.yml` tidak berubah
- [ ] Tidak ada tag baru hanya karena sample-app
- [ ] Setelah rilis library berikutnya, permintaan versi JitPack tetap membangun `:serial-port`

### 13.7 README / LICENSE

- [x] Dicek dari source `commit-exclude.ts`: `exclude-paths` hanya cocok jika file berada di bawah `path/`
- [x] `README.md` dan `LICENSE` dicatat sebagai **belum ter-exclude** pada release-please saat ini
- [x] Fallback: commit yang hanya mengubah README/LICENSE jangan memakai `feat`/`fix`

---

## 14. Urutan Merge dan Rollback

### 14.1 Urutan merge yang aman

1. Merge perubahan CI + release-please config dalam satu PR, atau CI dulu lalu config rilis.
2. Jika CI dan config rilis dipisah, jangan merge config rilis lebih dulu tanpa memahami bahwa push berikutnya sudah memakai exclude-paths.
3. Setelah workflow baru ada di `master`, update required check ke `ci-ok`.
4. Baru kemudian merge commit uji sample-app-only.

Alasan: jika required check masih menunjuk job lama `build`, PR berikutnya bisa tertahan setelah job itu dihapus.

### 14.2 Rollback

Jika CI baru bermasalah:

1. Kembalikan `.github/workflows/ci.yml` ke versi sebelumnya.
2. Kembalikan required check ke nama job lama jika sempat diubah.
3. Sample-app kembali tidak dicek, sama seperti kondisi sekarang.

Jika release-please config bermasalah:

1. Kembalikan `release-please-config.json` ke format sebelumnya.
2. Jangan ubah manifest kecuali release-please sudah menulis versi yang salah.
3. Jika Release PR yang salah sudah terbuka tetapi belum di-merge, tutup PR itu setelah config dikembalikan.
4. Jika tag yang salah sudah dibuat, jangan hapus tag secara diam-diam. Catat versinya, lalu putuskan apakah perlu rilis perbaikan. Konsumen JitPack mungkin sudah melihat tag itu.

---

## 15. Dampak dan Risiko

| Aspek | Penilaian | Detail |
|-------|-----------|--------|
| Artefak JitPack berubah? | Tidak | `jitpack.yml` dan modul publish tetap sama |
| API library berubah? | Tidak | Tidak ada perubahan kode `serial-port` |
| Sample-app berubah? | Tidak pada tahap ini | Hanya ditambah job assemble |
| Versi library bisa naik karena sample-app? | Tidak, setelah exclude-paths | Commit campuran tetap menaikkan versi |
| CI lebih lama pada perubahan library? | Ya, sedikit | Karena sample-app ikut di-assemble |
| CI lebih hemat pada perubahan sample-app/docs? | Ya | Job library di-skip |
| Risiko required check menggantung | Rendah jika aggregator dipakai | Tinggi jika hanya menambah `paths:` di trigger |
| Risiko Release PR berhenti muncul | Sedang | Config packages harus tetap memakai key `"."` dan manifest yang sama |
| Risiko README exclude gagal | Sedang | Tergantung dukungan exact file pada versi action |

### Risiko spesifik

| Risiko | Kemungkinan | Mitigasi |
|--------|-------------|----------|
| `dorny/paths-filter` tidak mendeteksi file pada event tertentu | Rendah–sedang | Uji PR dan push `master`; jika perlu, checkout dengan history yang cukup |
| Aggregator hijau padahal job gagal karena `if` salah | Sedang jika `ci-ok` ditulis keliru | Checklist 13.3 wajib dijalankan dengan kegagalan buatan |
| Format `packages` membuat release-please mengabaikan config lama | Sedang | Pertahankan `release-type`, `extra-files`, changelog sections, dan key manifest `"."` |
| `extra-files` berhenti meng-update `gradle.properties` | Rendah–sedang | Setelah rilis uji berikutnya, cek apakah `VERSION_NAME` ikut berubah. Saat ini file itu masih `0.2.1` sementara manifest `0.2.17`, jadi sudah ada indikasi extra-files perlu dicek terpisah |
| Sample-app baseline sudah gagal di Ubuntu CI | Sedang | Step 0 wajib assembleDebug sebelum job baru diaktifkan |
| Perubahan `gradle.properties` oleh Release PR memicu CI library | Tinggi, dan itu wajar | `gradle.properties` masuk kelompok shared build; CI library boleh jalan pada merge rilis |
| Developer mengira sample-app tidak perlu di-commit rapi karena “tidak dirilis” | Sedang | Job sample-app tetap membuat PR merah jika contoh rusak |

---

## 16. FAQ

### Apakah CI sama sekali tidak boleh jalan saat sample-app berubah?

Tidak. Yang tidak perlu adalah **merakit ulang AAR** dan **menaikkan versi**. Sample-app tetap boleh dan sebaiknya dicek oleh job sendiri.

### Mengapa tidak cukup `paths: serial-port/**`?

Karena AAR juga bergantung pada Gradle, wrapper, versi dependency, dan kadang `jitpack.yml`. Selain itu, path filter di trigger bisa membuat required check Pending.

### Mengapa release-please tidak cukup di-filter dengan `paths` di workflow?

Karena release-please menghitung rilis dari commit sejak tag terakhir. Workflow yang tidak jalan pada satu push sample-app tidak menghapus commit itu dari perhitungan. Push library berikutnya bisa tetap memasukkan commit sample-app lama ke changelog. `exclude-paths` membuang commit itu dari perhitungan.

### Apakah JitPack perlu diubah?

Tidak. JitPack sudah hanya publish `:serial-port`. Masalahnya ada di pemicu versi, bukan di perintah publish.

### Apakah docs plan ini akan menaikkan versi?

Setelah `docs` masuk `exclude-paths`, tidak. Sebelum implementasi, commit docs bertipe `docs:` masih bisa masuk changelog karena section `docs` saat ini visible.

### Apakah `chore` sample-app aman hari ini?

Belum tentu. `chore` saat ini masuk changelog. Yang membuat aman adalah exclude path, bukan tipe commit.

### Mengapa sample-app di-assemble debug, bukan release?

Karena sample-app belum dikonfigurasi signing release. Tujuan job ini adalah memastikan contoh masih compile bersama library.

### Apakah perubahan CI ini perlu rilis library?

Tidak perlu, selama tidak ada perubahan di `serial-port` atau file yang masuk AAR. Setelah exclude-paths aktif, commit CI/docs tidak menaikkan versi. Jika implementasi digabung dengan perubahan library, barulah versi naik.

### Bagaimana jika satu PR mengubah README dan library?

Commit yang menyentuh file library tetap dihitung. Exclude hanya membuang commit yang **seluruh** filenya berada di path yang dikecualikan.

---

## 17. Di Luar Scope

Jangan dikerjakan di PR yang sama kecuali diminta terpisah:

1. `consumer-rules.pro` / R8
2. keystore sample-app
3. unit test library
4. instrumented test serial port
5. menyamakan `VERSION_NAME` di `gradle.properties` dengan manifest, kecuali ditemukan saat verifikasi rilis
6. pin digest semua GitHub Action
7. composite action untuk setup Android SDK
8. memindah sample-app ke repo lain

---

## Lampiran A — Peta keputusan cepat

```
File berubah?
│
├─ serial-port/** ──────────────► CI library + CI sample-app + boleh rilis
├─ Gradle / wrapper / settings ─► CI library + CI sample-app + boleh rilis
├─ jitpack.yml / ci.yml ────────► CI library + boleh rilis jika conventional
├─ sample-app/** ───────────────► CI sample-app saja, tidak rilis
├─ docs/** ─────────────────────► tidak assemble, tidak rilis
├─ README.md / LICENSE ─────────► tidak assemble, target tidak rilis
└─ release-please files ────────► ditangani alur rilis, bukan CI library
```

## Lampiran B — File yang akan disentuh saat implementasi

| File | Tindakan |
|------|----------|
| `.github/workflows/ci.yml` | Tulis ulang menjadi jobs `changes`, `library`, `sample-app`, `ci-ok` |
| `release-please-config.json` | Pindah ke format `packages` + `exclude-paths` |
| `README.md` | Opsional: jelaskan perilaku CI/rilis baru |
| `docs/plan/PLAN_CI_CD_PATH_FILTER.md` | Update status dan hasil setelah implementasi |
| `.github/workflows/release-please.yml` | Tidak diubah |
| `jitpack.yml` | Tidak diubah |
| `.release-please-manifest.json` | Tidak diubah pada implementasi awal |

## Lampiran C — Kriteria selesai

Pekerjaan dianggap selesai jika:

1. PR sample-app-only tidak merakit library, tetapi `ci-ok` hijau.
2. PR library tetap merakit library dan sample-app.
3. Merge sample-app-only ke `master` tidak membuka Release PR.
4. Merge perubahan library tetap membuka Release PR.
5. JitPack tetap publish hanya `:serial-port`.
6. Hasil verifikasi dicatat di plan ini.

---

## Hasil Implementasi

Implementasi dikerjakan di branch `chore/ci-path-filter`. Perubahan belum di-commit dan belum di-push, sesuai permintaan pengerjaan di branch terpisah.

### File yang diubah

| File | Perubahan |
|------|-----------|
| `.github/workflows/ci.yml` | Diganti menjadi job `changes`, `library`, `sample-app`, dan `ci-ok` |
| `release-please-config.json` | Dipindah ke format `packages` + `exclude-paths` |
| `.github/workflows/release-please.yml` | `release-type: simple` dihapus agar config/manifest benar-benar dibaca |
| `README.md` | Ditambah catatan singkat perilaku CI dan rilis |
| `docs/plan/PLAN_CI_CD_PATH_FILTER.md` | Status dan hasil implementasi |
| `jitpack.yml` | Tidak diubah |
| `.release-please-manifest.json` | Tidak diubah, tetap `{ ".": "0.2.17" }` |

### Penyesuaian dari plan

**Penyesuaian 1 — `release-please.yml` harus diubah.**  
Plan awal menulis workflow rilis tidak diubah. Saat implementasi ditemukan bahwa action `googleapis/release-please-action@v4` **mengabaikan** `release-please-config.json` jika input `release-type` diisi. Source action:

```ts
if (inputs.releaseType) {
  return Manifest.fromConfig(...)
}
return Manifest.fromManifest(..., inputs.configFile, inputs.manifestFile, ...)
```

Workflow lama selalu mengirim `release-type: simple`, sehingga `extra-files` dan config lain tidak pernah dipakai. Itu juga menjelaskan mengapa `gradle.properties` masih `VERSION_NAME=0.2.1` sementara manifest sudah `0.2.17`. Input itu dihapus, dan workflow sekarang menunjuk config + manifest secara eksplisit.

**Penyesuaian 2 — paths-filter butuh permission dan history.**  
Job `changes` menambah:

- `permissions.pull-requests: read` karena deteksi PR memakai GitHub API
- `fetch-depth: 2` agar push ke `master` bisa membandingkan commit sebelumnya
- `base: ${{ github.ref }}` agar push `master` dibanding commit sebelumnya di branch yang sama

**Penyesuaian 3 — `README.md` dan `LICENSE` belum ter-exclude.**  
`exclude-paths` tetap mencantumkan keduanya sesuai target plan. Source release-please saat ini hanya menganggap path relevan jika file diawali `path/`:

```ts
return path === ROOT_PROJECT_PATH || file.indexOf(`${path}/`) === 0;
```

Akibatnya:

- `sample-app` mengecualikan `sample-app/...` ✅
- `docs` mengecualikan `docs/...` ✅
- `README.md` **tidak** mengecualikan file `README.md` ❌
- `LICENSE` **tidak** mengecualikan file `LICENSE` ❌

Fallback: commit yang hanya mengubah README atau LICENSE jangan memakai `feat`/`fix`. Entri itu dibiarkan di config agar otomatis aktif jika release-please nanti mendukung exact file match.

**Penyesuaian 4 — required check belum perlu diubah.**  
API publik GitHub menunjukkan `master` protected, tetapi required status checks tidak aktif. Nama check lama `build` tidak menahan merge saat ini. Jika protection nanti dinyalakan, wajibkan `ci-ok`.

### Baseline yang sudah dicek

- CI `master` terakhir hijau: merge PR #43, commit `2ed9eaa`
- Manifest library: `0.2.17`
- `./gradlew :serial-port:assembleRelease` sukses
- `./gradlew :sample-app:assembleDebug` sukses
- YAML workflow valid
- `release-please-config.json` valid
- Tidak ada perubahan kode library atau sample-app

### Yang belum bisa diverifikasi lokal

Skenario GitHub Actions dan release-please membutuhkan PR/push:

- skip/jalan job `library` dan `sample-app` sesuai path
- `ci-ok` hijau saat job build di-skip
- merge sample-app-only tidak membuka Release PR
- merge perubahan library tetap membuka Release PR

Setelah branch ini di-push dan PR dibuka, checklist 13.2, 13.3, dan 13.5 perlu dijalankan di GitHub.
