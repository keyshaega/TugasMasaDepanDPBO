package ecowarrior.presenter;

import ecowarrior.model.Database;
import ecowarrior.model.GameModel;
import ecowarrior.model.PlayerStats;
import ecowarrior.model.Projectile;
import ecowarrior.util.SoundManager;
import ecowarrior.view.MainFrame;
import ecowarrior.view.MenuPanel;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.sql.SQLException;
import javax.swing.*;

/**
 * PRESENTER: penghubung Model (GameModel, Database) dan View (MainFrame, MenuPanel, GamePanel).
 * - Menerima aksi pengguna dari View: Play, klik mouse, Space/Pause, tombol kembali.
 * - Menjalankan game loop dengan Swing Timer (tanpa thread manual).
 * - Meminta Model menyimpan hasil sesi ke database tepat sekali setiap sesi berakhir.
 */
public class GamePresenter {

    // Tiga keadaan aplikasi: sedang di menu, sedang bermain, atau di layar game over.
    private enum State { MENU, PLAYING, GAME_OVER }

    // Hal yang dikelola Presenter: jendela (View), akses database (Model), dan permainan yang sedang berjalan.
    private final MainFrame frame;
    private final Database db = new Database();

    private State state = State.MENU;
    private GameModel model;
    private Timer timer;          // game loop
    private long lastNanos;

    // Suara: backsound dan sound effect. Presenter yang memutar suara berdasarkan kejadian di Model.
    private final SoundManager sound = new SoundManager();
    // Nilai terakhir yang dilihat Presenter, dipakai untuk mendeteksi kejadian baru tiap tick.
    private int seenKills, seenFires, seenRecruited, seenDragons;
    private int seenWater, seenFireballs;

    // Constructor: menghubungkan View dengan Presenter dan memasang tombol Space.
    public GamePresenter(MainFrame frame) {
        this.frame = frame;
        frame.getMenuPanel().setPresenter(this);
        frame.getGamePanel().setPresenter(this);
        bindSpaceKey();
    }

    // Menampilkan jendela lalu membuka menu utama.
    public void start() {
        frame.setVisible(true);
        showMenu();
    }

