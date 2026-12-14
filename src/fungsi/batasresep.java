package fungsi;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Peringatan batas peresepan obat.
 *
 * Aturan disimpan di tabel set_batas_resep (lihat upgrade_peringatan_batas_resep.sql)
 * dan dipakai oleh form peresepan dokter untuk memberi peringatan bila jumlah obat
 * yang diresepkan untuk seorang pasien mendekati / melebihi batas pada periode
 * tertentu (HARI / MINGGU / BULAN / TAHUN).
 *
 * Pemakaian:
 *   batasresep.Hasil h = batasresep.cek(noRkmMedis, kodeBrng, jmlResep, noResepDikecualikan);
 *   if (h.adaAturan && h.melebihi) { ... }
 *
 * Semua method aman dipanggil walau tabel set_batas_resep belum ada: aturan
 * dianggap kosong sehingga peresepan tetap berjalan seperti biasa.
 *
 * @author penyesuaian lokal SIMRS
 */
public class batasresep {
    private static final Connection koneksi = koneksiDB.condb();
    private static final Map<String, List<Aturan>> aturanPerObat = new HashMap<String, List<Aturan>>();
    private static boolean sudahMuat = false;

    /** Satu baris aturan batas untuk satu obat. */
    public static class Aturan {
        public String kodeBrng = "";
        public String periode = "BULAN";
        public String tindakan = "PERINGATAN";
        public double jmlMaks = 0;
        public double persenPeringatan = 80;
        public String keterangan = "";
    }

    /** Satu periode yang terpicu pada pemeriksaan. */
    public static class Baris {
        public String periode = "";
        public String keterangan = "";
        public double jmlMaks = 0;
        public double jmlTerpakai = 0;
        public double jmlDiresepkan = 0;
        public double persen = 0;
        public boolean melebihi = false;
        public boolean blokir = false;
    }

    /** Hasil pemeriksaan satu obat. */
    public static class Hasil {
        public boolean adaAturan = false;
        public boolean adaPeringatan = false;
        public boolean mendekati = false;
        public boolean melebihi = false;
        public boolean blokir = false;
        public String kodeBrng = "";
        public String periode = "";
        public String keterangan = "";
        public double jmlMaks = 0;
        public double jmlTerpakai = 0;
        public double jmlDiresepkan = 0;
        public double persen = 0;
        public final List<Baris> daftar = new ArrayList<Baris>();

        /** true bila ada periode yang terlampaui dan pengaturannya memakai tindakan BLOKIR. */
        public boolean adaBlokir() {
            for (Baris b : daftar) {
                if (b.melebihi && b.blokir) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Paksa muat ulang aturan (dipanggil setelah pengaturan batas diubah). */
    public static synchronized void muatUlang() {
        sudahMuat = false;
        aturanPerObat.clear();
        muat();
    }

    private static synchronized void muat() {
        if (sudahMuat) {
            return;
        }
        sudahMuat = true;
        aturanPerObat.clear();
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = koneksi.prepareStatement(
                    "select set_batas_resep.kode_brng, set_batas_resep.periode, set_batas_resep.jml_maks, "
                    + "set_batas_resep.persen_peringatan, set_batas_resep.tindakan, ifnull(set_batas_resep.keterangan,'') as keterangan "
                    + "from set_batas_resep where set_batas_resep.aktif='Ya' order by set_batas_resep.kode_brng,set_batas_resep.periode");
            rs = ps.executeQuery();
            while (rs.next()) {
                Aturan a = new Aturan();
                a.kodeBrng = rs.getString("kode_brng");
                a.periode = rs.getString("periode");
                a.jmlMaks = rs.getDouble("jml_maks");
                a.persenPeringatan = rs.getDouble("persen_peringatan");
                a.tindakan = rs.getString("tindakan");
                a.keterangan = rs.getString("keterangan");
                if (a.jmlMaks <= 0) {
                    continue;
                }
                if (!aturanPerObat.containsKey(a.kodeBrng)) {
                    aturanPerObat.put(a.kodeBrng, new ArrayList<Aturan>());
                }
                aturanPerObat.get(a.kodeBrng).add(a);
            }
        } catch (Exception e) {
            // Tabel belum dibuat / database bermasalah: jangan pernah menghalangi peresepan.
            System.out.println("Notif Batas Resep : " + e);
            aturanPerObat.clear();
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
            } catch (Exception e) {
            }
            try {
                if (ps != null) {
                    ps.close();
                }
            } catch (Exception e) {
            }
        }
    }

