# PLAN ARCHITECTURAL EXERCISES REFACTOR

**IMFIT — Unifikasi input latihan, beban total, dan satu kontrak rutin/live tracking**

## 0. Metadata, status, dan batas revisi

| Atribut | Kontrak |
| --- | --- |
| Versi / tanggal | **1.6 / 2026-11-22** (v1.5 / 2026-11-08 + sinkronisasi status dan verifikasi lokal §18) |
| Status | **T01–T32, T34–T37 dan T39–T43 selesai; terbuka: T33, T38, T44–T49.** Backend v3 + kontrak rest aktual **DEPLOYED live** (T11 2026-11-06; T37 2026-11-08). Android: Room **v11**, codec v3, routine setup/edit/picker/detail (Phase 3), active session v3 Room-first dengan timer monotonic, Pause/Resume, Undo, rest aktual, metrik cardio dinamis, dan sync aggregate batch. **Writer sesi v3 tetap dimatikan** (`ActiveSessionV3Gate` off) sampai T48. Verifikasi lokal terbaru (Supabase lokal + emulator) di §18. |
| Prioritas | Konsistensi data dan logging cepat; bukan penambahan mode atau fitur analytics. |
| Ruang lingkup | Katalog → UI Detail → Setup Form → rutin → sesi aktif → penyimpanan lokal/remote → ringkasan, riwayat, dan progres. |
| Basis yang diperiksa | Sumber Android `app/src/main`, model domain, Room **v11**, schema `11.json`, 32 migrasi repository, backup/restore dan deployment Supabase live pada **2026-11-06** dan **2026-11-08** (§14, §17.13), bukti runtime emulator 2026-11-07 (§15), serta verifikasi lokal 2026-11-22 (§18). |
| Target versi | Payload sesi **v3** dan kontrak pengukuran **v3** sudah deployed pada backend; Room **v11** dan codec v3 aktif di data layer; writer sesi v3 Android di balik `ActiveSessionV3Gate` (default off, dinyalakan hanya di T48). |
| Otoritas | Server menentukan format katalog dan validasi; UI tidak memilih mode pencatatan. Snapshot mempertahankan makna data. |
| Gate | **Writer Android v3 tidak diaktifkan sampai T26–T38 selesai** (Room-first, finalisasi completed-only, aggregate upload terhubung; §17.9). Status pengujian v1.3 **tidak berlaku untuk v1.4**. Implementasi harus memenuhi acceptance §10 sebelum cutover. |

Revisi ini menggantikan keputusan lama yang mempertahankan enam mode, selector **Waktu saja / Jarak + waktu**, bodyweight reps-first, serta pemisahan input beban tambahan/bantuan untuk data baru. Laporan verifikasi Phase 5 untuk desain multimodality lama sudah dihapus dari repo (tersedia di riwayat Git, commit `d5386d4`/`5cc5457`); angka kelulusannya bukan bukti kontrak baru ini.

**Changelog:** v1.4 menyatukan Strength/bodyweight, memakai dynamic set rows pada setup/edit, menyimpan target/rest per baris, dan membatasi metrik cardio menurut profil/capability exercise. Default jumlah baris hanya diterapkan saat pertama ditambahkan; routine existing tidak direset. Revisi spesifikasi 2026-11-05 hanya dokumentasi. Implementasi/verifikasi terisolasi T01–T03 dicatat di §11; T04–T07 di §12; T08–T10 di §13; **T11 deployment live backend di §14**; **T12–T18 (Phase 2 Android data layer, Room v10, codec v3, adapter legacy) selesai dan terverifikasi pada 2026-11-07 di §15**. Writer Android v3 tetap belum diaktifkan; UI setup/active tetap v2 sampai Phase 3/4.

**Changelog v1.6 (2026-11-22):** sinkronisasi status dengan kode (T26–T43 sebagian besar selesai) dan penambahan §18 (verifikasi lokal penuh). Dokumen tidak terpakai di `docs/plans` dihapus: `PLAN_HOME_REFACTOR`, `PLAN_FLOW_ADD_ROUTINE_REFACTOR` (sudah terimplementasi; kode adalah sumber kebenaran), `PHASE5_VERIFICATION_REPORT` (desain lama) dan paket SQL Phase 1 (salinan `supabase/migrations` dan `supabase/tests`).

**Changelog v1.5 (2026-11-08):** dokumentasi saja. §17 menambahkan kontrak Active Session semi-offline: snapshot immutable, timer monotonic tanpa write per detik, Pause/Resume global, durasi set aktual, **rest aktual** (`rest_elapsed_ms`/`rest_end_reason`) terpisah dari target `rest_seconds`, recovery boot-aware, finalisasi atomik, dan sync satu aggregate per workout. Mengubah keputusan v1.4 "tidak ada rest hasil": yang tetap berlaku adalah rest **bukan input/measurement dan tidak mengubah target**; outcome aktual dicatat terpisah. Daftar task Phase 4–6 diganti (lihat TASKS).

**Penyempurnaan audit eksternal P-01–P-11:** aturan kategori/profil yang sudah konsisten dipertahankan; lifecycle baris, status completion, timer/recovery, picker, statistik dan sync diperjelas pada bagian terkait. Semua tambahan adalah kontrak target, bukan bukti implementasi. Estimasi routine yang memuat Strength masih memerlukan keputusan produk (§7.1); jangan menganggap angka heuristik existing sebagai durasi pasti.

**Penyelarasan mockup UI/UX:** enam frame existing pen.dev menjadi referensi visual target (§2.1). Pembaruan visual dan pemeriksaan lebar 360/412 dilaporkan user; identitas keenam node dibaca melalui MCP tanpa mutasi. Perubahan desain tidak berarti source Android, Room atau Supabase sudah memenuhi kontrak v1.4.

## 1. Keputusan arsitektur yang mengikat

| Dimensi | Keputusan target |
| --- | --- |
| Kategori Strength | **Strength** mencakup latihan alat dan bodyweight. Bodyweight adalah variasi gerakan, bukan kategori UI atau workflow pencatatan tersendiri. Metadata `CALISTHENICS` lama dipetakan ke Strength pada kontrak baru; snapshot historis tetap dibaca sesuai versi asal. |
| Setup/edit Strength | Setiap baris horizontal: **Set → Beban (kg) → Reps → Rest (s)**. Tiga field input tetap sejajar; satu field domain `weightKg`, input langsung user, 0 kg sah. |
| Setup/edit Cardio dan Isometric | Setiap baris horizontal: **Set → Durasi (HH:MM:SS) → Rest (s)**. Dua field input; tanpa beban/reps. |
| Jumlah set | **Dihitung dari jumlah baris**, bukan field numerik manual. Semua jenis mendukung tambah/hapus baris, penomoran ulang, dan nilai independen. |
| Active Session | Strength: **Set → Beban (kg) → Reps**. Cardio/Isometric: **Set → Durasi (HH:MM:SS)**. Metrik tambahan hanya jika didukung exercise, di bawah durasi dalam set yang sama. |
| Rest | Target **per baris routine**, default 60 detik, rentang 0..600. Active menampilkan rest read-only per set dari target snapshot; timer/recovery memakai sumber yang sama. Bukan input/measurement hasil. **v1.5:** durasi istirahat **aktual** (`rest_elapsed_ms`, `rest_end_reason`) dicatat terpisah saat rest berakhir; tidak pernah menimpa `rest_seconds` (§17.4). |
| Waktu & Pause (v1.5) | Timer memakai `SystemClock.elapsedRealtime()` (anchor + accumulated), tanpa write Room per detik. Pause global membekukan execution dan rest; durasi hasil/rest tidak memuat interval Pause (§17.2–17.3). |
| Sync (v1.5) | Tidak ada request backend saat tick/input/Pause/Resume/Complete. Satu workout = satu aggregate immutable setelah Finish (§17.6). |
| Mode pencatatan | Tidak ada selector/toggle/pengganti. Server menurunkan format dari kategori: Strength → `WEIGHT_REPS`; Cardio/Isometric → `DURATION`. `CONDITIONING` yang sudah ada tetap metadata deskriptif dengan format yang ditetapkan katalog, bukan pilihan user baru. |
| Profil cardio | `duration_only`, `distance_activity`, `equipment_metrics` adalah metadata internal kategori Cardio, bukan kategori utama atau pilihan mode baru. Seluruhnya memakai `DURATION`. |
| Metrik cardio | Field ditentukan `supportedMetrics` per exercise, bukan kategori Cardio saja. Supported tetap opsional; unsupported tidak dirender/tidak diisi. |
| Default baris baru | Strength/Isometric/cardio `duration_only`: 3; cardio `distance_activity`/`equipment_metrics`: 1. Berlaku saat pertama ditambahkan, tidak saat edit/recovery/perubahan metadata. |
| Target vs hasil | Routine menyimpan daftar target per set beserta rest; sesi menyimpan hasil per set yang dapat berbeda. Perubahan hasil tidak otomatis mengedit routine. |
| Kompatibilitas | Writer baru memakai dua format; reader/replay data lama tetap selama diperlukan. Tidak menghapus atau menafsir ulang data historis. |

### 1.1 Semantik satu field beban

- `weightKg` adalah angka beban yang ingin dicatat user, bukan hasil kalkulasi aplikasi. Dumbbell 20 kg → user mengisi **20**; tidak otomatis digandakan menjadi 40 kg.
- Pull-up dengan berat badan 70 kg dan plate 10 kg → user dapat mengisi **80** secara langsung. Tidak ada input komponen, penjumlahan otomatis, pengambilan berat badan profil, atau workflow bodyweight terpisah.
- Nilai **0 kg diperbolehkan**. Kosong tetap `null` pada draft, bukan nol otomatis; nilai harus tersedia sebelum set Strength selesai.
- Assisted tetap variasi Strength dengan satu angka beban yang dipilih user; tidak ada rumus wajib atau field bantuan baru. Rincian bantuan/additional weight historis tetap dipertahankan untuk pembacaan lama.
- Nilai yang tersimpan tidak berubah ketika berat badan profil berubah. Angka ini bukan estimasi biomekanik atau ukuran kerja mekanik.
- Volume hasil baru `Σ(weightKg × reps)` disebut **volume beban tercatat (kg·repetisi)**. Jangan menggabungkannya diam-diam dengan legacy external/additional volume yang memiliki konvensi berbeda.

## 2. Baseline repository dan perbedaan target

| Klaim yang diamati | Bukti repository | Status |
| --- | --- | --- |
| Domain masih memiliki enam enum `TrackingType`. | `app/src/main/java/com/diajarkoding/imfit/domain/model/TrackingType.kt:3-10` | Verified dari kode; bukan target v1.4. |
| `SetMeasurement.isCompleteEligible` membedakan enam validasi; `DISTANCE_DURATION` mewajibkan jarak. | `app/src/main/java/com/diajarkoding/imfit/domain/model/SetMeasurement.kt:3-18` | Verified dari kode. |
| Target belum menyimpan beban; memiliki reps, durasi, jarak, dan rest. | `app/src/main/java/com/diajarkoding/imfit/domain/model/ExerciseTarget.kt:3-20` | Verified dari kode. |
| `WorkoutSet` menggunakan `weight`, `additionalWeight`, `assistanceWeight`; pace membutuhkan waktu/jarak positif. | `app/src/main/java/com/diajarkoding/imfit/domain/model/WorkoutSet.kt:3-32` | Verified dari kode. |
| `TemplateExercise` memiliki `legacyRestSeconds` khusus replay immutable command lama. | `app/src/main/java/com/diajarkoding/imfit/domain/model/TemplateExercise.kt:3-26` | Verified dari kode. |
| Database lokal saat ini v9, bukan v7/v8. | `app/src/main/java/com/diajarkoding/imfit/data/local/database/IMFITDatabase.kt:26-38` | Verified dari kode. |
| Rest rutin merupakan metadata historis; RPC mempertahankan ownership, receipts, dan revision checks. | `supabase/migrations/20261102144339_routine_rest_runtime_contract.sql:1-68` | Verified dari SQL repository; deployment live tidak diperiksa. |
| Metadata modality terpisah dari tracking. | `app/src/main/java/com/diajarkoding/imfit/domain/model/ExerciseModality.kt:3-9` | Verified dari kode. |
| Android produksi memakai Room-first; start/mutasi/finish lokal, kemudian aggregate upload. | `app/src/production/java/com/diajarkoding/imfit/di/AppModule.kt:58`; `app/src/main/java/com/diajarkoding/imfit/data/repository/WorkoutRepositoryImpl.kt:147-173,248-368`; `app/src/main/java/com/diajarkoding/imfit/data/sync/SyncManager.kt:315-325` | Verified dari kode; tidak diganti menjadi remote-first. |
| Override rest lokal saat ini terpisah dari routine dan menerima 1..86399. | `app/src/main/java/com/diajarkoding/imfit/data/repository/WorkoutRepositoryImpl.kt:430-446` | Verified dari kode; target baru harus membaca rest routine, bukan mempertahankan override sesi sebagai sumber default. |
| `workout_sets.weight` dan `reps` lama NOT NULL dengan default 0; target durasi tidak cukup hanya menambah kolom baru. | `supabase/migrations/20260828130114_imfit_schema_baseline.sql:104-110` | Verified dari SQL repository; nullability perlu migrasi eksplisit. |
| Selector mode dan ekspansi beban merupakan state/callback, bukan label saja. | `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/EditWorkoutScreen.kt:240-320`; `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/EditWorkoutViewModel.kt:307-329`; `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/ActiveSetRow.kt:68-74,152-180` | Verified dari kode. |
| Enam referensi UI/UX existing | `imfit-ui-ux/IMFIT.pen`: `eR0yE`, `njlmZ`, `Q1BGbI`, `MdoRQ`, `Of1nW`, `TXyaw`; pemetaan lengkap §2.1. | Identitas/nama node Verified melalui MCP read-only; revisi visual serta pemeriksaan lebar 360/412 adalah laporan user, bukan verifikasi runtime Android. |
| Set completed existing dikunci untuk edit/hapus; belum ada undo completion pada ViewModel yang diperiksa. | `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/ActiveWorkoutViewModel.kt:282-365` | Verified dari kode; transisi koreksi completed di §4.2.1 masih direncanakan. |
| Timer menyimpan deadline monotonic, boot identity dan daftar set yang sudah memicu timer. | `app/src/main/java/com/diajarkoding/imfit/core/timer/RestTimerCoordinator.kt:23-55,129-136,190-217,251-278` | Verified dari kode; identitas timer existing masih dibentuk dari setNumber di `ActiveWorkoutViewModel.kt:349-352`. |
| Picker memakai exclusions, selected IDs, flow/result identity dan deduplikasi saat accept. | `app/src/main/java/com/diajarkoding/imfit/presentation/ui/exercise/ExerciseSelectionViewModel.kt:74-104,274-289`; `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/EditWorkoutViewModel.kt:345-363`; `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/RoutineFlowManager.kt:92-113` | Verified dari kode; §4.3 mengunci interpretasi membership vs penambahan. |
| Estimasi existing memakai durasi × set untuk tipe waktu dan 8 menit per exercise lainnya; tidak menjumlah rest. | `app/src/main/java/com/diajarkoding/imfit/presentation/ui/workout/WorkoutDetailViewModel.kt:196-205` | Verified dari kode; bukan formula final untuk array target v1.4. |
| Waktu aktif sesi mengurangi pause, tetapi durasi history existing memakai end−start. | `app/src/main/java/com/diajarkoding/imfit/domain/model/WorkoutSession.kt:44-53`; `app/src/main/java/com/diajarkoding/imfit/domain/model/WorkoutLog.kt:19-20` | Verified dari kode; dua konsep tidak boleh diberi arti yang sama (§7.1). |
| Finish lokal menyimpan hanya completed sets, memakai session ID sebagai workout ID, lalu menghapus active session dalam transaksi. | `app/src/main/java/com/diajarkoding/imfit/data/repository/WorkoutRepositoryImpl.kt:269-389` | Verified dari kode; target v3 harus mempertahankan stable set ID dan snapshot lengkap pada log yang dipersist. |
| Upload mengakui parent/children hanya setelah RPC sukses dan parent tidak berubah; kegagalan mempertahankan data lokal. | `app/src/main/java/com/diajarkoding/imfit/data/sync/SyncManager.kt:293-349`; `app/src/main/java/com/diajarkoding/imfit/data/sync/SyncWorker.kt:17-23` | Verified dari kode; bukan hasil uji offline v3. |
| Receipt server menggunakan workout ID dan menolak replay dengan payload berbeda. | `supabase/migrations/20261101000300_local_workout_legacy_provenance.sql:52-75` | Verified dari SQL repository; live DB tidak diperiksa. |

