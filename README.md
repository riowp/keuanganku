# KeuanganKu — Aplikasi Pencatatan Keuangan Rumah Tangga

Aplikasi Android (Kotlin + Jetpack Compose + Room) untuk pencatatan keuangan rumah tangga, **100% offline**, dengan export dashboard ke PDF.

## Fitur

1. **Pelaporan otomatis** — setiap tanggal 1, laporan PDF bulan sebelumnya dibuat otomatis (via WorkManager), tersimpan di `Download/KeuanganKu/`, dan muncul notifikasi.
2. **Pencatatan transaksi** — pemasukan & pengeluaran dengan kategori, tanggal, dan catatan. Bisa edit & hapus.
3. **Manajemen anggaran** — atur budget per kategori per bulan, progress bar realisasi, peringatan over budget.
4. **Manajemen utang piutang** — catat utang saya & piutang, pembayaran bertahap (cicilan), jatuh tempo, status lunas otomatis.
5. **Kategori yang dapat disesuaikan** — tambah/hapus kategori pemasukan & pengeluaran dengan pilihan warna. 15 kategori default sudah tersedia.
6. **Export PDF dashboard** — ringkasan pemasukan/pengeluaran/saldo, grafik batang per kategori, tabel status anggaran, daftar utang piutang, dan rincian transaksi. Tersimpan di folder **Download/KeuanganKu**.
7. **Dashboard keuangan** — saldo total sepanjang waktu, pemasukan/pengeluaran/sisa uang bulan ini, dan donut chart pengeluaran per kategori dengan warna kategori.
8. **Grafik analisis** (menu Analisis) — perbandingan dengan bulan lalu (▲▼ + persentase), persentase kategori (donut), tren 6 bulan (pemasukan vs pengeluaran), dan pengeluaran terbesar (top 5 kategori & transaksi).
9. **Scan Struk (OCR)** — foto struk lewat kamera atau pilih dari galeri; aplikasi membaca nominal total, tanggal, dan nama toko secara on-device (ML Kit, tetap offline setelah install), lalu mengisi form transaksi otomatis.
10. **Dark mode** — toggle 🌙/☀️ di header Dashboard, tersimpan permanen.

## Cara Build (GitHub Actions — tanpa Android Studio)

1. Buat repository baru di GitHub (private boleh).
2. Upload seluruh isi folder ini ke repository (branch `main`).
3. Buka tab **Actions** → workflow **Build APK** akan berjalan otomatis (atau klik **Run workflow**).
4. Setelah selesai (±5-8 menit), download artifact **KeuanganKu-debug-apk**.
5. Extract zip artifact → install `app-debug.apk` di HP (izinkan "install dari sumber tidak dikenal").

## Teknis

- minSdk 29 (Android 10+), targetSdk 34
- Jetpack Compose + Material 3, warna tema hijau #009540
- Room database (lokal, tidak butuh internet)
- PDF dibuat native dengan `android.graphics.pdf.PdfDocument` (tanpa library eksternal)
- WorkManager untuk pelaporan otomatis bulanan
