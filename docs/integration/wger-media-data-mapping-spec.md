# Integration & Data Mapping Spec: Media wger, Diagram Otot & Lokalisasi ID

> **Cakupan:** Integrasi lintas repositori antara `imfit-supabase` (branch `hybrid`) dan `imfit-mobile` (Android Kotlin + Jetpack Compose, branch `hybrid`).
> **Status:** Draft Arsitektur — siap dieksekusi setelah kurasi aset dan audit per-item selesai.

---

## 1. Arsitektur Integrasi End-to-End

Aplikasi Android **tidak pernah** menghubungi REST API publik `wger.de` saat runtime. Seluruh pengambilan teks dan aset wger dilakukan satu kali di fase kurasi (*build-time*) oleh tim, diverifikasi lisensinya, diterjemahkan, lalu didistribusikan melalui dua jalur terpisah:
- **Aset media biner** (SVG otot utuh, animasi `.lottie`, WebP/ikon fallback) di-bundel ke dalam APK/AAB Android.
- **Metadata katalog, pemetaan otot, daftar media, dan teks terjemahan Bahasa Indonesia** disimpan di `imfit-supabase` dan disinkronkan ke Room (`IMFITDatabase`) di Android.

```mermaid
flowchart LR
    subgraph Kurasi ["Fase Kurasi Lokal (Build-Time)"]
        W["wger API / Repo SVG"] -->|"Filter CC BY-SA 4.0 / CC0<br/>Cek SHA-256 & Bebas AGPL"| A["Audit & Kurasi Aset"]
        L["LottieFiles / Wikimedia"] -->|"Audit Lisensi & Bebas Wajah/Logo"| A
        A -->|"Teks EN/DE → Terjemahan ID (Glosarium)"| S["Seed SQL & Snapshot JSON"]
        A -->|"File SVG Utuh + .lottie + WebP"| B["Bundel Aset Android"]
    end

    subgraph Runtime ["Fase Runtime (Produksi)"]
        S -->|"Seed Idempoten"| SB[("imfit-supabase<br/>exercises + ref_*")]
        B -->|"APK / AAB"| APP["imfit-mobile (Kotlin + Compose)"]
        SB -->|"PostgREST / RPC (JWT authenticated)"| APP
        APP -->|"Cache Lokal"| RM[("Room DB + assets/data/")]
        RM -->|"Coil 3 (coil-svg) + Lottie"| UI["MuscleDiagram & MediaView"]
    end
```

---

## 2. Isolasi Aset & Kepatuhan Lisensi

### 2.1 Batas Koleksi vs Adaptasi (`CC BY-SA 4.0`) & Anti-`AGPL-3.0`

| Skenario di Proyek IMFIT | Status Hukum | Konsekuensi & Keputusan |
| --- | --- | --- |
| Menyalin kode `.py`, `.js`, `.dart` (`wger-project/flutter`), SQL, atau `Dockerfile` wger | **Terlarang (`AGPL-3.0`)** | Dilarang keras. Seluruh skema SQL dan kode Kotlin ditulis 100% dari nol. |
| Mengedit warna HEX atau menambah label teks di dalam berkas `.svg` wger | **Adaptasi (`CC BY-SA 4.0`)** | **Dihindari.** Memicu pembuatan file turunan baru dan beban audit. |
| Menyimpan berkas `.svg` wger utuh tanpa ubah 1 byte pun, lalu mewarnai di Compose via `ColorFilter.tint` | **Koleksi** | **Dipilih.** File SVG 100% asli (SHA-256 cocok); kode aplikasi Kotlin tetap milik IMFIT. |
| Menerjemahkan nama/deskripsi/instruksi latihan wger ke Bahasa Indonesia | **Adaptasi (`CC BY-SA 4.0`)** | **Diterima dengan isolasi.** Wajib diberi atribut `license_spdx = 'CC-BY-SA-4.0'`, `is_adapted = true`, dan tersedia sebagai paket terjemahan terbuka. |
| Menulis instruksi orisinal IMFIT untuk latihan yang tidak berasal dari wger | **Karya Orisinal IMFIT** | Ditandai `origin_type = 'imfit_original'` dan bebas dari *ShareAlike*. |

### 2.2 Struktur Direktori Isolasi di Kedua Repo

