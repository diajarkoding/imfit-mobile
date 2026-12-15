# PRD Ringkas: Integrasi Media, Diagram Otot, dan Lokalisasi Bahasa Indonesia (wger)

> **Catatan Arsitektur Penting:** Draf masukan awal mengasumsikan stack Flutter karena belum ada akses ke repositori. Berdasarkan audit kode aktual pada branch `hybrid`, klien mobile **IMFIT** dibangun dengan **Android Native (Kotlin + Jetpack Compose)** — `minSdk 24`, `compileSdk 37`, Hilt, Room (`version = 11`), Supabase Kotlin BOM `3.0.3`, dan Coil 3 (`coil-compose` + `coil-svg` sudah terpasang). Seluruh kebutuhan di dokumen ini menyesuaikan arsitektur Android Kotlin/Compose tersebut.

| Field | Nilai |
| --- | --- |
| Dokumen | PRD — Integrasi Media & Lokalisasi Katalog Latihan |
| Versi | v1.0-draft |
| Tanggal | 2026-12-15 |
| Target Branch | `imfit-mobile` (`hybrid`), `imfit-supabase` (`hybrid`) |
| Status | Draft untuk review sebelum implementasi |

---

## 1. Latar Belakang & Masalah

Katalog latihan pada `public.exercises` di `imfit-supabase` (161 entri lintas 8 `muscle_categories`) saat ini masih menggunakan nama dan deskripsi berbahasa Inggris, dengan `image_url` dan `video_url` seluruhnya `NULL`. Pengguna pemula di Indonesia kesulitan memahami posisi tubuh yang aman hanya dari kalimat singkat bahasa Inggris.

Mengambil aset dan teks dari proyek sumber terbuka **wger Workout Manager** memecahkan masalah ini secara gratis, tetapi membawa tiga risiko nyata jika langsung ditempel:
1. **Risiko Lisensi:** Kode sumber wger berlisensi `AGPL-3.0`, sementara data latihan dan diagram otot SVG umumnya `CC BY-SA 4.0` (berbeda per entri). Mengedit file SVG atau mencampur kode wger memicu kewajiban lisensi turunan.
2. **Cakupan Media Tidak Merata:** Mayoritas latihan di wger tidak memiliki video, hanya diagram otot SVG dan foto komunitas yang kualitas serta *model release*-nya beragam.
3. **Batas Kuota Supabase Free Tier:** Menaruh file video atau animasi di Supabase Storage akan menghabiskan batas egress bulanan (5 GB uncached) dalam hitungan hari pada 100 pengguna aktif harian.

---

## 2. Tujuan & Metrik Keberhasilan

| Tujuan | Metrik Target |
| --- | --- |
| Semua latihan punya panduan visual yang jelas | 100% baris aktif di `public.exercises` punya minimal 1 entri `ref_exercise_media` dengan status eksplisit (0 layar kosong/crash). |
| Katalog mudah dipahami pengguna Indonesia | 100% teks latihan aktif berstatus `review_status = 'approved'` di `ref_exercise_translations` (`locale = 'id'`) dan patuh pada glosarium baku. |
| Kepatuhan lisensi penuh | 0 temuan kontaminasi `AGPL-3.0`; SHA-256 seluruh file `.svg` wger 100% identik dengan berkas asli; atribusi `CC BY-SA 4.0` tampil di aplikasi. |
| Hemat kuota backend & ringan di perangkat | Egress media Supabase = **0 GB/bulan** (100% media di-bundel dalam APK/AAB); ukuran rilis AAB tetap di bawah **50 MB** (batas Play Store 200 MB). |
| Siap offline | Katalog, diagram otot, animasi bundel, dan instruksi Bahasa Indonesia tetap berjalan saat perangkat tidak terhubung ke internet. |

---

## 3. Ruang Lingkup

