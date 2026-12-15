# API Spec: Katalog Latihan, Media & Lokalisasi (`imfit-supabase`)

> **Lingkup:** Kontrak API antara klien Android `imfit-mobile` (`SupabaseExerciseCatalogRepository`) dan backend `imfit-supabase` (PostgREST & PostgreSQL RPC, branch `hybrid`).
> **Status:** Spesifikasi kontrak sebelum migrasi.

---

## 1. Konvensi Umum

- **Base URL:** `BuildConfig.SUPABASE_URL` (diambil dari `local.properties` pada flavor `production`).
- **Header Wajib:**
  - `apikey: <SUPABASE_ANON_KEY>`
  - `Authorization: Bearer <user_access_token_jwt>`
  - `Content-Type: application/json`
- **Keamanan & Role:** Klien hanya memakai `ANON_KEY` dan token sesi pengguna (`authenticated`). `service_role` hanya dipakai di pipeline migrasi/seed lokal/CI dan tidak pernah masuk ke kode Android.
- **Kompatibilitas Mundur:** Semua parameter baru bersifat opsional dengan nilai default (`p_locale DEFAULT 'id'`). Field respons lama (`id`, `muscle_category_id`, `name`, `description`, `image_url`, `difficulty`, `equipment`, `default_tracking_type`, `modality`, `allowed_modes`, `tracking_profile`, `supported_metrics`) tetap dikembalikan utuh sehingga versi aplikasi yang lebih lama tidak mengalami error deserialisasi.

---

## 2. Daftar Endpoint

| Operasi | Method & Path | Fungsi | Keterangan |
| --- | --- | --- | --- |
| Paginasi Katalog | `POST /rest/v1/rpc/get_exercise_catalog_page` | Upgrade backward-compatible | Tambah `p_locale`, `translation`, `primary_media`, dan `muscles` ringkas. |
| Detail Latihan | `POST /rest/v1/rpc/get_exercise_detail` | Baru | Mengambil instruksi lengkap, atribusi lisensi, seluruh otot, dan daftar media urut `priority_rank`. |
| Hydration Batch | `GET /rest/v1/exercises` | Perluasan select opsional | Dipakai `getExercisesByIds()`; mempertahankan urutan input pemanggil. |
| Delta Sync Lokal | `POST /rest/v1/rpc/get_catalog_sync_bundle` | Baru | Sinkronisasi taksonomi `ref_muscles` + delta terjemahan & media ke Room. |

---

## 3. Spesifikasi Endpoint

### 3.1 `POST /rest/v1/rpc/get_exercise_catalog_page`

Digunakan oleh `SupabaseExerciseCatalogRepository.fetchCatalogPage()` untuk menelusuri dan mencari katalog latihan dengan keyset cursor pagination.

**Request Body (JSON):**

```json
{
  "p_search": "push",
  "p_category_id": 1,
  "p_cursor": null,
  "p_limit": 25,
  "p_locale": "id"
}
```

| Parameter | Tipe | Wajib | Default | Validasi |
| --- | --- | --- | --- | --- |
| `p_search` | `text` | Tidak | `""` | Panjang `<= 100`; mencocokkan `exercises.name` atau `ref_exercise_translations.name`. |
| `p_category_id` | `integer` | Tidak | `null` | Jika diisi, harus ada di `public.muscle_categories(id)`. |
| `p_cursor` | `text` | Tidak | `null` | Cursor terenkripsi/tervalidasi dari `imfit_private.typed_cursor`. |
| `p_limit` | `integer` | Tidak | `25` | `1..100` (divalidasi oleh `imfit_private.validate_limit`). |
| `p_locale` | `text` | Tidak | `'id'` | Panjang `2..10` (mis. `'id'`, `'en'`). |

**Response `200 OK`:**

