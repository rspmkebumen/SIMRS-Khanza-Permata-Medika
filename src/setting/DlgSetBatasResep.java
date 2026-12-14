package setting;

import fungsi.WarnaTable;
import fungsi.akses;
import fungsi.batasInput;
import fungsi.batasresep;
import fungsi.koneksiDB;
import fungsi.validasi;
import inventory.DlgBarang;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import widget.Table;

/**
 * Pengaturan batas peresepan obat.
 *
 * Satu baris = satu aturan: kode barang + periode (HARI/MINGGU/BULAN/TAHUN) +
 * jumlah maksimal + ambang peringatan + tindakan (PERINGATAN/BLOKIR).
 * Satu obat boleh punya beberapa baris (mis. HARI 8 tablet dan BULAN 60 tablet).
 *
 * Data disimpan di tabel set_batas_resep
 * (lihat upgrade_peringatan_batas_resep.sql).
 *
 * Form ini sengaja dibuat tanpa file .form agar tidak mengganggu desain NetBeans.
 */
public class DlgSetBatasResep extends javax.swing.JDialog {

    private final DefaultTableModel tabMode;
    private final validasi Valid = new validasi();
    private final Connection koneksi = koneksiDB.condb();
    private final WarnaTable warna = new WarnaTable();

    private Table tbAturan;
    private JTextField TCari;
    private JTextField KodeBarang, NamaBarang, JmlMaks, Persen, Keterangan;
    private JComboBox<String> CmbPeriode, CmbTindakan, CmbAktif;
    private JButton BtnBarang, BtnSimpan, BtnHapus, BtnBersih, BtnKeluar, BtnAll;

    public DlgSetBatasResep(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        this.setTitle("::[ Pengaturan Batas Peresepan Obat ]::");
        tabMode = new DefaultTableModel(null, new Object[]{
            "Kode Barang", "Nama Barang", "Periode", "Maks", "Ambang(%)", "Tindakan", "Keterangan", "Aktif"
        }) {
            @Override
            public boolean isCellEditable(int rowIndex, int colIndex) {
                return false;
            }
        };
        initComponents();
        setSize(1000, 620);
        setLocationRelativeTo(null);
        tampil("");
    }

