# PDroidF

**PDroidF** adalah aplikasi editor dan pembaca dokumen PDF untuk Android dengan desain **Material You (Monet)** (mendukung mode **Terang**, **Gelap**, dan **Sistem**).

- **Developer:** Goldfimger
- **GitHub:** [@goldfimger](https://github.com/goldfimger)
- **Package ID:** `com.aistudio.pdroidf.kxmpzq`
- **Minimum SDK:** Android 7.0 (API 24) · **Target SDK:** API 36

---

## Fitur Utama

### 1. Tab Dokumen (File Explorer)
- Menjelajahi folder dan dokumen dari penyimpanan **Internal**, **Eksternal / SD**, ruang kerja **PDroidF**, serta folder **Ekspor** melalui Storage Access Framework (SAF).
- Menampilkan berkas secara terfilter khusus untuk **PDF**, **Word** (`.docx`, `.doc`, `.odt`), dan **Docs** (`.txt`, `.rtf`).
- Pencarian nama berkas dan tombol cepat **Pindai** kamera di bilah atas.
- Tekan lama (*long press*) pada berkas untuk membuka menu **Hapus**, **Rename**, **Info**, pratinjau, konversi ke PDF, atau proteksi kata sandi.
- Mengetuk berkas langsung membuka **Mode Preview**.

### 2. Mode Preview & Mode Baca
- Tampilan gulir vertikal (*continuous scroll*) untuk seluruh halaman dokumen PDF, maupun pratinjau dokumen Word & Docs.
- Tombol **Mode Baca** langsung di bilah atas **Mode Preview** serta dukungan **Mode Fullscreen** (layar penuh).
- Kontrol zoom melalui **gestur cubit (*pinch-to-zoom*)**, ketuk ganda, dan **bilah zoom interaktif** (slider serta tombol `+` / `-`) yang tersedia di mode biasa, mode baca, dan fullscreen.
- Pencarian kata atau kalimat di dalam dokumen dengan navigasi hasil antar halaman.

### 3. Editor PDF Terpadu
- **Edit Teks & Sunting Halaman:** Menambahkan teks baru atau menimpa teks lama dengan pilihan ukuran huruf, warna, dan latar belakang penutup.
- **Tambah Gambar:** Memilih gambar melalui Android Photo Picker, mengatur ukuran lebar gambar, dan menempelkannya langsung di posisi yang diketuk pada halaman PDF.
- **Tanda Tangan Digital:** Menggambar tanda tangan langsung di kanvas, menyimpannya untuk digunakan kembali, dan membubuhkan tanda tangan beserta segel waktu & ringkasan SHA-256 ke PDF.
- **OCR Halaman:** Mengenali teks dari halaman PDF atau gambar secara *offline* menggunakan Google ML Kit.
- **Keamanan Kata Sandi:** Mengunci (enkripsi) dan membuka kunci dokumen PDF dengan kata sandi.

### 4. Tab Alat (Pindai & Konversi)
- **Pindai Dokumen (Kamera):** Mengambil foto dokumen multi-halaman dengan CameraX lalu mengekspornya langsung menjadi PDF.
- **OCR Gambar & PDF:** Ekstrak teks dari foto atau halaman PDF menjadi teks yang dapat disalin atau disimpan sebagai PDF baru.
- **Konversi & Ekspor Format:**
  - Konversi **PDF → Word (`.docx`)** dan **Docs (`.txt`)**
  - Konversi **Word / Docs / Gambar → PDF**
  - Ekspor halaman PDF ke gambar **PNG** / **JPG**
  - Ekspor salinan **PDF** standar

### 5. Tab Tentang & Pengaturan
- Pilihan tema **Sistem**, **Terang**, dan **Gelap** serta sakelar **Warna Dinamis Monet** (Android 12+).
- Pengaturan tingkat zoom bawaan dan preferensi mode baca.
- Informasi aplikasi, developer **Goldfimger**, dan tombol menuju GitHub `@goldfimger`.

---

## Teknologi

- **Bahasa & UI:** Kotlin, Jetpack Compose, Material Design 3 (`androidx.compose.material3`)
- **PDF Engine:** `PdfBox-Android` (`com.tom-roush:pdfbox-android`) & Android `PdfRenderer`
- **Kamera & OCR:** CameraX (`androidx.camera:*`) & ML Kit Text Recognition (`com.google.mlkit:text-recognition`)
- **Navigasi & Preferensi:** Navigation Compose (`kotlinx.serialization`), Jetpack DataStore, Coil

---

## Build & Kompilasi

### Build di GitHub (GitHub Actions)
Repositori ini sudah dilengkapi alur kerja CI di `.github/workflows/android-build.yml` yang berjalan otomatis saat `push` ke branch `main`/`master` atau dijalankan manual melalui tab **Actions → Build PDroidF Android APK**:
1. Menggunakan **JDK 21** (Temurin) dan **Gradle 9.3.1**.
2. Menyiapkan `debug.keystore` dari `debug.keystore.base64` dan `.env` dari `.env.example`.
3. Menjalankan `./gradlew assembleDebug` lalu memverifikasi integritas serta tanda tangan APK (`unzip -t` & `apksigner verify`).
4. Mengunggah hasil ke halaman **Releases (`latest-debug`)** sebagai **`PDroidF-debug.apk`** (dapat langsung diinstal di Android tanpa ekstrak ZIP) dan **`PDroidF-debug-apk.zip`** (format PKZIP standar yang kompatibel dengan semua file manager Android), serta menyimpannya ke artifact **`PDroidF-debug-apk`**.

### Build Lokal
```bash
chmod +x gradlew
./gradlew assembleDebug
```
*(Untuk signing debug lokal tanpa `debug.keystore`, decode `debug.keystore.base64` terlebih dahulu atau biarkan skrip CI membuatnya otomatis.)*

---

## Izin Aplikasi

- `android.permission.CAMERA` — hanya digunakan saat fitur pindai dokumen kamera dibuka.
- Akses berkas & gambar menggunakan **Storage Access Framework (SAF)** dan **Android Photo Picker** tanpa memerlukan izin penyimpanan luas.
