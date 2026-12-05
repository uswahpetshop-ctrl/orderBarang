# Order Barang Pet Shop (Android)

Aplikasi Android untuk membuat pesanan stok barang cabang ke admin pusat.

## Spesifikasi
- Offline untuk membuka katalog, menyusun pesanan, menyimpan riwayat, dan membuat PDF.
- Identitas cabang dimasukkan manual saat pertama kali aplikasi dibuka.
- Satu pesanan dapat memuat barang dari semua kategori.
- Tidak ada harga atau total rupiah.
- Pesanan dikonfirmasi lalu langsung disimpan di database lokal perangkat.
- Hasil pesanan dapat dibagikan sebagai teks atau PDF melalui menu berbagi Android (pilih WhatsApp).
- Pencarian berdasarkan nama atau kode barang.
- Validasi kuantitas harus bilangan bulat positif.

## Status katalog
Katalog saat ini berisi 771 baris dari enam file Excel yang tersedia:
- Pasir: 69
- Karungan (kategori sumber tertulis `Karung`): 138
- Kaleng: 128
- Freshpack: 169
- Pouch: 166
- Creamy: 101

Enam kategori berikut sudah disediakan di aplikasi tetapi data produknya belum dimasukkan: Aksesoris, Shampoo, Susu, Obat/Vitamin, Burung, dan Ikan. Karena itu, build ini adalah prototipe uji alur, belum APK final dengan katalog lengkap. Nilai satuan, satuan alternatif, rasio, dan jenis barang disimpan di CSV; tidak ada konversi kuantitas otomatis.

## Build APK lewat GitHub Actions
1. Buat repository GitHub baru, lalu unggah seluruh ISI folder `OrderBarangPetShop` ke root repository (termasuk folder tersembunyi `.github`).
2. Pastikan workflow `.github/workflows/build-apk.yml` ikut terunggah.
3. Jalankan workflow **Build Order Barang Pet Shop APK** dari tab Actions.
4. Unduh artifact `OrderBarangPetShop-debug-APK` setelah build berhasil.

Build memakai JDK 17, Gradle 8.9, Android SDK 35, dan menghasilkan APK debug.
