package ecowarrior.view;

import ecowarrior.model.*;
import ecowarrior.presenter.GamePresenter;
import ecowarrior.util.Assets;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * VIEW: menggambar permainan. Hanya MEMBACA data dari GameModel, tidak mengubah logika game.
 *
 * Kanvas logika (diskalakan agar pas di jendela, proporsi tetap):
 *   - bagian atas  : dashboard HUD (HUD_H piksel) berisi 5 kartu statistik
 *   - bagian bawah : arena permainan (GameModel.WIDTH x GameModel.HEIGHT)
 *
 * Urutan render arena (sesuai modul):
 *  1 background (di-cache: rumput, jalur, dekorasi, pinggir arena) -> 2 tanah hangus -> bunker
 *  -> 3 pohon -> 4 api & asap -> 5 karakter -> 6 proyektil & efek -> 7 UI
 */
public class GamePanel extends javax.swing.JPanel {

    // Ukuran kanvas: dashboard di atas (HUD_H), arena di bawahnya. Semua digambar dalam ukuran logika lalu diskalakan ke jendela.
    static final int HUD_H = 100;
    static final int CANVAS_W = GameModel.WIDTH;
    static final int CANVAS_H = HUD_H + GameModel.HEIGHT;

    // Warna tema: hijau hutan, krem, cokelat tanah, oranye api, merah Destroyer, emas, dan biru langit.
    private static final Color CREAM = new Color(250, 243, 224);
    private static final Color FOREST = new Color(46, 94, 58);
    private static final Color BROWN = new Color(110, 78, 50);
    private static final Color ORANGE = new Color(224, 100, 36);
    private static final Color RED = new Color(190, 50, 40);
    private static final Color GOLD = new Color(214, 160, 30);
    private static final Color SKY = new Color(46, 128, 190);

    // Area klik tombol: Pause ada di arena, Kembali ke Menu ada di layar akhir.
    private static final Rectangle PAUSE_BTN = new Rectangle(GameModel.WIDTH - 150, 8, 140, 26);   // koordinat arena
    private static final Rectangle BACK_BTN = new Rectangle(CANVAS_W / 2 - 130, 140 + 460 - 72, 260, 48); // koordinat kanvas

    // Data yang ditampilkan: model permainan, presenter (untuk meneruskan klik), dan beberapa penanda tampilan.
    private GameModel model;
    private GamePresenter presenter;
    private int baseAchievement;        // achievement tersimpan sebelum sesi ini
    private boolean showGameOver;
    private String saveMessage = "";
    private BufferedImage background;   // background statis yang sudah digambar sekali

    // Skala dan geseran supaya tampilan pas dan proporsional di jendela berukuran berapa pun.
    private double scale = 1, offX = 0, offY = 0;