**Keselarasan desain terkini:** gunakan ulang keenam mockup existing pada §2.1, termasuk state inline; tidak menambah layar/workflow baru. Laporan user memperbarui bukti desain sebelumnya: Jumping Jacks pada `TXyaw` kini durasi saja, Bike memakai subset indikator, dan rest tampil read-only per set. Catatan lama bahwa Jumping Jacks masih menampilkan kelima metrik tidak lagi berlaku. Contoh jumlah set pada Edit adalah data tersimpan yang dipertahankan, bukan perintah mereset default.

Nama field, versi, batas baru, dan perubahan perilaku di §3–§10 adalah **kontrak target v1.4**. Subset database/backend T01–T10 diimplementasikan/diverifikasi terisolasi (§11–§13) dan deployed melalui T11 (§14); ini bukan bukti keseluruhan kontrak Android. Struktur skema aktual harus direkonsiliasi dengan server sebelum DDL; jangan menjalankan ulang migrasi yang sudah tercatat.

### 2.1 Referensi mockup pen.dev dan traceability UI → data

Sumber canvas: [IMFIT.pen](../../../imfit-ui-ux/IMFIT.pen), workspace `imfit-ui-ux`. Gunakan node ID untuk membuka frame existing melalui Pencil/pen.dev. Nama frame di bawah dibaca langsung dengan MCP; nilai contoh/nama seperti “3 dipilih” bukan konstanta perilaku aplikasi.

| Layar / node ID | Nama frame existing | Kontrak UI target dari revisi mockup | Sumber data → alur dan persistence |
| --- | --- | --- | --- |
| Home — `eR0yE` | REF 01 · Home · Happy state / Hybrid | Volume legacy tetap terpisah dari volume beban tercatat baru. | `WorkoutLog`/agregat completed beserta versi/quality → presentasi seri/label terpisah (§7.1). `recorded_load_volume` baru tidak digabung dengan external/additional volume legacy; status pending/synced tidak menggandakan workout ID. |
| Detail Routine — `njlmZ` | Routine · Detail / Light | Ringkasan target berbeda, misalnya `3 set · 12/10/8 reps`; gambar/nama mengikuti komponen existing. | Array canonical `template_exercises.set_targets` → urutan reps/durasi untuk ringkasan (§3). Bukan hasil active/history atau satu scalar yang meratakan seluruh target. |
| Setup — `Q1BGbI` | REF 02 · Setup Awal Rutinitas · Happy state | Target/rest independen; tiga field Strength atau dua field durasi/rest tetap horizontal per baris. | Draft keyed `row_id` → `SaveCommand` → `save_template_revision` → array target atomik (§4.1/§6.1). Jumlah set turunan dari baris; perubahan baris tidak menyebar. |
| Edit — `MdoRQ` | REF 03 · Edit Rutinitas · Happy state | Baris/nilai tersimpan dipertahankan, termasuk rest **0**. | Load canonical array atau ekspansi legacy → durable draft → commit revisi baru. Missing/null berbeda dari 0; tidak menjalankan ulang default 3/1 atau rest 60 pada edit/recovery (§4.1/§8.2). |
| Picker — `Of1nW` | REF 04 · Pilih Gerakan · Happy state / 3 dipilih | Anggota existing dibedakan dari pilihan baru dan tidak dapat diduplikasi. **Tanpa label/badge Strength, Cardio, Conditioning, Isometric, atau badge kategori sejenis**; status existing/terpilih tetap. | `memberIds` dari draft dan `selectedNewIds` → selection result → `acceptSelection` (§4.3). Tidak ada write routine saat memilih; CTA hanya menghitung penambahan baru. Metadata format/profil/capability tetap dibawa DTO/draft walaupun tidak dirender sebagai badge. |
| Active — `TXyaw` | REF 05 · Sesi Aktif · Happy state / v1.4 unified inputs | Unified inputs; Jumping Jacks hanya durasi, Bike hanya indikator supported; **rest read-only per set**. | Metadata snapshot → field hasil sesuai capability; `target_row_id` → target dalam `set_targets`/`extra_set_targets` → label rest dan timer. Hasil → `mutateActiveSession` → Room → finish/aggregate sync (§4.2/§6/§7.2). Tidak menulis rest ke measurement hasil. |

**Aturan lintas frame:**

- Layout pada lebar canvas **360 dan 412** serta state inline dilaporkan telah disiapkan/diperiksa user. Reuse struktur tersebut; jangan memperlakukan laporan desain sebagai hasil Compose/device test. Implementasi nanti tetap menguji nilai panjang/error inline pada kedua lebar tanpa memecah field Rest ke baris terpisah.
- Error field, save pending/gagal, existing/selected, dan error sesi/sync memakai slot state inline existing. State berasal dari draft/ViewModel/hasil operasi; jangan membuat screen, route, workflow, tabel atau kolom baru hanya untuk merepresentasikan state visual.
- Rest active adalah label konfigurasi, misalnya **Rest 90 s** atau **Rest 0 s**, bukan text field. Countdown dapat menampilkan sisa 60 s dari rest 90 s tanpa mengubah label/target 90. Reorder/delete memilih sumber lewat identitas target, bukan index; tidak ada write DB karena label dirender.
- Penghapusan badge di Picker hanya perubahan presentasi. Jangan menghapus `modality`, `trackingType`, `trackingProfile`, `supportedMetrics` atau data kategori otot dari katalog/DTO/cache/snapshot; metadata tersebut tetap menentukan form, default, validasi dan analytics. Pencarian/filter existing tidak didesain ulang oleh revisi ini.
- Angka/nilai dummy mockup bukan default global atau hasil pengukuran yang harus ditulis. Source canonical routine, snapshot sesi dan completed results tetap dibedakan sebagaimana kontrak PLAN.


## 3. Komponen: UI Detail Routine

**Detail Revisi**

Setiap exercise card di daftar routine **hanya** memuat gambar/ilustrasi bila tersedia sesuai perilaku sekarang, nama exercise, dan ringkasan target tepat di bawah nama. Tidak mengubah sumber, fallback, pemuatan, atau mekanisme gambar yang sudah berjalan.

| Kategori | Contoh ringkasan |
| --- | --- |
| Strength | `3 x 12 reps` atau `4 x 8 reps` |
| Isometric | `3 set · 60 s` |
| Cardio | `1 set · 30 min` |

Jangan menampilkan beban, rest, mode, badge kategori tambahan, maupun metrik kardio dalam ringkasan card. Ringkasan Isometric memakai detik; Cardio memakai menit jika kelipatan menit, selain itu detik. Editor dan active session tetap `HH:MM:SS`. Tidak menambah layar detail exercise mandiri.

**Logika Data**

Card membaca jumlah dan nilai **daftar target baris** routine tersimpan, bukan scalar target tunggal atau hasil sesi. Target homogen tetap diringkas seperti tabel di atas; target berbeda dapat ditampilkan `3 set · 12/10/8 reps` atau `3 set · 60/90/60 s`, sesuai urutan baris. Tidak meratakan nilai berbeda menjadi target seragam. Save memperbarui ringkasan; batal tidak mengubahnya. Durasi tidak pernah ditampilkan sebagai `0 reps`.

Navigasi tambah gerakan tetap detail → picker langsung → setup/edit setelah konfirmasi. Back dari picker kembali ke detail tanpa draft setup kosong atau write database.

**Rasionalitas & Output**

Card cukup untuk memindai isi routine. Beban/rest tetap disimpan dan dapat diedit pada setup/edit, tetapi tidak menambah kepadatan informasi di daftar detail routine.

## 4. Komponen: Setup Form dan Active Session

### 4.1 Setup awal dan edit routine: dynamic set rows

**Detail Revisi**

Hapus field jumlah set numerik. Gunakan pola baris, aksi **Tambah set**, dan hapus existing; `setCount = setTargets.size`. Nilai setiap baris independen. Penomoran tampilan selalu 1..N menurut urutan tersisa, bukan identitas permanen baris.

| Set | Beban (kg) | Reps | Rest (s) |
| --- | ---: | ---: | ---: |
| Set 1 | 20 | 12 | 60 |
| Set 2 | 25 | 10 | 60 |
| Set 3 | 30 | 8 | 60 |

Strength, termasuk bodyweight: **Set → Beban (kg) → Reps → Rest (s)** pada satu baris horizontal. Pertahankan tiga field seperti `Q1BGbI`; Rest tidak dipindah ke bawah atau menjadi form tersendiri.

| Set | Durasi | Rest (s) |
| --- | --- | ---: |
| Set 1 | 00:01:00 | 60 |
| Set 2 | 00:01:00 | 60 |
| Set 3 | 00:01:00 | 60 |

Cardio/Isometric: **Set → Durasi (HH:MM:SS) → Rest (s)**, dua field dalam satu baris horizontal seperti `MdoRQ`. Durasi/rest boleh berbeda antarbaris; tidak ada beban/reps. Metrik cardio bukan input target routine.

| Exercise saat pertama ditambahkan | Default jumlah baris |
| --- | ---: |
| Strength termasuk bodyweight | 3 |
| Isometric | 3 |
| Cardio `duration_only` | 3 |
| Cardio `distance_activity` | 1 |
| Cardio `equipment_metrics` | 1 |

- Tambah baris membuat target baru yang independen dengan struktur yang sama dan **Rest 60 detik**. Tidak menyalin referensi mutable atau menerapkan perubahan ke seluruh baris.
- Default jumlah baris hanya saat exercise pertama ditambahkan ke routine. Edit/recovery membaca seluruh baris/nilai tersimpan, termasuk rest 0; jangan regenerate default saat recomposition atau metadata diperbarui.
- Identitas baris stabil selama edit; hapus satu baris hanya menghapus baris tersebut lalu menomori ulang baris tersisa tanpa mengubah nilainya. Draft boleh kosong setelah hapus terakhir; save memerlukan 1..20 baris mengikuti batas existing. Jangan otomatis menambahkan ulang tiga baris.
- Beban 0..1000 kg, reps target 1..100, rest 0..600; satu field `weightKg`, tanpa kalkulasi bodyweight. Beban default baru dapat 0 terlihat; draft kosong bukan 0 otomatis.
- Durasi input selalu `HH:MM:SS` (`00:00:00`), disimpan detik; menit/detik 00..59 dan total positif ≤86400. Target isometric relevan diprioritaskan; plank/sejenisnya tanpa target memakai `00:01:00`. Durasi cardio mengikuti target exercise/routine bila tersedia, selain itu user mengisi sebelum save.
- Tidak ada mode manual, selector profil, atau konfigurasi metrik oleh user.

**Logika Data**

Picker → metadata kategori/profil → inisialisasi baris sekali → edit baris berdasarkan identitas → validasi daftar → `save_template_revision` menyimpan daftar target utuh dan `sets` turunan bila diperlukan API existing. `sets` tidak boleh menjadi sumber independen; server menolak mismatch dengan panjang daftar. Save atomik mempertahankan nilai tiap baris. Error menjaga draft; batal tidak menulis perubahan.