### In-Scope
1. Penambahan tabel referensi di `imfit-supabase` (`ref_muscles`, `ref_exercise_muscles`, `ref_exercise_translations`, `ref_exercise_media`) yang terhubung ke `public.exercises(id)`.
2. Kurasi media offline (build-time) mengikuti tangga prioritas 4 level dan bundel aset di `app/src/main/assets/` pada `imfit-mobile`.
3. Implementasi komponen render diagram otot SVG di Jetpack Compose memakai `Coil 3` (`coil-svg`) + pewarnaan dinamis saat runtime (`ColorFilter.tint`), tanpa mengedit berkas SVG sumber.
4. Lokalisasi nama, ringkasan, langkah instruksi bernomor, dan catatan keamanan ke Bahasa Indonesia.
5. Layar **Lisensi & Kredit** (termasuk tautan ke salinan dataset terjemahan `CC BY-SA 4.0`) serta kredit ringkas pada detail latihan.
6. Dukungan fallback lokal offline (Room + snapshot JSON `assets/data/exercises_fallback_id.json`).

### Out-of-Scope
- Pemanggilan REST API publik `wger.de` langsung dari aplikasi Android saat runtime.
- Penyalinan kode Python, JS, Dart (`wger-project/flutter`), Docker, atau skema SQL dari repositori wger.
- Modifikasi skema tabel tracking eksisting (`workout_logs`, `exercise_logs`, `workout_sets`, `template_exercises`, `active_sessions`).
- Streaming video dari Supabase Storage atau CDN berbayar.
- Pelatih AI, pembuat video kustom di aplikasi, atau terjemahan bahasa lain selain `id` (dan teks dasar `en` yang sudah ada).

---

## 4. Kebutuhan Fungsional

| ID | Kebutuhan | Detail Perilaku |
| --- | --- | --- |
| **FR-01** | **Tangga Prioritas Media Deterministik** | Sistem memilih media tampilan latihan berdasarkan `priority_rank` terkecil (`1..4`): **(1)** Video loop 4–6 detik tanpa audio (<250 KB) / Animated WebP; **(2)** Animasi vektor `.lottie` (`lottie-compose`, `Lottie Simple License`); **(3)** Komposisi diagram otot SVG wger; **(4)** Fallback eksplisit `fallback_text_only` + ikon kategori `CC0 1.0`. Media tidak boleh `NULL` tanpa status. |
| **FR-02** | **Diagram Otot Runtime Tinting** | File SVG tubuh (`front`/`back`) dan overlay otot wger disimpan utuh di `assets/third_party/wger_cc_by_sa/muscles/`. Compose menumpuk layer di dalam `Box` dan mewarnai otot primer & sekunder memakai `ColorFilter.tint(..., BlendMode.SrcIn)` mengikuti tema Light/Dark. |
| **FR-03** | **Lokalisasi Katalog Bahasa Indonesia** | Teks latihan (nama, ringkasan, langkah instruksi berurutan, catatan keamanan) dimuat dari `ref_exercise_translations` (`locale = 'id'`, `review_status = 'approved'`). Penamaan otot dan alat wajib mengikuti glosarium tetap; teks sisa bahasa Jerman atau terjemahan kaku ditolak sebelum seed. |
| **FR-04** | **Mode Offline & Kompatibilitas Versi Lama** | Saat offline atau tabel lokal belum ter-sync, aplikasi membaca cache Room dan fallback `assets/data/exercises_fallback_id.json`. Jika server mengirim `asset_path` yang tidak ada di APK versi lama, aplikasi turun ke `fallback_text_only` tanpa crash. |
| **FR-05** | **Atribusi & Layar Lisensi/Kredit** | Layar **Profil/Pengaturan → Lisensi & Kredit** menampilkan format TASL (Title, Author, Source, License `CC BY-SA 4.0` + indikasi perubahan *"diterjemahkan ke Bahasa Indonesia"*), plus tautan ke arsip dataset terjemahan `CC BY-SA 4.0`. Layar detail latihan menampilkan kredit ringkas per aset. |
| **FR-06** | **Kompatibilitas Mundur Katalog & Tracking** | `get_exercise_catalog_page` dan query `exercises` tetap mengembalikan seluruh field lama sehingga klien `hybrid` yang ada tidak rusak. Penambahan kolom baru bersifat aditif dan nullable di JSON DTO. |
| **FR-07** | **Kepatuhan Google Play Store** | Disclaimer medis/kebugaran non-medis muncul saat onboarding dan di menu Tentang/Lisensi. Arsip bukti hak cipta (Asset Register + snapshot URL/Wayback) disiapkan untuk proses review *Content Rights* dan deklarasi *Activity and Fitness* di Play Console. |

