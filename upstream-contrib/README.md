# Menyalurkan perubahan Permata Medika ke repo mas-elkhanza

Folder ini berisi bahan untuk mengirim perubahan kita ke
`https://github.com/mas-elkhanza/SIMRS-Khanza` (branch `master`) **tanpa error**.

## Kenapa tidak bisa asal push / merge

| Fakta | Akibat |
|---|---|
| Repo kita mulai dari commit `99c0937 Initial commit SIMRS Khanza Permata Medika` | Riwayat kita **tidak punya nenek moyang bersama** dengan upstream → PR GitHub tidak bisa, `merge` selalu "unrelated histories" |
| Base kita = upstream sekitar 28 Okt 2026, upstream `master` sekarang 16 Des 2026 | 13 file yang kita ubah sudah berubah di upstream (DlgRawatJalan ±4.000 baris, DlgUser ±4.400 baris) → patch mentah tidak apply |
| Repo kita me-track `lib/*.jar`, `build/`, hasil build | Upstream **tidak punya folder `lib/`** sama sekali → diff besar & berisik, bukan bagian kontribusi |

Jadi jalur yang benar: **buat cabang baru dari `upstream/master`, pindahkan fitur
ke situ (bukan sebaliknya), lalu PR per fitur.**

## STATUS: sudah diport dan diverifikasi (lokal)

Hasil kerja di `~/khanza-local/pr-work`, cabang `pr/permata` (19 commit di atas
`upstream/master` bfe208ef3, 30 file, **+6.987 / −77 baris**):

| Verifikasi | Hasil |
|---|---|
| Konflik merge | 0 (semua diselesaikan manual, tidak ada marker `<<<<<<<` tersisa) |
| Kompilasi seluruh `src` (1.681 file, `javac 25`, `-cp lib/*`) | **74 error, sama persis dengan upstream/master** (semuanya sudah ada sebelumnya: butuh JDK/lib versi Khanza). **0 error baru** dari perubahan kita |
| Kompilasi 22 file yang kita ubah | 0 error |
| Line ending | dipertahankan (CRLF tetap CRLF), tidak ada reformat |
| Patch siap kirim | `kirim/0001`–`0019` + `kirim/gabungan-semua.patch` |

### Keputusan saat port (perlu diketahui)

- `0010`, `0011` dibuang — isinya hapus+tulis ulang file utuh, bukan perubahan nyata.
- `0018`, `0019` dilewati — hanya mengunci pemilihan dokter/petugas, lalu dibuka lagi
  oleh `0022` (netral). `0022` tetap dipakai.
- `0020` (`nbproject/project.properties`) dibuang — itu path library mesin kita.
- `.gitignore` ikut di commit `0003`; buang saja kalau upstream tidak mau.
- `report/rptCetakPenilaianAwalMedisIGD.jasper` **tidak** disertakan (biner hasil
  kompilasi mesin kita). Kirim `.jrxml` saja, minta upstream mengompilasi.
- Blok header tabel pada cetak HTML `RMPenilaianAwalMedisIGD` (kode mati di upstream
  karena `htmlContent` dibuat ulang setelahnya) dibuang; versi upstream dipakai.
- `DlgSalinHakAkses.KOLOM` diselaraskan: 34 kolom hak akses baru milik upstream
  (penilaian_bishop_scor … rekap_kepatuhan_bundle_hais) disisipkan sebelum
  `set_batas_resep` → 1.257 kolom, sama dengan model `DlgUser` (1.261 − 4).
- `DlgCariTagihanOperasi` ditambah `import java.sql.PreparedStatement;` (kalau tidak,
  tidak bisa dikompilasi).
- Baris INSERT `penilaian_medis_igd` disesuaikan: 37 `?` + 25 kolom kosong mengikuti
  25 kolom baru upstream, sementara `perencanaan` tetap kolom ke-37 (sesuai
  `ALTER TABLE ... AFTER tata`).

## Isi folder

- `kirim/` — **hasil final**: `0001`–`0019` (satu commit per fitur, bisa langsung
  `git am -3` di atas `upstream/master`) + `gabungan-semua.patch` (diff tunggal).
- `patches/` — patch asli dari repo Permata (bahan mentah, untuk pembanding).
- `siapkan-cabang-pr.sh` — buat cabang dari `upstream/master` lalu terapkan patch satu per satu.

Commit `0010` dan `0011` **sengaja tidak disertakan** di folder ini: keduanya
commit "hapus lalu tulis ulang file utuh" (-20.098 / +19.824 baris) yang bukan
perubahan nyata. Perubahan asli tab Riwayat Perawatan ada di `0009`; saat
mengirim, gabungkan `0008` + `0009` menjadi satu patch.