```json
{
  "data": [
    {
      "id": "ex_chest_4",
      "muscle_category_id": 1,
      "name": "Push-Ups",
      "description": "Standard push-up, lower until chest nearly touches floor, push back up.",
      "image_url": null,
      "difficulty": "BEGINNER",
      "equipment": null,
      "default_tracking_type": "BODYWEIGHT_REPS",
      "modality": "CALISTHENICS",
      "allowed_modes": ["BODYWEIGHT_REPS", "REPS_ONLY"],
      "tracking_profile": null,
      "supported_metrics": [],
      "translation": {
        "locale": "id",
        "name": "Push-up",
        "summary": "Latihan berat badan untuk kekuatan dada, bahu depan, dan trisep.",
        "translation_version": 1,
        "license_spdx": "CC-BY-SA-4.0",
        "source_author": "wger contributors",
        "is_adapted": true
      },
      "primary_media": {
        "id": "ex_chest_4__anim__v1",
        "media_type": "animation",
        "priority_rank": 2,
        "delivery_mode": "bundled_asset",
        "asset_path": "media/lottie/ex_chest_4.lottie",
        "license_spdx": "Lottie Simple License"
      },
      "muscles": [
        {
          "slug": "pectoralis_major",
          "short_name_id": "Dada",
          "role": "primary",
          "body_side": "front",
          "svg_asset_path": "third_party/wger_cc_by_sa/muscles/muscle-4.svg"
        }
      ]
    }
  ],
  "page_info": {
    "limit": 25,
    "has_more": false,
    "next_cursor": null
  }
}
```

> **Catatan:** Jika entri belum punya baris `approved` di `ref_exercise_translations` untuk `p_locale`, field `translation` bernilai `null` dan klien memakai `name` + `description` bawaan. Jika `primary_media` belum ada, nilainya tetap dikembalikan eksplisit sebagai `media_type: "fallback_text_only"`, `priority_rank: 4`, `asset_path: null`.

---

### 3.2 `POST /rest/v1/rpc/get_exercise_detail`

Dipanggil saat pengguna membuka lembar/layar detail suatu latihan untuk melihat langkah instruksi penuh, catatan keamanan, komposisi diagram otot lengkap, dan seluruh sumber media cadangan.

**Request Body (JSON):**

```json
{
  "p_exercise_id": "ex_cardio_1",
  "p_locale": "id"
}
```

| Parameter | Tipe | Wajib | Default | Validasi |
| --- | --- | --- | --- | --- |
| `p_exercise_id` | `text` | Ya | — | Tidak boleh kosong; harus ada dan `is_active = true` di `public.exercises`. |
| `p_locale` | `text` | Tidak | `'id'` | Panjang `2..10`. |

**Response `200 OK` (Contoh Cardio `ex_cardio_1`):**

```json
{
  "id": "ex_cardio_1",
  "muscle_category_id": 8,
  "name": "Treadmill Running",
  "description": "Run on treadmill.",
  "difficulty": "BEGINNER",
  "equipment": "Treadmill",
  "default_tracking_type": "DURATION",
  "modality": "CARDIO",
  "allowed_modes": ["DURATION", "DISTANCE_DURATION"],
  "tracking_profile": "equipment_metrics",
  "supported_metrics": ["calories", "distance", "speed", "incline"],
  "translation": {
    "locale": "id",
    "origin_type": "wger",
    "name": "Lari Treadmill",
    "summary": "Latihan kardio di atas mesin treadmill untuk daya tahan jantung dan kaki.",
    "instructions": [
      "Berdiri di tepi sabuk treadmill dan pasang klip pengaman ke pakaian.",
      "Mulai dengan kecepatan rendah untuk pemanasan selama 2 hingga 3 menit.",
      "Naikkan kecepatan secara bertahap sambil menjaga postur tegak dan pandangan ke depan.",
      "Ayunkan lengan secara alami dan mendarat lembut dengan bagian tengah telapak kaki."
    ],
    "safety_notes": "Turunkan kecepatan secara bertahap sebelum berhenti; jangan melompat turun saat sabuk masih bergerak.",
    "translation_version": 1,
    "source_revision": "2026-12-15",
    "source_url": "https://wger.de/api/v2/exerciseinfo/",
    "source_author": "wger contributors",
    "license_spdx": "CC-BY-SA-4.0",
    "license_url": "https://creativecommons.org/licenses/by-sa/4.0/",
    "is_adapted": true,
    "adaptation_note": "Diterjemahkan ke Bahasa Indonesia dan dipecah menjadi langkah berurutan dari teks asli wger."
  },
  "muscles": [
    {
      "slug": "quadriceps_femoris",
      "name_id": "Otot paha depan",
      "short_name_id": "Paha Depan",
      "role": "primary",
      "body_side": "front",
      "svg_asset_path": "third_party/wger_cc_by_sa/muscles/muscle-10.svg"
    },
    {
      "slug": "gastrocnemius",
      "name_id": "Otot betis",
      "short_name_id": "Betis",
      "role": "secondary",
      "body_side": "back",
      "svg_asset_path": "third_party/wger_cc_by_sa/muscles/muscle-7.svg"
    }
  ],
  "media": [
    {
      "id": "ex_cardio_1__anim__v1",
      "media_type": "animation",
      "priority_rank": 2,
      "delivery_mode": "bundled_asset",
      "asset_path": "media/lottie/ex_cardio_1.lottie",
      "license_spdx": "Lottie Simple License",
      "license_url": "https://lottiefiles.com/page/license",
      "source_author": "LottieFiles contributor",
      "is_modified": false
    },
    {
      "id": "ex_cardio_1__svg__v1",
      "media_type": "svg",
      "priority_rank": 3,
      "delivery_mode": "bundled_asset",
      "asset_path": "third_party/wger_cc_by_sa/muscles/muscle-10.svg",
      "license_spdx": "CC-BY-SA-4.0",
      "license_url": "https://creativecommons.org/licenses/by-sa/4.0/",
      "source_author": "wger contributors",
      "is_modified": false
    }
  ]
}
```