**Lifecycle baris dan kegagalan save:**

| Aksi | State/persistence yang wajib | Contoh benar / kegagalan |
| --- | --- | --- |
| Tambah | Buat `row_id` baru sekali, append, isi default baris baru, lalu persist draft. Jangan membuat ulang ID baris lain. | `r1,r2,r3` → `r1,r2,r3,r4`; rest `r4=60`, nilai `r1..r3` tetap. |
| Edit | Update hanya `row_id` yang dituju; simpan raw input yang belum valid di draft, bukan ke routine canonical. | Target `r2` 45 kg/8/90 s → 47.5 kg/8/90 s; baris lain tidak berubah. |
| Hapus | Buang baris terpilih dari draft; nomor posisi dihitung ulang. ID yang dihapus tidak dipakai kembali oleh tambah berikutnya. | Hapus `r2` → `r1,r3`, nomor 1/2; `r3` tetap 50 kg/6/120 s. |
| Save/reload | Command menyimpan ID, urutan dan nilai seluruh array; RPC commit atomik, reload mengikuti array canonical yang diakui. | Reload `r1,r3` tetap dua baris yang sama, bukan tiga default baru. |
| Save gagal | Validasi lokal/server menjaga raw draft dan menyorot baris/field; revision conflict tidak menimpa canonical. Timeout/outcome unknown mempertahankan `SaveCommand` dan request ID existing untuk replay identik. | Respons terlambat tidak menghasilkan routine ganda; perubahan baru menunggu outcome command lama terselesaikan, bukan mengganti payload request yang sama. |

Gunakan `EditWorkoutViewModel` durable draft/`SavedStateHandle`, `SaveCommand`, dan `saveChanges` existing; perluas isi command untuk array, bukan membuat draft owner/service baru. Batal kembali ke canonical tanpa write. Draft setelah process death hanya dijamin untuk data yang telah disimpan oleh mekanisme state existing; jangan menjanjikan raw keystroke yang belum dipersist.

**Rasionalitas & Output**

Setup/edit mengikuti komponen existing, bukan satu target global yang menggandakan semua set. Jumlah, urutan dan target per set tetap konsisten setelah tambah/hapus/save/recovery.

### 4.2 Active Session, tambah set, dan timer

**Detail Revisi**

- Strength: **Set → Beban (kg) → Reps** setiap baris. Hapus **+ Tambah Beban**/`additionalWeightExpanded` dan pemisahan additional/assistance pada jalur baru; nilai beban/reps boleh berbeda antarset.
- Isometric: **Set → Durasi (HH:MM:SS)**, tanpa metrik tambahan; plank/sejenisnya fallback 60 detik jika belum ada target relevan.
- Cardio: **Set → Durasi (HH:MM:SS)**. `duration_only` tampil identik dengan Isometric; profil lain hanya menampilkan metrik yang didukung snapshot exercise, di bawah durasi dalam set yang sama (§5).
- Tidak ada field **input** rest hasil. Tampilkan rest **read-only per set** sesuai `TXyaw`, dari `restSeconds` target snapshot yang direferensikan `target_row_id`; sumber yang sama dipakai timer, bukan rest global exercise atau kolom measurement baru. Rest 0 tetap terlihat sebagai 0, bukan dianggap missing.
- Saat start, setiap baris target menjadi draft hasil dengan asosiasi identitas baris dan urutan yang sama. Target eksplisit per baris mengalahkan history; prefill hanya kompatibel exercise/format/versi/semantik dan tidak meratakan target berbeda.
- Tambah/hapus set memakai pola active session existing dan menjaga nilai set lain. Set tambahan memakai target exercise relevan jika tersedia; rest konfigurasi fallback 60 bila tidak memiliki baris routine asal. Ini state konfigurasi sesi, bukan field input hasil dan tidak otomatis mengubah routine.

**Logika Data**

Android tetap **Room-first**: `startWorkout` menyimpan daftar target/rest per baris dan metadata exercise sebagai snapshot; `updateSetMeasurement`/`completeSet` hanya mengubah hasil set yang dituju. Completion membekukan timer eksekusi lalu memicu rest dari target baris snapshot set tersebut (detail timer/Pause/rest aktual: §17). Finish menyimpan hasil/pending sync atomik; aggregate import memvalidasi ulang.

Rest 0 melewati countdown. State deadline/recovery timer tetap state sesi yang terpisah dari timer eksekusi dan hasil set. Edit routine setelah sesi dimulai tidak mengubah snapshot/timer sesi berjalan. Target rest tidak menjadi measurement dan tidak ada command override sesi baru; durasi rest **aktual** (v1.5) adalah outcome terpisah per `set_id` (§17.4), bukan kolom target maupun input user. Override rest yang sudah ada pada sesi lama tetap dibaca sesuai versi asal; sesi baru memakai rest routine.

**Rasionalitas & Output**

Input per set tetap singkat dan konsisten, sementara routine menyediakan durasi istirahat. Hasil aktual, konfigurasi routine, serta state timer memiliki tanggung jawab terpisah.

### 4.2.1 Lifecycle hasil set dan completion

Ini **perilaku target v3**; existing `updateSetMeasurement` dan `removeSet` mengunci completed set, sedangkan `completeSet` hanya melakukan transisi belum-selesai → selesai.

- Set hasil mempunyai `set_id` stabil (UUID) yang dipersist saat dibuat; gunakan sebagai `WorkoutSetEntity.id` saat finish. `target_row_id` menunjuk konfigurasi snapshot, `set_number` hanya posisi tampilan. Jangan lagi membentuk identitas hasil/timer dari index atau nomor yang dapat berubah.
- Saat start, buat tepat satu draft hasil per target. Snapshot `set_targets` routine awal tetap immutable. Pada tambah active, append hanya konfigurasi tambahan ke `extra_set_targets` JSON sesi (awal `[]`), dengan `row_id` baru/rest 60 dan hasil `set_id` baru. Beban/reps/durasi mengikuti default relevan, bukan hasil/metric set terakhir; routine tidak bertambah.
- Hapus hanya set **belum selesai** dan sisakan minimal satu hasil per exercise sesuai guard existing. Buang konfigurasi tambahan yang tak direferensikan dari `extra_set_targets`, tetapi jangan menghapus target routine awal dari `set_targets`. Nomor hasil diurutkan ulang, ID/asosiasi/nilai/status hasil lain tetap; hapus completed ditolak sampai undo eksplisit. Target awal yang hasilnya dihapus tetap tersedia sebagai bukti rencana awal, bukan hasil completed.
- Edit hanya draft; completed tetap read-only. Aksi **Batal selesai** pada kontrol completion existing direncanakan mengubah `is_completed=false` tanpa menghapus angka; setelah itu user dapat edit/hapus. Sesi final tidak diedit lewat layar active.
- Complete memvalidasi hasil sesuai snapshot, membekukan stopwatch, lalu commit `is_completed=true` ke Room. Nilai wajib invalid → tetap draft, error pada field, tidak memulai rest. Double tap/replay pada set yang sudah selesai adalah no-op.
- Batal selesai mengurangi completed count dan seluruh statistik hasil seketika setelah commit, menghentikan timer hanya jika timer itu milik set yang dibatalkan, serta mempertahankan nilai untuk koreksi. Complete ulang memvalidasi lagi; tidak menggandakan hasil atau menambah completion count dua kali.
- `completedSets = count(is_completed=true)` dihitung dari state yang tercommit, bukan counter yang di-increment terpisah. Edit/delete/undo menghitung ulang agregat; hasil sesi tidak pernah menulis ulang target routine.
- Saat paused, finishing/cancelling, atau mutasi set yang sama masih berlangsung, kunci mutasi/completion. Error transaksi mengembalikan UI ke state Room terakhir, mempertahankan raw input yang belum berhasil disimpan untuk retry, dan tidak menyalakan timer seolah commit berhasil.

**Contoh:** hasil `a/b/c` berasal dari target `r1/r2/r3`, nilai 40/10, 45/8, 50/6. Hapus draft `b` → hasil `a/c` bernomor 1/2 dengan nilai dan asosiasi `r1/r3` tetap. Complete `c` → completed 1, reps 6, volume 300; undo → completed/reps/volume kontribusi `c` kembali 0, nilai 50/6 tetap terlihat.

### 4.2.2 Rest per set dan recovery

- Complete target rest 60/90/120 memicu masing-masing durasi itu; tidak membaca override global sesi baru. `RestTimerCoordinator` existing tetap satu countdown aktif: complete set lain menggantikan countdown sebelumnya, bukan menumpuk timer paralel.
- Rest **0** tidak membuat countdown/alarm; hentikan countdown sebelumnya agar tidak terasosiasi keliru dengan set yang baru selesai. Set tambahan active memakai rest 60 pada konfigurasi snapshot sesinya, tanpa field hasil rest.
- Timer memakai identitas `(session.id, exercise.id, set_id)` stabil. Pertahankan deduplikasi `startedSetIds` existing: replay complete maupun complete ulang setelah undo **tidak mengulang timer yang pernah dimulai untuk set itu**; status/angka hasil tetap dapat dikoreksi. Undo menghentikan countdown yang cocok, tidak menghentikan timer set lain.
- Persist completion dan **pemicu rest pending** pada JSON active session dalam transaksi Room yang sama. Pemicu memuat stable set ID, waktu completion, deadline monotonic asal dan boot identity; ini metadata runtime, bukan measurement atau tabel baru. Coordinator memprosesnya memakai store/deadline existing, lalu menandai handled; recovery mengulang proses secara idempotent bila aplikasi mati di antara commit completion dan penyimpanan timer.
- Perluas codec/reconcile existing agar memakai deadline pemicu yang sudah tersimpan, **bukan `now + rest` saat recovery**. Ini perubahan target; `start` existing saat ini membentuk deadline dari waktu panggil. Bila store timer sudah memuat set itu, jangan mulai ulang. Pemicu superseded/undo/rest 0/finish/cancel tidak boleh membangkitkan timer lama.
- Reopen pada boot yang sama: sisa `max(0, ceil((deadlineElapsedMs-nowElapsedMs)/1000))`. Rest 90, aplikasi tertutup setelah 20 detik dan dibuka 10 detik kemudian → sekitar 60 detik tersisa, bukan 90.
- Deadline lewat → expired sesuai kebijakan coordinator, tanpa restart atau suara ganda. **Revisi v1.5 (§17.5):** boot tidak cocok/tidak diketahui → jangan menebak deadline/elapsed dari wall clock; rest dibatalkan **tanpa outcome**, dan sesi ditandai perlu rekonsiliasi (tidak dihapus, elapsed terakumulasi sampai transisi terakhir dipertahankan). Session/owner tidak valid → cancel/cleanup seperti sebelumnya. Pertahankan kebijakan existing untuk alert terlambat (`RestTimerRecoveryPolicy.MAX_ALERT_LATENESS_MS`), notification failure dan retry; jangan mengubahnya menjadi jaminan delivery Android.
- Gagal timer store/scheduling tidak membatalkan hasil set yang sudah committed. Tampilkan error timer/recovery, pertahankan pemicu untuk retry yang memakai deadline asal, dan jangan menghapus sesi. Finish/cancel membersihkan timer setelah outcome lokal yang sah; kegagalan transaksi finish tidak boleh menghapus hasil aktif.

### 4.3 Exercise Picker: anggota routine vs pilihan tambahan

**Existing yang digunakan:** `ExerciseSelectionViewModel.initialize(excludedIds, selectionContextId)`, `selectedExercises`, `toggleExercise`; `RoutineFlowManager.updateSelection`/`acknowledgeResult`; `EditWorkoutViewModel.acceptSelection` dan durable draft. Picker tetap jalur pemilihan, bukan writer routine.

**Presentasi sesuai `Of1nW`:** hapus label/badge kategori/modalitas Strength, Cardio, Conditioning, Isometric dan sejenisnya dari row picker. Pertahankan status **sudah ditambahkan** dan **terpilih** sebagai state interaksi yang berbeda, bukan badge kategori. Metadata exercise tetap melewati selection result/draft untuk menentukan input setelah pemilihan; user tidak memilih mode dan tidak perlu melihat enum/profil internal.

1. Bentuk `memberIds` dari semua exercise dalam **draft editor saat ini** (atau canonical detail bila belum ada editor), termasuk penambahan yang belum disimpan. Anggota existing dikecualikan dari hasil picker atau ditampilkan disabled dengan status sudah ditambahkan; tidak dimasukkan ke `selectedExercises`.
2. `selectedNewIds` adalah pilihan unik yang belum termasuk `memberIds`. Label/count/enable konfirmasi mengikuti **jumlah penambahan baru**, bukan total anggota routine. Reset pilihan hanya mengosongkan pilihan baru, bukan menghapus anggota routine.
3. Konfirmasi mengirim ordered selection snapshot dengan owner/routine/flow/result ID existing. `acceptSelection` memfilter ulang ID duplikat/anggota, menginisialisasi target hanya untuk exercise baru, mempersist draft lalu acknowledge result. Replay result ID tidak menambahkan exercise/baris default dua kali.
4. Tidak ada RPC save saat toggle/filter/confirm picker; penambahan baru menjadi canonical hanya setelah user menyimpan setup/edit. Kembali dari picker ke editor mempertahankan nama routine, target/rest/ID/urutan seluruh baris draft sebelumnya.
5. Back tanpa confirm membatalkan pilihan picker pada kunjungan itu, bukan membuang draft editor. Pada direct-add dari Detail tanpa editor, kembali langsung ke Detail seperti §3. Reopen picker memakai konteks/selection state existing yang valid, tetapi exclusions dihitung ulang dari draft agar anggota tidak terpilih kembali.
6. Hydration exercise gagal/tidak aktif/missing → tetap di picker dengan retry, jangan append placeholder atau menghapus draft. Result dari owner/flow/routine lain atau account berubah ditolak; tidak bocor ke routine lain. Save revision conflict tetap ditangani editor, bukan picker.