**Di `imfit-mobile` (`hybrid`):**
Melanjutkan pola folder `app/src/main/assets/licenses/` (`inter-OFL.txt`, `lucide-LICENSE.txt`) dan `app/src/main/assets/muscle-categories/` yang sudah ada:

```text
app/src/main/assets/
  licenses/
    inter-OFL.txt
    lucide-LICENSE.txt
    wger-CC-BY-SA-4.0.txt             # Teks lisensi resmi untuk layar Lisensi & Kredit
  data/
    exercises_fallback_id.json        # Snapshot offline awal (sinkron dengan seed Supabase)
    attributions.json                 # Daftar kredit TASL untuk UI Lisensi & Kredit
  media/
    inhouse/                          # Aset orisinal IMFIT (opsional)
    lottie/                           # Animasi vektor .lottie (Lottie Simple License)
    webp/                             # Animated WebP loop 4-6 detik tanpa audio (<250 KB)
  third_party/
    wger_cc_by_sa/                    # ISOLASI KETAT CC BY-SA 4.0
      LICENSE-CC-BY-SA-4.0.txt
      NOTICE.md                       # Daftar kreator (license_author), URL sumber & catatan
      MANIFEST.json                   # Inventaris file + checksum SHA-256
      muscles/                        # File SVG wger UTUH (nama asli dipertahankan, mis. muscle-4.svg)
        muscular_system_front.svg
        muscular_system_back.svg
        muscle-4.svg
        ...
```

**Di `imfit-supabase` (`hybrid`):**
Mengikuti pola migrasi `supabase/migrations/<YYYYMMDDHHMMSS>_*.sql` yang sudah ada:

```text
supabase/
  migrations/
    <timestamp>_add_wger_catalog_metadata.sql   # DDL 4 tabel ref_* + index + RLS
    <timestamp>_upgrade_catalog_rpcs_l10n.sql   # Upgrade get_exercise_catalog_page + RPC baru
  seeds/
    third_party/
      wger_cc_by_sa/
        LICENSE-CC-BY-SA-4.0.txt
        NOTICE.md
        01_seed_ref_muscles.sql
        02_seed_ref_exercise_muscles.sql
        03_seed_ref_exercise_translations_id.sql
        04_seed_ref_exercise_media.sql
```

---

## 3. Skema Database (`imfit-supabase`)

### 3.1 Prinsip Desain Non-Destruktif
Tabel `public.exercises` di `imfit-supabase` sudah memakai PK `id VARCHAR` yang stabil (contoh: `ex_chest_4`, `ex_back_1`, `ex_cardio_1`) dan dirujuk langsung oleh `template_exercises`, `exercise_logs`, `workout_sets`, serta `active_sessions`.

Karena itu, **kita tidak membuat tabel `ref_exercises` tandingan dan tidak menyentuh tabel tracking**. Empat tabel referensi baru merujuk langsung ke `public.exercises(id)`.

### 3.2 DDL Migrasi (PostgreSQL / Supabase)