`kirim/` berisi patch yang **sudah diuji** masuk bersih di atas `upstream/master`.

## Daftar fitur dan status port

`BERSIH` = apply otomatis. `PORT` = file tujuan sudah berubah di upstream, harus
merge manual (3-way, biasanya cuma beberapa hunk).

| Fitur | File | Baris | Status |
|---|---|---|---|
| 0001 Tab Data Operasi di Rawat Jalan | DlgRawatJalan | +144 | PORT |
| 0002 Cetak PDF laporan operasi (ralan/ranap) | DlgCariTagihanOperasi, DlgRawatInap, DlgRawatJalan | +345/−8 | PORT |
| 0003 Verifikasi SOAP + template laporan operasi | 10 file (termasuk SoapVerifikasiDPJP, EditSOAPDPJP baru) | +978/−26 | PORT |
| 0004 Tombol verifikasi SOAP manual (ranap) | SoapVerifikasiDPJP, DlgRawatInap | +80/−9 | PORT |
| 0005 Login lockout + audit | LoginAttemptTracker (baru), frmUtama, login_audit.sql, test/ | +151/−1 | PORT (frmUtama) |
| 0006–0007 Perbaikan tampilan & hitungan gagal login | LoginAttemptTracker, frmUtama | +25/−6 | PORT (frmUtama) |
| 0008–0011 Tab Riwayat Perawatan + panel riwayat lintas kunjungan | PanelRiwayatRalan/Soap/Ttv (baru), DlgRawatJalan, DlgRawatInap | +1.105 | PORT (2 dialog besar) |
| 0012–0013 Kolom pencarian menu | DlgRawatInap, DlgRawatJalan | +195/−5 | PORT |
| 0014–0015 Dialog Bandingkan / Salin Hak Akses | DlgSalinHakAkses (baru), DlgUser | +1.043/−18 | PORT (DlgUser) |
| 0016 Perbaikan hak akses DPJP & verifikasi SOAP | RMRiwayatPerawatan, SoapVerifikasiDPJP, DlgIGD | +115/−16 | PORT |
| 0017 Nama admin dari ID petugas | frmUtama | +8/−1 | PORT |
| 0018–0019, 0022 Batasi/buka lock pemilihan dokter & petugas | DlgRawatInap, DlgRawatJalan | +45/−31 | PORT |
| 0020 Path library relatif (nbproject) | project.properties | +280/−280 | PORT — **jangan dikirim ke upstream** (khusus mesin kita) |
| 0021 Tab RESUME di riwayat perawatan | PanelRiwayatSoap | +266/−69 | BERSIH |
| 0024 Peringatan batas peresepan obat | batasresep (baru), akses, DlgPeresepanDokter, DlgUser, DlgSetBatasResep, frmUtama, upgrade_peringatan_batas_resep.sql | +1.174/−14 | PORT |
| 0025 Kebutuhan pelayanan (perencanaan) penilaian awal medis IGD | RMPenilaianAwalMedisIGD.{java,form}, RMRiwayatPerawatan, rptCetakPenilaianAwalMedisIGD.{jrxml,jasper}, upgrade_*.sql | +562/−34 | PORT |
| 0026 Longgarkan `sql_mode` tanggal (MySQL/MariaDB baru) | koneksiDB | +40 | PORT — paling mudah, kirim pertama |

## Hasil uji awal (sebelum port, klon upstream master 16 Des 2026, `git am -3`)

Masuk otomatis tanpa konflik — bisa dikirim hampir apa adanya:

| Patch | Fitur |
|---|---|
| 0005 | Login lockout + audit (+ test unit) |
| 0013 | Kolom pencarian menu (DlgRawatJalan) |
| 0014 | Dialog Salin/Bandingkan Hak Akses |
| 0017 | Nama admin dari ID petugas |
| 0026 | Longgarkan `sql_mode` tanggal |

Perlu merge manual (upstream sudah mengubah file yang sama):

| Patch | Fitur | Konflik |
|---|---|---|
| 0001 | Tab Data Operasi | DlgRawatJalan |
| 0012 | Cari menu DlgRawatInap | DlgRawatInap |
| 0024 | Peringatan batas peresepan obat | 4 file (akses, DlgUser, frmUtama, DlgPeresepanDokter) |
| 0025 | Kebutuhan pelayanan penilaian IGD | RMPenilaianAwalMedisIGD (+ .form, .jrxml/.jasper) |
| 0002–0011, 0016, 0018–0022 | sisanya | dialog besar ralan/ranap |