**Contoh benar:** draft memiliki Bench Press, Push-Ups, Plank dengan target yang sudah diedit. Pilih Treadmill → tombol **Tambah 1 Gerakan**, bukan Tambah 4; konfirmasi menghasilkan empat anggota dan hanya target Treadmill yang baru. Back tanpa konfirmasi tetap tiga anggota beserta target semula; double confirm/replay tetap hanya satu Treadmill.

## 5. Komponen: klasifikasi dan metrik cardio per exercise

**Detail Revisi**

Cardio tetap kategori utama dengan input wajib durasi. Profil berikut hanya metadata pencatatan/default, bukan `TrackingType` baru atau pilihan mode user.

| Profil | Contoh | Metrik yang dapat didukung | Default baris baru |
| --- | --- | --- | ---: |
| `duration_only` | Jumping jacks, high knees, mountain climbers, burpees berbasis waktu | Tidak ada; `supportedMetrics=[]` | 3 |
| `distance_activity` | Jogging outdoor, jalan santai, outdoor cycling | Jarak, kecepatan; lap bila relevan | 1 |
| `equipment_metrics` | Treadmill, sepeda statis, elliptical, rowing machine berindikator | Subset indikator alat: kalori, jarak, kecepatan, lap, incline bila relevan | 1 |

### 5.1 Metadata dan rendering field

Gunakan metadata exercise existing yang diperluas secara sederhana: domain `trackingProfile` dan `supportedMetrics`; wire/storage `tracking_profile` dan `supported_metrics`. Satu profil dan daftar key metric cukup; tidak ada tabel/service baru, nama exercise hardcoded, atau konfigurasi capability manual oleh user.

| Exercise (contoh metadata) | Profil | Supported metrics |
| --- | --- | --- |
| Jumping Jacks | `duration_only` | `[]` |
| Outdoor Jogging | `distance_activity` | `[distance, speed, laps]` bila lap relevan |
| Stationary Bike | `equipment_metrics` | `[calories, distance, speed]` |
| Treadmill berindikator lengkap | `equipment_metrics` | `[calories, distance, speed, laps, incline]` |

Contoh tersebut bukan asumsi semua alat memiliki seluruh indikator. Elliptical/rowing/bike lain mendeklarasikan subset yang benar-benar relevan. Incline tidak ditampilkan untuk distance activity atau alat tanpa dukungan. `duration_only` tidak menampilkan satu pun dari lima metrik, termasuk kalori.

| Key metadata | Field UI | Unit | Field hasil yang direncanakan |
| --- | --- | --- | --- |
| `calories` | Kalori | kcal | `calories_kcal`, desimal nullable |
| `distance` | Jarak | km | `distance_meters`, desimal nullable; konversi km di boundary |
| `speed` | Kecepatan | km/h | `speed_kph`, desimal nullable |
| `laps` | Lap / Rep | Jumlah | `lap_reps`, integer nullable; bukan reps Strength |
| `incline` | Incline | % | `incline_percent`, desimal nullable |

Renderer mengiterasi urutan key tabel di atas yang terdapat pada `supportedMetrics`; tidak merender field unsupported. Isometric tidak mempunyai profil cardio atau optional metrics. Tambah exercise baru cukup melalui metadata katalog tervalidasi, tanpa percabangan UI berdasarkan nama/ID/jenis alat.

### 5.2 Logika Data

1. Snapshot menyimpan kategori, profil dan daftar supported metrics. Profil menentukan default awal; daftar metrics menentukan field hasil yang ditampilkan. Keduanya tidak mengubah durasi sebagai input utama.
2. Setiap metric supported tetap **opsional**; durasi positif saja dapat complete. Unsupported wajib null/tidak dikirim pada hasil baru, bukan disembunyikan sambil menyimpan angka aktif.
3. Kosong → null/tidak tercatat, bukan 0 otomatis. Kalori/jarak/speed nonnegatif, lap/rep integer nonnegatif; incline boleh negatif untuk decline. Nol eksplisit sah bila metric didukung. Semua angka finite dan sesuai tipe penyimpanan.
4. Durasi dan metric opsional tetap satu objek/row set; tambah set tidak membuat exercise atau row khusus metric. Nilai antarset independen.
5. Clear → null eksplisit; PATCH omitted → tidak diubah. Draft/recovery dan round-trip Room/finish/sync/read-back menjaga seluruh nilai yang tercatat.
6. Tidak mengisi otomatis kalori, jarak dari speed × durasi, atau speed dari jarak. Pace hanya jika durasi/jarak positif. `lap_reps` tidak menjadi total reps Strength.
7. Update metadata katalog tidak menulis ulang snapshot aktif/riwayat atau mereset routine. Nilai legacy di luar capability baru tetap dapat dibaca pada versi asal; jangan dihapus karena renderer baru menyembunyikan field.

**Rasionalitas & Output**

Jumping jacks tetap sesingkat Isometric; jogging dapat mencatat jarak tanpa alat; indikator treadmill tidak bocor ke semua Cardio. Satu renderer memakai metadata, tanpa workflow/mode baru.

> **Dipindahkan ke repo backend.** §6 DB Schema dan kontrak pengukuran — lihat `imfit-supabase/docs/plans/ARCHITECTURAL_EXERCISES_BACKEND.md` (repo `imfit-supabase`).

> **Dipindahkan ke repo backend.** §7 RPC, snapshot, dan alur routine/live tracking (sisi server) — lihat `imfit-supabase/docs/plans/ARCHITECTURAL_EXERCISES_BACKEND.md` (repo `imfit-supabase`).

> **Dipindahkan ke repo backend.** §8 Kompatibilitas dan rencana migrasi (expand/contract) — lihat `imfit-supabase/docs/plans/ARCHITECTURAL_EXERCISES_BACKEND.md` (repo `imfit-supabase`).

## 9. Peta implementasi dan risiko

### 9.1 Area implementasi mendatang

| Komponen | Area / simbol existing | Output yang harus selaras |
| --- | --- | --- |
| UI Detail | `WorkoutDetailScreen`, `RoutineExerciseRow` | Gambar existing, nama, ringkasan target routine saja. |
| Setup/edit | `EditWorkoutScreen`, `RoutineExerciseEditor`, `EditWorkoutViewModel`, `RoutineFlowManager` | Baris horizontal 3/2 field, tambah/hapus, ID stabil, jumlah turunan, tanpa mode; draft/command menyimpan array target/rest. |
| Active | `ActiveSetRow`, `ActiveWorkoutComponents`, `ActiveWorkoutViewModel` | Unified inputs existing; metric subset menurut metadata, tambah/hapus mempertahankan hasil lain; label rest read-only dan timer dari target baris yang sama (`TXyaw`, §2.1). |
| Domain/persistence | `ExerciseTarget`, `TemplateExercise`, `SetMeasurement`, `WorkoutSet`, `ExerciseInputDefaults`, `IMFITDatabase`, entity/codec | Daftar target per set, metadata profile/metrics, weightKg tunggal, target association, versi/null/presisi; migrasi lossless. |
| Backend/sync | `SupabaseRoutineRepository`, `WorkoutRepositoryImpl`, `SyncManager`, `RemoteSnapshotImporter`, DTO/RPC | Array atomik/jumlah turunan, validasi metadata snapshot, hasil per set dan rest association round-trip; receipt/ownership/provenance tetap. |
| Picker | `ExerciseSelectionScreen`, `ExerciseSelectionViewModel`, `RoutineFlowManager` | Row tanpa badge kategori/modalitas; status existing/selected dan CTA penambahan baru dipertahankan (`Of1nW`). Metadata tetap ikut selection result, bukan dibuang bersama badge. |
| Summary/history/progress | Presentation/read-back existing | Unit/makna sesuai snapshot; tidak memperluas fitur analytics. |

### 9.2 Risiko dan mitigasi

| Risiko | Keputusan |
| --- | --- |
| Bodyweight tetap workflow tersendiri | Satu Strength, satu beban, tanpa rumus profil/toggle tambahan. |
| Baris saling mengubah nilai atau tertukar saat hapus | State per stable row ID; nomor hanya posisi. Persist urutan/ID/nilai utuh; server memeriksa jumlah turunan. |
| Rest target tidak dipakai timer set terkait | Snapshot rest per target baris dan asosiasi hasil → target; tidak memakai rest global exercise. |
| Default/classification mereset edit routine | Default 3/1 hanya first insert; edit/recovery/migrasi scalar mempertahankan jumlah/nilai asal. |
| Metrik alat bocor ke seluruh Cardio | Renderer/validator memakai profil dan supported metrics snapshot, bukan kategori Cardio atau nama alat saja. |
| Metrik hilang setelah finish/sync | Preserve field supported yang tercatat, null, snapshot capability dan versi; perubahan katalog tidak menghapus histori. |
| Histori berubah arti | Versi/snapshot; tidak otomatis menjumlah beban, menggandakan dumbbell atau mengubah reps menjadi detik. |
| Drift routine/hasil | Target/hasil terpisah; sesi memakai snapshot. |
| Duplikasi/akun silang | Pertahankan receipt, CAS, transaction, FK dan ownership/RLS existing. |

## 10. Acceptance dan pemeriksaan konsistensi

### 10.1 Acceptance dokumentasi

- [x] Setup/edit tidak memakai field jumlah set numerik; jumlah mengikuti baris dinamis.
- [x] Semua jenis mendukung tambah/hapus set; nomor mengikuti urutan baris tersisa.
- [x] Setiap baris punya nilai independen, identitas stabil, dan perubahan tidak memengaruhi baris lain.
- [x] Strength setup/edit: Set → Beban → Reps → Rest, tiga field horizontal; Rest tidak dipindah ke bawah.
- [x] Cardio/Isometric setup/edit: Set → Durasi → Rest, dua field horizontal, tanpa beban/reps.
- [x] Rest default 60 detik per baris; rest existing termasuk 0 dipertahankan.
- [x] Default 3 baris Strength/Isometric/`duration_only`; 1 baris `distance_activity`/`equipment_metrics`.
- [x] Default hanya first insert; edit/recovery/perubahan klasifikasi tidak mereset routine existing.
- [x] Active Strength tetap Set → Beban → Reps, tanpa + Tambah Beban.
- [x] Active Isometric tetap Set → Durasi; default plank relevan 60 detik.
- [x] Active Cardio tetap Set → Durasi; rest tampil read-only per set dari target snapshot, bukan input/measurement hasil.
- [x] Cardio `duration_only` tidak menampilkan metrik tambahan, sama seperti Isometric.
- [x] `distance_activity` hanya menawarkan subset jarak/speed/lap yang relevan, tanpa kalori/incline.
- [x] `equipment_metrics` hanya menawarkan indikator supported; incline tidak universal.
- [x] Supported metrics tetap opsional, kosong berarti tidak tercatat; unsupported tidak dirender.
- [x] Metrik tetap atribut set yang sama; tidak ada mode manual atau konfigurasi metric oleh user.
- [x] Metadata mendukung exercise baru tanpa percabangan UI berdasarkan nama/ID.
- [x] Array target, snapshot, timer, payload dan kompatibilitas historis konsisten.
- [x] Completion/undo/delete membedakan draft, completed dan hasil final; agregat hanya hasil tercommit.
- [x] Rest pending/deadline/recovery dideduplikasi berdasarkan stable set ID, bukan nomor posisi.
- [x] Picker memisahkan anggota routine dari pilihan baru dan tidak melakukan write prematur.
- [x] Keenam mockup pen.dev dipetakan ke sumber data/persistence; state inline existing dipakai tanpa layar/workflow baru.
- [x] Picker tanpa label/badge kategori/modalitas; status existing/selected tetap, metadata internal tidak dihapus.
- [x] Statistik memiliki sumber/formula lintas surface; estimasi Strength yang belum final ditandai eksplisit.
- [x] Finish offline dan retry mempertahankan workout ID, snapshot dan payload immutable.
- [x] Card detail tetap gambar/nama/ringkasan target saja, termasuk target heterogen.
- [x] Referensi enam node canvas dicatat read-only; laporan layout 360/412 dibedakan dari verifikasi runtime. Tidak ada source code, UI, DB, schema atau artefak implementasi diubah.

Checkbox menunjukkan cakupan **spesifikasi dokumentasi**, bukan implementasi atau pengujian aplikasi. Acceptance tambahan revisi v1.5: A-22–A-32 pada §17.8.

### 10.2 Kriteria verifikasi implementasi mendatang

**Seluruh skenario di bawah belum dijalankan terhadap implementasi v3.** Audit P-11 memperluas skenario A-01–A-15 existing menjadi lima aspek yang dapat diamati; A-16–A-21 hanya menutup celah completion/recovery/picker/statistik/sync/estimasi. Kelulusan validasi dokumen bukan kelulusan aplikasi, Room migration, RPC atau Supabase live.

