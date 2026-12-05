# IMFIT Supabase and Compose Integration (Android)

**Status:** Implemented - partially runtime-tested
**Scope:** `app` Android module, `production` flavor, sisi klien integrasi Supabase
**Last updated:** 2026-08-29
**Backend:** Seluruh schema, migration, RLS, RPC, dan konfigurasi dashboard dipindah ke repo `imfit-supabase`. Lihat `imfit-supabase/docs/architecture/supabase-backend.md`.

## Purpose

This document records the Android-to-Supabase integration: the production Compose/Android client, the auth callback, and the local cleanup behavior on logout. Backend contract (tables, RLS, RPC signatures) is owned by the `imfit-supabase` repository.

It does not describe future delta-sync work as implemented. Existing pull methods still fetch whole remote collections; no `updated_at` filter, child-record update reconciliation, or child `deleted_at` tombstone protocol has been added.

## Before and After

| Area | Before | Current implementation |
| --- | --- | --- |
| Schema source control | Schema/seed/hardening SQL was outside standard CLI migration discovery | Three timestamped files are tracked in `supabase/migrations/` of the `imfit-supabase` repo and recorded remotely |
| Workout push | `SyncManager` issued separate PostgREST upserts for `workout_logs`, every `exercise_logs` row, and every `workout_sets` row | One `upsert_workout_aggregate` RPC receives the whole aggregate; server work is one PostgreSQL transaction |
| Failure acknowledgement | Failed workout push changed the parent to `SYNC_FAILED` | Failed RPC is rethrown to sync orchestration without changing acknowledgement rows; pending operation remains retryable |
| Registration result | Missing session after signup was returned as an error | `RegisterResult` distinguishes `Authenticated` from `CheckEmail` |
| Auth callback | PKCE host was `login-callback`; no Android callback handler | Production uses `imfit://auth`, Android intent filter, `handleDeeplinks`, and Main navigation reset |
| Logout | Cancels WorkManager only, signs out, and keeps Room/DataStore user state | Blocks sync, cancels user work, deletes user-scoped Room data, clears user sync keys, then signs out |
| Cross-user active session | Singleton in-memory session and unscoped DAO fallback could expose an earlier user's session | Cached session is associated with an authenticated user; unscoped fallback is removed from restoration/rest settings paths |

## Android Production Integration

### Dependencies and Configuration

The Android version catalog declares Supabase Kotlin BOM `3.0.3` and the app includes PostgREST, Auth, Storage, Ktor, and Kotlin serialization dependencies in `app/build.gradle.kts`.

`production` reads `SUPABASE_URL` and `SUPABASE_ANON_KEY` from ignored `local.properties` into `BuildConfig`. No service-role key is used by the Android client.

`SupabaseModule.provideSupabaseClient()` configures:

```kotlin
install(Auth) {
    flowType = FlowType.PKCE
    scheme = "imfit"
    host = "auth"
}
```

It also installs PostgREST and Storage.

### Workout Push Flow

```mermaid
sequenceDiagram
    participant Room as Room aggregate
    participant Sync as SyncManager
    participant Remote as ImfitAggregateRemoteDataSource
    participant DB as Supabase RPC

    Sync->>Room: Load pending workout, exercises, sets
    Sync->>Sync: Serialize DTOs to JSON object/arrays
    Sync->>Remote: upsertWorkout(...)
    Remote->>DB: upsert_workout_aggregate
    DB-->>Remote: aggregate result JSON
    Remote-->>Sync: WorkoutAggregateRpcResult
    Sync->>Room: Transactionally acknowledge parent and children
```

`ImfitAggregateRemoteDataSource` serializes its parameter wrapper to a `JsonObject` because Supabase Kotlin `postgrest.rpc()` expects a JSON object. `SyncManager.syncWorkoutAggregate()` serializes the pre-existing private workout DTOs with `encodeDefaults = true` and `explicitNulls = false`.

On successful RPC response, the Room transaction calls `WorkoutLogDao.markAsSyncedIfUnchanged()` for the parent. Only if that guarded update changed one row does it clear child pending state with `markWorkoutExerciseLogsAsSynced()` and `markWorkoutSetsAsSynced()`.

If RPC serialization, network transport, PostgREST, or decoding throws, `syncWorkoutAggregate()` rethrows. `syncPendingWorkoutLogs()` records the failure in aggregate sync state but does not mark the workout aggregate as synced or set its parent status to `SYNC_FAILED`.