---

## 5. Kebutuhan Non-Fungsional

1. **Performa UI:** Animasi Lottie/WebP dibungkus agar tidak memicu rekomposisi berulang pada input set/repetisi saat latihan aktif. Dua SVG siluet dasar (`base_front`, `base_back`) di-precache melalui `ImageLoader` Coil saat inisialisasi pustaka latihan.
2. **Ukuran Bundel:** Total penambahan aset (SVG ~0,4 MB + hingga ~100 animasi `.lottie` atau WebP ~4–15 MB + JSON fallback ~0,3 MB) menjaga ukuran AAB rilis di kisaran **30–41 MB**, jauh di bawah batas 200 MB Google Play.
3. **Efisiensi Backend:** Seluruh media disajikan dari aset APK lokal; egress Supabase hanya untuk sinkronisasi metadata JSON (~30 MB/bulan untuk 100 DAU, <1% kuota Free Tier 5 GB).
4. **Kepatuhan Lisensi & Kebersihan Kode:**
   - Pemindaian kode sumber dengan `rg -i "AGPL|Affero|wger-project/flutter|django\.db|from wger"` wajib menghasilkan 0 temuan.
   - Seluruh dependensi Gradle baru (seperti `lottie-compose`) wajib berlisensi permisif (`Apache-2.0` / `MIT`, bukan `GPL`/`AGPL`).
   - Tidak ada `service_role` key atau pemanggilan runtime ke `wger.de` di dalam kode Android.

---

## 6. Kriteria Penerimaan (Acceptance Criteria) & Gerbang Rilis

Rilis hanya disetujui jika seluruh poin berikut terverifikasi:
- [ ] **AC-01 (Data & Fallback):** Setiap latihan aktif di `public.exercises` terhubung ke minimal 1 baris `ref_exercise_media`; tidak ada tampilan gambar rusak saat membuka 161 latihan maupun saat `asset_path` tidak ditemukan.
- [ ] **AC-02 (Akurasi SVG & Tema):** Uji visual pada minimal 10 latihan (anterior, posterior, dan kombinasi depan-belakang) memastikan otot primer & sekunder tersorot tepat di mode terang dan gelap, dan hash SHA-256 setiap file `.svg` identik 100% dengan file asli wger.
- [ ] **AC-03 (Kualitas Bahasa ID):** 100% entri di `ref_exercise_translations` berstatus `approved`, lolos skrip cek anti-kata-Jerman dan glosarium, serta instruksi keselamatan terbaca jelas tanpa ambiguitas gerak.
- [ ] **AC-04 (Atribusi Legal):** Layar Lisensi & Kredit serta detail latihan memuat atribusi `CC BY-SA 4.0` lengkap beserta keterangan adaptasi terjemahan dan tautan dataset terbuka.
- [ ] **AC-05 (Regresi & Offline):** Alur Login, Register, Buat Template, Catat Latihan Aktif, Riwayat, dan Sync berjalan normal; dalam *Airplane Mode*, katalog, diagram otot, dan instruksi ID tetap tampil penuh.
- [ ] **AC-06 (Build & Audit):** `assembleProductionRelease` / `bundleProductionRelease` sukses dengan ukuran AAB < 50 MB, dan audit `AGPL` serta `pubspec`/Gradle license check bersih.