| ID / Audit | Kondisi awal | Tindakan user/sistem | Hasil UI yang diharapkan | Hasil data yang diharapkan | Gagal / edge case material |
| --- | --- | --- | --- | --- | --- |
| A-01 / P-02 | Routine tiga target ber-ID r1/r2/r3. | Tambah r4, hapus r2, save lalu reload. | Tiga baris bernomor 1..3; tidak ada input jumlah manual. | Urutan r1/r3/r4; ID/nilai r1/r3 tetap, r4 ID baru, `sets=3`. | Hapus terakhir menghasilkan draft kosong; save diblokir, bukan otomatis membuat tiga baris. |
| A-02 / P-01,P-02 | Setup/edit mengikuti `Q1BGbI`/`MdoRQ`; canvas 360/412 sesuai laporan desain. | Buka/edit tiap baris, tampilkan raw input panjang dan error inline pada kedua lebar implementasi. | Tiga field Strength atau dua field durasi/rest tetap horizontal; state inline tidak membutuhkan layar baru; tanpa mode manual. | Format internal tetap `WEIGHT_REPS`/`DURATION`; field tidak relevan null, raw draft tidak berubah karena layout. | Recomposition/rotasi/error tidak memindah Rest, mereset nilai atau mengubah target; laporan layout mockup bukan bukti lulus device test. |
| A-03 / P-02,P-04 | Target r1=40/10/60, r2=45/8/90, r3=50/6/120. | Edit hanya beban r2 ke 47.5, save, reload. | Hanya r2 berubah; nilai/urutan lainnya tetap. | Array memuat nilai masing-masing dan rest independen; stable row IDs tidak diregenerasi. | Validasi gagal mempertahankan raw draft; timeout save mempertahankan command/request ID untuk replay, bukan payload baru. |
| A-04 / P-01,P-02 | Exercise baru lima jenis default §4.1; routine existing alat punya tiga baris/rest 0. | Tambah exercise baru, lalu buka edit existing. | Default baru 3/3/3/1/1; existing tetap tiga dan rest 0. | Default hanya first insert; recovery/edit tidak overwrite count/nilai existing. | Metadata baru tidak mereset array yang sudah disimpan; unknown profile tidak diberi fallback lima metric. |
| A-05 / P-01,P-05 | Sesi mengikuti `TXyaw`, dengan target rest berbeda per set termasuk 0. | Edit hasil/tambah set; baca label rest dan jalankan timer. | Unified inputs tanpa input Rest/+ Tambah Beban; rest read-only per set menunjukkan nilai snapshot, termasuk 0. | Hasil berubah hanya pada field measurement; label tidak menulis rest hasil atau mengubah target routine. | Countdown yang berkurang tidak menimpa label target rest; paused/finishing/cancelling mengunci mutasi. |
| A-06 / P-03 | Jumping Jacks/burpees waktu memiliki `duration_only`, list kosong. | Isi durasi positif lalu complete. | Hanya durasi, sama seperti Isometric; tidak ada lima metric alat. | Satu hasil completed; metric unsupported null/omitted. | Durasi 0/null ditolak; payload baru dengan metric unsupported terisi ditolak, bukan disembunyikan. |
| A-07 / P-03 | Outdoor jogging mendukung distance/speed/laps. | Isi durasi, biarkan ketiga metric kosong, complete. | Hanya tiga optional metrics itu; tanpa kalori/incline; complete berhasil. | Ketiganya null, tidak ada distance/speed/pace palsu. | Key asing/calories/incline terisi ditolak; nilai lap pecahan ditolak. |
| A-08 / P-03,P-04 | Treadmill full dan bike mendukung calories/distance/speed saja. | Isi indikator yang tersedia pada satu set masing-masing; finish/read-back. | Treadmill dapat lima field, bike tidak menampilkan lap/incline. | Nilai tersimpan pada row set terkait dan bertahan sync. | Supported kosong tetap sah; alat lain mengikuti subset metadata, bukan nama/if-else UI. |
| A-09 / P-03,P-04 | Cardio mempunyai nilai distance dan metric supported lain kosong. | Clear distance; PATCH yang tidak menyertakan speed; simpan. | Clear menjadi tidak tercatat; speed yang sudah ada tetap. | Explicit null menghapus distance, omission tidak mengubah speed; nol eksplisit bukan null. | Nilai negatif pada metric nonnegatif/non-finite ditolak; lap/rep tidak masuk reps Strength. |
| A-10 / P-05,P-06 | Target r1/r2/r3 rest 60/90/120; hasil a/b/c sesuai target. | Hapus draft b, lalu complete c yang kini bernomor 2. | Dua baris; c nilainya tetap, timer 120 sesuai r3. | ID c/target r3 tetap; timer key memakai stable set ID, bukan nomor 2. | Completed c tidak dapat dihapus sebelum undo; penomoran tidak mengubah set lain atau target routine. |
| A-11 / P-04,P-09 | Sesi memiliki hasil/target/optional metrics yang sudah committed. | Process death, reopen akun sama; katalog kemudian berubah. | Sesi yang sama pulih dengan angka/urutan/status sebelumnya, bukan halaman default baru. | Array/ID/metadata snapshot, target association dan pause/stopwatch tetap; katalog baru tidak rewrite snapshot. | JSON rusak/versi unsupported → error recovery, record mentah dipertahankan; akun lain tidak mendapat data sesi. |
| A-12 / P-04,P-10 | Routine legacy N=2 scalar dan history/pending enam format lama. | Baca/konversi routine ke editor baru; save hasil konfirmasi. | Dua baris nilai asal, bukan default 3/1; histori tetap semantik lama. | Ekspansi ID deterministik; pending payload/receipt, rest 0, quality legacy dan additional/assistance tidak berubah. | Scalar write baru client lama ke routine v3 ditolak; replay receipt lama tetap no-op; tidak menebak total bodyweight/detik dari reps. |
| A-13 / P-01,P-03 | Target plank unknown atau existing 90 s; dumbbell user 20 kg; cardio input 5 km. | Buka/tambah set dan simpan pengukuran. | Plank unknown 00:01:00, existing 00:01:30; beban tetap 20; jarak UI km. | Durasi detik, distance 5000 m, weight 20 tanpa penggandaan/profil. | Unknown bukan perintah rewrite histori; parser menolak menit/detik >59 dan waktu melampaui batas. |
| A-14 / P-02,P-08 | Routine target homogen lalu heterogen tersimpan. | Buka Detail/Home routine; edit target, batal atau save. | Gambar existing/nama/ringkasan target saja; heterogen tidak diratakan. | Canonical berubah hanya setelah save ack; ringkasan tidak mengambil hasil history/prefill. | Read sesudah save gagal → tampil error/stale state yang jelas, bukan sukses palsu atau reset target. |
| A-15 / P-04,P-09 | Dua akun, revision/session version lama, dan workout ID ber-receipt. | Coba mutasi akun lain, save stale revision, replay payload identik lalu berbeda. | Error sesuai konteks; draft/hasil lokal tidak hilang. | Ownership/CAS menolak overwrite; replay identik receipt sama; berbeda ditolak tanpa log/set baru. | Account change membatalkan context flow; parent berubah saat upload tidak ditandai synced oleh ack versi lama. |
| A-16 / P-05 | Draft hasil stable ID x, nilai 40/10; target routine tetap. | Complete → undo → edit 45/8 → complete lagi. | Read-only saat selesai; count 1→0→1; angka tetap saat undo lalu dapat diedit. | Satu hasil ID x, final reps 8/volume 360; target routine tidak berubah. | Double tap/replay no-op; nilai wajib invalid atau write Room gagal tidak menaikkan count/memulai timer. |
| A-17 / P-06,P-09 | Rest 90 dimulai; boot sama, 30 s sudah berlalu. | Reopen, atau matikan proses antara completion commit dan timer store. | Sekitar 60 s tersisa; tidak reset 90. Rest 0 tidak menampilkan countdown. | Pemicu pending diproses idempotent dengan deadline asal; undo/recomplete tidak menggandakan trigger. | Reboot/owner/session invalid cancel; expired tidak restart; kegagalan timer store menjaga hasil dan pemicu untuk retry. |
| A-18 / P-07 | Draft berisi Bench Press/Push-Ups/Plank; Picker `Of1nW` tidak menampilkan badge kategori/modalitas. | Pilih Treadmill, confirm dua kali; ulang dengan Back tanpa confirm. | Existing dibedakan dari selected baru; Tambah 1 Gerakan, bukan 4; tanpa badge Strength/Cardio/Conditioning/Isometric; Back menjaga draft. | Satu Treadmill setelah accept; metadata format/profil/metrics tetap dibawa, tanpa RPC save hingga editor disimpan. | Duplicate/result replay no-op; hydration gagal memakai state inline/retry tanpa placeholder/draft hilang; context akun lain ditolak. |
| A-19 / P-05,P-08 | Fixture §7.1 dan Home `eR0yE` memiliki hasil legacy serta kontrak baru. | Baca active, finish, Home/History; undo sebelum finish pada variasi fixture. | Active 4/6; Home memisahkan volume legacy dari volume tercatat baru; durasi sesi/Waktu aktif dibedakan. | Agregat completed memakai versi/semantik masing-masing; satu workout ID, tidak menjumlah legacy external/additional ke volume baru. | Semua jarak null → tidak tercatat; exercise tanpa completed bukan performed final; undo menghitung ulang kontribusi, bukan mengubah target. |
| A-20 / P-09 | Minimal satu completed set; koneksi offline atau respons server akan hilang. | Finish, reopen History, online dan retry upload identik. | Finish lokal berhasil/pending terlihat; kemudian synced; hanya satu workout di Home/History. | Parent/children pending atomik, ID=ID sesi; active row dihapus hanya pada commit sukses; ack receipt sama tanpa duplikasi. | Finish tanpa completed tetap active; transaksi gagal rollback; network gagal tetap pending, server validation gagal tidak menghapus data/mengganti ID. |
| A-21 / P-08 | Routine durasi 60/90/60 s, rest 60/60/120; variasi mengandung Strength. | Hitung estimasi dan bandingkan durasi sesi aktual. | Durasi-only perkiraan 6 menit; Strength/mixed `—` sampai formula disetujui, bukan angka pasti 8 menit. | Subtotal 330 s mengecualikan rest terakhir; tidak disimpan sebagai workout duration aktual. | Target invalid/unknown tidak dipaksa nol; asumsi tempo/transisi Strength tetap TODO/VERIFY, tidak dibuat formula tanpa persetujuan. |

> **Dipindahkan ke repo backend.** §11–§14 Implementasi T01–T11, rekonsiliasi, backup DDL, dan deployment gates (2026-11-06) — lihat `imfit-supabase/docs/plans/ARCHITECTURAL_EXERCISES_BACKEND.md` (repo `imfit-supabase`).

## 15. Implementasi T12–T18 (Android Domain, Room v10 & Serialization) — 2026-11-07

**Status: IMPLEMENTED & VERIFIED.** Seluruh tugas Phase 2 (T12–T18) telah diimplementasikan pada codebase Android, terkompilasi bersih pada flavor demo dan production, serta lolos verifikasi regresi unit test dan instrumentation test pada emulator Android (API 34). Database lokal kini berada pada Room **v10** (schema `app/schemas/.../10.json`). Writer sesi dan rutin v3 belum diaktifkan secara otomatis; writer lokal default tetap menghasilkan sesi v2 sampai Phase 3/4 diimplementasikan.

### 15.1 Kontrak yang Diterapkan

| Task | Komponen / Berkas | Kontrak yang Diterapkan |
| --- | --- | --- |
| **T12** | Domain model (`ExerciseTarget`, `TemplateExercise`, `SetMeasurement`, `WorkoutSet`, `ExerciseInputDefaults`, `ExerciseLog`, `WorkoutLog`, `WorkoutSession`, `Exercise`) | Unified single field `weightKg` bertipe `Double?` (0 kg sah; null pada draft/cardio); reps `Int?`; optional cardio metrics (`caloriesKcal`, `speedKph`, `lapReps`, `inclinePercent`); `totalDistanceMeters` bertipe `Double?` (null jika seluruh cardio unrecorded; 0.0 eksplisit sah); `recordedLoadVolume` dipisahkan dari `totalVolume` legacy; `SetMeasurement.isCompleteEligible` dua cabang (legacy 1 argumen vs v3 4 argumen berkapabilitas). |
| **T13** | Metadata tracking (`TrackingProfile`, `CardioMetric`, `Exercise`, `ExerciseDto`, `ExerciseEntity`, `ExerciseRepositoryImpl`) | Enum `TrackingProfile` (`duration_only`, `distance_activity`, `equipment_metrics`) dan `CardioMetric` (`calories`, `distance`, `speed`, `laps`, `incline`); validasi metadata kategori/profil/metrik ketat (`validTrackingMetadata`); tersimpan di Room `ExerciseEntity` dan DTO remote; reader katalog/cache membawa metadata tanpa menghapus enum legacy. |
| **T14** | Stable target/result IDs (`SetTarget`, `WorkoutSet`, `WorkoutSessionCodec`, `WorkoutLogDto`) | Konfigurasi target baris memakai `row_id` stabil; hasil sesi memakai UUID `set_id` stabil; `set_number` hanya urutan tampilan (1..N); setiap hasil menyimpan `target_row_id` yang wajib berelasi ke target snapshot (awal maupun ekstra); UUID hasil dipersist utuh saat finish ke `WorkoutSetEntity.id`. |
| **T15** | Codec sesi v3 (`WorkoutSessionCodec.kt`, `WorkoutSessionCodecTest.kt`, `RestTimerTrigger.kt`) | Enkoder/dekoder sesi Room independen yang menangani schemaVersion 1, 2, dan 3; validasi v3 ketat (wajib snapshot lengkap, UUID hasil unik berelasi ke target, tanpa beban/reps pada durasi, metrik hanya yang didukung, order 1..N contiguous); kegagalan recovery melempar `SessionRecoveryException` dan **mempertahankan raw JSON Room** tanpa overwrite/delete; dukungan metadata runtime `RestTimerTrigger`. |
| **T16** | Migrasi Room v9 → v10 (`IMFITDatabase.kt`, `MIGRATION_9_10`, `DatabaseModule.kt`, `IMFITDatabaseMigrationTest.kt`, `10.json`) | Migrasi non-destruktif: alter table `exercises`, `workout_templates`, `template_exercises`; tabel baru `workout_sets_new`, `exercise_logs_new`, `workout_logs_new` dengan tipe nullable `REAL` weight/distance/metrics dan penambahan kolom v3; migrasi data lama tanpa backfill versi palsu (kolom v3 null pada histori); PK, index, status sync, pending operation, dan JSON sesi lama dipertahankan byte-for-byte; terdaftar pada `DatabaseModule`. |
| **T17** | Adapter legacy target (`LegacyTargetAdapter.kt`, `TemplateExercise.kt`, `MeasurementV3ContractTest.kt`) | `LegacyTargetAdapter.expand` mengekspansi scalar target lama menjadi N baris target dengan ID deterministik berbasis namespace UUID berlingkup (`imfit:legacy-target:$scope:$index`), mempertahankan urutan, nilai reps/durasi, rest 0, dan unknown weight sebagai null; tidak pernah memutasi data asal atau pending payload. |
| **T18** | Sinkronisasi DTO & wire format (`WorkoutAggregatePayloadCodec.kt`, `WorkoutLogDto.kt`, `RemoteSnapshotImporter.kt`, `WorkoutRemoteDataSource.kt`) | `input_defaults` v3 dikirim sebagai native JSON object (8 key wajib backend), bukan double-encoded string; `WorkoutAggregatePayloadCodec` memisahkan branch v3 dari legacy: legacy tetap integer distance dan Float widening identik; v3 mengirim nullable/decimal metrik dan recorded_load_volume; importer membandingkan equality seluruh performa v3 dan menolak overwrite pending local changes. |