    /** Daftar aturan aktif untuk satu obat (kosong bila tidak dibatasi). */
    public static List<Aturan> getAturan(String kodeBrng) {
        muat();
        List<Aturan> daftar = aturanPerObat.get(kodeBrng == null ? "" : kodeBrng.trim());
        if (daftar == null) {
            daftar = new ArrayList<Aturan>();
        }
        return daftar;
    }

    public static boolean adaAturan(String kodeBrng) {
        return !getAturan(kodeBrng).isEmpty();
    }

    /**
     * Periksa satu obat untuk satu pasien.
     *
     * @param noRkmMedis nomor rekam medis pasien (bukan no_rawat)
     * @param kodeBrng   kode barang obat
     * @param jmlResep   jumlah yang akan diresepkan, dalam satuan resep_dokter.jml
     * @param noResepDikecualikan nomor resep yang sedang diedit (agar tidak dihitung dua kali); boleh ""
     * @return hasil pemeriksaan; gunakan field adaAturan/mendekati/melebihi
     */
    public static Hasil cek(String noRkmMedis, String kodeBrng, double jmlResep, String noResepDikecualikan) {
        Hasil hasil = new Hasil();
        hasil.kodeBrng = kodeBrng == null ? "" : kodeBrng.trim();
        hasil.jmlDiresepkan = jmlResep;
        List<Aturan> daftar = getAturan(hasil.kodeBrng);
        hasil.adaAturan = !daftar.isEmpty();
        if (daftar.isEmpty() || noRkmMedis == null || noRkmMedis.trim().equals("")) {
            return hasil;
        }
        String pengecualian = noResepDikecualikan == null ? "" : noResepDikecualikan.trim();

        for (Aturan a : daftar) {
            double terpakai = pemakaianPeriode(noRkmMedis.trim(), hasil.kodeBrng, a.periode, pengecualian);
            double total = terpakai + jmlResep;
            double persen = a.jmlMaks > 0 ? (total / a.jmlMaks) * 100 : 0;
            boolean lebih = total > a.jmlMaks;
            if (!lebih && persen < a.persenPeringatan) {
                // periode ini masih jauh dari batas, tidak perlu dilaporkan
                continue;
            }
            Baris b = new Baris();
            b.periode = a.periode;
            b.keterangan = a.keterangan;
            b.jmlMaks = a.jmlMaks;
            b.jmlTerpakai = terpakai;
            b.jmlDiresepkan = jmlResep;
            b.persen = persen;
            b.melebihi = lebih;
            b.blokir = "BLOKIR".equalsIgnoreCase(a.tindakan);
            hasil.daftar.add(b);
            hasil.adaPeringatan = true;

            // Simpan periode terberat: yang melebihi selalu menang,
            // sesama melebihi / sesama mendekati dipilih persen terbesar.
            boolean ganti = hasil.periode.equals("")
                    || (lebih && !hasil.melebihi)
                    || (lebih == hasil.melebihi && persen > hasil.persen);
            if (ganti) {
                hasil.periode = b.periode;
                hasil.jmlMaks = b.jmlMaks;
                hasil.jmlTerpakai = b.jmlTerpakai;
                hasil.persen = b.persen;
                hasil.keterangan = b.keterangan;
                hasil.melebihi = b.melebihi;
                hasil.blokir = b.blokir;
                hasil.mendekati = !b.melebihi;
            }
        }
        return hasil;
    }