```sql
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';

-- 1. Taksonomi otot anatomi (dipetakan ke aset SVG wger yang utuh)
CREATE TABLE IF NOT EXISTS public.ref_muscles (
  slug TEXT PRIMARY KEY,
  wger_muscle_id INTEGER UNIQUE,
  name_en TEXT NOT NULL,
  name_id TEXT NOT NULL,
  short_name_id TEXT NOT NULL,
  body_side TEXT NOT NULL CHECK (body_side IN ('front', 'back')),
  svg_asset_path TEXT NOT NULL,
  source_url TEXT NOT NULL,
  license_spdx TEXT NOT NULL DEFAULT 'CC-BY-SA-4.0',
  license_url TEXT NOT NULL DEFAULT 'https://creativecommons.org/licenses/by-sa/4.0/',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. Relasi banyak-ke-banyak antara public.exercises dan public.ref_muscles
CREATE TABLE IF NOT EXISTS public.ref_exercise_muscles (
  exercise_id VARCHAR NOT NULL REFERENCES public.exercises(id) ON DELETE CASCADE,
  muscle_slug TEXT NOT NULL REFERENCES public.ref_muscles(slug) ON DELETE RESTRICT,
  role TEXT NOT NULL CHECK (role IN ('primary', 'secondary')),
  PRIMARY KEY (exercise_id, muscle_slug)
);

-- 3. Terjemahan & lokalisasi teks (audit lisensi & versi per baris)
CREATE TABLE IF NOT EXISTS public.ref_exercise_translations (
  exercise_id VARCHAR NOT NULL REFERENCES public.exercises(id) ON DELETE CASCADE,
  locale TEXT NOT NULL DEFAULT 'id',
  origin_type TEXT NOT NULL CHECK (origin_type IN ('wger', 'imfit_original', 'other_open')),
  wger_exercise_base_id INTEGER,
  name TEXT NOT NULL,
  summary TEXT,
  instructions JSONB NOT NULL DEFAULT '[]'::jsonb,
  safety_notes TEXT,
  translation_version INTEGER NOT NULL DEFAULT 1,
  source_revision TEXT,
  source_url TEXT,
  source_author TEXT NOT NULL,
  license_spdx TEXT NOT NULL,
  license_url TEXT NOT NULL,
  is_adapted BOOLEAN NOT NULL DEFAULT true,
  adaptation_note TEXT,
  review_status TEXT NOT NULL DEFAULT 'draft'
    CHECK (review_status IN ('draft', 'reviewed', 'approved')),
  reviewed_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (exercise_id, locale)
);

-- 4. Manifest media per latihan mengikuti tangga prioritas 1..4
CREATE TABLE IF NOT EXISTS public.ref_exercise_media (
  id TEXT PRIMARY KEY, -- format stabil: '<exercise_id>__<tier>__v<n>'
  exercise_id VARCHAR NOT NULL REFERENCES public.exercises(id) ON DELETE CASCADE,
  media_type TEXT NOT NULL
    CHECK (media_type IN ('video', 'animation', 'svg', 'fallback_text_only')),
  priority_rank SMALLINT NOT NULL CHECK (priority_rank BETWEEN 1 AND 4),
  delivery_mode TEXT NOT NULL DEFAULT 'bundled_asset'
    CHECK (delivery_mode IN ('bundled_asset', 'remote_url')),
  asset_path TEXT, -- NULL hanya bila media_type = 'fallback_text_only'
  checksum_sha256 TEXT,
  byte_size INTEGER,
  source_url TEXT,
  source_author TEXT,
  license_spdx TEXT NOT NULL,
  license_url TEXT NOT NULL,
  is_modified BOOLEAN NOT NULL DEFAULT false,
  modification_note TEXT,
  model_release_status TEXT NOT NULL DEFAULT 'not_applicable'
    CHECK (model_release_status IN ('not_applicable', 'verified', 'unverified_no_face')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ref_exercise_media_asset_path_check CHECK (
    (media_type = 'fallback_text_only' AND asset_path IS NULL)
    OR (media_type <> 'fallback_text_only' AND asset_path IS NOT NULL)
  )
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_ref_exercise_muscles_muscle
  ON public.ref_exercise_muscles(muscle_slug, role);
CREATE INDEX IF NOT EXISTS idx_ref_exercise_translations_locale_status
  ON public.ref_exercise_translations(locale, review_status);
CREATE INDEX IF NOT EXISTS idx_ref_exercise_translations_updated
  ON public.ref_exercise_translations(updated_at);
CREATE INDEX IF NOT EXISTS idx_ref_exercise_media_lookup
  ON public.ref_exercise_media(exercise_id, priority_rank);

-- Grants & RLS (selaras dengan 20260828130154_imfit_backend_hardening.sql)
REVOKE ALL PRIVILEGES ON TABLE
  public.ref_muscles,
  public.ref_exercise_muscles,
  public.ref_exercise_translations,
  public.ref_exercise_media
FROM anon, authenticated;

GRANT SELECT ON TABLE
  public.ref_muscles,
  public.ref_exercise_muscles,
  public.ref_exercise_translations,
  public.ref_exercise_media
TO authenticated;

ALTER TABLE public.ref_muscles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ref_exercise_muscles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ref_exercise_translations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ref_exercise_media ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "ref_muscles_read_authenticated" ON public.ref_muscles;
CREATE POLICY "ref_muscles_read_authenticated"
  ON public.ref_muscles FOR SELECT TO authenticated USING (true);

DROP POLICY IF EXISTS "ref_exercise_muscles_read_authenticated" ON public.ref_exercise_muscles;
CREATE POLICY "ref_exercise_muscles_read_authenticated"
  ON public.ref_exercise_muscles FOR SELECT TO authenticated USING (true);

DROP POLICY IF EXISTS "ref_exercise_translations_read_authenticated" ON public.ref_exercise_translations;
CREATE POLICY "ref_exercise_translations_read_authenticated"
  ON public.ref_exercise_translations FOR SELECT TO authenticated
  USING (review_status = 'approved');

DROP POLICY IF EXISTS "ref_exercise_media_read_authenticated" ON public.ref_exercise_media;
CREATE POLICY "ref_exercise_media_read_authenticated"
  ON public.ref_exercise_media FOR SELECT TO authenticated USING (true);
```

