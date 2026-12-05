# IMFIT — Laporan Acceptance A-01–A-32 (T45) dan Verifikasi Rilis (T33, T46, T47)

Tanggal: 2026-12-05. Branch `hybrid`. Backend: Supabase lokal (32 migration, katalog 161 exercise) dari repo `imfit-supabase`. Emulator `Pixel_5_API_34`.

## 1. Ringkasan bukti yang dijalankan

| Pemeriksaan | Hasil |
| --- | --- |
| Unit `testProductionDebugUnitTest` / `testDemoDebugUnitTest` | 335 / 341 lulus, 0 gagal (termasuk `WorkoutLogTrainingMinutesTest`, `ActiveSessionStatisticsTest` baru) |
| Instrumentasi demo penuh, lebar 412dp (layar default) | 143 tes, 1 gagal (Home, helper locale bergantung urutan) → diperbaiki, kelas lulus |
| Instrumentasi demo penuh, lebar 360dp (`wm density 480`) | 143 tes, 1 gagal (`RedesignNavigationTest`, baris kedua belum ter-compose di layar lebih pendek) → diperbaiki, kelas lulus |
| Instrumentasi demo penuh setelah gate v3 diaktifkan | 143 tes: 3 gagal di run penuh (`RestTimerBackgroundTest.twoMinuteRest...` timeout, `ActiveSessionEditingTest.cardioTime...` window tanpa fokus, `RedesignNavigationTest.editedName...`); ketiga kelas lulus penuh saat dijalankan terpisah pada emulator bersih. Dianggap flaky/lingkungan (emulator memegang sesi manual sebelumnya), belum ada run penuh yang bersih sepenuhnya setelah gate aktif |
| E2E production ke Supabase lokal (`RestOutcomeEndToEndTest`, `AuthenticatedWorkspaceIntegrationTest`) | 3/3 lulus, juga setelah gate v3 diaktifkan |
| Build rilis ber-minify (`assembleProductionRelease`, `-PrestTestBuildType=release`) | berhasil |
| `RestTimerProductionReleaseTest` pada `productionRelease`, user Android terisolasi | 9/9 skenario runner lulus (desugaring, render-fault, background, receiver-only, cancel, inexact, screen-off, doze, **cold process kill**) |
| Mode pesawat literal (`airplane_mode_on=1`, `Network is unreachable`) | seluruh tes `data.repository` (Room-first, finish, sesi aktif) lulus |
| Upgrade APK nyata Room 9→10→11 tanpa uninstall | lulus (§3) |

## 2. Acceptance per item

Legenda: **FULL** = asersi tes sesuai hasil yang diharapkan; **PARTIAL** = sebagian sisi terbukti, sisanya dijelaskan. U = unit JVM, D = instrumentasi demo, P = E2E production, SQL = `imfit-supabase/supabase/tests`.