Catatan: `.jasper` sebaiknya **jangan** dikirim mentah. Kirim `.jrxml`, lalu minta
pemilik repo mengompilasi dengan JDK/Jaspersoft versi dia — hasil kompilasi berbeda
biner dan selalu bentrok.

## Ruang kerja (lokal, tanpa menyentuh repo mas-elkhanza)

```
~/khanza-local/upstream.git   cermin bare repo upstream (85 MB, semua riwayat)
~/khanza-local/pr-work        clone kerja: origin = cermin (push MATI), rspm = repo kita
```

Detail: `~/khanza-local/README.md`. Tidak ada langkah di sini yang menulis ke
`github.com/mas-elkhanza/SIMRS-Khanza`.

## Memakai hasil port

```bash
cd ~/khanza-local/pr-work
git switch pr/permata          # 19 commit siap kirim, di atas upstream/master
git log --oneline master..HEAD
git diff --stat master..HEAD
```

Mengulang dari nol di atas master terbaru:

```bash
git switch -c pr/ulang master
git am -3 ~/SIMRS-Khanza-Permata-Medika/upstream-contrib/kirim/00*.patch
```

Menyiapkan cabang lain dari patch mentah (kalau perlu manual):

```bash
./upstream-contrib/siapkan-cabang-pr.sh pr/sqlmode   # nama cabang bebas
```

Script akan berhenti di patch pertama yang butuh merge manual dan menampilkan
file yang konflik. Selesaikan seperti merge biasa (`git add`, `git am --continue`),
lalu lanjutkan script untuk patch berikutnya.

Untuk file besar yang berubah di upstream, cara tercepat: buka versi upstream,
cari titik sisip yang sama (biasanya blok `initComponents()` / method yang sama),
tempel blok kita, lalu pastikan `.java` **dan** `.form` tetap sinkron.

## Push: hanya ke repo kita

Tujuan push satu-satunya: `git@github-rspm:rspmkebumen/SIMRS-Khanza-Permata-Medika.git`
(remote `origin` di repo Permata, remote `rspm` di `pr-work`).
Push ke `mas-elkhanza` sudah dimatikan di `pr-work` (`origin` pushurl = `no-push-lokal`).

Status push (16 Des 2026):

| Ref di repo kita | Isi |
|---|---|
| `main` | artefak: `upstream-contrib/` + `kirim/0001–0019` + `gabungan-semua.patch` |
| `upstream-pr/permata` | cabang hasil port, 19 commit di atas `upstream/master` |

```bash
cd ~/khanza-local/pr-work
git push rspm pr/permata:upstream-pr/permata   # bukan ke origin!
```

Push pertama sempat gagal (`remote end hung up`) karena pack ±600 MB; berhasil
saat diulang dengan `GIT_SSH_COMMAND='ssh -o ServerAliveInterval=30'`.

## Aturan agar PR diterima

1. **Satu fitur = satu PR.** Jangan kirim 26 commit sekaligus.
2. Jangan reformat file. Diff harus kecil dan bisa dibaca.
3. `.java` + `.form` selalu satu paket; `.jrxml` + `.jasper` juga (`.jasper` hasil
   kompilasi NetBeans/Jaspersoft, bukan editor tangan).
4. Sertakan skrip SQL upgrade (`upgrade_*.sql`) terpisah dari kode, dan menjelaskan
   di PR bahwa DDL dijalankan manual oleh RS.
5. Jangan pernah commit: `lib/*.jar`, `build/`, `webapps/conf/conf.php` berisi
   kredensial, dump database, folder `Claude outputs/`.
6. Buang yang khusus RS kita: nama RS di label/judul, path library lokal
   (`nbproject/project.properties`), IP/nama server. Itu yang bikin PR ditolak.
7. Jelaskan singkat di PR: masalah klinis yang diselesaikan, tabel/kolom baru,
   file yang diubah, cara uji. Bahasa Indonesia.
8. Tanya dulu lewat issue apakah mas-elkhanza lebih suka PR atau patch lewat issue —
   banyak kontribusi Khanza masuk lewat issue + lampiran patch.

## Urutan kirim yang disarankan

1. `0026` (sql_mode) — 1 file, 40 baris, paling aman, membangun kepercayaan.
2. `0005` login lockout — mayoritas file baru, mudah direview.
3. `0024` batas peresepan obat.
4. `0014/0015` Salin Hak Akses.
5. Baru yang berat: Riwayat Perawatan (`0008–0011`) dan penilaian IGD (`0025`).