    /** Key Binding: Space bekerja selama jendela aktif, apa pun komponen yang sedang fokus. */
    private void bindSpaceKey() {
        JRootPane root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0, false), "pauseGame");
        root.getActionMap().put("pauseGame", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { onPauseRequested(); }
        });
    }

    // ===================== MENU =====================
    // Kembali ke menu: hentikan game loop, lalu segarkan tabel dari database.
    private void showMenu() {
        stopLoop();
        state = State.MENU;
        model = null;
        sound.playMusic("music_menu");
        refreshTable();
        frame.showMenu();
    }

    /** Tabel selalu diambil langsung dari database. */
    private void refreshTable() {
        MenuPanel menu = frame.getMenuPanel();
        try {
            menu.showAchievements(db.findAll());
        } catch (SQLException e) {
            menu.clearAchievements();
            menu.setStatus("Database tidak dapat dibaca: " + e.getMessage(), true);
        }
    }

    /** Dipanggil View saat tombol PLAY ditekan. */
    public void onPlay(String rawName) {
        if (state != State.MENU) return;
        // Buang spasi di awal dan akhir nama.
        String username = rawName == null ? "" : rawName.trim();
        // Validasi: username tidak boleh kosong.
        if (username.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Username tidak boleh kosong.", "Eco Warrior", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (username.length() > 50) {
            JOptionPane.showMessageDialog(frame, "Username maksimal 50 karakter.", "Eco Warrior", JOptionPane.WARNING_MESSAGE);
            return;
        }
        PlayerStats stats;
        try {
            stats = db.registerIfAbsent(username);   // baru -> INSERT nilai 0; sudah ada -> pakai data tersimpan
        } catch (SQLException e) {
            showDbError("Tidak dapat terhubung ke database, permainan tidak dapat dimulai.", e.getMessage());
            return;
        }
        // Semua syarat terpenuhi: buat permainan baru lalu jalankan game loop.
        model = new GameModel(stats.username);
        frame.getGamePanel().startSession(model, stats.achievement);
        state = State.PLAYING;
        resetSoundCounters();
        sound.play("click");
        sound.playMusic("music_game");
        frame.showGame();
        startLoop();
    }

    // ===================== GAME LOOP (Swing Timer) =====================
    // Memulai game loop dengan Swing Timer. Timer ini jalan di thread Swing, jadi tidak perlu thread manual.
    private void startLoop() {
        lastNanos = System.nanoTime();
        timer = new Timer(16, new ActionListener() {     // ~60 FPS, dijalankan di thread Swing
            @Override public void actionPerformed(ActionEvent e) { tick(); }
        });
        timer.start();
    }

    // Menghentikan game loop.
    private void stopLoop() {
        if (timer != null) { timer.stop(); timer = null; }
    }

    /** Satu langkah game: hitung dt, perbarui Model, minta View menggambar ulang. */
    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min((now - lastNanos) / 1e9, 0.05);   // batasi agar tidak "loncat" saat lag
        lastNanos = now;
        // Semua logika game dihitung oleh Model. Presenter hanya memanggilnya.
        model.update(dt);
        playEventSounds();
        frame.getGamePanel().repaint();
        // Kalau sudah menang atau kalah, akhiri permainan.
        if (model.isGameOver()) onGameOver();
    }

    // ===================== GAME OVER, PAUSE, INPUT =====================
    // Permainan selesai (menang atau kalah): hentikan loop, simpan hasil satu kali, lalu tampilkan layar akhir.
    private void onGameOver() {
        stopLoop();                                 // hentikan seluruh pergerakan dan serangan
        state = State.GAME_OVER;
        sound.stopMusic();
        sound.play(model.getResult() == GameModel.Result.WON ? "victory" : "gameover");
        frame.getGamePanel().showGameOver(saveSession());
    }

    /** Space / tombol Pause: hentikan game, simpan hasil sesi, kembali ke tampilan awal. */
    public void onPauseRequested() {
        // Kalau sedang bermain: berhenti, simpan hasil, lalu kembali ke menu.
        if (state == State.PLAYING) {
            stopLoop();
            String msg = saveSession();
            if (msg.startsWith("Gagal")) showDbError("Hasil sesi tidak dapat disimpan.", msg);
            showMenu();
        } else if (state == State.GAME_OVER) {
            showMenu();
        }
    }

    // Tombol kembali di layar akhir. Hasil sudah tersimpan, jadi langsung ke menu.
    public void onBackToMenu() {
        if (state == State.GAME_OVER) showMenu();
    }

    /** Klik mouse di arena: pilih Destroyer / titik api; Eco Warrior terdekat bergerak menyerang. */
    public void onArenaClick(double x, double y) {
        if (state == State.PLAYING && model.handleClick(x, y)) sound.play("click");
    }

    // ===================== SUARA =====================
    /** Dipanggil View saat pemain menggeser slider volume musik (0..100). */
    public void onMusicVolume(int percent) { sound.setMusicVolume(percent / 100.0); }

    /** Dipanggil View saat slider volume SFX dilepas (0..100); memainkan contoh bunyi. */
    public void onSfxVolume(int percent, boolean preview) {
        sound.setSfxVolume(percent / 100.0);
        if (preview) sound.play("splash");
    }

    public int getMusicPercent() { return (int) Math.round(sound.getMusicVolume() * 100); }
    public int getSfxPercent() { return (int) Math.round(sound.getSfxVolume() * 100); }

    // Mengosongkan penghitung kejadian saat permainan baru dimulai.
    private void resetSoundCounters() {
        seenKills = 0; seenFires = 0; seenRecruited = 0; seenDragons = 0;
        seenWater = 0; seenFireballs = 0;
    }

    /** Membandingkan kondisi Model dengan tick sebelumnya; kalau ada yang bertambah, putar suaranya. */
    private void playEventSounds() {
        int kills = model.getSessionDestroyer(), fires = model.getSessionFire();
        if (kills > seenKills) sound.play("explosion");          // Destroyer kalah
        if (fires > seenFires) sound.play("splash");             // api padam
        if (model.getRecruited() > seenRecruited) sound.play("recruit");   // warrior baru
        if (model.getDestroyers().size() > seenDragons) sound.play("roar");   // Destroyer baru muncul
        int water = 0, balls = 0;
        for (Projectile p : model.getProjectiles()) { if (p.isFire) balls++; else water++; }
        if (water > seenWater) sound.play("water");              // warrior menembak air
        if (balls > seenFireballs) sound.play("fireball");       // naga menyembur api
        seenKills = kills; seenFires = fires; seenRecruited = model.getRecruited();
        seenDragons = model.getDestroyers().size(); seenWater = water; seenFireballs = balls;
    }

    // ===================== DATABASE =====================
    /**
     * Menyimpan statistik yang BELUM tersimpan. Setelah berhasil, model.markSaved() dipanggil
     * sehingga penyimpanan kedua tidak akan menghitung hal yang sama lagi.
     */
    private String saveSession() {
        // Ambil hanya statistik yang BELUM disimpan, jadi tidak ada penghitungan ganda.
        int d = model.getUnsavedDestroyer(), f = model.getUnsavedFire();
        // Tidak ada yang perlu disimpan.
        if (d == 0 && f == 0) return "Hasil sesi: tidak ada perubahan untuk disimpan.";
        try {
            db.addSessionResult(model.getUsername(), d, f);
            model.markSaved();
            return "Hasil sesi berhasil disimpan ke database (+" + (d + f) + " achievement).";
        } catch (SQLException e) {
            return "Gagal menyimpan ke database: " + e.getMessage();
        }
    }

    // Menampilkan dialog error database beserta langkah pengecekannya.
    private void showDbError(String info, String detail) {
        JOptionPane.showMessageDialog(frame,
                info + "\n\nPeriksa:\n- MySQL sudah berjalan\n- Database db_ecowarrior sudah dibuat (sql/db_ecowarrior.sql)\n"
                + "- Pengaturan di db.properties sudah benar\n- Driver mysql-connector-j ada di folder lib/\n\nDetail: " + detail,
                "Kesalahan Database", JOptionPane.ERROR_MESSAGE);
    }
}
