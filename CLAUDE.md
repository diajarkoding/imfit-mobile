# CLAUDE.md — IMFIT-MOBILE (klien Android)

Backend Supabase ada di repo `/Users/iskan/development/Project Android/IMFIT/imfit-supabase`. Repo ini hanya berisi integrasi klien (`SupabaseModule`, auth deep link, remote source). Migration/SQL test/operasi DB TIDAK di sini.

## Akses database dan rahasia (BACA SEBELUM menyentuh DB)

Dua repo bersaudara: `IMFIT-MOBILE` (Android, klien) dan `imfit-supabase` (backend). Semua rahasia
berada DI LUAR repo. Jangan menyalin isinya ke chat, log, commit, atau dokumen.

### Peta lokasi (path absolut)
| Lokasi | Isi | Aturan |
|---|---|---|
| `/Users/iskan/development/Project Android/IMFIT/credentials/` | `prod.env` (variabel PG*), `prod.pgpass` (password DB prod), `prod-ca-2021.crt`, `README.md` | Hanya dibaca lewat `source`/`PGPASSFILE`. Jangan `cat` `prod.pgpass`. Jangan di-commit. |
| `~/IMFIT-SAFE/` (`/Users/iskan/IMFIT-SAFE`) | `db-password.md` (sumber password), backup penuh `full-database-20261106/`, evidence deploy `t37-live-20261108/` | Root bawaan skrip backup. Izin 700/600. Folder evidence harus BARU. |
| `/Users/iskan/development/Project Android/IMFIT/IMFIT-SAFE/` | arsip fase lama: `phase0/` (backups, evidence, restore-lab), `phase2/`, `phase5/` | Hanya baca. Jangan timpa. |
| `IMFIT-MOBILE/local.properties` | `SUPABASE_URL`, `SUPABASE_ANON_KEY` untuk build Android | Di-gitignore. Jangan dicetak. Kembalikan ke nilai semula setelah tes. |

### Lokal (aman, boleh bebas)
- Jalankan dari `imfit-supabase`: `npx supabase start`, `npx supabase db reset`, `npx supabase stop`.
- Port: API 54321, DB 54322, Studio 54323. Docker lewat Colima (`colima start`).
- Test SQL: `supabase/tests/*.sql` ke DB 54322 (`psql -h 127.0.0.1 -p 54322 -U postgres`).
- Android ke Supabase lokal: emulator memakai `http://10.0.2.2:54321`. Kunci anon HS256 lokal ditolak;
  gunakan publishable key dari `npx supabase status`. Letakkan di `local.properties`, lalu pulihkan.
- Hapus user uji lokal setelah E2E.

### Remote produksi (project `imfit`, ref `ltcxltahkrjnsjaxndsa`)
- Koneksi: `cd "/Users/iskan/development/Project Android/IMFIT/credentials" && set -a && source ./prod.env && set +a`
  lalu `psql -X -qAt -w -c "<SQL>"`. Host pooler IPv4 `aws-1-ap-south-1.pooler.supabase.com:5432`
  (host `db.<ref>.supabase.co` hanya IPv6 dan gagal di jaringan ini).
- Selalu kutip path yang berisi spasi. Gunakan `-w` agar psql tidak menunggu prompt password.
- **Read-only dulu**: cek ledger dengan `select version,name from supabase_migrations.schema_migrations order by 1`
  dan bandingkan dengan `imfit-supabase/supabase/migrations`.
- Status terakhir terverifikasi (2026-12-06): produksi memuat 32 migration, identik dengan repo, terakhir
  `20261108000100 rest_outcome_contract`.

### Larangan dan gerbang konfirmasi
1. DILARANG menulis ke produksi (DDL, DML, `db push`, `db reset --linked`, `migration repair`) tanpa
   perintah eksplisit user pada sesi itu. Persetujuan lama tidak berlaku untuk tindakan baru.
2. DILARANG mengirim data lokal ke produksi (`pg_dump | psql`, seed, `--include-seed`). Hanya skema/migration.
3. Deploy live hanya lewat `imfit-supabase/supabase/operations/architectural_deploy.py --target live`
   dengan `--backup-directory` (backup + restore lulus) dan `--evidence-directory` BARU di luar repo
   (mis. `~/IMFIT-SAFE/evidence-<tanggal>`). Skrip tidak punya rollback/resume; jangan membuatnya.
4. Backup: `full_database_backup_restore.py backup --host aws-1-ap-south-1.pooler.supabase.com --user postgres.ltcxltahkrjnsjaxndsa`
   (meminta password via prompt; user menjalankannya dengan awalan `!`). Restore hanya ke container Docker lokal.
5. Jangan `supabase link`/`login` ulang, reset password DB, atau memakai Management API untuk data.
6. Jangan menaruh password, token, atau key ke file di dalam repo, riwayat git, atau output tool.
   Jika rahasia bocor ke output, beri tahu user agar merotasinya.