---

## 4. Matriks Pemetaan Data (Data Mapping)

### 4.1 Pemetaan wger API → `imfit-supabase`

| Sumber wger (`exerciseinfo` / `muscle` / `license`) | Target di `imfit-supabase` | Aturan Transformasi |
| --- | --- | --- |
| `muscle.id`, `muscle.name`, `muscle.is_front` | `ref_muscles` (`wger_muscle_id`, `slug`, `body_side`, `svg_asset_path`) | Dipetakan manual ke 13–15 otot baku di glosarium (`front`/`back`) dan path berkas SVG asli wger. |
| `exercise.id` / `exercisebase.id` | `ref_exercise_translations.wger_exercise_base_id` | Dicocokkan ke `public.exercises(id)` eksisting (mis. `ex_chest_4` ↔ `Push-ups`). Latihan IMFIT tanpa padanan di wger memakai `origin_type = 'imfit_original'`. |
| `translations[].name`, `translations[].description` | `ref_exercise_translations` (`name`, `summary`, `instructions`, `safety_notes`) | Strip tag HTML dari deskripsi wger, terjemahkan ke Bahasa Indonesia baku sesuai glosarium, pecah menjadi array langkah bernomor di JSONB `instructions`. |
| `license.short_name`, `license_author` | `license_spdx`, `license_url`, `source_author` | Entri berlisensi `NC` atau lisensi tidak jelas wajib dibuang pada fase kurasi. `is_adapted = true` untuk terjemahan dari wger. |
| Video / Lottie / SVG / Fallback | `ref_exercise_media` (`media_type`, `priority_rank`, `asset_path`) | Diisi deterministik: 1 = `video` (MP4/WebP <250 KB), 2 = `animation` (`.lottie`), 3 = `svg`, 4 = `fallback_text_only` (`asset_path = NULL`). |

### 4.2 Pemetaan Supabase → Android (`imfit-mobile`)

| Kontrak Server (`imfit-supabase`) | DTO Kotlin (`data/remote/dto/`) | Room (`data/local/entity/`) | Domain Model (`domain/model/`) |
| --- | --- | --- | --- |
| Kolom eksisting `exercises` (`id`, `muscle_category_id`, `name`, `description`, `modality`, `default_tracking_type`, `allowed_modes`, `tracking_profile`, `supported_metrics`) | `ExerciseDto` (tidak mengubah field wajib yang sudah ada) | `ExerciseEntity` (`IMFITDatabase` v11 → v12 jika tambah tabel cache lokal) | `Exercise` (field tracking v3 tetap sama) |
| `translation` (`name`, `summary`, `instructions`, `safety_notes`, `license_spdx`, `source_author`, `is_adapted`, `translation_version`) | `ExerciseTranslationDto` (nullable untuk kompatibilitas mundur) | `ExerciseTranslationEntity` (PK: `exerciseId, locale`) atau kolom JSON terstruktur | `ExerciseTranslation` (fallback ke `Exercise.name` & `Exercise.description` jika null) |
| `muscles[]` (`slug`, `name_id`, `short_name_id`, `role`, `body_side`, `svg_asset_path`) | `ExerciseMuscleDto` | `ExerciseMuscleEntity` (`exerciseId`, `muscleSlug`, `role`) + `RefMuscleEntity` | `List<ExerciseMuscle>` (`primary` & `secondary`) |
| `media[]` / `primary_media` (`id`, `media_type`, `priority_rank`, `delivery_mode`, `asset_path`, `license_spdx`) | `ExerciseMediaDto` | `ExerciseMediaEntity` (`id`, `exerciseId`, `priorityRank`, ...) | `List<ExerciseMedia>` diurutkan `priorityRank ASC` |