WorkManager work is unique per user, requires a connected network, and has exponential backoff starting at 10 seconds. `SyncManager` also observes network availability and serializes all runs with `syncMutex`.

### Registration and Email Confirmation

The domain contract is:

```kotlin
sealed interface RegisterResult {
    data class Authenticated(val user: User) : RegisterResult
    data object CheckEmail : RegisterResult
}
```

`AuthRepositoryImpl.register()` calls `signUpWith(Email)` with `name` and optional `birth_date` in user metadata. It checks `currentUserOrNull()` after signup:

- A session returns `Authenticated` after optional avatar upload and profile update.
- No session returns `CheckEmail` without trying to write profile data or upload to private storage.

`RegisterViewModel` validates an eight-or-more-character password with at least one uppercase character, lowercase character, and digit. Its `RegisterState.registerResult` is consumed by `RegisterScreen`:

| Result | Compose navigation |
| --- | --- |
| `Authenticated` | Resets to `Main` |
| `CheckEmail` | Resets to `RegisterConfirmation` |

`RegisterConfirmationScreen` uses `register_confirmation_title`, `register_confirmation_message`, and `register_confirmation_login` resources. The selected pre-confirmation avatar URI is not persisted or uploaded; the user must choose an avatar later while authenticated.

### Android Deep Link and Callback

The `production` source-set manifest augments `MainActivity` with `singleTop` and an `ACTION_VIEW` filter for scheme `imfit` and host `auth`. The demo flavor has a no-op `DemoAuthDeepLinkHandler` and does not claim the scheme.

`MainActivity` sends both `onCreate` and `onNewIntent` intents to `AuthDeepLinkHandler`. The production implementation:

1. Ignores URIs other than `imfit://auth`.
2. Calls `SupabaseClient.handleDeeplinks(intent)`.
3. When Supabase imports a session, unblocks/schedules that user sync.
4. Calls back to `MainActivity`, which sets Compose state.
5. `NavGraph` observes the state and resets its Navigation 3 stack to `Main`.

The route `RegisterConfirmation` exists solely for the no-session signup result. A confirmed PKCE callback is designed to enter `Main` automatically.

### Logout Cleanup

`AuthRepositoryImpl.logout()` captures the current user ID before session changes and performs this order:

```text
cancel unique WorkManager sync
-> block and drain SyncManager
-> delete user-scoped Room data in one transaction
-> clear that user's DataStore sync keys
-> clear cached user
-> Supabase signOut
```

`SyncManager.blockAndAwaitIdle()` adds the user to a synchronized blocked-user set before acquiring `syncMutex`. New worker or network-observer runs for that user return without syncing; an existing run leaves the mutex before deletion begins.

`IMFITDatabase.deleteUserData()` deletes, in one Room transaction:

1. `workout_sets` belonging to the user's workout logs.
2. `exercise_logs` belonging to those logs.
3. `workout_logs`.
4. `template_exercises` belonging to the user's templates.
5. `workout_templates`.
6. `active_sessions`.
7. The local `users` row.

It never deletes `exercises`. There is no local Room `muscle_categories` table; muscle categories are represented by the domain enum.

`SyncPreferences.clearForUser()` removes only the five dynamic keys for the user:

- `last_sync_timestamp_<userId>`
- `last_templates_sync_<userId>`
- `last_workout_logs_sync_<userId>`
- `last_exercises_sync_<userId>`
- `initial_sync_completed_<userId>`

`WorkoutRepositoryImpl` associates its cached `WorkoutSession` with the authenticated user and no longer restores an active session through `getAnyActiveSession()` when unauthenticated.

> ⚠️ TODO/VERIFY: Logout does not explicitly stop `WorkoutService`. Test logout while an active workout notification/service exists before treating this flow as complete.

## Dashboard Configuration

Aplikasi mensyaratkan callback URI `imfit://auth`. Pengaturan dashboard Supabase (Site URL, redirect, password rules, Confirm email) didokumentasikan di `imfit-supabase/docs/architecture/supabase-backend.md`.

## Tests and Verification Matrix

### Completed