---

### 3.3 `GET /rest/v1/exercises` (Batch Hydration)

Dipakai oleh `SupabaseExerciseCatalogRepository.getExercisesByIds(ids)` saat memulihkan template atau riwayat latihan.

**Query Eksisting (tetap didukung penuh):**
```http
GET /rest/v1/exercises?select=*,muscle_categories(*),exercise_tracking_modes(tracking_type)&id=in.(ex_chest_4,ex_back_1)
```

**Query Diperluas (untuk menyertakan terjemahan, otot, dan media):**
```http
GET /rest/v1/exercises?select=*,muscle_categories(*),exercise_tracking_modes(tracking_type),ref_exercise_translations!left(*),ref_exercise_muscles!left(role,ref_muscles(*)),ref_exercise_media!left(*)&id=in.(ex_chest_4,ex_back_1)&ref_exercise_translations.locale=eq.id
```

- **Aturan Klien:** `SupabaseExerciseCatalogRepository` wajib mempertahankan urutan `ids` asli dari pemanggil (`ids.mapNotNull { byId[it]?.toDomain() }`) dan memisahkan `missingIds` ke `ExerciseHydrationResult.Missing`.

---

### 3.4 `POST /rest/v1/rpc/get_catalog_sync_bundle`

Dipakai saat inisialisasi atau pembaruan berkala cache lokal Room agar revisi terjemahan (`translation_version`) terbaru diterima tanpa membebani jaringan.

**Request Body (JSON):**

```json
{
  "p_locale": "id",
  "p_since": "2026-12-01T00:00:00Z"
}
```

**Response `200 OK`:**

```json
{
  "server_time": "2026-12-15T05:30:00Z",
  "muscles": [
    {
      "slug": "pectoralis_major",
      "name_en": "Pectoralis major",
      "name_id": "Otot dada besar",
      "short_name_id": "Dada",
      "body_side": "front",
      "svg_asset_path": "third_party/wger_cc_by_sa/muscles/muscle-4.svg",
      "license_spdx": "CC-BY-SA-4.0"
    }
  ],
  "translations": [
    {
      "exercise_id": "ex_chest_4",
      "locale": "id",
      "name": "Push-up",
      "summary": "...",
      "instructions": ["..."],
      "safety_notes": "...",
      "translation_version": 2,
      "source_author": "wger contributors",
      "license_spdx": "CC-BY-SA-4.0",
      "is_adapted": true,
      "adaptation_note": "Diterjemahkan ke Bahasa Indonesia dari data wger.",
      "updated_at": "2026-12-14T10:00:00Z"
    }
  ],
  "media": [
    {
      "id": "ex_chest_4__anim__v1",
      "exercise_id": "ex_chest_4",
      "media_type": "animation",
      "priority_rank": 2,
      "delivery_mode": "bundled_asset",
      "asset_path": "media/lottie/ex_chest_4.lottie",
      "license_spdx": "Lottie Simple License",
      "updated_at": "2026-12-14T10:00:00Z"
    }
  ]
}
```

---

## 4. Kontrak Error, Status HTTP & Keamanan RLS

### 4.1 Kode Status HTTP & Format Error PostgREST