> **Catatan Subgroup UI Eksisting:** Saat ini `ExerciseCategory.kt` memakai peta statis `verifiedSubgroups` untuk memfilter `GLUTES` dan `CALVES` dari `ex_legs_*`. Setelah `ref_exercise_muscles` aktif, filter subgroup `FOREARMS`, `GLUTES`, dan `CALVES` dapat membaca langsung dari `muscle_slug` primer (`gluteus_maximus`, `gastrocnemius`, `brachioradialis`), sambil mempertahankan `verifiedSubgroups` sebagai fallback offline.

### 4.3 Glosarium Baku Bahasa Indonesia (Ringkas)

Terjemahan wajib mengikuti termbase tunggal (`docs/glossary-id.json` atau `res/values-in/`):

| Kategori | Istilah Sumber | Padanan Baku ID | Dilarang |
| --- | --- | --- | --- |
| **Otot** | `Pectoralis major`, `Latissimus dorsi`, `Rectus abdominis`, `Gluteus maximus`, `Quadriceps femoris`, `Hamstrings`, `Gastrocnemius` | Otot dada besar, Otot punggung lebar, Otot perut depan, Otot bokong besar, Otot paha depan, Otot paha belakang, Otot betis | Sayap, sixpack, pantat, kuadrisep, urat lutut |
| **Alat** | `Barbell`, `Dumbbell`, `Kettlebell`, `Pull-up bar`, `Bench`, `Cable machine`, `Resistance band`, `Bodyweight` | Barbel, Dumbbell, Kettlebell, Palang pull-up, Bangku datar/miring, Mesin kabel, Pita resistensi, Berat badan | Dambel (pilih satu konsisten: Dumbbell) |
| **Nama Gerakan** | *Squat, Deadlift, Bench Press, Push-up, Pull-up, Plank, Lunge, Row, Dip, Curl, Crunch* | Dipertahankan EN jika lazim di gym ID; gerakan deskriptif diterjemahkan (mis. *Calf Raise* → Angkat Tumit) | Terjemahan harfiah aneh (mis. *Deadlift* → Angkat Mati) |
| **Instruksi & Metrik** | `Shoulder-width`, `Neutral spine`, `Engage core`, `Rep`, `Rest`, `ROM` | Selebar bahu, punggung netral, kencangkan otot inti, repetisi, istirahat, rentang gerak | Ulangan/kali, punggung lurus kaku |

**Pemeriksaan Pra-Seed:** Jalankan cek regex terhadap berkas seed SQL/JSON untuk menolak sisa kata bahasa Jerman (`\b(und|der|die|das|mit|auf|langsam|Übung|Rücken|atmen)\b`) serta kalimat pasif kaku hasil terjemahan mesin.

---

## 5. Pipeline Render Media di Jetpack Compose (`imfit-mobile`)

### 5.1 Pemilihan Media Deterministik (4 Level)

```kotlin
sealed interface ResolvedExerciseMedia {
    data class VideoLoop(val assetUri: String) : ResolvedExerciseMedia        // Rank 1: Animated WebP / MP4 <250KB
    data class LottieAnim(val assetPath: String) : ResolvedExerciseMedia      // Rank 2: .lottie
    data class MuscleSvg(
        val bodySides: List<BodySideLayers>
    ) : ResolvedExerciseMedia                                                 // Rank 3: SVG wger utuh + tint
    data class TextOnlyFallback(val categoryIconAsset: String) : ResolvedExerciseMedia // Rank 4
}
```

Aturan resolusi di klien:
1. Iterasi `media` urut `priorityRank ASC`.
2. Untuk `delivery_mode == "bundled_asset"`, periksa apakah berkas ada di `context.assets` (cached check). Jika berkas belum ada (misalnya APK versi lama menerima metadata baru dari server), **lewati ke rank berikutnya**; jika semua rank gagal, tampilkan `TextOnlyFallback`.
3. Untuk Level 1 & Level 2 (`Animated WebP` / `.lottie`), bungkus komponen media di area terpisah agar tidak memicu rekomposisi input set/repetisi pada `ActiveWorkoutScreen`.

### 5.2 Render Diagram Otot Tanpa Mengubah Berkas SVG (Coil 3)

Proyek `hybrid` sudah menyertakan `io.coil-kt.coil3:coil-compose` dan `io.coil-kt.coil3:coil-svg` (`coil = "3.3.0"`). Dua siluet tubuh dasar (`muscular_system_front.svg`, `muscular_system_back.svg`) di-precache saat inisialisasi pustaka latihan.