| ID | Bukti utama | Verdict | Sisa |
| --- | --- | --- | --- |
| A-01 | U `RoutineRefactorFlowTest` (add r4/hapus r2/save), SQL `routine_revision_targets_v3` | PARTIAL | Tidak ada asersi Compose "tiga baris bernomor, tanpa input jumlah" |
| A-02 | U raw draft, recreation; D diverifikasi di 360/412dp (suite penuh) | PARTIAL | Tidak ada tes Compose khusus editor routine (error inline, rotasi) |
| A-03 | U `RoutineRefactorFlowTest`, SQL `routine_revision_targets_v3` | FULL | — |
| A-04 | U `firstInsertGeneratesThreeOrOneRowByProfile...`, `CatalogMetadataContractTest` | FULL | — |
| A-05 | D `ActiveSetRowV3UiTest` (rest read-only, 0 s), U `ActiveSessionRuntimeTest` | PARTIAL | Tidak ada asersi label target tidak tertimpa countdown |
| A-06 | D `ActiveSetRowV3UiTest.durationOnly...`, SQL `local_workout_aggregate_v3` | PARTIAL | Penolakan metric pada profil `duration_only` tidak diasersi eksplisit |
| A-07 | D `ActiveSetRowV3UiTest.onlySupportedMetrics...` | PARTIAL | Belum ada kasus jogging dengan tiga metric kosong end-to-end |
| A-08 | SQL `local_workout_aggregate_v3`, `active_session_v3`; U codec | PARTIAL | Tidak ada tes UI 5 field treadmill / bike |
| A-09 | D, U codec, SQL `active_session_v3`, `workout_results_v3` | FULL | — |
| A-10 | U `ActiveSessionRuntimeTest` (renumber, rest per target), SQL `active_session_v3` | PARTIAL | Skenario gabungan hapus b lalu complete c tidak ada dalam satu tes |
| A-11 | D `ActiveSessionSemiOfflineTest` (cold read), P `RestTimerProductionReleaseTest` (kill proses) | PARTIAL | Kill proses nyata memakai sesi legacy; sesi v3 hanya via repository kedua |
| A-12 | U legacy expansion, D `IMFITDatabaseMigrationTest`, SQL; **§3 upgrade APK nyata** | FULL | — |
| A-13 | U `RoutineRefactorFlowTest`, `DurationInputTest`, D `ActiveSetRowV3UiTest` | PARTIAL | Tidak ada asersi eksplisit beban dumbbell 20 kg tetap |
| A-14 | U `routineDetailTargetSummary...`, SQL `workout_read_contract_v3` | PARTIAL | Tidak ada tes Compose Detail/Home routine |
| A-15 | SQL (stale revision, cross-owner, replay), U account switch | PARTIAL | Stale versi active session dan race ack lama tidak diuji |
| A-16 | D `ActiveSetRowV3UiTest`, U `ActiveSessionRuntimeTest`, **U `ActiveSessionStatisticsTest` (1→0→1, 45×8 = 360)**, SQL | FULL | Kegagalan tulis Room tidak menyalakan timer: tidak diuji end-to-end |
| A-17 | U `RestOutcomeAndPauseTest.triggerDeadlineIsHonored...`, `RestTimerCoordinatorTest`, P kill proses (cold) | PARTIAL | Konsumsi `pendingRestTrigger` oleh `ActiveWorkoutViewModel` saat reopen belum diuji |
| A-18 | U `ExercisePickerStateTest`, `ExerciseSelectionViewModelTest` | PARTIAL | Label "Tambah N Gerakan" dan ketiadaan badge tidak diuji di UI |
| A-19 | U/D Home, Progress, Summary; `WorkoutLogTrainingMinutesTest` | PARTIAL | Fixture "Active 4/6" tidak ada |
| A-20 | D `WorkoutRepositoryRoomFirstTest`, P `RestOutcomeEndToEndTest` | PARTIAL | Rollback transaksi dan network-failure-stays-pending tidak diinjeksi |
| A-21 | U `RoutineEstimateTest` | PARTIAL | Tampilan "—" tidak dites |
| A-22 | D `startSnapshots...`, P (routine diedit setelah start), SQL | PARTIAL | Tidak ada tes v3 yang mengedit routine setelah start (hanya legacy di P) |
| A-23 | D `tickDerivationNeverTouchesRoom` (30 tick), U | PARTIAL | Bukan 5 menit nyata; tidak menghitung request backend |
| A-24 | U `activeSixtyPlusPauseThirtyPlusTwenty...`, SQL `rest_outcome_contract` | FULL | — |
| A-25 | sama dengan A-16 + double complete (`ActiveSessionStatisticsTest.doubleComplete...`) | FULL | — |
| A-26 | U `RestOutcomeAndPauseTest`, D, SQL `rest_outcome_contract` | FULL | — |
| A-27 | U `RestOutcomeAndPauseTest`, `RestTimerCoordinatorTest` | FULL | — |
| A-28 | U `triggerDeadlineIsHonored...`, D cold recovery, P cold kill | PARTIAL | Kill tepat di antara commit completion dan timer store tidak diinjeksi |
| A-29 | U reboot, D, P reboot fixture | FULL | Fixture reboot nyata memakai sesi legacy |
| A-30 | D `WorkoutRepositoryRoomFirstTest`, `ActiveSessionSemiOfflineTest` **dijalankan dalam mode pesawat literal**, P Finish Room-only | FULL (jalur Room-first) | Mode pesawat di tengah *upload* production tidak disimulasikan |
| A-31 | P `RestOutcomeEndToEndTest` (satu upload, receipt sama), SQL | PARTIAL | Ack hilang / kegagalan jaringan saat upload tidak diinjeksi |
| A-32 | P round-trip, U codec, SQL `rest_outcome_contract` | PARTIAL | Set ID tak dikenal: penolakan backend tidak diasersi eksplisit |

Total: FULL 11 (A-03, 04, 09, 12, 16, 24, 25, 26, 27, 29, 30), PARTIAL 21. Tidak ada item NONE. Gap yang tersisa terutama: tes Compose editor/picker/detail, injeksi kegagalan jaringan pada sync, dan konsumsi `pendingRestTrigger` di ViewModel.

## 3. Backward compatibility (T46) — upgrade APK nyata

1. Build `09442c6^` (Room v9) dan buat database `imfit_database` dari `app/schemas/.../9.json` (8 tabel, `room_master_table` hash `ab4c10ab...`, `user_version=9`) berisi 1 user, 1 routine, 1 `workout_logs` berstatus `PENDING_SYNC`.
2. Pasang build `productionDebug` saat ini di atas data tersebut (tanpa uninstall), login dengan akun uji lokal agar Room terbuka.
3. Hasil: `PRAGMA user_version = 11`; baris `workout_logs` identik (`w-legacy|u-legacy|Legacy Routine|PENDING_SYNC`), routine dan user tetap; kolom `active_elapsed_ms` dan `paused_elapsed_ms` ditambahkan nullable. Payload pending lama tidak diubah.

Batas: data v9 dibuat dari skema ekspor, bukan hasil pemakaian build v9 yang login. Tes migrasi Room dan SQL legacy (`legacy_snapshot_metadata`, `phase2_*`) melengkapi pembuktian enam format measurement lama.

## 4. Catatan T33, T47

- **T33:** skenario `cold` runner rilis (kill proses nyata, boot sama) lulus: sesi dan ID sama, tanpa timer 90 s baru. Fixture memakai sesi legacy. Untuk sesi v3, recovery dibuktikan lewat `ActiveSessionSemiOfflineTest` (repository kedua) dan `RestOutcomeAndPauseTest`.
- **T47:** build rilis ber-minify, Room 9→10→11, SQL/RPC, 360/412dp, dan mode pesawat literal terbukti. Mode pesawat di tengah upload production belum disimulasikan.

## 5. Perbaikan yang dibuat selama verifikasi

- T38: `WorkoutLog.trainingMinutes` (aktif tanpa Pause untuk v3, gross untuk legacy) dipakai Home, History, dan Progress; sebelumnya History/Progress memakai gross.
- `HomeScreenPresentationTest`: locale dipaksa lewat `LocaleManager.setLanguage` di setUp (pola `RedesignNavigationTest`).
- `RedesignNavigationTest.populatedRoutineAddsDirectly...`: scroll ke node sebelum asersi (layar 360dp).
- T48: `ActiveSessionV3Gate.enabled` default `true`; tes memulihkan `true`, bukan `false`.
