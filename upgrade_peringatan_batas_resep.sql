-- ============================================================================
-- Peringatan batas peresepan obat (SIMRS Khanza)
--
-- Jalankan sekali pada database `sik` SEBELUM memakai fitur ini.
-- Aman dijalankan berulang (IF NOT EXISTS).
--
-- Konsep:
--   set_batas_resep  = aturan batas jumlah obat per pasien per periode.
--                      Boleh lebih dari satu baris untuk satu obat
--                      (mis. Paracetamol: HARI 8 tablet DAN BULAN 60 tablet).
--   log_batas_resep  = jejak audit setiap peringatan yang muncul, termasuk
--                      keputusan dokter (dilanjutkan / dibatalkan).
--                      Dipakai untuk bukti monitoring & evaluasi farmasi.
--
-- Catatan satuan:
--   Batas diisi dalam satuan yang sama dengan kolom `resep_dokter.jml`
--   (satuan terkecil / satuan resep yang tampil di layar peresepan),
--   BUKAN dalam kemasan/box.
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 1. Izin akses tersendiri untuk menu "Batas Peresepan Obat".
--    Ditambahkan di akhir daftar hak akses agar indeks kolom lama tidak bergeser.
-- ---------------------------------------------------------------------------
SET @ada_kolom := (SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema=DATABASE() AND table_name='user' AND column_name='set_batas_resep');
-- Tipe mengikuti kolom hak akses lain di tabel user: enum('true','false').
SET @sql_kolom := IF(@ada_kolom=0,
    'ALTER TABLE `user` ADD COLUMN `set_batas_resep` enum(\'true\',\'false\') DEFAULT \'false\'',
    'SELECT 1');
PREPARE stmt_kolom FROM @sql_kolom;
EXECUTE stmt_kolom;
DEALLOCATE PREPARE stmt_kolom;

-- ---------------------------------------------------------------------------
-- 2. Aturan batas dan jejak audit.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `set_batas_resep` (
  `kode_brng` varchar(15) NOT NULL,
  `periode` enum('HARI','MINGGU','BULAN','TAHUN') NOT NULL DEFAULT 'BULAN',
  `jml_maks` double NOT NULL DEFAULT '0',
  `persen_peringatan` double NOT NULL DEFAULT '80' COMMENT 'ambang "mendekati batas", dalam persen',
  `tindakan` enum('PERINGATAN','BLOKIR') NOT NULL DEFAULT 'PERINGATAN'
    COMMENT 'PERINGATAN = dokter boleh lanjut, BLOKIR = resep tidak boleh disimpan',
  `keterangan` varchar(150) DEFAULT NULL COMMENT 'alasan klinis / dasar kebijakan',
  `aktif` enum('Ya','Tidak') NOT NULL DEFAULT 'Ya',
  PRIMARY KEY (`kode_brng`,`periode`),
  CONSTRAINT `set_batas_resep_ibfk_1` FOREIGN KEY (`kode_brng`)
    REFERENCES `databarang` (`kode_brng`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

CREATE TABLE IF NOT EXISTS `log_batas_resep` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `waktu` datetime NOT NULL,
  `no_resep` varchar(14) DEFAULT NULL,
  `no_rawat` varchar(17) DEFAULT NULL,
  `no_rkm_medis` varchar(15) DEFAULT NULL,
  `kode_brng` varchar(15) DEFAULT NULL,
  `nama_brng` varchar(80) DEFAULT NULL,
  `periode` enum('HARI','MINGGU','BULAN','TAHUN') DEFAULT NULL,
  `jml_terpakai` double DEFAULT NULL COMMENT 'pemakaian periode berjalan sebelum resep ini',
  `jml_diresepkan` double DEFAULT NULL COMMENT 'jumlah pada resep ini',
  `jml_maks` double DEFAULT NULL,
  `persen` double DEFAULT NULL,
  `status` enum('MENDEKATI','MELEBIHI') DEFAULT NULL,
  `keputusan` enum('DILANJUTKAN','DIBATALKAN') DEFAULT NULL,
  `user` varchar(50) DEFAULT NULL,
  `keterangan` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_pasien_obat` (`no_rkm_medis`,`kode_brng`,`waktu`),
  KEY `idx_waktu` (`waktu`),
  KEY `idx_resep` (`no_resep`)
) ENGINE=InnoDB DEFAULT CHARSET=latin1;

-- ---------------------------------------------------------------------------
-- Memberi izin ke user tertentu (contoh: user 'admin'):
-- ---------------------------------------------------------------------------
-- UPDATE `user` SET set_batas_resep='true' WHERE AES_DECRYPT(id_user,'nur')='admin';

-- ---------------------------------------------------------------------------
-- Contoh pengisian (hapus / sesuaikan dengan kebijakan farmasi RS Anda).
-- Ganti kode_brng dengan kode barang nyata di tabel databarang.
-- ---------------------------------------------------------------------------
-- INSERT INTO `set_batas_resep` (kode_brng,periode,jml_maks,persen_peringatan,tindakan,keterangan)
-- SELECT kode_brng,'HARI',8,80,'PERINGATAN','Paracetamol maks 4 g/hari'
--   FROM databarang WHERE nama_brng LIKE 'PARACETAMOL%' LIMIT 1;

-- ---------------------------------------------------------------------------
-- Query bantu untuk meninjau peringatan terbaru:
-- ---------------------------------------------------------------------------
-- SELECT l.waktu,l.no_rkm_medis,d.nama_brng,l.periode,l.jml_terpakai,
--        l.jml_diresepkan,l.jml_maks,l.status,l.keputusan,l.user
--   FROM log_batas_resep l LEFT JOIN databarang d ON d.kode_brng=l.kode_brng
--  ORDER BY l.waktu DESC LIMIT 100;
