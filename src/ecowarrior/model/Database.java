package ecowarrior.model;

import ecowarrior.util.Assets;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * MODEL (operasi database): koneksi JDBC dan semua query ke tabel tachievement.
 * Hanya satu tabel dengan kolom username, destroyer, fire, achievement (sesuai modul).
 * Pengaturan koneksi dibaca dari db.properties (bawaan: XAMPP, user root tanpa password).
 */
public class Database {

    // Pengaturan koneksi bawaan (cocok untuk XAMPP). Bisa diubah lewat file db.properties.
    private String url = "jdbc:mysql://localhost:3306/db_ecowarrior?useSSL=false&allowPublicKeyRetrieval=true";
    private String user = "root";
    private String password = "";

    // Constructor: membaca db.properties kalau filenya ada.
    public Database() {
        File f = new File(Assets.projectRoot(), "db.properties");
        if (!f.isFile()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            url = p.getProperty("db.url", url);
            user = p.getProperty("db.user", user);
            password = p.getProperty("db.password", password);
        } catch (IOException e) {
            System.err.println("db.properties tidak terbaca, memakai pengaturan bawaan.");
        }
    }

    // Membuka koneksi ke MySQL. Kalau driver tidak ada, tampilkan pesan yang jelas.
    private Connection connect() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Driver MySQL (mysql-connector-j) tidak ditemukan. "
                    + "Letakkan file .jar-nya di folder lib/.", e);
        }
        return DriverManager.getConnection(url, user, password);
    }

    /** Seluruh data untuk tabel di menu utama, achievement tertinggi di atas. */
    public List<PlayerStats> findAll() throws SQLException {
        // Perintah SQL: ambil semua pemain, achievement tertinggi di atas.
        String sql = "SELECT username, destroyer, fire, achievement FROM tachievement "
                   + "ORDER BY achievement DESC, username ASC";
        List<PlayerStats> list = new ArrayList<PlayerStats>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(read(rs));
        }
        return list;
    }

    /** Data pemain, atau null jika username belum terdaftar. */
    public PlayerStats findByUsername(String username) throws SQLException {
        String sql = "SELECT username, destroyer, fire, achievement FROM tachievement WHERE username = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            // Isi tanda ? di SQL dengan username. PreparedStatement juga mencegah SQL injection.
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? read(rs) : null;
            }
        }
    }

    /** Dipanggil saat Play: username baru -> INSERT (nilai 0); sudah ada -> tidak membuat baris baru. */
    public PlayerStats registerIfAbsent(String username) throws SQLException {
        PlayerStats existing = findByUsername(username);
        // Username sudah ada: jangan buat baris baru, pakai data yang sudah tersimpan.
        if (existing != null) return existing;
        String sql = "INSERT INTO tachievement (username, destroyer, fire, achievement) VALUES (?, 0, 0, 0)";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.executeUpdate();
        }
        return new PlayerStats(username, 0, 0, 0);
    }

    /** Menambah hasil sesi ke total tersimpan (akumulatif). achievement += destroyer + fire. */
    public void addSessionResult(String username, int destroyer, int fire) throws SQLException {
        // UPDATE menambah nilai lama dengan hasil sesi ini (bukan menggantinya), jadi achievement bersifat akumulatif.
        String sql = "UPDATE tachievement SET destroyer = destroyer + ?, fire = fire + ?, "
                   + "achievement = achievement + ? WHERE username = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, destroyer);
            ps.setInt(2, fire);
            ps.setInt(3, destroyer + fire);
            ps.setString(4, username);
            ps.executeUpdate();
        }
    }

    // Mengubah satu baris hasil query menjadi objek PlayerStats.
    private PlayerStats read(ResultSet rs) throws SQLException {
        return new PlayerStats(rs.getString("username"), rs.getInt("destroyer"), rs.getInt("fire"), rs.getInt("achievement"));
    }
}
