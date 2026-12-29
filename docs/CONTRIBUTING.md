# Contributing

Dokumen ini adalah standar resmi untuk kontribusi ke `serial-port-lib`.

Repository ini dibuat untuk membangun library `:serial-port`, dan hanya modul itu yang di-publish ke JitPack. Modul `:sample-app` adalah contoh pemakaian di repository ini.

**Versi dan `CHANGELOG.md` hanya mencatat perubahan yang memengaruhi library**, baik kode di `serial-port/` maupun pendukung build-nya. Pengguna library tidak perlu tahu perubahan lain.

## Alur singkat

1. Buat branch dari `master`.
2. Kerjakan satu tujuan per branch dan per Pull Request.
3. Pakai conventional commit.
4. Buka Pull Request ke `master`.
5. Tunggu CI hijau.
6. Merge Pull Request jika review dan CI sudah sesuai.

Jangan bump versi library secara manual. Jangan membuat tag rilis sendiri.

## Branch

Pakai prefix sesuai jenis pekerjaan:

| Prefix | Dipakai untuk | Contoh |
|--------|----------------|--------|
| `feat/` | fitur baru | `feat/check-serial-number` |
| `fix/` | perbaikan bug | `fix/readme-link` |
| `docs/` | dokumentasi saja | `docs/contributing-guide` |
| `chore/` | perawatan repo, CI, tooling | `chore/ci-path-filter` |
| `refactor/` | ubah struktur tanpa ubah perilaku | `refactor/serial-port-module` |

Satu branch untuk satu tujuan. Jangan campur fitur library, perbaikan yang tidak terkait, dan perubahan sample-app jika bisa dipisah.

## Commit