    /**
     * Total pemakaian obat oleh pasien pada periode berjalan (sebelum resep ini),
     * dihitung dari resep dokter biasa + kandungan racikan.
     */
    public static double pemakaianPeriode(String noRkmMedis, String kodeBrng, String periode, String noResepDikecualikan) {
        double total = 0;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            ps = koneksi.prepareStatement(
                    "select coalesce(sum(x.jml),0) as total from ("
                    + "select resep_dokter.jml as jml from resep_dokter "
                    + "inner join resep_obat on resep_obat.no_resep=resep_dokter.no_resep "
                    + "inner join reg_periksa on reg_periksa.no_rawat=resep_obat.no_rawat "
                    + "where reg_periksa.no_rkm_medis=? and resep_dokter.kode_brng=? "
                    + "and reg_periksa.stts<>'Batal' and resep_obat.tgl_peresepan between " + tanggalAwal(periode) + " and curdate() "
                    + "and resep_dokter.no_resep<>? "
                    + "union all "
                    + "select (resep_dokter_racikan_detail.jml*resep_dokter_racikan.jml_dr) as jml "
                    + "from resep_dokter_racikan_detail "
                    + "inner join resep_dokter_racikan on resep_dokter_racikan.no_resep=resep_dokter_racikan_detail.no_resep "
                    + "and resep_dokter_racikan.no_racik=resep_dokter_racikan_detail.no_racik "
                    + "inner join resep_obat on resep_obat.no_resep=resep_dokter_racikan_detail.no_resep "
                    + "inner join reg_periksa on reg_periksa.no_rawat=resep_obat.no_rawat "
                    + "where reg_periksa.no_rkm_medis=? and resep_dokter_racikan_detail.kode_brng=? "
                    + "and reg_periksa.stts<>'Batal' and resep_obat.tgl_peresepan between " + tanggalAwal(periode) + " and curdate() "
                    + "and resep_dokter_racikan_detail.no_resep<>?"
                    + ") x");
            ps.setString(1, noRkmMedis);
            ps.setString(2, kodeBrng);
            ps.setString(3, noResepDikecualikan);
            ps.setString(4, noRkmMedis);
            ps.setString(5, kodeBrng);
            ps.setString(6, noResepDikecualikan);
            rs = ps.executeQuery();
            if (rs.next()) {
                total = rs.getDouble("total");
            }
        } catch (Exception e) {
            System.out.println("Notif Batas Resep (pemakaian) : " + e);
            total = 0;
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
            } catch (Exception e) {
            }
            try {
                if (ps != null) {
                    ps.close();
                }
            } catch (Exception e) {
            }
        }
        return total;
    }

    /** Awal periode dalam bentuk ekspresi SQL (aman, bukan input pengguna). */
    private static String tanggalAwal(String periode) {
        if ("HARI".equalsIgnoreCase(periode)) {
            return "curdate()";
        } else if ("MINGGU".equalsIgnoreCase(periode)) {
            return "date_sub(curdate(),interval 6 day)";
        } else if ("TAHUN".equalsIgnoreCase(periode)) {
            return "makedate(year(curdate()),1)";
        }
        return "date_format(curdate(),'%Y-%m-01')";
    }

    /** Label periode untuk ditampilkan ke pengguna. */
    public static String labelPeriode(String periode) {
        if ("HARI".equalsIgnoreCase(periode)) {
            return "hari ini";
        } else if ("MINGGU".equalsIgnoreCase(periode)) {
            return "7 hari terakhir";
        } else if ("TAHUN".equalsIgnoreCase(periode)) {
            return "tahun ini";
        }
        return "bulan ini";
    }

    /** Label periode dari sisi batas, mis. "per hari". */
    public static String labelPeriodeBatas(String periode) {
        if ("HARI".equalsIgnoreCase(periode)) {
            return "per hari";
        } else if ("MINGGU".equalsIgnoreCase(periode)) {
            return "per minggu (7 hari)";
        } else if ("TAHUN".equalsIgnoreCase(periode)) {
            return "per tahun";
        }
        return "per bulan";
    }

    /**
     * Kalimat peringatan siap tampil, memakai bahasa yang mudah dipahami dokter
     * (tanpa istilah teknis/tanda kurung siku).
     */
    public static String pesan(Hasil h, String namaBrng, String satuan) {
        String sat = (satuan == null || satuan.trim().equals("")) ? "" : " " + satuan.trim();
        StringBuilder sb = new StringBuilder();

        sb.append(namaBrng).append("\n");
        sb.append("------------------------------------------------------------------\n");
        if (h.melebihi) {
            sb.append("Jumlah yang Anda resepkan MELEBIHI batas yang ditetapkan farmasi.\n\n");
        } else {
            sb.append("Jumlah yang Anda resepkan sudah MENDEKATI batas yang ditetapkan farmasi.\n\n");
        }

        sb.append("Resep Anda sekarang : ").append(batasAngka(h.jmlDiresepkan)).append(sat).append("\n\n");

        for (Baris b : h.daftar) {
            sb.append("Batas maksimal ").append(labelPeriodeBatas(b.periode)).append(" : ")
              .append(batasAngka(b.jmlMaks)).append(sat).append("\n");
            sb.append("Sudah diresepkan ").append(labelPeriode(b.periode)).append(" : ")
              .append(batasAngka(b.jmlTerpakai)).append(sat).append("\n");
            sb.append("Bila resep ini disimpan, total menjadi ")
              .append(batasAngka(b.jmlTerpakai + b.jmlDiresepkan)).append(sat)
              .append(", yaitu ").append(Math.round(b.persen)).append("% dari batas ")
              .append(labelPeriodeBatas(b.periode)).append(".");
            if (b.melebihi && b.blokir) {
                sb.append(" PADA BATAS INI RESEP TIDAK BOLEH DISIMPAN.");
            }
            sb.append("\n\n");
        }

        if (h.keterangan != null && !h.keterangan.trim().equals("")) {
            sb.append("Dasar aturan dari farmasi: ").append(h.keterangan.trim()).append("\n\n");
        }

        if (h.adaBlokir()) {
            sb.append("Apa yang bisa dilakukan:\n")
              .append("- Kurangi jumlah obat, atau\n")
              .append("- ganti dengan obat lain, atau\n")
              .append("- hubungi farmasi / DPJP bila pasien memang memerlukan dosis ini.\n\n")
              .append("Resep ini belum bisa disimpan sampai jumlahnya disesuaikan.");
        } else if (h.melebihi) {
            sb.append("Saran: kurangi jumlahnya atau ganti obat lain. Bila pasien memang memerlukan dosis ini, ")
              .append("resep boleh dilanjutkan, tetapi tuliskan alasannya pada kolom keterangan/aturan pakai.");
        } else {
            sb.append("Saran: periksa kembali kebutuhan obat pasien sebelum resep disimpan.");
        }
        return sb.toString();
    }

    private static String batasAngka(double angka) {
        if (angka == Math.floor(angka)) {
            return String.valueOf((long) angka);
        }
        return String.valueOf(angka);
    }

    /** Simpan jejak audit peringatan. Kegagalan pencatatan tidak menghentikan peresepan. */
    public static void catat(String noResep, String noRawat, String noRkmMedis, Hasil h,
            String namaBrng, String keputusan, String user, String keterangan) {
        if (h == null || !h.adaAturan) {
            return;
        }
        PreparedStatement ps = null;
        try {
            ps = koneksi.prepareStatement(
                    "insert into log_batas_resep (waktu,no_resep,no_rawat,no_rkm_medis,kode_brng,nama_brng,periode,"
                    + "jml_terpakai,jml_diresepkan,jml_maks,persen,status,keputusan,user,keterangan) "
                    + "values (now(),?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
            ps.setString(1, noResep);
            ps.setString(2, noRawat);
            ps.setString(3, noRkmMedis);
            ps.setString(4, h.kodeBrng);
            ps.setString(5, namaBrng);
            ps.setString(6, h.periode);
            ps.setDouble(7, h.jmlTerpakai);
            ps.setDouble(8, h.jmlDiresepkan);
            ps.setDouble(9, h.jmlMaks);
            ps.setDouble(10, h.persen);
            ps.setString(11, h.melebihi ? "MELEBIHI" : "MENDEKATI");
            ps.setString(12, keputusan);
            ps.setString(13, user);
            ps.setString(14, keterangan);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Notif Batas Resep (log) : " + e);
        } finally {
            try {
                if (ps != null) {
                    ps.close();
                }
            } catch (Exception e) {
            }
        }
    }
}