### 15.2 Verifikasi yang Dijalankan

Lingkungan pengujian: macOS arm64, OpenLogic OpenJDK 21, Android SDK Platform 37, Gradle 9.5.0 / AGP 9.1, emulator `sdk_gphone64_arm64` Android 14 (API 34).

| Pemeriksaan | Cakupan / Berkas | Hasil |
| --- | --- | --- |
| Unit tests — Demo flavor | `:app:testDemoDebugUnitTest` (39 test suites) | **290 tests PASS**, 0 failures, 0 errors, 0 skipped. |
| Unit tests — Production flavor | `:app:testProductionDebugUnitTest` (38 test suites) | **284 tests PASS**, 0 failures, 0 errors, 0 skipped. |
| Regresi Domain & Codec | `MeasurementV3ContractTest`, `WorkoutSessionCodecTest`, `WorkoutAggregatePayloadCodecTest`, `WorkoutV3WireContractTest`, `RoutinePayloadContractTest` | **PASS**: snapshot v3 native JSON, roundtrip null vs 0, decimal distance/speed/incline, stable UUIDs, corruption refusal, duplicate ID rejection, legacy payload immutability. |
| Connected Instrumentation Tests | `:app:connectedDemoDebugAndroidTest` pada Pixel 5 API 34 AVD | **36 tests PASS**, 0 failures: <br>• `IMFITDatabaseMigrationTest` (8 tests: v6→v7, v7→v8, v8→v9, v9→v10, v6→v10 chain, schema PRAGMA equality fresh vs migrated, active session preservation) <br>• `MultimodalityPersistenceGateTest` (7 tests: 6 mode measurements, cold Room read, finish persistence, remote import) <br>• `WorkoutRepositoryRoomFirstTest` (10 tests: lifecycle, finish atomik, prefill survival, corrupt session retention) <br>• `LegacyRoutineRecoveryUpgradeTest` (1 test: pending export preservation across v10 upgrade) <br>• `RemoteSnapshotImporterTest` (4 tests: atomic update, pending local protection) <br>• `WorkoutInteractionTest` (5 tests: Compose UI active set interaction, decimal comma parsing, 320dp width) <br>• `Phase2RuntimeSmoke` (1 test: full cycle persist→cold recovery→finish→aggregate encode→v2 writer check→corrupt retain). |
| Runtime proof logcat | Disposable driver `Phase2RuntimeSmoke` | `PHASE2_RUNTIME_PASS Room=10 cold-recovery=3 stable-result=... recorded-load=300.0 distance=1234.56 null-weight-reps=true native-json=true writer=2 future-raw-retained=true` |
| APK builds | `:app:assembleProductionDebug`, `:app:assembleDemoDebugAndroidTest`, `:app:assembleProductionDebugAndroidTest` | **BUILD SUCCESSFUL**, dexing lolos tanpa konflik bytecode atau desugaring. |
| Scaffold cleanup | `Phase2RuntimeSmoke.kt` | Dihapus setelah pembuktian runtime; tidak ada scaffold sementara tertinggal di repository. |

Ringkasan artefak pengujian disimpan di luar Git pada `~/IMFIT-SAFE/android-phase2-20261106/`:
- `unit-results.json`: hasil test runner kedua varian (574 unit tests total).
- `connected-results.json`: hasil connected Android test runner (36 tests).

Phase 2 selesai. Database lokal Room siap (v10), codec siap (v3 + legacy), DTO/wire siap. Kode selanjutnya dapat melanjutkan ke **Phase 3 (T19–T25: Routine Setup, Edit & Picker)**. Writer Android v3 tetap tidak diaktifkan sampai seluruh integrasi selesai.

## 16. Implementasi T19–T25 (Routine Setup, Edit, Picker & Detail) — 2026-11-07

**Status: IMPLEMENTED & VERIFIED.** Seluruh tugas Phase 3 (T19–T25) telah diimplementasikan sesuai referensi node canvas `njlmZ`, `Q1BGbI`, `MdoRQ`, dan `Of1nW`, terkompilasi bersih pada varian Demo dan Production, serta lulus unit test suite lengkap.

### 16.1 Kontrak yang Diterapkan

| Task | Komponen / Berkas | Kontrak yang Diterapkan |
| --- | --- | --- |
| **T19** | `EditWorkoutViewModel.kt` (`RawSetTargetDraft`, `RawExerciseConfig`, `DraftRow`, `addSetRow`, `removeSetRow`, `updateSetRow`) | Menyimpan dynamic set rows berdasarkan `row_id` stabil di dalam `DurableRoutineDraft` (`SavedStateHandle`). Operasi tambah menghasilkan UUID baru ber-rest 60 detik; edit memutasi hanya `row_id` sasaran; hapus membuang hanya `row_id` sasaran dan menomori ulang (`1..N`) tanpa mengubah nilai/ID baris lain atau otomatis membuat ulang 3 baris saat habis (`0` baris). |
| **T20** | `EditWorkoutViewModel.kt` (`defaultInitialRowCount`, `acceptSelection`, `toDraftRow`) | First insert dari Picker menghasilkan 3 baris untuk Strength, Isometric, dan Cardio `duration_only`, serta 1 baris untuk Cardio `distance_activity` dan `equipment_metrics`, seluruhnya dengan rest awal 60 detik. Pembukaan edit/recovery membaca `setTargets` tersimpan atau ekspansi deterministik `LegacyTargetAdapter.expand` tanpa pernah menjalankan ulang default 3/1 atau mereset rest `0`. |
| **T21** | `EditWorkoutScreen.kt` (`RoutineExerciseEditor`, `RoutineSetField`) | Menghapus input jumlah set manual dan selector tracking mode. Merender baris dinamis sejajar horizontal: Strength `Set \| Beban (kg) \| Reps \| Rest (s)` + tombol hapus baris; Cardio/Isometric `Set \| Durasi (HH:MM:SS) \| Rest (s)` + tombol hapus baris, disertai tombol `+ Tambah Set` dan state kosong inline (`routine_empty_sets_error`). |
| **T22** | `DurationInput.kt`, `EditWorkoutViewModel.kt`, `EditWorkoutScreen.kt` | Validasi draft per baris dan exercise: beban `0..1000` kg (maksimal 2 desimal, `0` sah, kosong tidak sah), target reps `1..100`, rest `0..600` detik, durasi `HH:MM:SS` positif `1..86400` detik (`MM` dan `SS` `00..59`, menolak `MM:SS` seperti `01:30`), dan jumlah baris `1..20`. Raw input invalid tetap tersimpan di draft melintasi reorder, kunjungan picker, dan process recreation. |
| **T23** | `EditWorkoutViewModel.kt` (`CommandExercise`, `SaveCommand`, `saveChanges`), `DemoRoutineRepository.kt` | `SaveCommand` menyimpan array `setTargets` lengkap (`row_id`, `set_number` `1..N`, `weight`, `reps`, `duration_seconds`, `rest_seconds`) dengan `measurementVersion = 3` beserta metadata kapabilitas exercise sebelum dispatch RPC `save_template_revision`. Mempertahankan `requestId` dan mengunci draft saat outcome unknown (`Network`/`Server`) untuk replay identik, mempertahankan draft saat gagal validasi/konflik, dan menjaga state canonical saat batal. |
| **T24** | `ExerciseSelectionViewModel.kt`, `ExerciseSelectionScreen.kt`, `RoutineFlowManager.kt` | Memisahkan `memberIds` (anggota rutinitas/draft saat ini) dan `selectedNewIds` (pilihan tambahan baru). Mencegah duplikasi dan replay `resultId`, menghitung CTA hanya dari tambahan baru, mereset hanya pilihan baru, menghapus badge kategori/modalitas dan teks mode dari `ExercisePickerRow` sesuai `Of1nW`, serta tetap meneruskan `trackingProfile` dan `supportedMetrics` melalui `SavedExercise`. |
| **T25** | `WorkoutDetailScreen.kt` (`RoutineExerciseRow`, `formatRoutineTargetSummary`) | Menampilkan hanya gambar kategori otot existing, nama exercise, dan ringkasan target tersimpan tepat di bawah nama sesuai `njlmZ`. Mendukung format homogen (`3 x 8 reps`, `3 set · 60 s`, `1 set · 30 min`) dan heterogen (`3 set · 12/10/8 reps`, `3 set · 60/90/60 s`, `2 set · 45/90 s`) tanpa menampilkan beban, rest, awalan kategori otot, atau badge tambahan. |

## 17. Revisi v1.5 — Active Session Semi-Offline, Timer Monotonic, dan Batch Sync

**Status: SPESIFIKASI (2026-11-08), belum diimplementasikan.** Baseline: T01–T25 selesai; Room v10; writer Android v3 belum aktif. Bagian ini mengikat T26–T38 (TASKS Phase 4–5) dan memperbarui keputusan v1.4 yang bertentangan (ditandai di §0, §1, §4.2, §4.2.2, §6.1, §6.2, §7.2). Bagian lain v1.4 tetap berlaku.

**Tujuan:** Active Workout memakai Room sebagai sumber utama dan tetap berjalan tanpa internet; semua timer akurat saat Pause/Resume; backend hanya menerima **satu aggregate workout lengkap** setelah Finish.

**Catatan baseline (VERIFY saat implementasi):** `core/timer/*` (`RestTimerCoordinator`, `AndroidRestTimerStore`) dan `ActiveSetRow` sudah memakai `elapsedRealtime`; belum ada representasi rest aktual di model, Room, DTO, maupun RPC. Task T28/T29 harus mengaudit jalur existing (termasuk `WorkoutService`, stopwatch global di `ActiveWorkoutViewModel`) sebelum menambah state baru, bukan menduplikasi.

### 17.1 Urutan dan dependensi

**Urutan eksekusi (dikoreksi):** T26 snapshot → T27 pemisahan state → T28 timer monotonic → T29 Pause/Resume → T30 completion → T31 rest per target → T32 rest aktual → T33 atomic/recovery → T34 persist Room-first → **T37 kontrak Room v11 + backend rest aktual** → T35 finish atomik → T36 batch sync → T38 statistik/UI. Nomor task tidak berubah; T35 membutuhkan kolom Room v11 dari T37, sehingga T37 (migrasi Room dan SQL, termasuk deploy backend) mendahului T35/T36. Sebelum T32 selesai menyimpan outcome di JSON sesi, kolom Room v11 belum diperlukan; outcome runtime hidup di `sessionDataJson`. T39–T43 (UI row, cardio metrics, mutasi set, importer, estimasi) berjalan paralel menurut dependensi. **Gate writer:** aggregate **tidak boleh** memuat `rest_outcome`, `paused_elapsed_ms`, atau `active_elapsed_ms` sebelum backend T37 deployed dan tervalidasi (G-gate seperti §14); T35 hanya menulis kolom lokal v11, dan encoder T36 menghasilkan field tersebut hanya untuk payload v3 setelah gate lolos. Payload legacy tidak berubah.

### 17.2 Pemisahan state

| State | Isi | Lokasi | Ditulis ke Room |
| --- | --- | --- | --- |
| `set_targets` / `extra_set_targets` | Konfigurasi routine awal + tambahan active, rest target | Snapshot `ActiveSessionEntity` | Saat start / tambah set |
| `sets` | Hasil per `set_id`: `DRAFT`/`COMPLETED`, nilai, `target_row_id` | Snapshot sesi | Setiap commit edit/complete/undo |
| `executionTimer` | Per set: `accumulatedMs`, `anchorElapsedMs?`, status | Runtime sesi | Hanya transisi Start/Pause/Resume/Stop |
| `restTimer` | Satu aktif: `set_id` pemicu, target s, `accumulatedMs`, anchor/deadline, boot identity | Runtime sesi + store timer existing | Hanya Start/Pause/Resume/End |
| `pauseState` | `paused`, `pausedAtElapsedMs?`, `pausedTotalMs` | Runtime sesi | Hanya Pause/Resume |
| Rest outcome | `rest_elapsed_ms`, `rest_end_reason` per `set_id` | Result set (setelah rest berakhir) | Sekali saat rest berakhir |

Countdown tidak pernah ditulis ke measurement atau target; nilai tick hidup di memori/Compose dan dihitung ulang dari anchor.