Pakai [Conventional Commits](https://www.conventionalcommits.org/):

```text
<type>(optional-scope): <description>
```

Tipe yang dipakai di repo ini:

| Type | Arti | Contoh |
|------|------|--------|
| `feat` | fitur baru | `feat(serial-port): read device hardware serial number` |
| `fix` | perbaikan bug | `fix(serial-port): close fd when baudrate is invalid` |
| `docs` | dokumentasi | `docs: add contributing guide` |
| `build` | pendukung build yang memengaruhi library (Gradle, NDK, dependency, JitPack) | `build: upgrade ndk to 28` |
| `chore` | perawatan yang tidak memengaruhi library | `chore(ci): filter library builds` |
| `refactor` | ubah struktur tanpa ubah perilaku | `refactor(serial-port): move helper class` |
| `perf` | peningkatan performa | `perf(serial-port): reduce read allocations` |

Aturan tambahan:

- Tulis deskripsi dalam bahasa Inggris, huruf kecil di awal, tanpa titik di akhir.
- Scope boleh dipakai, misalnya `serial-port` atau `sample-app`, tetapi scope **tidak** menentukan rilis. Yang menentukan rilis adalah tipe commit dan path file yang berubah.
- Satu commit untuk satu perubahan yang utuh.
- Jangan commit file lokal seperti catatan eksplorasi, keystore, atau hasil build.

### Breaking change

Jika perubahan merusak kompatibilitas API atau perilaku yang sudah dipakai konsumen, tandai dengan `!` atau footer `BREAKING CHANGE`:

```text
feat(serial-port)!: rename SerialModuleAccess API

BREAKING CHANGE: getListPort() now returns non-null port names only
```

## Pull Request

Setiap perubahan masuk `master` melalui Pull Request.

Standar PR:

- Base branch: `master`
- Satu PR untuk satu tujuan
- Judul PR mengikuti conventional commit. Jika PR memengaruhi library, judulnya harus menjelaskan perubahan library, karena bisa masuk `CHANGELOG.md`
- Deskripsi menjelaskan apa yang berubah, kenapa, dan bagaimana diuji
- CI wajib hijau sebelum merge
- Jangan merge PR yang masih draft atau CI-nya gagal

Contoh deskripsi:

```markdown
## Summary
- Add hardware serial number API to the library.

## Test plan
- [ ] `./gradlew :serial-port:assembleRelease`
- [ ] `./gradlew :sample-app:assembleDebug`
- [ ] Verify on device if the change affects runtime behavior
```

PR dokumentasi atau sample-app tetap boleh dibuka dan di-merge tanpa menunggu rilis library.

## CI

Workflow CI selalu start pada Pull Request. Job yang tidak relevan akan di-skip, lalu `ci-ok` menjadi gerbang hasil akhir.

| Perubahan | `library` | `sample-app` | `ci-ok` |
|-----------|-----------|--------------|---------|
| hanya `docs/**` | skip | skip | hijau jika skip sukses |
| hanya `sample-app/**` | skip | jalan | hijau jika sample-app lulus |
| `serial-port/**` | jalan | jalan | hijau jika kedua build lulus |
| Gradle, wrapper, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties` | jalan | jalan | hijau jika kedua build lulus |
| `jitpack.yml` atau `.github/workflows/ci.yml` | jalan | skip, kecuali ada perubahan lain | hijau jika job yang jalan lulus |

Build yang dijalankan:

- library: `./gradlew :serial-port:assembleRelease`
- library unit test: `./gradlew :serial-port:testDebugUnitTest`
- sample-app: `./gradlew :sample-app:assembleDebug`

### Cek tipe PR

Workflow `PR type check` menggagalkan PR yang mengubah `README.md` atau `LICENSE` tanpa menyentuh library, jika judul PR atau commit terkait bukan `docs` atau `chore`. File di `docs/`, `sample-app/`, dan `.github/` yang ikut berubah tidak membuatnya lolos.

## Versi library

Versi library memakai pola:

```text
MAJOR.MINOR.PATCH
```

Versi yang berlaku ada di [`.release-please-manifest.json`](../.release-please-manifest.json).  
Nilai `VERSION_NAME` di [`gradle.properties`](../gradle.properties) ikut diperbarui oleh Release PR.

| Digit | Nama | Naik jika rilis berikutnya berisi |
|------|------|-----------------------------------|
| 1 | MAJOR | breaking change, misalnya `feat!:` atau footer `BREAKING CHANGE` |
| 2 | MINOR | minimal satu commit `feat`, tanpa breaking change |
| 3 | PATCH | `fix`, `perf`, `refactor`, atau `build`, tanpa `feat` dan tanpa breaking change |

Commit yang hanya mengubah folder yang dikecualikan tidak dihitung. Jika satu rilis berisi beberapa jenis commit, yang dipakai adalah bump terbesar:

- ada breaking change pada versi `0.x` → MINOR
- ada breaking change pada versi `1.0.0` atau lebih baru → MAJOR
- tidak ada breaking change, tetapi ada `feat` → MINOR
- tidak ada keduanya, tetapi ada `fix`, `perf`, `refactor`, atau `build` → PATCH
- hanya `docs` atau `chore` → tidak ada rilis

Contoh jika versi sekarang `0.3.0`:

| Isi rilis | Versi berikutnya |
|-----------|------------------|
| ada `fix` / `perf` / `refactor` / `build` | `0.3.1` |
| ada `feat` | `0.4.0` |
| ada breaking change | `0.4.0` |
| hanya `docs` / `chore` | tidak ada rilis |

Karena versi masih `0.x`, library ini belum dianggap API stabil. Breaking change menaikkan MINOR, bukan MAJOR ke `1.0.0`.

## Kapan angka versi berubah

**Ya. Angka versi baru berubah saat Release PR di-merge.**

Urutannya:

1. Contributor merge PR ke `master`.
2. release-please membaca commit yang belum dirilis.
3. release-please membuka atau memperbarui **satu** Release PR, biasanya berjudul `chore(master): release x.y.z`.
4. Versi library, `CHANGELOG.md`, dan tag Git baru dibuat **setelah Release PR itu di-merge**.
5. JitPack mem-publish AAR saat versi/tag itu diminta.

Artinya:

- Merge PR fitur ke `master` **tidak** langsung menaikkan versi JitPack.
- Beberapa fitur boleh masuk `master` dulu, lalu dirilis sekali.
- Jangan merge Release PR hanya untuk mencoba CI.
- Jangan ubah `.release-please-manifest.json`, `CHANGELOG.md`, atau tag rilis secara manual.

Release PR dikelola oleh maintainer. Contributor cukup memastikan tipe commit dan path PR-nya benar.

## Perubahan yang tidak menaikkan versi

Ada dua penyaring:

1. **Folder.** Commit yang semua filenya ada di `sample-app/`, `docs/`, atau `.github/` tidak dihitung, apa pun tipenya.
2. **Tipe.** Commit `docs` dan `chore` tidak memicu rilis, di folder mana pun, kecuali berisi breaking change.

Perubahan pendukung library di luar `serial-port/` (`gradle/`, file Gradle di root, `gradle.properties`, `jitpack.yml`) menaikkan versi jika tipenya `build`, `fix`, `feat`, `perf`, atau `refactor`.

Catatan:

- Pakai `build` jika hasil build library yang diterima pengguna berubah. Pakai `chore` jika tidak, misalnya menambah dependency di `gradle/libs.versions.toml` yang hanya dipakai sample-app.
- `README.md` dan `LICENSE` tidak boleh memicu rilis, jadi selalu pakai `docs` atau `chore`. Keduanya tidak bisa dikecualikan lewat `exclude-paths`, karena release-please hanya mencocokkan folder.
- Hal yang sama berlaku untuk file root lain yang tidak memengaruhi library: jangan pakai `build`, `fix`, atau `feat`.
- Scope commit tidak melindungi dari rilis. `fix(sample-app): ...` yang ternyata mengubah file library tetap dihitung.

## File yang menjadi acuan

| File | Peran |
|------|--------|
| [`docs/CONTRIBUTING.md`](CONTRIBUTING.md) | standar kontribusi, PR, dan versi |
| [`.release-please-manifest.json`](../.release-please-manifest.json) | versi library saat ini |
| [`release-please-config.json`](../release-please-config.json) | aturan release-please dan path yang dikecualikan |
| [`CHANGELOG.md`](../CHANGELOG.md) | catatan rilis |
| [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) | CI library dan sample-app |
| [`.github/workflows/release-please.yml`](../.github/workflows/release-please.yml) | pembuka/pembaruan Release PR |
| [`.github/workflows/pr-type.yml`](../.github/workflows/pr-type.yml) | cek tipe PR untuk `README.md` dan `LICENSE` |
| [`jitpack.yml`](../jitpack.yml) | publish `:serial-port` ke JitPack |

## Checklist sebelum membuka PR

- [ ] Branch dibuat dari `master` terbaru
- [ ] Perubahan hanya untuk satu tujuan
- [ ] Commit memakai conventional commit
- [ ] Tidak ada bump versi manual
- [ ] Library berubah: `./gradlew :serial-port:assembleRelease` sukses
- [ ] Library berubah: `./gradlew :serial-port:testDebugUnitTest` sukses
- [ ] Sample-app atau library berubah: `./gradlew :sample-app:assembleDebug` sukses
- [ ] PR menjelaskan cara uji
- [ ] Tidak ada file lokal atau secret yang ikut ter-commit