    // Constructor: mengatur warna dasar dan mulai mendengarkan mouse.
    public GamePanel() {
        setBackground(new Color(24, 48, 30));
        setFocusable(true);
        // Klik mouse: View tidak mengurus logikanya. Dia hanya mengubah posisi klik lalu meneruskannya ke Presenter.
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (presenter == null || model == null) return;
                // Ubah posisi klik di layar menjadi posisi di kanvas logika.
                double lx = (e.getX() - offX) / scale, ly = (e.getY() - offY) / scale;   // layar -> koordinat kanvas
                if (showGameOver) {
                    if (BACK_BTN.contains(lx, ly)) presenter.onBackToMenu();
                    return;
                }
                if (ly < HUD_H) return;                       // klik di dashboard tidak memilih target
                double ax = lx, ay = ly - HUD_H;              // koordinat arena
                if (PAUSE_BTN.contains(ax, ay)) presenter.onPauseRequested();
                else presenter.onArenaClick(ax, ay);
            }
        });
        // Gerakan mouse: kursor berubah menjadi tangan kalau ada di atas target yang bisa diklik.
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                if (model == null) return;
                double lx = (e.getX() - offX) / scale, ly = (e.getY() - offY) / scale;
                boolean hand = showGameOver ? BACK_BTN.contains(lx, ly)
                        : (ly >= HUD_H && (PAUSE_BTN.contains(lx, ly - HUD_H) || model.hasTargetAt(lx, ly - HUD_H)));
                setCursor(Cursor.getPredefinedCursor(hand ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        });
    }

    // ===== Dipanggil Presenter =====
    // Dipanggil saat awal program untuk menghubungkan View dengan Presenter.
    public void setPresenter(GamePresenter p) { this.presenter = p; }

    // Dipanggil Presenter saat permainan baru dimulai: simpan model, lalu gambar background statisnya sekali.
    public void startSession(GameModel m, int baseAchievement) {
        this.model = m;
        this.baseAchievement = baseAchievement;
        this.showGameOver = false;
        this.saveMessage = "";
        this.background = buildBackground(m);
        repaint();
    }

    // Dipanggil Presenter saat permainan selesai, supaya layar menang atau kalah ditampilkan.
    public void showGameOver(String saveMessage) {
        this.saveMessage = saveMessage;
        this.showGameOver = true;
        setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    // =====================================================================
    // Method utama untuk menggambar. Swing memanggilnya otomatis setiap kali repaint() dipanggil.
    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (model == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Hitung skala supaya seluruh kanvas muat di jendela, tidak terpotong dan tidak gepeng.
        scale = Math.min(getWidth() / (double) CANVAS_W, getHeight() / (double) CANVAS_H);
        offX = (getWidth() - CANVAS_W * scale) / 2;
        offY = (getHeight() - CANVAS_H * scale) / 2;
        g2.translate(offX, offY);
        g2.scale(scale, scale);
        g2.setClip(0, 0, CANVAS_W, CANVAS_H);

        // Gambar arena di bawah dashboard (digeser ke bawah sebesar HUD_H).
        Graphics2D arena = (Graphics2D) g2.create();
        arena.translate(0, HUD_H);
        arena.setClip(0, 0, GameModel.WIDTH, GameModel.HEIGHT);
        drawArena(arena);
        arena.dispose();

        // Dashboard digambar di atas arena, lalu layar menang/kalah kalau permainan sudah selesai.
        drawHud(g2);
        if (showGameOver) drawGameOver(g2);
        g2.dispose();
    }

    // =====================================================================
    //  ARENA
    // =====================================================================
    // Menggambar arena sesuai urutan dari modul: background paling belakang, UI paling depan.
    private void drawArena(Graphics2D g) {
        double t = model.getElapsed();
        g.drawImage(background, 0, 0, null);                       // 1. background + dekorasi
        drawScorched(g);                                           // 2. tanah hangus
        drawBunkers(g, t);
        drawTrees(g);                                              // 3. pohon
        drawFireAndSmoke(g, t);                                    // 4. api dan asap
        drawWarriors(g);                                           // 5. karakter
        drawDestroyers(g, t);
        drawProjectiles(g, t);                                     // 6. proyektil dan efek
        drawEffects(g);
        drawPauseButton(g);                                        // 7. UI di arena
    }

    private void drawScorched(Graphics2D g) {
        // Tanah hangus ada tepat di bawah setiap pohon CHARRED (posisi mengikuti pohon, lebih lebar dari tajuk)
        for (Tree t : model.getTrees()) {
            if (t.isCharred()) drawCentered(g, Assets.scorchedGround, t.getX(), t.getY() - t.getHeight() * 0.10, t.getHeight() * 1.30, 1f);
        }
    }

    // Menggambar kedua bunker. Bunker Destroyer diberi cahaya membara yang berdenyut.
    private void drawBunkers(Graphics2D g, double time) {
        // cahaya membara berdenyut di depan bunker Destroyer
        double pulse = 0.5 + 0.5 * Math.sin(time * 3);
        float r = 95;
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(GameModel.DEST_X, GameModel.DEST_Y + 55), r,
                new float[]{0f, 1f}, new Color[]{new Color(255, 110, 30, (int) (70 + 50 * pulse)), new Color(255, 110, 30, 0)}));
        g.fill(new Ellipse2D.Double(GameModel.DEST_X - r, GameModel.DEST_Y + 55 - r, r * 2, r * 2));
        drawCentered(g, Assets.ecoBunker, GameModel.ECO_X, GameModel.ECO_Y, GameModel.ECO_W, 1f);
        drawCentered(g, Assets.destroyerBunker, GameModel.DEST_X, GameModel.DEST_Y, GameModel.DEST_W, 1f);
    }

    // Menggambar pohon. Gambar yang dipakai dipilih berdasarkan status pohon.
    private void drawTrees(Graphics2D g) {
        for (Tree t : model.getTrees()) {
            BufferedImage img;
            switch (t.getState()) {
                case DAMAGED: img = Assets.treeDamaged; break;
                case CHARRED: img = Assets.treeCharred; break;
                default:      img = Assets.treeHealthy[t.getVariant()];   // HEALTHY & BURNING
            }
            drawBottomCenter(g, img, t.getX(), t.getY(), t.getHeight(), t.isFlipped());
        }
    }

    // Menggambar api dan asap di pohon yang terbakar, plus bar kecil progres kerusakannya.
    private void drawFireAndSmoke(Graphics2D g, double time) {
        for (Tree t : model.getTrees()) {
            if (!t.isOnFire()) continue;
            boolean damaged = t.getState() == Tree.State.DAMAGED;
            double fx = t.getFireX(), fy = t.getFireY();
            int puffs = damaged ? 4 : 2;                           // asap naik (lebih banyak jika DAMAGED)
            for (int i = 0; i < puffs; i++) {
                double ph = (time * 0.6 + i / (double) puffs + t.getX() * 0.013) % 1.0;
                double r = 8 + 16 * ph;
                int alpha = (int) (110 * (1 - ph));
                g.setColor(new Color(70, 70, 70, Math.max(0, alpha)));
                g.fill(new Ellipse2D.Double(fx + Math.sin(ph * 6 + i) * 10 - r, fy - 20 - ph * 55 - r, r * 2, r * 2));
            }
            double flick = 1 + 0.12 * Math.sin(time * 14 + t.getX());   // api berkedip
            double w = (damaged ? 62 : 46) * flick;
            drawBottomCenter(g, Assets.fire, fx, fy + 18, w * Assets.fire.getHeight() / Assets.fire.getWidth(), false);
            double bw = 44, bx = t.getX() - bw / 2, by = fy - 58;   // bar progres menuju kerusakan berikutnya
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(new RoundRectangle2D.Double(bx - 1, by - 1, bw + 2, 7, 6, 6));
            g.setColor(damaged ? new Color(200, 40, 30) : ORANGE);
            g.fill(new RoundRectangle2D.Double(bx, by, bw * t.getBurnProgress(), 5, 5, 5));
        }
    }

    // Menggambar semua Eco Warrior. Warrior yang diperintah pemain diberi lingkaran putus-putus ke targetnya.
    private void drawWarriors(Graphics2D g) {
        for (EcoWarrior w : model.getWarriors()) {
            g.setColor(new Color(0, 0, 0, 40));                    // bayangan
            g.fill(new Ellipse2D.Double(w.x - 16, w.y - 5, 32, 10));
            drawBottomCenter(g, Assets.ecoWarrior, w.x, w.y, 74, w.facingRight);   // senjata di kiri gambar -> cerminkan
            if (w.manualTarget && w.hasTarget()) {                 // indikator target pilihan pemain (lingkaran putus-putus)
                double cx = w.treeTarget != null ? w.treeTarget.getCenterX() : w.dragonTarget.x;
                double cy = w.treeTarget != null ? w.treeTarget.getCenterY() : w.dragonTarget.y;
                double rad = (w.treeTarget != null ? w.treeTarget.getHitRadius() : w.dragonTarget.getHitRadius()) + 8;
                g.setColor(new Color(255, 255, 255, 230));
                g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{7, 6}, 0));
                g.draw(new Ellipse2D.Double(cx - rad, cy - rad, rad * 2, rad * 2));
                g.setStroke(new BasicStroke(1.8f));
                g.setColor(new Color(255, 210, 60, 200));          // garis penghubung warrior -> target
                g.drawLine((int) w.x, (int) (w.y - 40), (int) cx, (int) cy);
                g.setStroke(new BasicStroke(1f));
            }
        }
    }

    // Menggambar naga: bayangan, gambar naga yang naik-turun, dan bar nyawa.
    private void drawDestroyers(Graphics2D g, double time) {
        for (Destroyer d : model.getDestroyers()) {
            double bob = Math.sin(time * 4 + d.phase) * 5;         // naik-turun saat terbang
            g.setColor(new Color(0, 0, 0, 45));
            g.fill(new Ellipse2D.Double(d.x - 32, d.y + 50, 64, 14));
            drawCentered(g, Assets.destroyerDragon, d.x, d.y + bob, Destroyer.SIZE * Assets.destroyerDragon.getWidth()
                    / Assets.destroyerDragon.getHeight(), 1f);
            double bw = 64, bx = d.x - bw / 2, by = d.y - 74;       // bar HP
            g.setColor(new Color(0, 0, 0, 140));
            g.fill(new RoundRectangle2D.Double(bx - 1, by - 1, bw + 2, 9, 6, 6));
            g.setColor(new Color(220, 50, 40));
            g.fill(new RoundRectangle2D.Double(bx, by, bw * Math.max(0, d.hp) / d.maxHp, 7, 6, 6));
        }
    }

    // Menggambar bola api (berkedip) dan peluru air (diputar mengikuti arah geraknya).
    private void drawProjectiles(Graphics2D g, double time) {
        for (Projectile p : model.getProjectiles()) {
            if (p.isFire) {
                drawCentered(g, Assets.fire, p.x, p.y, 36 * (1 + 0.15 * Math.sin(time * 25)), 1f);
            } else {
                AffineTransform old = g.getTransform();
                g.rotate(p.angle, p.x, p.y);
                drawCentered(g, Assets.waterProjectile, p.x, p.y, 30, 1f);
                g.setTransform(old);
            }
        }
    }

    /** Efek visual: cipratan, uap, percikan, target baru, rekrut, dan teks poin. */
    private void drawEffects(Graphics2D g) {
        for (Effect e : model.getEffects()) {
            double p = e.progress();
            int fade = (int) (255 * (1 - p));
            switch (e.type) {
                case SPLASH:
                    drawCentered(g, Assets.waterSplash, e.x, e.y, 30 + 50 * p, (float) (1 - p));
                    break;
                case STEAM:                                         // uap putih naik saat air mengenai api
                    for (int i = 0; i < 4; i++) {
                        double r = 7 + 9 * p + i * 2;
                        g.setColor(new Color(240, 245, 250, (int) (150 * (1 - p))));
                        g.fill(new Ellipse2D.Double(e.x + (i - 1.5) * 9 - r, e.y - p * 38 - i * 5 - r, r * 2, r * 2));
                    }
                    break;
                case SPARKLE:                                       // percikan hijau-biru saat api padam
                    for (int i = 0; i < 9; i++) {
                        double ang = i * Math.PI * 2 / 9, dist = 14 + 44 * p;
                        double sx = e.x + Math.cos(ang) * dist, sy = e.y + Math.sin(ang) * dist - 10 * p;
                        g.setColor(i % 2 == 0 ? new Color(90, 220, 120, fade) : new Color(120, 210, 255, fade));
                        drawStar(g, sx, sy, 7 * (1 - p * 0.5), 3);
                    }
                    break;
                case HIT:                                           // percikan merah saat Destroyer terkena
                    g.setColor(new Color(255, 90, 40, (int) (170 * (1 - p))));
                    double hr = 10 + 22 * p;
                    g.fill(new Ellipse2D.Double(e.x - hr, e.y - hr, hr * 2, hr * 2));
                    g.setStroke(new BasicStroke(2.5f));
                    g.setColor(new Color(255, 220, 90, fade));
                    for (int i = 0; i < 6; i++) {
                        double ang = i * Math.PI / 3 + 0.4;
                        g.drawLine((int) (e.x + Math.cos(ang) * (hr + 2)), (int) (e.y + Math.sin(ang) * (hr + 2)),
                                   (int) (e.x + Math.cos(ang) * (hr + 12)), (int) (e.y + Math.sin(ang) * (hr + 12)));
                    }
                    g.setStroke(new BasicStroke(1f));
                    break;
                case EXPLOSION:
                    for (int i = 0; i < 3; i++) {
                        double r = (20 + 70 * p) * (1 - i * 0.25);
                        g.setColor(new Color(255, i == 0 ? 120 : 200, i == 2 ? 80 : 30, (int) (200 * (1 - p))));
                        g.fill(new Ellipse2D.Double(e.x - r, e.y - r, r * 2, r * 2));
                    }
                    break;
                case TARGET:                                        // warrior baru mendapat target: cincin + tanda seru
                    g.setColor(new Color(120, 220, 255, fade));
                    g.setStroke(new BasicStroke(2.5f));
                    double tr = 10 + 22 * p;
                    g.draw(new Ellipse2D.Double(e.x - tr, e.y + 30 - tr * 0.5, tr * 2, tr));
                    g.setStroke(new BasicStroke(1f));
                    outlinedText(g, "!", e.x - 3, e.y - 6 - 12 * p, new Font("SansSerif", Font.BOLD, 22), new Color(255, 215, 50, fade));
                    break;
                case MARKER:                                        // penanda target yang diklik
                    double mr = 50 * (1 - p) + 14;
                    g.setColor(new Color(255, 255, 255, (int) (230 * (1 - p))));
                    g.setStroke(new BasicStroke(3f));
                    g.draw(new Ellipse2D.Double(e.x - mr, e.y - mr, mr * 2, mr * 2));
                    g.setStroke(new BasicStroke(1f));
                    break;
                case RECRUIT:                                       // Eco Warrior baru direkrut
                    double rr = 16 + 40 * p;
                    g.setColor(new Color(90, 220, 120, (int) (200 * (1 - p))));
                    g.setStroke(new BasicStroke(3.5f));
                    g.draw(new Ellipse2D.Double(e.x - rr, e.y + 30 - rr * 0.6, rr * 2, rr * 1.2));
                    g.setStroke(new BasicStroke(1f));
                    drawText(g, e.text, e.x, e.y - 20 - 26 * p, 17, new Color(60, 190, 90, fade), true);
                    break;
                case TEXT:                                          // teks poin melayang naik
                    drawText(g, e.text, e.x, e.y - 34 * p, 19, new Color((e.color >> 16) & 255, (e.color >> 8) & 255, e.color & 255, fade), true);
                    break;
            }
        }
    }

    // Tombol Pause kecil di pojok kanan atas arena. Fungsinya sama dengan tombol Space.
    private void drawPauseButton(Graphics2D g) {
        g.setColor(new Color(224, 100, 36, 235));
        g.fill(new RoundRectangle2D.Double(PAUSE_BTN.x, PAUSE_BTN.y, PAUSE_BTN.width, PAUSE_BTN.height, 12, 12));
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.drawString("II Pause (Space)", PAUSE_BTN.x + 16, PAUSE_BTN.y + 18);
    }

    // =====================================================================
    //  DASHBOARD HUD (5 kartu)
    // =====================================================================
    // Dashboard 5 kartu: Player, Battle, Forest, Achievement, dan Waktu.
    private void drawHud(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(40, 82, 50), 0, HUD_H, new Color(24, 54, 33)));
        g.fillRect(0, 0, CANVAS_W, HUD_H);
        g.setColor(new Color(0, 0, 0, 90));
        g.fillRect(0, HUD_H - 3, CANVAS_W, 3);

        // Tinggi kartu, jarak antar kartu, dan lebar masing-masing kartu.
        int y = 7, h = HUD_H - 15, gap = 6;
        int[] w = {215, 235, 265, 190, 150};
        int x = 10;

        // ---- 1. PLAYER ----
        drawCard(g, x, y, w[0], h, FOREST, "PLAYER", 0);
        int warriors = model.getWarriors().size();
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.setColor(FOREST);
        g.drawString(clip(g, model.getUsername(), w[0] - 20), x + 10, y + 45);
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g.setColor(BROWN);
        g.drawString("Eco Warrior", x + 10, y + 62);
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        g.setColor(FOREST);
        String wtxt = warriors + "/" + GameModel.MAX_WARRIORS;
        g.drawString(wtxt, x + w[0] - 10 - g.getFontMetrics().stringWidth(wtxt), y + 62);
        // Penanda warrior baru saja direkrut (berlaku 1,5 detik).
        boolean justRecruited = model.getElapsed() - model.getLastRecruitTime() < 1.5;
        boolean full = warriors >= GameModel.MAX_WARRIORS;
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.setColor(justRecruited ? new Color(40, 150, 70) : BROWN);
        g.drawString(full ? "Pasukan penuh" : justRecruited ? "Warrior baru!" : "Rekrut berikutnya", x + 10, y + 78);
        if (!full) {
            for (int i = 0; i < GameModel.POINTS_PER_WARRIOR; i++) {          // 3 lingkaran progres poin
                double cx = x + w[0] - 20 - (GameModel.POINTS_PER_WARRIOR - 1 - i) * 17, cy = y + 74;
                boolean filled = justRecruited || i < model.getRecruitProgress();
                g.setColor(filled ? (justRecruited ? new Color(60, 190, 90) : ORANGE) : new Color(210, 200, 175));
                g.fill(new Ellipse2D.Double(cx - 6, cy - 6, 12, 12));
                g.setColor(BROWN);
                g.draw(new Ellipse2D.Double(cx - 6, cy - 6, 12, 12));
            }
        }
        x += w[0] + gap;

        // ---- 2. BATTLE ----
        drawCard(g, x, y, w[1], h, RED, "BATTLE", 1);
        int half = w[1] / 2;
        drawStat(g, x + 10, y + 30, "Destroyer kalah", String.valueOf(model.getSessionDestroyer()), RED);
        drawStat(g, x + half + 2, y + 30, "Destroyer aktif", String.valueOf(model.getDestroyers().size()), new Color(200, 90, 20));
        drawStat(g, x + 10, y + 55, "Api dipadamkan", String.valueOf(model.getSessionFire()), SKY);
        drawStat(g, x + half + 2, y + 55, "Api aktif", String.valueOf(model.getActiveFires()), ORANGE);
        x += w[1] + gap;

        // ---- 3. FOREST ----
        drawCard(g, x, y, w[2], h, new Color(70, 140, 70), "FOREST  -  " + model.getTrees().size() + " pohon", 2);
        String[] labels = {"Sehat", "Terbakar", "Rusak", "Hangus"};
        int[] counts = {model.countTrees(Tree.State.HEALTHY), model.countTrees(Tree.State.BURNING),
                        model.countTrees(Tree.State.DAMAGED), model.countTrees(Tree.State.CHARRED)};
        Color[] cols = {new Color(60, 150, 60), ORANGE, new Color(170, 115, 35), new Color(80, 80, 80)};
        int cw = (w[2] - 12) / 4;
        for (int i = 0; i < 4; i++) {
            int cx = x + 6 + i * cw;
            g.setColor(cols[i]);
            g.fill(new Ellipse2D.Double(cx + 4, y + 34, 9, 9));
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g.setColor(BROWN);
            g.drawString(labels[i], cx + 15, y + 43);
            g.setFont(new Font("SansSerif", Font.BOLD, 26));
            g.setColor(cols[i]);
            g.drawString(String.valueOf(counts[i]), cx + 6, y + 72);
        }
        x += w[2] + gap;

        // ---- 4. ACHIEVEMENT ----
        // Kartu Achievement berkilau sebentar setiap pemain mendapat poin.
        boolean pulse = model.getElapsed() - model.getLastPointTime() < 0.6;
        if (pulse) {                                                           // kilau saat mendapat poin
            double k = 1 - (model.getElapsed() - model.getLastPointTime()) / 0.6;
            g.setColor(new Color(255, 215, 70, (int) (150 * k)));
            g.fill(new RoundRectangle2D.Double(x - 4, y - 4, w[3] + 8, h + 8, 18, 18));
        }
        drawCard(g, x, y, w[3], h, GOLD, "ACHIEVEMENT", 3);
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.setColor(BROWN);
        g.drawString("Sesi ini", x + 10, y + 40);
        g.drawString("Total", x + w[3] / 2 + 6, y + 40);
        g.setFont(new Font("SansSerif", Font.BOLD, pulse ? 30 : 28));
        g.setColor(GOLD.darker());
        g.drawString("+" + model.getSessionAchievement(), x + 10, y + 72);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.setColor(FOREST);
        g.drawString(String.valueOf(baseAchievement + model.getSessionAchievement()), x + w[3] / 2 + 6, y + 72);
        x += w[3] + gap;

        // ---- 5. TIMER ----
        // Sisa waktu. Di bawah 60 detik jadi oranye, di bawah 30 detik jadi merah dan berkedip.
        int left = (int) Math.ceil(model.getTimeLeft());
        boolean critical = left <= 30, warn = left <= 60;
        boolean blink = critical && ((int) (model.getElapsed() * 2) % 2 == 0);
        boolean over = model.isGameOver();
        if (over) { critical = false; warn = false; blink = false; }
        Color tcol = over ? (model.getResult() == GameModel.Result.WON ? new Color(46, 140, 75) : RED) : critical ? RED : warn ? ORANGE : SKY;
        drawCard(g, x, y, w[4], h, tcol, over ? "SELESAI" : critical ? "HAMPIR HABIS!" : "WAKTU", 4);
        if (blink) {
            g.setColor(new Color(255, 80, 60, 70));
            g.fill(new RoundRectangle2D.Double(x, y, w[4], h, 14, 14));
        }
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        g.setColor(tcol);
        String tt = String.format("%02d:%02d", left / 60, left % 60);
        g.drawString(tt, x + (w[4] - g.getFontMetrics().stringWidth(tt)) / 2, y + 62);
        double frac = Math.min(1.0, model.getElapsed() / GameModel.DURATION);
        g.setColor(new Color(210, 200, 175));
        g.fill(new RoundRectangle2D.Double(x + 10, y + 70, w[4] - 20, 8, 8, 8));
        g.setColor(tcol);
        g.fill(new RoundRectangle2D.Double(x + 10, y + 70, (w[4] - 20) * frac, 8, 8, 8));
    }

    /** Kartu dengan header berwarna dan ikon. */
    private void drawCard(Graphics2D g, int x, int y, int w, int h, Color accent, String title, int icon) {
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 3, w, h, 14, 14));       // bayangan
        RoundRectangle2D shape = new RoundRectangle2D.Double(x, y, w, h, 14, 14);
        g.setColor(CREAM);
        g.fill(shape);
        Shape oldClip = g.getClip();
        g.clip(shape);
        g.setColor(accent);
        g.fillRect(x, y, w, 25);                                               // header
        g.setClip(oldClip);
        g.setColor(accent.darker());
        g.setStroke(new BasicStroke(2f));
        g.draw(shape);
        g.setStroke(new BasicStroke(1f));
        g.setColor(Color.WHITE);                                               // ikon di lingkaran putih
        g.fill(new Ellipse2D.Double(x + 5, y + 3, 19, 19));
        drawIcon(g, icon, x + 14.5, y + 12.5);
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.setColor(Color.WHITE);
        g.drawString(title, x + 30, y + 17);
    }

    /** Ikon kategori: 0 warrior, 1 naga, 2 pohon, 3 bintang, 4 jam. */
    private void drawIcon(Graphics2D g, int icon, double cx, double cy) {
        switch (icon) {
            case 0: drawFit(g, Assets.ecoWarrior, cx, cy, 17); break;
            case 1: drawFit(g, Assets.destroyerDragon, cx, cy, 17); break;
            case 2: drawFit(g, Assets.treeHealthy[0], cx, cy, 17); break;
            case 3: g.setColor(GOLD); drawStar(g, cx, cy, 8.5, 5); break;
            default:
                g.setColor(SKY);
                g.setStroke(new BasicStroke(1.8f));
                g.draw(new Ellipse2D.Double(cx - 7, cy - 7, 14, 14));
                g.drawLine((int) cx, (int) cy, (int) cx, (int) cy - 5);
                g.drawLine((int) cx, (int) cy, (int) cx + 4, (int) cy + 2);
                g.setStroke(new BasicStroke(1f));
        }
    }

    // Menggambar satu statistik: label kecil di atas, angka besar di bawahnya.
    private void drawStat(Graphics2D g, int x, int y, String label, String value, Color color) {
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.setColor(BROWN);
        g.drawString(label, x, y + 8);
        g.setFont(new Font("SansSerif", Font.BOLD, 17));
        g.setColor(color);
        g.drawString(value, x, y + 23);
    }

    // =====================================================================
    //  LAYAR AKHIR: MENANG / KALAH
    // =====================================================================
    // Layar akhir. Menang dan kalah dibedakan lewat warna, judul, dan pesan.
    private void drawGameOver(Graphics2D g) {
        boolean win = model.getResult() == GameModel.Result.WON;
        g.setColor(win ? new Color(20, 70, 35, 120) : new Color(70, 12, 10, 150));
        g.fillRect(0, HUD_H, CANVAS_W, GameModel.HEIGHT);

        int px = 240, py = 140, pw = 620, ph = 460;
        Color accent = win ? new Color(46, 140, 75) : RED;
        RoundRectangle2D panel = new RoundRectangle2D.Double(px, py, pw, ph, 30, 30);
        g.setColor(new Color(250, 243, 224, 248));
        g.fill(panel);
        Shape oldClip = g.getClip();
        g.clip(panel);
        g.setColor(accent);
        g.fillRect(px, py, pw, 92);
        g.setClip(oldClip);
        g.setColor(BROWN);
        g.setStroke(new BasicStroke(3f));
        g.draw(panel);
        g.setStroke(new BasicStroke(1f));

        // Judul dan pesan berbeda untuk menang dan kalah.
        String title = win ? "VICTORY!" : "GAME OVER";
        centerText(g, title, new Font("SansSerif", Font.BOLD, 46), Color.WHITE, py + 58);
        if (win) {                                                             // bintang emas di kiri-kanan judul
            g.setColor(new Color(255, 214, 70));
            drawStar(g, px + 70, py + 46, 24, 5);
            drawStar(g, px + pw - 70, py + 46, 24, 5);
        } else {
            drawFit(g, Assets.destroyerDragon, px + 70, py + 46, 60);
            drawFit(g, Assets.destroyerDragon, px + pw - 70, py + 46, 60);
        }
        centerText(g, win ? "Kamu berhasil mempertahankan hutan!" : "Hutan berhasil dihancurkan oleh Destroyer...",
                new Font("SansSerif", Font.ITALIC, 17), accent.darker(), py + 122);

        int t = model.getTrees().size();
        String forest = "Sehat " + model.countTrees(Tree.State.HEALTHY) + "  |  Terbakar " + model.countTrees(Tree.State.BURNING)
                + "  |  Rusak " + model.countTrees(Tree.State.DAMAGED) + "  |  Hangus " + model.countTrees(Tree.State.CHARRED) + "  (dari " + t + ")";
        int sec = (int) model.getElapsed();
        // Daftar statistik yang ditampilkan. Tiap baris berisi nama dan nilainya.
        String[][] rows = {
            {"Username", model.getUsername()},
            {"Destroyer dikalahkan", String.valueOf(model.getSessionDestroyer())},
            {"Titik api dipadamkan", String.valueOf(model.getSessionFire())},
            {"Achievement sesi ini", String.valueOf(model.getSessionAchievement())},
            {"Eco Warrior direkrut", model.getRecruited() + "  (pasukan akhir: " + model.getWarriors().size() + ")"},
            {"Waktu permainan", String.format("%02d:%02d dari %02d:00", sec / 60, sec % 60, (int) GameModel.DURATION / 60)},
        };
        int y = py + 160;
        for (String[] r : rows) {
            g.setFont(new Font("SansSerif", Font.PLAIN, 16));
            g.setColor(BROWN);
            g.drawString(r[0], px + 50, y);
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            g.setColor(FOREST);
            g.drawString(clip(g, r[1], 300), px + 270, y);
            y += 27;
        }
        g.setFont(new Font("SansSerif", Font.PLAIN, 16));
        g.setColor(BROWN);
        g.drawString("Kondisi hutan", px + 50, y);
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.setColor(FOREST);
        g.drawString(clip(g, forest, pw - 100), px + 50, y + 20);

        boolean failed = saveMessage != null && saveMessage.startsWith("Gagal");
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        g.setColor(failed ? RED : BROWN);
        g.drawString(clip(g, saveMessage == null ? "" : saveMessage, pw - 80), px + 50, y + 46);

        g.setColor(ORANGE);
        g.fill(new RoundRectangle2D.Double(BACK_BTN.x, BACK_BTN.y, BACK_BTN.width, BACK_BTN.height, 16, 16));
        centerText(g, "Kembali ke Menu", new Font("SansSerif", Font.BOLD, 20), Color.WHITE, BACK_BTN.y + 32);
    }

    // =====================================================================
    //  BACKGROUND ARENA (digambar SEKALI per sesi, lalu di-cache)
    // =====================================================================
    // Background arena digambar SEKALI saja lalu disimpan sebagai gambar (cache), supaya game tetap ringan.
    private BufferedImage buildBackground(GameModel m) {
        int W = GameModel.WIDTH, H = GameModel.HEIGHT;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Random r = new Random(11);

        // Dasar background: gambar rumput dari aset.
        g.drawImage(Assets.arenaGround, 0, 0, W, H, null);

        // bercak rumput terang/gelap agar tidak polos
        for (int i = 0; i < 34; i++) {
            double w = 120 + r.nextDouble() * 150, h = 60 + r.nextDouble() * 80, x = r.nextDouble() * W, y = r.nextDouble() * H;
            g.setColor(i % 2 == 0 ? new Color(150, 200, 100, 26) : new Color(30, 90, 50, 26));
            g.fill(new Ellipse2D.Double(x - w / 2, y - h / 2, w, h));
        }

        // jalur tanah antar bunker (jalur utama pergerakan)
        double x1 = GameModel.ECO_X + 90, y1 = GameModel.ECO_Y - 10, x2 = GameModel.DEST_X - 90, y2 = GameModel.DEST_Y + 80;
        g.setStroke(new BasicStroke(54f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(160, 128, 84, 70));
        g.drawLine((int) x1, (int) y1, (int) x2, (int) y2);
        g.setStroke(new BasicStroke(32f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(190, 158, 108, 60));
        g.drawLine((int) x1, (int) y1, (int) x2, (int) y2);
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 26; i++) {                                         // batu-batu kecil di jalur
            double k = r.nextDouble();
            double sx = x1 + (x2 - x1) * k + (r.nextDouble() - 0.5) * 36, sy = y1 + (y2 - y1) * k + (r.nextDouble() - 0.5) * 36;
            g.setColor(new Color(150, 140, 125, 150));
            g.fill(new Ellipse2D.Double(sx, sy, 5 + r.nextDouble() * 4, 3 + r.nextDouble() * 3));
        }

        drawBunkerBases(g, r);

        for (Decoration d : m.getDecorations()) drawDecoration(g, d);

        drawBorder(g, W, H, r);

        // vignette lembut agar fokus ke tengah arena
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(W / 2.0, H / 2.0), (float) (W * 0.62),
                new float[]{0.6f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 25, 10, 90)}));
        g.fillRect(0, 0, W, H);
        g.dispose();
        return img;
    }

    /** Alas dan detail di sekitar kedua bunker. */
    private void drawBunkerBases(Graphics2D g, Random r) {
        // --- Eco Warrior Bunker: halaman batu krem dengan bunga dan bendera hijau ---
        double ex = GameModel.ECO_X, ey = GameModel.ECO_Y + 40;
        g.setColor(new Color(235, 225, 190, 150));
        g.fill(new Ellipse2D.Double(ex - 145, ey - 55, 290, 125));
        g.setColor(new Color(150, 130, 95, 170));
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(ex - 145, ey - 55, 290, 125));
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 24; i++) {                                         // batu tepi halaman
            double a = i * Math.PI * 2 / 24;
            g.setColor(new Color(165, 160, 150));
            g.fill(new Ellipse2D.Double(ex + Math.cos(a) * 145 - 5, ey + 7 + Math.sin(a) * 62 - 3, 10, 7));
        }
        drawFlag(g, ex - 125, ey + 40, new Color(60, 160, 80));
        // --- Destroyer Bunker: tanah hangus berbara dengan retakan ---
        double dx = GameModel.DEST_X, dy = GameModel.DEST_Y + 40;
        g.setColor(new Color(45, 28, 24, 175));
        g.fill(new Ellipse2D.Double(dx - 140, dy - 50, 280, 125));
        g.setColor(new Color(120, 30, 20, 190));
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(dx - 140, dy - 50, 280, 125));
        g.setStroke(new BasicStroke(1.8f));
        g.setColor(new Color(255, 120, 40, 140));
        for (int i = 0; i < 12; i++) {                                         // retakan lava
            double a = r.nextDouble() * Math.PI * 2, d0 = 30 + r.nextDouble() * 50, len = 14 + r.nextDouble() * 24;
            double sx = dx + Math.cos(a) * d0 * 1.3, sy = dy + 10 + Math.sin(a) * d0 * 0.55;
            g.drawLine((int) sx, (int) sy, (int) (sx + Math.cos(a + 0.6) * len), (int) (sy + Math.sin(a + 0.6) * len * 0.5));
        }
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 18; i++) {                                         // bara kecil
            g.setColor(new Color(255, 170 + r.nextInt(60), 50, 170));
            g.fill(new Ellipse2D.Double(dx - 120 + r.nextDouble() * 240, dy - 30 + r.nextDouble() * 100, 3, 3));
        }
        drawFlag(g, dx + 120, dy + 45, new Color(190, 40, 35));
    }

    // Menggambar bendera kecil: tiang cokelat dan kain berwarna.
    private void drawFlag(Graphics2D g, double x, double y, Color c) {
        g.setColor(new Color(0, 0, 0, 50));
        g.fill(new Ellipse2D.Double(x - 8, y - 3, 18, 6));
        g.setColor(new Color(90, 62, 40));
        g.setStroke(new BasicStroke(3f));
        g.drawLine((int) x, (int) y, (int) x, (int) y - 52);
        g.setStroke(new BasicStroke(1f));
        Path2D flag = new Path2D.Double();
        flag.moveTo(x + 1, y - 52);
        flag.lineTo(x + 30, y - 44);
        flag.lineTo(x + 1, y - 33);
        flag.closePath();
        g.setColor(c);
        g.fill(flag);
        g.setColor(c.darker());
        g.draw(flag);
    }

    /** Pagar semak di pinggir arena + bunga dan batu agar terlihat sebagai medan permainan. */
    private void drawBorder(Graphics2D g, int W, int H, Random r) {
        Color[] greens = {new Color(38, 92, 52), new Color(48, 110, 60), new Color(60, 128, 66), new Color(34, 80, 46)};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 2 * (W + H) / 20; i++) {
                double p = (i * 20.0) % (2.0 * (W + H)), x, y;
                if (p < W) { x = p; y = 6 + r.nextDouble() * 12; }                           // atas
                else if (p < W + H) { x = W - 6 - r.nextDouble() * 12; y = p - W; }           // kanan
                else if (p < 2 * W + H) { x = 2 * W + H - p; y = H - 6 - r.nextDouble() * 12; } // bawah
                else { x = 6 + r.nextDouble() * 12; y = 2 * (W + H) - p; }                    // kiri
                double rad = 11 + r.nextDouble() * 10;
                if (pass == 0) {
                    g.setColor(new Color(0, 0, 0, 45));
                    g.fill(new Ellipse2D.Double(x - rad + 3, y - rad + 4, rad * 2, rad * 2));
                } else {
                    g.setColor(greens[r.nextInt(greens.length)]);
                    g.fill(new Ellipse2D.Double(x - rad, y - rad, rad * 2, rad * 2));
                    g.setColor(new Color(150, 210, 110, 55));
                    g.fill(new Ellipse2D.Double(x - rad * 0.5, y - rad * 0.7, rad * 0.8, rad * 0.6));
                    if (r.nextInt(7) == 0) {                                                  // bunga kecil di pagar
                        g.setColor(r.nextBoolean() ? new Color(255, 245, 200) : new Color(255, 170, 190));
                        g.fill(new Ellipse2D.Double(x + rad * 0.2, y - rad * 0.2, 4, 4));
                    }
                }
            }
        }
        for (int i = 0; i < 14; i++) {                                                         // batu di tepi
            double bx = r.nextBoolean() ? 22 + r.nextDouble() * (W - 44) : (r.nextBoolean() ? 18 : W - 22);
            double by = bx < 25 || bx > W - 25 ? 40 + r.nextDouble() * (H - 80) : (r.nextBoolean() ? 22 : H - 22);
            drawRock(g, bx, by, 8 + r.nextDouble() * 8, i);
        }
    }

    // ---------- dekorasi procedural (tanpa aset tambahan, jadi tidak ada masalah lisensi) ----------
    // Memilih cara menggambar sesuai jenis dekorasi.
    private void drawDecoration(Graphics2D g, Decoration d) {
        switch (d.type) {
            case GRASS:  drawGrass(g, d.x, d.y, d.size, d.seed); break;
            case FLOWER: drawFlowers(g, d.x, d.y, d.size, d.seed); break;
            case BUSH:   drawBush(g, d.x, d.y, d.size, d.seed); break;
            default:     drawRock(g, d.x, d.y, d.size, d.seed);
        }
    }

    // Rumput: beberapa helai garis kecil yang agak melengkung.
    private void drawGrass(Graphics2D g, double x, double y, double s, int seed) {
        Random r = new Random(seed);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 6; i++) {
            double ang = -Math.PI / 2 + (i - 2.5) * 0.28 + (r.nextDouble() - 0.5) * 0.2, len = s * (0.7 + r.nextDouble() * 0.6);
            g.setColor(i % 2 == 0 ? new Color(36, 100, 48, 200) : new Color(70, 140, 70, 200));
            g.drawLine((int) x, (int) y, (int) (x + Math.cos(ang) * len), (int) (y + Math.sin(ang) * len));
        }
        g.setStroke(new BasicStroke(1f));
    }

    // Bunga: batang kecil dengan lima kelopak dan putik kuning.
    private void drawFlowers(Graphics2D g, double x, double y, double s, int seed) {
        Random r = new Random(seed);
        Color[] petals = {new Color(255, 250, 225), new Color(255, 214, 80), new Color(255, 160, 185), new Color(160, 200, 255)};
        Color pc = petals[seed % petals.length];
        for (int i = 0; i < 4; i++) {
            double fx = x + (r.nextDouble() - 0.5) * s * 2.2, fy = y + (r.nextDouble() - 0.5) * s * 0.9;
            g.setColor(new Color(50, 120, 60));
            g.drawLine((int) fx, (int) fy, (int) fx, (int) fy + 7);
            g.setColor(pc);
            for (int k = 0; k < 5; k++) {
                double a = k * Math.PI * 2 / 5;
                g.fill(new Ellipse2D.Double(fx + Math.cos(a) * 2.6 - 1.8, fy + Math.sin(a) * 2.6 - 1.8, 3.6, 3.6));
            }
            g.setColor(new Color(240, 170, 30));
            g.fill(new Ellipse2D.Double(fx - 1.5, fy - 1.5, 3, 3));
        }
    }

    // Semak: beberapa lingkaran hijau yang bertumpuk.
    private void drawBush(Graphics2D g, double x, double y, double s, int seed) {
        Random r = new Random(seed);
        g.setColor(new Color(0, 0, 0, 50));
        g.fill(new Ellipse2D.Double(x - s * 0.9, y - s * 0.15, s * 1.8, s * 0.4));
        Color[] greens = {new Color(44, 112, 58), new Color(58, 134, 66), new Color(72, 150, 74)};
        for (int i = 0; i < 5; i++) {
            double bx = x + (i - 2) * s * 0.38, by = y - s * 0.35 - Math.abs(i - 2) * -s * 0.05 - r.nextDouble() * s * 0.2;
            double rad = s * (0.42 + r.nextDouble() * 0.18);
            g.setColor(greens[i % 3]);
            g.fill(new Ellipse2D.Double(bx - rad, by - rad, rad * 2, rad * 2));
            g.setColor(new Color(170, 225, 120, 60));
            g.fill(new Ellipse2D.Double(bx - rad * 0.5, by - rad * 0.75, rad * 0.8, rad * 0.55));
        }
        if (seed % 3 == 0) {                                                                    // beberapa semak berbunga/berbuah
            g.setColor(new Color(235, 90, 80));
            for (int i = 0; i < 4; i++) g.fill(new Ellipse2D.Double(x + (r.nextDouble() - 0.5) * s * 1.3, y - s * (0.2 + r.nextDouble() * 0.6), 4, 4));
        }
    }

    // Batu: bentuk bulat tidak beraturan dengan bayangan dan kilau.
    private void drawRock(Graphics2D g, double x, double y, double s, int seed) {
        g.setColor(new Color(0, 0, 0, 55));
        g.fill(new Ellipse2D.Double(x - s * 0.9, y - s * 0.1, s * 1.8, s * 0.45));
        Path2D p = new Path2D.Double();
        Random r = new Random(seed);
        int n = 7;
        for (int i = 0; i < n; i++) {
            double a = Math.PI + i * Math.PI / (n - 1);
            double rad = s * (0.85 + r.nextDouble() * 0.25);
            double px = x + Math.cos(a) * rad * 1.15, py = y + Math.sin(a) * rad * 0.8;
            if (i == 0) p.moveTo(px, y); else p.lineTo(px, py);
            if (i == n - 1) p.lineTo(px, y);
        }
        p.closePath();
        g.setColor(new Color(138, 136, 128));
        g.fill(p);
        g.setColor(new Color(190, 188, 178, 150));
        g.fill(new Ellipse2D.Double(x - s * 0.5, y - s * 0.65, s * 0.7, s * 0.3));
        g.setColor(new Color(85, 84, 78));
        g.draw(p);
    }

    // =====================================================================
    //  HELPER GAMBAR
    // =====================================================================
    // Memotong teks yang terlalu panjang supaya tidak keluar dari kotaknya.
    private String clip(Graphics2D g, String s, int maxW) {
        FontMetrics fm = g.getFontMetrics();
        while (s.length() > 3 && fm.stringWidth(s) > maxW) s = s.substring(0, s.length() - 2) + "...";
        return s;
    }

    private void centerText(Graphics2D g, String s, Font f, Color c, int y) {
        g.setFont(f);
        g.setColor(c);
        g.drawString(s, (CANVAS_W - g.getFontMetrics().stringWidth(s)) / 2, y);
    }

    /** Teks (opsional dengan garis tepi gelap agar terbaca di atas rumput) di tengah titik (x, y). */
    private void drawText(Graphics2D g, String s, double x, double y, int size, Color c, boolean outline) {
        g.setFont(new Font("SansSerif", Font.BOLD, size));
        int tx = (int) (x - g.getFontMetrics().stringWidth(s) / 2.0);
        if (outline) {
            g.setColor(new Color(0, 0, 0, Math.min(200, c.getAlpha())));
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (dx != 0 || dy != 0) g.drawString(s, tx + dx, (int) y + dy);
        }
        g.setColor(c);
        g.drawString(s, tx, (int) y);
    }

    private void outlinedText(Graphics2D g, String s, double x, double y, Font f, Color c) {
        g.setFont(f);
        g.setColor(new Color(0, 0, 0, Math.min(200, c.getAlpha())));
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (dx != 0 || dy != 0) g.drawString(s, (int) x + dx, (int) y + dy);
        g.setColor(c);
        g.drawString(s, (int) x, (int) y);
    }

    /** Bintang (outer = radius luar, points = jumlah sudut). */
    private void drawStar(Graphics2D g, double cx, double cy, double outer, int points) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < points * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / points, r = i % 2 == 0 ? outer : outer * 0.45;
            double px = cx + Math.cos(a) * r, py = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.closePath();
        g.fill(p);
    }

    /** Gambar dengan tinggi tertentu, titik tengahnya di (cx, cy). */
    private void drawFit(Graphics2D g, BufferedImage img, double cx, double cy, double h) {
        double w = h * img.getWidth() / img.getHeight();
        g.drawImage(img, (int) Math.round(cx - w / 2), (int) Math.round(cy - h / 2), (int) Math.round(w), (int) Math.round(h), null);
    }

    /** Gambar dengan lebar tertentu; titik tengah di (cx, cy); tinggi mengikuti rasio gambar. */
    private void drawCentered(Graphics2D g, BufferedImage img, double cx, double cy, double w, float alpha) {
        double h = w * img.getHeight() / img.getWidth();
        Composite old = g.getComposite();
        if (alpha < 1f) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, alpha)));
        g.drawImage(img, (int) Math.round(cx - w / 2), (int) Math.round(cy - h / 2), (int) Math.round(w), (int) Math.round(h), null);
        g.setComposite(old);
    }

    /** Gambar dengan tinggi tertentu; titik tengah-bawah gambar berada di (x, y). */
    private void drawBottomCenter(Graphics2D g, BufferedImage img, double x, double y, double h, boolean flip) {
        double w = h * img.getWidth() / img.getHeight();
        int ix = (int) Math.round(x - w / 2), iy = (int) Math.round(y - h);
        if (flip) g.drawImage(img, ix + (int) Math.round(w), iy, -(int) Math.round(w), (int) Math.round(h), null);
        else g.drawImage(img, ix, iy, (int) Math.round(w), (int) Math.round(h), null);
    }
}