```kotlin
@Composable
fun MuscleDiagramView(
    bodySide: BodySide,
    primaryMuscleAssets: List<String>,
    secondaryMuscleAssets: List<String>,
    modifier: Modifier = Modifier
) {
    val baseAsset = if (bodySide == BodySide.FRONT) {
        "file:///android_asset/third_party/wger_cc_by_sa/muscles/muscular_system_front.svg"
    } else {
        "file:///android_asset/third_party/wger_cc_by_sa/muscles/muscular_system_back.svg"
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)

    Box(modifier = modifier.aspectRatio(1f)) {
        AsyncImage(
            model = baseAsset,
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
        secondaryMuscleAssets.forEach { path ->
            AsyncImage(
                model = "file:///android_asset/$path",
                contentDescription = null,
                colorFilter = ColorFilter.tint(secondaryColor, BlendMode.SrcIn),
                modifier = Modifier.fillMaxSize()
            )
        }
        primaryMuscleAssets.forEach { path ->
            AsyncImage(
                model = "file:///android_asset/$path",
                contentDescription = null,
                colorFilter = ColorFilter.tint(primaryColor, BlendMode.SrcIn),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
```

### 5.3 Distribusi & Estimasi Ukuran Bundel

| Komponen | Lokasi | Perkiraan Ukuran | Egress Supabase |
| --- | --- | --- | --- |
| SVG siluet + ~15 otot wger | `assets/third_party/wger_cc_by_sa/muscles/` | ~0,4 MB | 0 GB/bulan |
| 100 animasi `.lottie` (rata-rata 40 KB) atau WebP (150 KB) | `assets/media/lottie/` atau `webp/` | 4 – 15 MB | 0 GB/bulan |
| Snapshot JSON offline + atribusi | `assets/data/` | ~0,3 MB | 0 GB/bulan |
| Sinkronisasi metadata katalog & terjemahan | Supabase → Room | — | ~30 MB/bulan (100 DAU, <1% kuota 5 GB) |
| **Total Perkiraan AAB Rilis** | Google Play App Bundle | **~30 – 41 MB** | Batas Play Store: **200 MB** |

---

## 6. Urutan Eksekusi Lintas-Repo, Branching & Rollback

### 6.1 Urutan Pengerjaan
1. **Audit & Kurasi Offline:** Petakan seluruh 161 ID latihan di `public.exercises`, verifikasi lisensi wger/Lottie per item, susun terjemahan ID & catat SHA-256 file SVG.
2. **`imfit-supabase` terlebih dahulu** (branch `feat/wger-catalog-l10n` dari `hybrid`):
   - Migrasi 4 tabel `ref_*` + index + RLS.
   - Migrasi upgrade `get_exercise_catalog_page` (aditif) + `get_exercise_detail` + `get_catalog_sync_bundle`.
   - Seed idempoten (`ON CONFLICT ... DO UPDATE`) pada `supabase/seeds/third_party/wger_cc_by_sa/`.
3. **`imfit-mobile` berikutnya** (branch `feat/wger-media-l10n` dari `hybrid`):
   - Tambah aset terisolasi (`assets/third_party/wger_cc_by_sa/`, `assets/data/`, `assets/media/`).
   - Tambah dependensi `lottie-compose` (verifikasi lisensi Apache-2.0) di `gradle/libs.versions.toml`.
   - Perbarui `ExerciseDto`, `IMFITDatabase` (Room migration `11 → 12`), `SupabaseExerciseCatalogRepository`, UI `MuscleDiagramView`, `ExerciseMediaView`, serta layar **Lisensi & Kredit**.
4. **Uji Regresi & Build:** Tes offline mode, Light/Dark mode, tracking workout end-to-end, pemindaian anti-AGPL, dan cek ukuran `bundleProductionRelease`.

### 6.2 Rencana Rollback
- **Backend (`imfit-supabase`):** Tabel `ref_*` terpisah penuh dari tabel tracking. Rollback cukup dengan menghapus 4 tabel referensi (`DROP TABLE IF EXISTS public.ref_exercise_media, public.ref_exercise_translations, public.ref_exercise_muscles, public.ref_muscles;`) dan mengembalikan signature lama `get_exercise_catalog_page`. Nol dampak pada data pengguna.
- **Mobile (`imfit-mobile`):** Gunakan *feature flag* build/lokal untuk kembali menampilkan deskripsi teks standar bila terjadi regresi render, atau `git revert` PR merge ke `hybrid`.