    private void initComponents() {
        JPanel panelUtama = new JPanel(new BorderLayout(4, 4));
        panelUtama.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        // ---------- atas: pencarian ----------
        JPanel panelCari = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 3));
        panelCari.add(new JLabel("Cari Obat :"));
        TCari = new JTextField(30);
        TCari.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyReleased(java.awt.event.KeyEvent evt) {
                tampil(TCari.getText().trim());
            }
        });
        panelCari.add(TCari);
        BtnAll = new JButton("Tampilkan Semua");
        BtnAll.addActionListener((ActionEvent e) -> {
            TCari.setText("");
            tampil("");
        });
        panelCari.add(BtnAll);
        panelUtama.add(panelCari, BorderLayout.NORTH);

        // ---------- tengah: tabel ----------
        tbAturan = new Table();
        tbAturan.setModel(tabMode);
        tbAturan.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        int[] lebar = {110, 260, 90, 70, 85, 110, 240, 60};
        for (int k = 0; k < lebar.length; k++) {
            TableColumn kolom = tbAturan.getColumnModel().getColumn(k);
            kolom.setPreferredWidth(lebar[k]);
        }
        tbAturan.setDefaultRenderer(Object.class, warna);
        tbAturan.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (tbAturan.getSelectedRow() != -1) {
                    isiField(tbAturan.getSelectedRow());
                }
            }
        });
        JScrollPane scroll = new JScrollPane(tbAturan);
        scroll.setBorder(BorderFactory.createLineBorder(new java.awt.Color(200, 200, 200)));
        panelUtama.add(scroll, BorderLayout.CENTER);

        // ---------- kanan: form input ----------
        JPanel panelIsi = new JPanel(new GridBagLayout());
        panelIsi.setBorder(BorderFactory.createTitledBorder("Aturan Batas"));
        panelIsi.setPreferredSize(new Dimension(330, 420));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 3, 3, 3);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        KodeBarang = new JTextField(12);
        KodeBarang.setEditable(false);
        NamaBarang = new JTextField(18);
        NamaBarang.setEditable(false);
        BtnBarang = new JButton("Pilih Obat");
        BtnBarang.addActionListener((ActionEvent e) -> pilihBarang());
        JPanel panelObat = new JPanel(new BorderLayout(3, 0));
        panelObat.add(KodeBarang, BorderLayout.WEST);
        panelObat.add(BtnBarang, BorderLayout.EAST);

        CmbPeriode = new JComboBox<>(new String[]{"HARI", "MINGGU", "BULAN", "TAHUN"});
        CmbPeriode.setSelectedItem("BULAN");
        JmlMaks = new JTextField(8);
        JmlMaks.setDocument(new batasInput((byte)10).getOnlyAngka(JmlMaks));
        Persen = new JTextField(5);
        Persen.setDocument(new batasInput((byte)3).getOnlyAngka(Persen));
        Persen.setText("80");
        CmbTindakan = new JComboBox<>(new String[]{"PERINGATAN", "BLOKIR"});
        Keterangan = new JTextField(20);
        Keterangan.setDocument(new batasInput((byte)150).getKata(Keterangan));
        CmbAktif = new JComboBox<>(new String[]{"Ya", "Tidak"});

        int baris = 0;
        baris = tambahBaris(panelIsi, g, baris, "Kode Obat", panelObat);
        baris = tambahBaris(panelIsi, g, baris, "Nama Obat", NamaBarang);
        baris = tambahBaris(panelIsi, g, baris, "Periode", CmbPeriode);
        baris = tambahBaris(panelIsi, g, baris, "Jumlah Maks", JmlMaks);
        baris = tambahBaris(panelIsi, g, baris, "Ambang (%)", Persen);
        baris = tambahBaris(panelIsi, g, baris, "Tindakan", CmbTindakan);
        baris = tambahBaris(panelIsi, g, baris, "Keterangan", Keterangan);
        baris = tambahBaris(panelIsi, g, baris, "Aktif", CmbAktif);

        JLabel info = new JLabel("<html><body style='width:290px'>"
                + "Peringatan muncul bila total pemakaian pasien pada periode berjalan "
                + "mencapai ambang di atas, dan BLOKIR mencegah resep disimpan bila batas terlampaui."
                + "</body></html>");
        g.gridx = 0;
        g.gridy = baris;
        g.gridwidth = 2;
        panelIsi.add(info, g);
        g.gridwidth = 1;

        panelUtama.add(panelIsi, BorderLayout.EAST);

        // ---------- bawah: tombol ----------
        JPanel panelTombol = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        BtnSimpan = new JButton("Simpan");
        BtnSimpan.addActionListener((ActionEvent e) -> simpandata());
        BtnHapus = new JButton("Hapus");
        BtnHapus.addActionListener((ActionEvent e) -> hapus());
        BtnBersih = new JButton("Bersihkan");
        BtnBersih.addActionListener((ActionEvent e) -> bersih());
        BtnKeluar = new JButton("Keluar");
        BtnKeluar.addActionListener((ActionEvent e) -> dispose());
        panelTombol.add(BtnSimpan);
        panelTombol.add(BtnHapus);
        panelTombol.add(BtnBersih);
        panelTombol.add(BtnKeluar);
        panelUtama.add(panelTombol, BorderLayout.SOUTH);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(panelUtama, BorderLayout.CENTER);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    }

    private int tambahBaris(JPanel panel, GridBagConstraints g, int baris, String label, java.awt.Component komponen) {
        g.gridx = 0;
        g.gridy = baris;
        g.weightx = 0;
        panel.add(new JLabel(label), g);
        g.gridx = 1;
        g.weightx = 1;
        panel.add(komponen, g);
        return baris + 1;
    }

    /** Muat daftar aturan. */
    public void tampil(String cari) {
        Valid.tabelKosong(tabMode);
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            String sql = "select set_batas_resep.kode_brng,ifnull(databarang.nama_brng,'') as nama_brng,"
                    + "set_batas_resep.periode,set_batas_resep.jml_maks,set_batas_resep.persen_peringatan,"
                    + "set_batas_resep.tindakan,ifnull(set_batas_resep.keterangan,'') as keterangan,set_batas_resep.aktif "
                    + "from set_batas_resep left join databarang on databarang.kode_brng=set_batas_resep.kode_brng ";
            if (cari.equals("")) {
                ps = koneksi.prepareStatement(sql + "order by databarang.nama_brng,set_batas_resep.periode");
            } else {
                ps = koneksi.prepareStatement(sql
                        + "where databarang.nama_brng like ? or set_batas_resep.kode_brng like ? "
                        + "order by databarang.nama_brng,set_batas_resep.periode");
                ps.setString(1, "%" + cari + "%");
                ps.setString(2, "%" + cari + "%");
            }
            rs = ps.executeQuery();
            while (rs.next()) {
                tabMode.addRow(new Object[]{
                    rs.getString("kode_brng"), rs.getString("nama_brng"), rs.getString("periode"),
                    Valid.SetAngka(rs.getString("jml_maks")), Valid.SetAngka(rs.getString("persen_peringatan")),
                    rs.getString("tindakan"), rs.getString("keterangan"), rs.getString("aktif")
                });
            }
        } catch (Exception e) {
            String pesan = String.valueOf(e);
            if (pesan.toLowerCase().contains("doesn't exist") || pesan.toLowerCase().contains("unknown column")) {
                JOptionPane.showMessageDialog(rootPane,
                        "Pengaturan batas peresepan belum siap.\n\n"
                        + "Tabel/kolom baru belum ada di database. Jalankan sekali berkas\n"
                        + "upgrade_peringatan_batas_resep.sql pada database sik, lalu buka menu ini lagi.\n\n"
                        + "Detail : " + pesan, "Batas Peresepan Belum Siap", JOptionPane.WARNING_MESSAGE);
                BtnSimpan.setEnabled(false);
                BtnHapus.setEnabled(false);
            } else {
                JOptionPane.showMessageDialog(rootPane, "Gagal membaca pengaturan batas peresepan :\n" + pesan);
            }
        } finally {
            tutup(rs, ps);
        }
    }

    private void isiField(int baris) {
        try {
            KodeBarang.setText(tabMode.getValueAt(baris, 0).toString());
            NamaBarang.setText(tabMode.getValueAt(baris, 1).toString());
            CmbPeriode.setSelectedItem(tabMode.getValueAt(baris, 2).toString());
            JmlMaks.setText(tabMode.getValueAt(baris, 3).toString());
            Persen.setText(tabMode.getValueAt(baris, 4).toString());
            CmbTindakan.setSelectedItem(tabMode.getValueAt(baris, 5).toString());
            Keterangan.setText(tabMode.getValueAt(baris, 6).toString());
            CmbAktif.setSelectedItem(tabMode.getValueAt(baris, 7).toString());
        } catch (Exception e) {
        }
    }

    private void bersih() {
        KodeBarang.setText("");
        NamaBarang.setText("");
        CmbPeriode.setSelectedItem("BULAN");
        JmlMaks.setText("");
        Persen.setText("80");
        CmbTindakan.setSelectedItem("PERINGATAN");
        Keterangan.setText("");
        CmbAktif.setSelectedItem("Ya");
        TCari.requestFocus();
    }

    private void pilihBarang() {
        final DlgBarang barang = new DlgBarang(null, false);
        barang.emptTeks();
        barang.isCek();
        barang.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        barang.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (barang.getTable().getSelectedRow() != -1) {
                    KodeBarang.setText(barang.getTable().getValueAt(barang.getTable().getSelectedRow(), 1).toString());
                    NamaBarang.setText(barang.getTable().getValueAt(barang.getTable().getSelectedRow(), 2).toString());
                }
            }
        });
        barang.setSize(getWidth() - 40, getHeight() - 40);
        barang.setLocationRelativeTo(this);
        barang.setVisible(true);
    }

    private void simpandata() {
        if (KodeBarang.getText().trim().equals("")) {
            Valid.textKosong(KodeBarang, "Obat");
            return;
        }
        if (JmlMaks.getText().trim().equals("") || Valid.SetAngka(JmlMaks.getText()) <= 0) {
            Valid.textKosong(JmlMaks, "Jumlah Maksimal");
            return;
        }
        double ambang = 80;
        if (!Persen.getText().trim().equals("")) {
            ambang = Valid.SetAngka(Persen.getText());
        }
        if (ambang <= 0 || ambang > 100) {
            JOptionPane.showMessageDialog(rootPane, "Ambang peringatan harus antara 1 sampai 100 persen.");
            Persen.requestFocus();
            return;
        }
        PreparedStatement ps = null;
        try {
            ps = koneksi.prepareStatement(
                    "insert into set_batas_resep (kode_brng,periode,jml_maks,persen_peringatan,tindakan,keterangan,aktif) "
                    + "values (?,?,?,?,?,?,?) on duplicate key update jml_maks=values(jml_maks),"
                    + "persen_peringatan=values(persen_peringatan),tindakan=values(tindakan),"
                    + "keterangan=values(keterangan),aktif=values(aktif)");
            ps.setString(1, KodeBarang.getText().trim());
            ps.setString(2, CmbPeriode.getSelectedItem().toString());
            ps.setDouble(3, Valid.SetAngka(JmlMaks.getText()));
            ps.setDouble(4, ambang);
            ps.setString(5, CmbTindakan.getSelectedItem().toString());
            ps.setString(6, Keterangan.getText().trim());
            ps.setString(7, CmbAktif.getSelectedItem().toString());
            ps.executeUpdate();
            batasresep.muatUlang();
            tampil(TCari.getText().trim());
            bersih();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(rootPane, "Gagal menyimpan aturan batas peresepan :\n" + e);
        } finally {
            tutup(null, ps);
        }
    }

    private void hapus() {
        if (tbAturan.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(rootPane, "Pilih dulu aturan pada tabel yang mau dihapus.");
            return;
        }
        int baris = tbAturan.getSelectedRow();
        String kode = tabMode.getValueAt(baris, 0).toString();
        String periode = tabMode.getValueAt(baris, 2).toString();
        if (JOptionPane.showConfirmDialog(rootPane, "Hapus aturan " + tabMode.getValueAt(baris, 1)
                + " periode " + periode + " ?", "Konfirmasi", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        PreparedStatement ps = null;
        try {
            ps = koneksi.prepareStatement("delete from set_batas_resep where kode_brng=? and periode=?");
            ps.setString(1, kode);
            ps.setString(2, periode);
            ps.executeUpdate();
            batasresep.muatUlang();
            tampil(TCari.getText().trim());
            bersih();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(rootPane, "Gagal menghapus aturan :\n" + e);
        } finally {
            tutup(null, ps);
        }
    }

    private void tutup(ResultSet rs, PreparedStatement ps) {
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

    public void isCek() {
        if (!akses.getset_batas_resep()) {
            BtnSimpan.setEnabled(false);
            BtnHapus.setEnabled(false);
            BtnBarang.setEnabled(false);
        }
    }
}