| Check | Result | Evidence Type |
| --- | --- | --- |
| `testDemoDebugUnitTest` | Passed | test run |
| `testProductionDebugUnitTest` | Passed | test run |
| `compileDemoDebugAndroidTestKotlin` | Passed | test run |
| `lint` | Passed | test run |
| `assembleDemoDebug` | Passed | test run |
| `assembleProductionDebug` | Passed | test run |
| Production custom-scheme cold start | Passed on `emulator-5554` | runtime-sample |

### Required Before Delta Sync

| ID | Scenario | Expected result |
| --- | --- | --- |
| AUTH-01 | Signup with a new email after Confirm email is enabled | `CheckEmail` confirmation screen; no session-dependent upload |
| AUTH-02 | Open actual confirmation link on emulator when app is closed | Browser returns to `imfit://auth`; Supabase session imports; NavGraph resets to Main |
| AUTH-03 | Open actual confirmation link while app is open | `onNewIntent()` handles callback without crash |
| SYNC-01 | User A completes template/workout offline | All local aggregate rows remain pending |
| SYNC-02 | Restore network | One atomic workout RPC succeeds; Room rows are acknowledged |
| SYNC-03 | Force RPC/network failure then retry | No partial remote workout; local parent/children remain retryable until success |
| SYNC-04 | Retry after remote RPC succeeded but before local acknowledgement | Idempotent upsert; no duplicate primary-key rows |
| LOGOUT-01 | Logout User A and login User B on same device | No Room data/session from A is visible to B; catalog remains |
| LOGOUT-02 | Login A again | Remote data is pulled again as initial sync state was cleared |
| LOGOUT-03 | Logout with active workout | Verify `WorkoutService` and notification behavior |
| RLS-01 | User B attempts to access or mutate User A's aggregate | RLS/RPC ownership checks reject or hide the data |

There are no automated tests for production RPC transport, remote transaction rollback, actual PKCE callback, two-user cleanup, or WorkManager/logout races. Existing tests compile the changed contracts and cover local room-first workout persistence, but they do not prove remote behavior.


## Evidence Map

| Claim | Source | Evidence Type | Confidence |
| --- | --- | --- | --- |
| RPC client contract | `app/src/main/java/com/diajarkoding/imfit/data/remote/ImfitAggregateRemoteDataSource.kt:13-83` | code | Verified |
| Workout serialization and acknowledgement | `app/src/main/java/com/diajarkoding/imfit/data/sync/SyncManager.kt:415-448,765-828` | code | Verified |
| Sync serialization and blocked-user lifecycle | `app/src/main/java/com/diajarkoding/imfit/data/sync/SyncManager.kt:74-152` | code | Verified |
| WorkManager scheduling/cancellation | `app/src/production/java/com/diajarkoding/imfit/data/sync/WorkManagerSyncScheduler.kt:21-45` | code | Verified |
| PKCE client config | `app/src/production/java/com/diajarkoding/imfit/di/SupabaseModule.kt:22-34` | code | Verified |
| Production intent filter | `app/src/production/AndroidManifest.xml:4-17` | manifest | Verified |
| Callback handling | `app/src/main/java/com/diajarkoding/imfit/MainActivity.kt:43-108`; `app/src/production/java/com/diajarkoding/imfit/data/auth/SupabaseAuthDeepLinkHandler.kt:18-27` | code | Verified |
| Compose registration and confirmation navigation | `RegisterViewModel.kt:17-170`; `NavGraph.kt:62-111`; `RegisterConfirmationScreen.kt:18-44` | code | Verified |
| Logout order and local cleanup | `AuthRepositoryImpl.kt:268-276`; `IMFITDatabase.kt:51-59`; `SyncPreferences.kt:66-74` | code | Verified |
| Pre-change separate workout write sequence | `git show HEAD:.../SyncManager.kt`, historical lines 415-452 | code | Verified |
| Pre-change no-session signup error and minimal logout | `git show HEAD:.../AuthRepositoryImpl.kt`, historical lines 39-117 and 258-266 | code | Verified |

## Open Questions and Risks

1. `SyncManager` still calls methods described as delta pull but currently selects complete collections. Future `updated_at` cursor queries must be implemented before calling it true delta sync.
2. Existing pull code inserts remote exercise logs and sets only when local rows are absent; remote edits to existing child rows are not reconciled.
4. `WorkManager.cancelUniqueWork()` is asynchronous. The sync block and mutex prevent a newly-started sync from writing after logout, but cancellation completion itself is not awaited.
5. Logout removes unsynced user data by design. The product needs a warning or explicit policy if users must preserve offline work before logout.