**Kepemilikan execution timer (keputusan):** satu sesi memiliki **paling banyak satu** execution timer aktif, terikat ke satu `set_id` (field `executionTimer.setId`). Start pada set lain saat ada timer aktif/paused ditolak dengan pesan (user harus Complete atau Stop set tersebut dahulu); tidak ada timer paralel. Elapsed disimpan pada set pemilik; Complete hanya membekukan dan menyimpan durasi untuk `set_id` pemilik. Undo set pemilik membuang timer dan elapsed-nya; Undo/Complete set lain tidak menyentuhnya. Hapus draft set pemilik membuang timernya. Process death/restart memulihkan timer dengan `set_id` yang sama; timer tanpa pemilik valid dibersihkan tanpa menulis durasi ke set lain.

### 17.3 Timer monotonic, Pause, Resume

- **Tiga durasi berbeda (jangan dicampur):** (a) `duration_seconds` set = durasi eksekusi aktif set itu (tanpa Pause, tanpa rest); (b) `active_elapsed_ms` sesi = **seluruh waktu sesi tanpa Pause, termasuk rest dan perpindahan** = `(end−start) − paused_elapsed_ms − segmen tak terbukti (§17.5)`; (c) durasi sesi gross = `end−start`. Server hanya memaksakan `paused + active ≤ gross (+1 s toleransi)`; `Σ durasi set + Σ rest aktual ≤ active` **tidak** dipaksakan karena durasi set yang diisi manual tidak terikat jam sesi.
- Rumus: `elapsed(now) = accumulatedMs + (running ? now − anchorElapsedMs : 0)` dengan `now = SystemClock.elapsedRealtime()`. Tick UI menghitung ulang dari state memori; **tidak ada Room UPDATE per detik**.
- Transisi bermakna yang menulis Room: Start, Pause, Resume, Stop/Complete, rest end. Wall clock hanya untuk `start_time`/`end_time` tampilan, bukan untuk elapsed.
- Pause global membekukan execution dan rest aktif: `accumulatedMs += now − anchor`, anchor dihapus, `pausedAtElapsedMs = now`. Resume: `pausedTotalMs += now − pausedAtElapsedMs`, anchor baru `= now`; rest aktif memperoleh deadline baru `= now + sisa`. Alarm/notifikasi rest existing dibatalkan saat Pause dan dijadwalkan ulang saat Resume.
- Background tanpa Pause: timer tetap berjalan (`elapsedRealtime` mencakup deep sleep). Mutasi/completion terkunci saat paused (§4.2.1).
- **Contoh:** 60 s aktif + 30 s pause + 20 s aktif → durasi set **80 s**, `paused_elapsed_ms=30000`; bukan 110 s. Bila setelah itu rest 35 s aktif (Skip), `active_elapsed_ms ≥ 115000` (80 s set + 35 s rest), bukan 80000; gross ≥ 145000.

### 17.4 Completion, durasi aktual, dan rest aktual

- Selama `DRAFT` nilai boleh berubah dan tidak masuk statistik. Complete memvalidasi sesuai snapshot; untuk set berdurasi, stopwatch dibekukan dan `duration_seconds` hasil = **durasi aktif aktual** (bukan target); hasil + `is_completed=true` + pending rest trigger commit **satu transaksi**. Strength tidak memakai durasi eksekusi sebagai hasil. Double Complete = no-op; Undo → `DRAFT`, nilai dipertahankan, rest outcome set itu dibuang bila ada, countdown yang cocok dihentikan.
- Rest dimulai hanya setelah commit Complete sukses; target `rest_seconds` dari `target_row_id`; 0 → tanpa countdown. Satu countdown aktif per sesi.
- **Outcome rest** (hanya saat rest berakhir): `EXPIRED` → `rest_elapsed_ms` = durasi aktif yang tercapai pada deadline (≈ target×1000, tanpa interval Pause); `SKIPPED` → durasi aktif sampai Skip. Dicatat sekali per `set_id`, terkait set pemicu, tanpa mengubah `rest_seconds`.
- **Tidak ada outcome** bila rest dibatalkan, digantikan complete set lain, di-undo, atau diputus rekonsiliasi reboot (§17.5). **Keputusan:** Finish saat rest masih berjalan menghentikan rest **tanpa outcome**; `SKIPPED` hanya dicatat bila user benar-benar menekan Skip, dan `EXPIRED` hanya bila deadline tercapai.
- **Contoh:** target 90 s, Skip setelah 35 s aktif → `rest_elapsed_ms=35000`, `rest_end_reason=SKIPPED`, `rest_seconds` target tetap 90.

### 17.5 Atomic completion dan recovery

- Kunci stabil `(session_id, exercise_id, set_id)`; trigger rest memuat anchor/deadline monotonic, accumulated, pause state, **boot identity**. `handled` trigger diset setelah diproses → tidak dijalankan ulang. Process death: baca sesi yang sama, tanpa ID baru; countdown dihitung dari state tersimpan, bukan reset ke target (pada boot sama: sisa `max(0, ceil((deadline−now)/1000))`).
- **Rest sudah lewat deadline saat proses mati, boot sama:** recovery memproses expiry **tepat satu kali** dari deadline tersimpan (trigger belum `handled`): menyimpan outcome `EXPIRED` dengan `rest_elapsed_ms` = durasi aktif sampai deadline (akumulasi tersimpan + sisa sampai deadline, tanpa Pause), menandai trigger handled, tanpa memulai ulang 90 s dan tanpa alert di luar kebijakan keterlambatan existing (§4.2.2). Replay recovery tidak membuat outcome kedua.
- **Reboot / boot identity berbeda:** continuity monotonic tidak dapat dibuktikan → elapsed segmen berjalan sejak anchor terakhir **tidak dikarang** dari wall clock. Pulihkan sebagai kondisi *perlu rekonsiliasi*: sesi, draft, completed sets, dan **elapsed terakhir yang valid (akumulasi sampai transisi tersimpan terakhir)** dipertahankan; timer berjalan berhenti (tidak dihitung), rest dibatalkan tanpa outcome, user dapat Resume dengan anchor baru. Segmen tak terbukti tetap masuk durasi sesi gross (`end−start`) tetapi tidak ke `active_elapsed_ms`. **TODO/VERIFY:** apakah penanda rekonsiliasi dikirim ke backend; default v1.5 = hanya lokal, tanpa field payload baru.
- Persist gagal: UI kembali ke state Room terakhir, tidak menyalakan timer seolah sukses; kegagalan timer store tidak membatalkan hasil committed (§4.2.2).

### 17.6 Persist Room-first, Finish, dan batch sync

- Semua edit, add/remove set, completion, undo, Pause/Resume, dan transisi timer dipersist ke Room; offline tidak memblokir Complete. Tidak memakai RPC `update_active_session` per perubahan lokal; sesi v1/v2 tetap terbaca (codec existing).
- **Finish** (T35): minimal satu completed set; bekukan timer aktif; satu transaksi `WorkoutLogEntity` + `ExerciseLogEntity` + `WorkoutSetEntity` (hanya completed; rest outcome hanya yang valid terkait completed set); simpan template ref, revision, snapshot target, versi measurement, ID stabil, `paused_elapsed_ms`, `active_elapsed_ms`; `PENDING_SYNC`; hapus active session hanya jika commit sukses. Offline tetap menghasilkan histori lokal.
- **Sync** (T36): setelah Finish bangun **satu** payload aggregate dari data committed → RPC existing `persist_local_workout_aggregate`. Payload immutable; retry memakai payload/workout ID/request identity yang sama; `SYNCED` hanya setelah ack valid; kegagalan jaringan mempertahankan data lokal. Tidak ada upload per set/measurement.

**Bentuk logis payload** (nama field final harus diselaraskan dengan envelope RPC existing; `rest_outcome` adalah **ekstensi T37**, bukan field yang dijamin diterima backend v3 hari ini):

```json
{
  "measurement_version": 3,
  "workout_id": "session-uuid",
  "template_id": "routine-id",
  "template_revision": 7,
  "session": {"start_time": "...", "end_time": "...", "paused_elapsed_ms": 30000, "active_elapsed_ms": 115000},
  "exercises": [{
    "exercise_id": "ex_core_1",
    "tracking_type": "DURATION",
    "set_targets": [{"row_id": "r1", "set_number": 1, "duration_seconds": 90, "rest_seconds": 90}],
    "sets": [{
      "set_id": "stable-set-uuid", "target_row_id": "r1", "is_completed": true,
      "duration_seconds": 80,
      "rest_outcome": {"elapsed_ms": 35000, "end_reason": "SKIPPED"}
    }]
  }]
}
```

Makna: target 90 s, aktual 80 s (30 s Pause dikeluarkan); rest target 90 s, Skip pada 35 s aktif; `active_elapsed_ms=115000` = 80 s set + 35 s rest (waktu sesi tanpa pause, bukan durasi set); set non-completed tidak dikirim; seluruh objek dikirim setelah Finish. Contoh disederhanakan (field weight/reps/null mengikuti §6.3).

### 17.7 Kontrak backend dan Room untuk rest aktual (T37)

- **Tabel existing, kolom additive, nullable:** `workout_sets.rest_elapsed_ms BIGINT`, `workout_sets.rest_end_reason TEXT`; durasi sesi `workout_logs.paused_elapsed_ms`, `workout_logs.active_elapsed_ms` (nama final ditetapkan di §17.11). CHECK bersyarat: kedua field rest null bersama atau terisi bersama; `rest_elapsed_ms ≥ 0`; `rest_end_reason ∈ {EXPIRED, SKIPPED}`; outcome hanya pada `is_completed=true`. Tanpa tabel/service baru.
- **Room v10 → v11** (`MIGRATION_10_11`, additive, tanpa destructive fallback): kolom baru null pada histori, tidak ada backfill palsu; PK, FK, sync status, pending operation, dan JSON sesi lama dipertahankan byte-for-byte. Codec (`WorkoutSessionCodec`, `WorkoutAggregatePayloadCodec`, DTO) membedakan payload dengan/tanpa `rest_outcome`; payload pending lama tidak ditulis ulang.
- **Backend:** migrasi baru (tidak mengedit migrasi yang sudah deployed) memperluas `persist_local_workout_aggregate` untuk mengenali outcome; menolak set ID tak dikenal, durasi negatif, end_reason di luar enum, pasangan tak lengkap, atau outcome pada set non-completed. `get_workout_detail` dan read-back mengembalikan outcome; payload v1/v2/v3 lama dan receipt terbit tetap valid dan replay immutable. Pola deployment: backup, rehearsal terisolasi, ledger (seperti §14).
- Round-trip Room → Backend → Room mempertahankan nilai dan relasi; `rest_seconds` target tidak berubah arti.

### 17.8 Acceptance tambahan A-22–A-32

| ID | Skenario | Hasil yang diharapkan |
| --- | --- | --- |
| A-22 | Start routine, lalu edit routine/katalog. | Snapshot sesi (target, rest, metadata, `template_id`/revision, set ID) tidak berubah; sesi berjalan tanpa internet. |
| A-23 | Timer berjalan 5 menit, amati Room. | Tidak ada UPDATE per detik; hanya transisi Start/Pause/Resume/Stop; tidak ada request backend. |
| A-24 | 60 s aktif, Pause 30 s, aktif 20 s, Complete. | `duration_seconds=80`, `paused_elapsed_ms=30000`; rest aktif ikut beku selama Pause. |
| A-25 | Edit draft set, Complete, Undo, edit, Complete lagi; double tap. | Satu hasil `set_id`; read-only saat completed; statistik 1→0→1; tidak ada duplikasi. |
| A-26 | Rest target 90, Skip pada 35 s aktif; ulang dengan expired. | Skip → 35000 ms `SKIPPED`; expired → ≈90000 ms `EXPIRED`; target tetap 90; tanpa Pause dihitung. |
| A-27 | Rest berjalan lalu digantikan complete set lain / Undo / rest 0. | Tidak ada outcome palsu; satu countdown aktif; rest 0 tanpa countdown. |
| A-28 | Process death di antara commit completion dan timer store; boot sama. | Sesi/ID sama; countdown lanjut dari deadline asal (bukan 90); trigger tidak diulang. |
| A-29 | Reboot saat timer berjalan. | Tidak ada elapsed karangan; sesi pulih berstatus perlu rekonsiliasi; rest dibatalkan tanpa outcome; data committed utuh. |
| A-30 | Mode pesawat di tengah workout dan saat Finish. | Complete tetap berhasil; Finish menulis histori lokal `PENDING_SYNC`; active session terhapus hanya setelah commit. |
| A-31 | Online kembali; ack hilang lalu retry. | Satu RPC aggregate; payload/workout ID/request identity sama; receipt sama; `SYNCED` setelah ack; kegagalan jaringan menjaga data lokal. |
| A-32 | Round-trip rest outcome; payload lama tanpa `rest_outcome`; set ID tak dikenal/durasi negatif. | Room → Backend → Room identik; payload lama tetap terbaca dan immutable; input invalid ditolak tanpa mengubah data. |

### 17.9 Batas write, gate, dan Definition of Done

| Peristiwa | Room | Backend |
| --- | --- | --- |
| Timer tick tiap detik | Tidak menulis | Tidak mengirim |
| Start/Pause/Resume timer | Simpan state runtime | Tidak mengirim |
| Ubah angka set | Simpan draft | Tidak mengirim |
| Complete/Undo set | Commit hasil/status (+ trigger rest) | Tidak mengirim |
| Rest expired/Skip | Simpan outcome aktual sekali | Tidak mengirim |
| Finish workout | Commit aggregate `PENDING_SYNC` | Tidak harus online |
| Koneksi kembali | Data lokal tetap | Kirim satu batch aggregate |
| RPC berhasil | Tandai `SYNCED` | Simpan satu workout atomik |
| RPC gagal | Tetap `PENDING_SYNC`/status error | Retry sesuai kebijakan |

**Gate:** writer Android v3 tidak diaktifkan sebelum alur Room-first (T26–T34), finalisasi completed-only (T35), dan aggregate upload lengkap (T36) terhubung, serta kontrak rest aktual (T37) deployed.