| Status HTTP | Kode / Kondisi | Contoh Penyebab | Perilaku Klien Android |
| --- | --- | --- | --- |
| `200 OK` | Sukses | Payload JSON valid | Simpan ke `ExerciseCatalogMemoryCache` / Room; tampilkan UI. |
| `400 Bad Request` | `PT400` (`VALIDATION`) | `p_limit` di luar `1..100`, `p_search > 100` karakter, `p_category_id` tidak valid, atau cursor korup. | Jangan retry otomatis; tampilkan state validasi/pesan aman. |
| `401 Unauthorized` | JWT hilang / kedaluwarsa / `require_owner()` gagal | Sesi pengguna habis atau belum login. | Arahkan refresh sesi atau login ulang; hentikan panggilan repo. |
| `403 Forbidden` | `42501` RLS / Grant ditolak | Mencoba `INSERT`/`UPDATE`/`DELETE` pada tabel `ref_*` dari klien. | Log error non-fatal; data `ref_*` bersifat read-only dari klien. |
| `404 Not Found` | `PT404` / entri tidak aktif | `get_exercise_detail` dipanggil untuk `p_exercise_id` yang tidak ada atau `is_active = false`. | Tampilkan fallback dari Room / pesan latihan tidak tersedia. |
| `5xx` / Timeout | Jaringan putus / server error | Offline atau gangguan konektivitas. | Kembali mulus ke cache Room + `assets/data/exercises_fallback_id.json` tanpa crash. |

Format body error standar PostgREST / `imfit_private.fail`:
```json
{
  "code": "PT400",
  "details": null,
  "hint": null,
  "message": "VALIDATION"
}
```

### 4.2 Ringkasan Hak Akses (RLS & Privileges)

| Role | `ref_muscles`, `ref_exercise_muscles`, `ref_exercise_media` | `ref_exercise_translations` | RPC (`get_exercise_*`, `get_catalog_sync_bundle`) |
| --- | --- | --- | --- |
| `anon` | Ditolak (`REVOKE ALL`) | Ditolak (`REVOKE ALL`) | Ditolak (`REVOKE ALL`) |
| `authenticated` | `SELECT` saja | `SELECT` di mana `review_status = 'approved'` | `EXECUTE` (wajib sesi user valid via `imfit_private.require_owner()`) |
| `service_role` | Full (migrasi & seed) | Full (migrasi & seed) | — |

---

## 5. Kontrak DTO Kotlin (`kotlinx.serialization`)

Tambahan DTO aditif di `app/src/main/java/com/diajarkoding/imfit/data/remote/dto/` agar kompatibel dengan `ExerciseDto.kt`:

```kotlin
@Serializable
data class ExerciseTranslationDto(
    val locale: String = "id",
    @SerialName("origin_type") val originType: String = "wger",
    val name: String,
    val summary: String? = null,
    val instructions: List<String> = emptyList(),
    @SerialName("safety_notes") val safetyNotes: String? = null,
    @SerialName("translation_version") val translationVersion: Int = 1,
    @SerialName("source_url") val sourceUrl: String? = null,
    @SerialName("source_author") val sourceAuthor: String,
    @SerialName("license_spdx") val licenseSpdx: String,
    @SerialName("license_url") val licenseUrl: String? = null,
    @SerialName("is_adapted") val isAdapted: Boolean = true,
    @SerialName("adaptation_note") val adaptationNote: String? = null
)

@Serializable
data class ExerciseMuscleDto(
    val slug: String,
    @SerialName("name_id") val nameId: String? = null,
    @SerialName("short_name_id") val shortNameId: String,
    val role: String, // "primary" | "secondary"
    @SerialName("body_side") val bodySide: String, // "front" | "back"
    @SerialName("svg_asset_path") val svgAssetPath: String
)

@Serializable
data class ExerciseMediaDto(
    val id: String,
    @SerialName("media_type") val mediaType: String, // "video" | "animation" | "svg" | "fallback_text_only"
    @SerialName("priority_rank") val priorityRank: Int,
    @SerialName("delivery_mode") val deliveryMode: String = "bundled_asset",
    @SerialName("asset_path") val assetPath: String? = null,
    @SerialName("license_spdx") val licenseSpdx: String,
    @SerialName("license_url") val licenseUrl: String? = null,
    @SerialName("source_author") val sourceAuthor: String? = null,
    @SerialName("is_modified") val isModified: Boolean = false
)
```

Pada `ExerciseDto`, tambahkan properti opsional berikut agar respons lama tetap ter-parse:

```kotlin
val translation: ExerciseTranslationDto? = null,
val muscles: List<ExerciseMuscleDto> = emptyList(),
@SerialName("primary_media")
val primaryMedia: ExerciseMediaDto? = null,
val media: List<ExerciseMediaDto> = emptyList()
```