**Definition of Done:** tidak ada write DB atau request backend per detik · Pause membekukan semua waktu relevan dan Resume tidak menghitung interval pause · rest expired menyimpan durasi tercapai, Skip menyimpan elapsed aktual · stopwatch membeku pada Complete · hanya completed sets berkontribusi · sesi mempertahankan `template_id`, snapshot, dan ID stabil · offline tidak menghilangkan data committed · Finish offline menghasilkan histori lokal dan aggregate pending utuh · sync per-workout satu payload immutable · backend menerima, menyimpan, dan mengembalikan nilai serta relasi yang sama.

**Item terbuka (TODO/VERIFY):** (1) ~~nama final field~~ — ditetapkan di §17.11; (2) ekspos penanda rekonsiliasi reboot ke backend; (3) T39–T43 ikut dimutakhirkan bila kontrak di atas berubah.

### 17.10 Catatan implementasi T26–T34 (2026-11-08)

Keputusan yang diambil saat implementasi (melengkapi §17.2–17.5; bukan perubahan kontrak):

- **Rest yang di-pause** disimpan sebagai `TimerStatus.PAUSED` + `pausedRemainingMs` (durasi, tidak terikat boot), sehingga tetap valid setelah reboot; Resume membuat deadline baru dan mengunci `adjustedDurationMs` agar kenaikan `generation` tidak terbaca sebagai +30 s.
- **Outcome rest** diputuskan sekali di `RestTimerCoordinator` (`outcomeReason`/`outcomeElapsedMs`) lalu dikirim at-least-once ke sesi (`recordRestOutcome` → `withRestOutcome`, idempoten). Deadline yang terlewat jauh pada boot sama tetap menghasilkan `EXPIRED` walau alert sudah terlalu terlambat; replaced/undo/finish/boot berubah/sesi invalid tidak menghasilkan outcome.
- **Waktu sesi** memakai `sessionStopwatch` (aktif, termasuk rest) dan `pauseStopwatch` (hanya saat pause). Karena tick tidak lagi menulis Room, reboot kehilangan segmen stopwatch sejak transisi terakhir dan menandai rekonsiliasi; process death pada boot sama tidak kehilangan waktu.
- **Durasi set:** nilai durasi yang diisi manual dianggap hasil user; jika stopwatch dipakai, durasi aktual stopwatch yang disimpan. Target hanya prefill draft.
- **Gate:** `ActiveSessionV3Gate` (default off) menolak start sesi v3 di produksi sampai T48; sesi legacy v2 tidak berubah perilakunya (Pause saat rest tetap diblokir di v2).
- Temuan: ticker sebelumnya menulis Room tiap detik selama stopwatch berjalan (`checkpointExecutionStopwatches`); dihapus dan diganti derivasi in-memory.

### 17.11 Implementasi T37 — Room v11 dan migrasi backend (2026-11-08)

**Status: DIIMPLEMENTASIKAN, DIREHEARSAL, dan DEPLOYED ke Supabase live pada 2026-11-08 (§17.13).**

**Kontrak wire final (flat, sejajar field hasil lain; bukan objek `rest_outcome` bersarang):**

| Level | Field | Aturan |
| --- | --- | --- |
| Set (`p_sets[]`) | `rest_elapsed_ms` (integer 0..86.400.000), `rest_end_reason` (`EXPIRED`/`SKIPPED`) | Keduanya atau tidak sama sekali; hanya pada set completed v3; set tak dikenal/outcome tanpa set completed ditolak `PT400`. |
| Workout (`p_workout`) | `paused_elapsed_ms`, `active_elapsed_ms` (integer 0..172.800.000) | Keduanya atau tidak sama sekali; `paused + active ≤ (end−start) + 1 s`. |

Penyimpanan (kolom additive, nullable, tanpa tabel baru): `workout_sets.rest_elapsed_ms BIGINT`, `rest_end_reason TEXT`; `workout_logs.paused_elapsed_ms BIGINT`, `active_elapsed_ms BIGINT`; CHECK menjaga pasangan, rentang, enum, dan `measurement_version=3`/`is_completed`. `rest_seconds` target (di snapshot `input_defaults`) tidak disentuh.

**Backend** — `supabase/migrations/20261108000100_rest_outcome_contract.sql` (menggantikan fungsi lewat `CREATE OR REPLACE`, tidak mengedit migrasi lama): `validate_result_v3` (whitelist + validasi), `insert_workout_v3` (validasi + insert), `persist_local_workout_aggregate` (jalur legacy menolak field baru, bukan membuangnya), `workout_summary` dan `get_workout_detail` (read-back hanya untuk v3); `get_workout_sync_page` otomatis memuat kolom baru. Receipt/replay tidak berubah.

**Android** — Room **v11** (`MIGRATION_10_11`, `ALTER TABLE ADD COLUMN` nullable; terdaftar di `DatabaseModule`; schema `11.json`), entity/DTO/`RemoteSnapshotImporter`/`SyncManager`/read-mapping membawa field baru, `WorkoutAggregatePayloadCodec` menulis field hanya bila ada pada payload v3 (legacy/draft/pasangan tak lengkap/negatif ditolak). **Belum:** `finishWorkout` belum mengisi `paused/active_elapsed_ms` (T35); kolom outcome set sudah dipetakan.

**Verifikasi (lokal, bukan live):** rehearsal PostgreSQL 17 lokal dari **restore backup `backup-20261106T131705Z`** (161 exercise, 19 workout, 121 set, 3 receipt) + 12 migrasi T11 + migrasi T37: migrasi berhasil; jumlah baris dan hash receipt identik sebelum/sesudah; `rest_outcome_contract.sql` PASS (simpan, 14 payload ditolak, legacy menolak, round-trip detail + sync page, CHECK tabel, replay identik/mismatch) dan test v3 lama PASS (`workout_results_v3`, `active_session_v3`, `local_workout_aggregate_v3`, `workout_read_contract_v3`, `legacy_snapshot_metadata`, `routine_revision_targets_v3`, `routine_rest_contract`). `phase2_verification_regressions.sql` gagal 1 kasus pada rehearsal **sebelum maupun sesudah** migrasi T37 (lingkungan scaffold lokal; tidak dikaitkan dengan T37, belum diselidiki). Android: unit demo 322 / production 316 lulus; migrasi Room 10→11 dan 6→11 + data/JSON sesi utuh lulus di emulator.

> **Dipindahkan ke repo backend.** §17.12–§17.13 Urutan deploy dan deploy live T37 — lihat `imfit-supabase/docs/plans/ARCHITECTURAL_EXERCISES_BACKEND.md` (repo `imfit-supabase`).

### 17.14 Bukti end-to-end T35–T37 (2026-11-08)

`app/src/androidTestProduction/.../workspace/RestOutcomeEndToEndTest.kt` dijalankan pada emulator (flavor production, backend **live**, akun uji; kredensial dibaca dari file sementara di perangkat dan dihapus sesudahnya). Hasil: **PASS** (15 s). Rantai yang dibuktikan: routine v3 (rest target 90/0/60) → start (gate dinyalakan hanya selama test) → timer eksekusi ±3 s → Complete (durasi aktual 2–5 s, bukan target 60 s; trigger rest 90 s) → outcome rest `SKIPPED` 2000 ms → Pause ±2 s/Resume → set rest 0 tanpa trigger, set ketiga tetap draft → Finish hanya ke Room (`PENDING_SYNC`; server belum memiliki workout) → satu upload aggregate → server menyimpan `rest_elapsed_ms`/`rest_end_reason`/`paused_elapsed_ms`/`active_elapsed_ms` dan snapshot target tetap 90/0/60 → retry payload identik = receipt identik → data lokal dihapus lalu di-hydrate dari server: outcome, durasi, dan ID set kembali identik, set draft tidak ada.

Sisa data uji di akun tes: satu workout `d8692a3a-dd04-4cde-8f2f-3fd8d0e02cb7` (riwayat immutable; routine fixture sudah di-soft-delete). Writer v3 tetap **off** untuk pengguna (gate default off) sampai T38/T39–T43 dan cutover T48.

### 17.15 Phase 5B dan penutupan T26–T32, T34, T39–T43 (2026-11-08)

Rujukan UI dibaca read-only dari Pencil MCP (`TXyaw` Sesi Aktif: baris set, teks `Rest target: N s`, Delete terkunci saat completed, label metrik `Kalori (kcal)`, `Jarak (km)`, `Kecepatan (km/h)`, `Lap / Rep`, `Incline (%)`, petunjuk `Metrik opsional · kosong = tidak dicatat`). Implementasi: `ActiveSetRow` (rest target read-only, undo, metrik cardio dinamis), `ActiveExerciseCard`/`ActiveWorkoutScreen` (teruskan metadata snapshot dan callback undo), dialog rest dengan Jeda/Lanjutkan, `ExerciseLog.addV3Set`, `estimateRoutineDurationMinutes`, metrik Waktu aktif di Summary, banner rekonsiliasi. Verifikasi: unit demo 334 / production 328 lulus; Compose `ActiveSetRowV3UiTest` (8) dan `WorkoutSummaryActiveTimeTest` (2) lulus; suite instrumentasi penuh 139 dari 140 lulus.

**Satu kegagalan di luar lingkup (sudah selesai 2026-11-22, §18.5):** `HomeScreenPresentationTest.homeLastWorkoutCardRendersThreeColumnLegacyMultiModalSummary` gagal karena ekspektasi usang (UI memakai `kg·repetisi`); test diperbarui dan lulus.

**Masih terbuka:** T33 (test kill proses nyata), T38 (History/Progress waktu aktif + audit volume), lalu T44–T49 (integrasi, kompatibilitas, build rilis, cutover T48, finalisasi).

## 18. Verifikasi lokal penuh — 2026-11-22

Tujuan: membuktikan seluruh kontrak T01–T43 berjalan pada Supabase **lokal** (bukan produksi) dengan emulator Android. Tidak ada request ke Supabase produksi; `local.properties` hanya dialihkan sementara ke `http://10.0.2.2:54321` dan dipulihkan setelahnya.

### 18.1 Lingkungan

| Komponen | Nilai |
| --- | --- |
| Stack | Supabase CLI 2.122.0, PostgreSQL 17.11, Docker via colima; service dibatasi `127.0.0.1` |
| Emulator | `Pixel_5_API_34`, flavor `production` (backend lokal) dan `demo` |
| Akun uji | dibuat di GoTrue lokal; kredensial dikirim lewat file sementara di perangkat dan dihapus setelahnya |

### 18.2 Catatan setup (penting untuk reproduksi)

Replay 32 migration dari database kosong **tidak berjalan apa adanya**: seed repo (`20260828130132_imfit_catalog_seed.sql`) hanya berisi 81 exercise, sedangkan migration `20261101000100` mewajibkan katalog live 161 exercise. Cara yang dipakai: terapkan 16 migration pertama (sampai `20261031154000`), muat **hanya tabel katalog** (`muscle_categories` 8 baris, `exercises` 161 baris, tanpa data user) dari backup `backup-20261106T131705Z`, lalu terapkan 16 migration sisanya (T11 dan T37). Hasil: ledger 32 migration; katalog 138 Strength, 2 Isometric, 12 Cardio, 9 Conditioning (sesuai §11.3). Database lokal bersifat sementara.

> **Dipindahkan ke repo backend.** §18.3 Hasil SQL test (`supabase/tests`) — lihat `imfit-supabase/docs/plans/ARCHITECTURAL_EXERCISES_BACKEND.md` (repo `imfit-supabase`).

### 18.4 Android

| Pemeriksaan | Hasil |
| --- | --- |
| Unit `testDemoDebugUnitTest` | **334 PASS**, 0 gagal |
| Unit `testProductionDebugUnitTest` | **328 PASS**, 0 gagal |
| Instrumentasi demo (emulator) | 141 test: 127 PASS, 13 dilewati, 1 gagal (Home, §18.5; lulus 4/4 setelah perbaikan) |
| E2E production ke Supabase lokal: `RestOutcomeEndToEndTest` | PASS (routine v3 → start → timer → Complete → rest outcome → Pause/Resume → Finish hanya Room → satu upload aggregate → read-back identik) |
| E2E production: `AuthenticatedWorkspaceIntegrationTest` | PASS 2/2 setelah perbaikan §18.5 |
| `RestTimerProductionReleaseTest` (16) | **Tidak dijalankan**: hanya valid pada build `productionRelease` ber-minify (asersi "Must test minified productionRelease") |

### 18.5 Temuan dan perbaikan

1. **Bug aplikasi:** `WorkoutRemoteDataSource.fetchLatestCompletedWorkoutLog` memakai `Instant.parse` yang gagal pada timestamp `…+00:00` di emulator API 34; Home diam-diam jatuh ke `LocalFallback`. Diganti `OffsetDateTime.parse(...).withOffsetSameInstant(UTC)`. Dampak pada produksi belum diverifikasi.
2. **Test usang diperbarui:** Home mengharapkan `400 kg` (UI kini `400 kg·repetisi`); `AuthenticatedWorkspaceIntegrationTest` mengharapkan `restSeconds=30` dari writer scalar (rest rutin kini runtime-only, default 60) dan membangun payload agregat manual berbeda dari `WorkoutAggregatePayloadCodec` sehingga ditolak `IDEMPOTENCY_MISMATCH` (perilaku server benar; helper kini memakai codec produksi); `phase1_assertions.sql` (§18.3).

### 18.6 Belum terbukti

Acceptance A-01–A-32 secara penuh (T45), kill proses nyata (T33), mode pesawat literal, layout 360/412, build rilis ber-minify dan test timer rilis (T47), backward compatibility penuh v1/v2 (T46), dan cutover writer v3 (T48). Semua tetap terbuka di TASKS.
