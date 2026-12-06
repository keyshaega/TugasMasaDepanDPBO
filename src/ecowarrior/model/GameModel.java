package ecowarrior.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * MODEL: data dan logika satu sesi permainan (tanpa kode menggambar).
 *
 * update(dt) dipanggil oleh Swing Timer di Presenter (~60x per detik); dt = detik sejak update terakhir.
 * Urutan: spawn naga -> timer pohon -> pilih target -> gerak warrior -> gerak naga -> proyektil -> efek -> cek hasil.
 * Semuanya berjalan di thread Swing yang sama, jadi tidak perlu thread manual maupun synchronized.
 *
 * ATURAN MENANG / KALAH
 *   KALAH : seluruh pohon CHARRED sebelum waktu habis.
 *   MENANG: waktu mencapai 00:00 dan masih ada pohon yang belum hangus.
 *
 * ATURAN ECO WARRIOR
 *   Mulai dengan 2 warrior. Setiap 1 poin (api padam / Destroyer kalah) menambah progres rekrut;
 *   setiap 3 poin otomatis mendapat 1 warrior baru (maksimal 8). Tidak ada penambahan berdasarkan waktu.
 */
public class GameModel {

    // Hasil permainan: masih berjalan, menang, atau kalah.
    public enum Result { PLAYING, WON, LOST }

    // ===== Ukuran arena (koordinat logika; View menskalakannya ke ukuran jendela) =====
    // Ukuran arena dalam koordinat logika. View yang menyesuaikannya dengan ukuran jendela.
    public static final int WIDTH = 1100;
    public static final int HEIGHT = 640;

    // ===== Pengaturan permainan (mudah diubah untuk menyeimbangkan game) =====
    public static final double DURATION = 300;          // durasi permainan: 5 menit
    public static final int START_WARRIORS = 2;
    public static final int MAX_WARRIORS = 8;
    public static final int POINTS_PER_WARRIOR = 3;     // 3 poin = 1 Eco Warrior baru

    private static final double FIRST_DRAGON_DELAY = 13;  // jeda awal sebelum Destroyer pertama
    private static final int MAX_DRAGONS_LIMIT = 5;       // maksimum Destroyer aktif bersamaan
    private static final int DRAGON_HP = 26;

    public static final int TREE_TARGET = 24;
    // Area penempatan pohon dibagi menjadi ZONE_COLS x ZONE_ROWS zona (pohon sebaiknya tersebar merata di semua zona)
    private static final int ZONE_COLS = 4, ZONE_ROWS = 3;
    private static final double AREA_X0 = 55, AREA_X1 = WIDTH - 55, AREA_Y0 = 145, AREA_Y1 = HEIGHT - 18;
    private static final double TREE_MIN_DISTANCE = 92;    // jarak minimum antar pohon
    private static final double LANE_HALF_WIDTH = 70;      // lebar jalur bebas pohon antar bunker
    private static final double BUNKER_CLEARANCE = 175;    // jarak aman pohon dari bunker

    // Jarak tembak dan kecepatan. Warrior menembak dari jauh, jadi tidak perlu menempel ke target.
    private static final double TREE_RANGE = 140;          // jarak tembak warrior ke pohon
    private static final double DRAGON_RANGE = 220;        // jarak tembak warrior ke naga
    private static final double SIGHT = 240;               // naga dalam jarak ini dikejar otomatis
    public static final double AUTO_FIRE_RANGE = 380;     // auto-target hanya memadamkan api dalam jarak ini; api yang lebih jauh perlu diklik pemain
    private static final double FIRE_DELAY = 0.9;
    private static final double WATER_SPEED = 480;
    private static final double STRIKE_RANGE = 230;        // jarak naga dari pohon saat menyembur api
    private static final double FIREBALL_SPEED = 300;
    private static final double TRUNK_RADIUS = 16;         // batang pohon = penghalang gerak
    private static final double WARRIOR_RADIUS = 12;

    // ===== Posisi bunker (titik tengah, koordinat arena) =====
    public static final double ECO_X = 125, ECO_Y = 520, ECO_W = 210;        // kiri bawah
    public static final double DEST_X = 975, DEST_Y = 140, DEST_W = 190;     // kanan atas

    // Data satu sesi: nama pemain, pembuat angka acak, dan daftar semua objek yang ada di arena.
    private final String username;
    private final Random rnd = new Random();

    private final List<Tree> trees = new ArrayList<Tree>();
    private final List<Decoration> decorations = new ArrayList<Decoration>();
    private final List<EcoWarrior> warriors = new ArrayList<EcoWarrior>();
    private final List<Destroyer> destroyers = new ArrayList<Destroyer>();
    private final List<Projectile> projectiles = new ArrayList<Projectile>();
    private final List<Effect> effects = new ArrayList<Effect>();

    // elapsed = lama permainan berjalan (detik). nextDragonTime = kapan naga berikutnya muncul.
    private double elapsed = 0;
    private double nextDragonTime = FIRST_DRAGON_DELAY;
    private Result result = Result.PLAYING;

    // Statistik sesi ini, dan bagian yang sudah disimpan ke database (supaya tidak tersimpan dua kali).
    private int sessionDestroyer = 0, sessionFire = 0;   // statistik sesi ini
    private int savedDestroyer = 0, savedFire = 0;       // bagian yang SUDAH disimpan ke database
    private int recruitProgress = 0;                     // poin menuju warrior berikutnya (0..2)
    private int recruited = 0;                           // jumlah warrior hasil rekrut sesi ini
    private double lastPointTime = -99, lastRecruitTime = -99;   // untuk animasi HUD

    // Constructor: menyiapkan arena baru yaitu pohon, dekorasi, dan 2 Eco Warrior awal.
    public GameModel(String username) {
        this.username = username;
        generateTrees();
        generateDecorations();
        for (int i = 0; i < START_WARRIORS; i++) spawnWarrior();
    }

    // =====================================================================
    //  POHON: dibagi per zona agar persebaran merata dan natural
    // =====================================================================
    // Membuat semua pohon. Arena dibagi 4 kolom x 3 baris = 12 zona supaya pohon tersebar merata.
    private void generateTrees() {
        // Satu kali penempatan acak kadang hanya muat 22-23 pohon (karena aturan jarak tidak boleh dilanggar).
        // Jadi seluruh penempatan diulang sampai jumlahnya TREE_TARGET, tanpa memaksa pohon bertumpuk.
        List<Tree> best = new ArrayList<Tree>();
        for (int attempt = 0; attempt < 500; attempt++) {
            trees.clear();
            placeTreesOnce();
            if (trees.size() > best.size()) best = new ArrayList<Tree>(trees);   // simpan hasil terbaik
            if (trees.size() >= TREE_TARGET && zonesBalanced()) return;           // jumlah pas dan merata, selesai
        }
        trees.clear();                                                            // (hampir tidak pernah terjadi)
        trees.addAll(best);
    }

    // Cek pemerataan: setiap zona harus punya minimal 1 dan maksimal 4 pohon (tidak ada zona kosong atau terlalu padat).
    private boolean zonesBalanced() {
        int[][] count = new int[ZONE_ROWS][ZONE_COLS];
        double zw = (AREA_X1 - AREA_X0) / ZONE_COLS, zh = (AREA_Y1 - AREA_Y0) / ZONE_ROWS;
        for (Tree t : trees) {
            int c = (int) Math.min(ZONE_COLS - 1, Math.max(0, (t.getX() - AREA_X0) / zw));
            int r = (int) Math.min(ZONE_ROWS - 1, Math.max(0, (t.getY() - AREA_Y0) / zh));
            count[r][c]++;
        }
        for (int[] row : count) for (int n : row) if (n < 1 || n > 4) return false;
        return true;
    }

    // Satu kali percobaan menempatkan pohon: per zona dulu, lalu mengisi celah kosong.
    private void placeTreesOnce() {
        final int cols = ZONE_COLS, rows = ZONE_ROWS;    // arena dibagi 12 zona
        double x0 = AREA_X0, x1 = AREA_X1, y0 = AREA_Y0, y1 = AREA_Y1;
        double zw = (x1 - x0) / cols, zh = (y1 - y0) / rows;

        // Tahap 1: setiap zona diusahakan mendapat 2 pohon (acak di dalam zonanya)
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int placed = 0;
                for (int attempt = 0; attempt < 60 && placed < 2; attempt++) {
                    double x = x0 + c * zw + rnd.nextDouble() * zw;
                    double y = y0 + r * zh + rnd.nextDouble() * zh;
                    if (isFreeSpot(x, y)) { addTree(x, y); placed++; }
                }
            }
        }
        // Tahap 2: isi area yang masih kosong. Dari beberapa kandidat dipilih yang paling jauh
        // dari pohon terdekat, sehingga celah kosong terisi lebih dulu.
        while (trees.size() < TREE_TARGET) {
            double bx = 0, by = 0, bestGap = 0;
            for (int i = 0; i < 40; i++) {
                double x = x0 + rnd.nextDouble() * (x1 - x0), y = y0 + rnd.nextDouble() * (y1 - y0);
                if (!isFreeSpot(x, y)) continue;
                double gap = nearestTreeDistance(x, y);
                if (gap > bestGap) { bestGap = gap; bx = x; by = y; }
            }
            if (bestGap < TREE_MIN_DISTANCE) break;      // tidak ada ruang lagi
            addTree(bx, by);
        }
    }

    // Menambah satu pohon dengan ukuran, jenis gambar, dan arah yang diacak supaya hutan terlihat natural.
    private void addTree(double x, double y) {
        // ukuran, jenis gambar, dan arah dibuat bervariasi
        trees.add(new Tree(x, y, 95 + rnd.nextDouble() * 38, rnd.nextInt(3), rnd.nextBoolean()));
    }

    private double nearestTreeDistance(double x, double y) {
        double best = Double.MAX_VALUE;
        for (Tree t : trees) best = Math.min(best, Math.hypot(x - t.getX(), y - t.getY()));
        return best;
    }

    /** Valid jika: jauh dari bunker, di luar jalur utama, dan tidak terlalu dekat pohon lain. */
    private boolean isFreeSpot(double x, double y) {
        if (Math.hypot(x - ECO_X, y - ECO_Y) < BUNKER_CLEARANCE) return false;
        if (Math.hypot(x - DEST_X, y - DEST_Y) < BUNKER_CLEARANCE) return false;
        if (distanceToLane(x, y) < LANE_HALF_WIDTH) return false;
        return nearestTreeDistance(x, y) >= TREE_MIN_DISTANCE;
    }

    /** Jarak titik ke garis lurus antar kedua bunker (jalur pergerakan utama). */
    private double distanceToLane(double px, double py) {
        double abx = DEST_X - ECO_X, aby = DEST_Y - ECO_Y;
        double t = ((px - ECO_X) * abx + (py - ECO_Y) * aby) / (abx * abx + aby * aby);
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(px - (ECO_X + t * abx), py - (ECO_Y + t * aby));
    }

    /** Dekorasi (rumput, bunga, semak, batu) di sela-sela pohon; tidak menimpa pohon maupun bunker. */
    private void generateDecorations() {
        int[] counts = {34, 22, 12, 10};   // GRASS, FLOWER, BUSH, ROCK
        Decoration.Type[] types = Decoration.Type.values();
        for (int k = 0; k < types.length; k++) {
            int placed = 0;
            for (int attempt = 0; attempt < 400 && placed < counts[k]; attempt++) {
                double x = 30 + rnd.nextDouble() * (WIDTH - 60);
                double y = 40 + rnd.nextDouble() * (HEIGHT - 60);
                if (Math.hypot(x - ECO_X, y - ECO_Y) < 105 || Math.hypot(x - DEST_X, y - DEST_Y) < 105) continue;
                if (nearestTreeDistance(x, y) < 42) continue;
                boolean solid = types[k] == Decoration.Type.BUSH || types[k] == Decoration.Type.ROCK;
                if (solid && distanceToLane(x, y) < 55) continue;      // jalur utama tetap terbuka
                double size = types[k] == Decoration.Type.BUSH ? 26 + rnd.nextDouble() * 14
                            : types[k] == Decoration.Type.ROCK ? 14 + rnd.nextDouble() * 12
                            : 12 + rnd.nextDouble() * 8;
                decorations.add(new Decoration(types[k], x, y, size, rnd.nextInt(1000)));
                placed++;
            }
        }
        // urutkan dari atas ke bawah agar tumpang tindih terlihat wajar
        Collections.sort(decorations, new Comparator<Decoration>() {
            public int compare(Decoration a, Decoration b) { return Double.compare(a.y, b.y); }
        });
    }

    // =====================================================================
    //  UPDATE UTAMA
    // =====================================================================
    public void update(double dt) {
        if (result != Result.PLAYING) return;     // permainan selesai: tidak ada spawn atau gerak lagi
        // Tambah lama permainan. Semua perhitungan memakai dt supaya kecepatan game sama di semua komputer.
        elapsed += dt;
        // Urutan langkah game dalam satu putaran (dijalankan sekitar 60 kali per detik).
        spawnDestroyers();
        updateTrees(dt);
        assignTargets();
        updateWarriors(dt);
        updateDestroyers(dt);
        updateProjectiles(dt);
        for (Effect e : effects) e.age += dt;
        // Hapus efek visual yang sudah selesai.
        effects.removeIf(e -> e.age >= e.life);
        checkResult();
    }

    /** KALAH jika semua pohon hangus; MENANG hanya jika waktu habis DAN masih ada pohon tersisa. */
    private void checkResult() {
        // Cek kalah dulu: kalau semua pohon hangus, pemain KALAH walaupun waktu belum habis.
        if (allTreesCharred()) {
            result = Result.LOST;
        } else if (elapsed >= DURATION) {
            // Waktu habis dan masih ada pohon yang selamat berarti MENANG. Timer dikunci di 00:00.
            elapsed = DURATION;
            result = Result.WON;
        }
    }

    // =====================================================================
    //  SPAWN DESTROYER: jeda awal, lalu makin sering secara bertahap, dengan batas jumlah aktif
    // =====================================================================
    // Jeda antar naga: mulai 14 detik, makin lama makin pendek, minimal 6 detik. Jadi kesulitan naik pelan-pelan.
    private double dragonInterval() { return Math.max(6.0, 14.0 - elapsed * 0.03); }
    // Batas naga aktif bersamaan: mulai 1, bertambah 1 tiap 50 detik, maksimal 5.
    private int maxDragons() { return Math.min(MAX_DRAGONS_LIMIT, 1 + (int) (elapsed / 50.0)); }

    // Memunculkan naga baru dari Destroyer Bunker kalau waktunya sudah tiba.
    private void spawnDestroyers() {
        // Belum waktunya muncul (termasuk jeda awal 13 detik), jadi keluar dulu.
        if (elapsed < nextDragonTime) return;
        if (destroyers.size() >= maxDragons()) {      // arena sudah penuh: cek lagi sebentar lagi
            nextDragonTime = elapsed + 2.0;
            return;
        }
        // Naga muncul di sekitar bunker, bukan tepat di tengah gambar bunker.
        double x = DEST_X - 70 + rnd.nextDouble() * 40;
        double y = DEST_Y + 110 + rnd.nextDouble() * 20;
        destroyers.add(new Destroyer(x, y, DRAGON_HP + (int) (elapsed / 100.0), 2.0, rnd.nextDouble() * 6.28));
        // Jadwalkan kemunculan naga berikutnya.
        nextDragonTime = elapsed + dragonInterval();
    }

    // =====================================================================
    //  POIN & REKRUT ECO WARRIOR
    // =====================================================================
    /**
     * Dipanggil TEPAT SATU KALI untuk setiap keberhasilan (api padam atau Destroyer kalah).
     * Setiap POINTS_PER_WARRIOR poin -> 1 Eco Warrior baru, lalu progres kembali ke 0.
     */
    private void onPoint() {
        // Catat waktu dapat poin. View memakainya untuk animasi kilau di kartu Achievement.
        lastPointTime = elapsed;
        if (warriors.size() >= MAX_WARRIORS) { recruitProgress = 0; return; }   // penuh: poin hanya jadi achievement
        // Tambah progres rekrut. Kalau sudah 3, warrior baru muncul dan progres kembali ke 0.
        // Method ini dipanggil sekali per poin, jadi warrior tidak bertambah dobel.
        recruitProgress++;
        if (recruitProgress >= POINTS_PER_WARRIOR) {
            recruitProgress = 0;
            EcoWarrior w = spawnWarrior();
            recruited++;
            lastRecruitTime = elapsed;
            effects.add(new Effect(Effect.Type.RECRUIT, w.x, w.y - 30, 1.4, "+1 Eco Warrior!"));
        }
    }

    // Membuat satu Eco Warrior baru di dekat Eco Warrior Bunker, lengkap dengan titik jaganya.
    private EcoWarrior spawnWarrior() {
        // muncul di SEKITAR bunker (di depan pintunya), bukan di tengah gambar
        double x = ECO_X + 120 + rnd.nextDouble() * 50;
        double y = ECO_Y + 5 + rnd.nextDouble() * 60;
        // titik jaga di sepanjang jalur utama, tidak jauh dari bunker sendiri
        double t = 0.12 + rnd.nextDouble() * 0.35;
        double lx = ECO_X + (DEST_X - ECO_X) * t, ly = ECO_Y + (DEST_Y - ECO_Y) * t;
        EcoWarrior w = new EcoWarrior(x, y, lx + (rnd.nextDouble() - 0.5) * 100, ly + (rnd.nextDouble() - 0.5) * 100);
        warriors.add(w);
        return w;
    }

    // ---------- pohon: timer tiap pohon berjalan sendiri ----------
    // Memajukan timer api semua pohon. Tiap pohon punya timer sendiri.
    private void updateTrees(double dt) {
        double fireSpeed = 1 + elapsed / 500.0;           // api merambat sedikit lebih cepat di akhir permainan
        for (Tree t : trees) t.update(dt * fireSpeed);
    }

    // Cek apakah semua pohon sudah hangus (syarat kalah).
    private boolean allTreesCharred() {
        for (Tree t : trees) if (!t.isCharred()) return false;
        return !trees.isEmpty();
    }

    // =====================================================================
    //  TARGET Eco Warrior: prioritas pohon terbakar, lalu Destroyer; dipilih berdasarkan jarak terdekat
    // =====================================================================
    private void assignTargets() {
        Set<Tree> claimed = new HashSet<Tree>();          // pohon yang sudah ditangani seorang warrior
        // 1) bersihkan target yang sudah tidak valid, catat target pilihan pemain
        for (EcoWarrior w : warriors) {
            if (w.treeTarget != null && !w.treeTarget.isValidTarget()) w.treeTarget = null;
            if (w.dragonTarget != null && w.dragonTarget.hp <= 0) w.dragonTarget = null;
            if (!w.hasTarget()) w.manualTarget = false;
            if (w.manualTarget && w.treeTarget != null) claimed.add(w.treeTarget);
        }
        // 2) warrior otomatis: pertahankan pohon yang sedang diurus, target naga dievaluasi ulang
        for (EcoWarrior w : warriors) {
            if (w.manualTarget) continue;
            w.dragonTarget = null;
            if (w.treeTarget != null) {
                if (claimed.contains(w.treeTarget)) w.treeTarget = null;   // sudah diambil pilihan pemain
                else claimed.add(w.treeTarget);
            }
        }
        // 3) warrior yang menganggur mencari target terdekat (warrior berbeda -> pohon berbeda)
        for (EcoWarrior w : warriors) {
            if (w.hasTarget()) continue;
            w.treeTarget = nearestBurningTree(w, claimed);
            if (w.treeTarget != null) claimed.add(w.treeTarget);
            else w.dragonTarget = nearestDestroyer(w);
        }
        // 4) efek visual hanya pada saat warrior BARU mendapat target
        for (EcoWarrior w : warriors) {
            if (w.hasTarget() && !w.hadTarget) {
                effects.add(new Effect(Effect.Type.TARGET, w.x, w.y - 38, 0.6, null));
            }
            w.hadTarget = w.hasTarget();
        }
    }

    // Mencari pohon terbakar terdekat yang belum diurus warrior lain.
    private Tree nearestBurningTree(EcoWarrior w, Set<Tree> claimed) {
        Tree best = null;
        double bestDist = Double.MAX_VALUE;
        for (Tree t : trees) {
            if (!t.isValidTarget() || claimed.contains(t)) continue;
            double d = Math.hypot(t.getX() - w.x, t.getY() - w.y);
            if (d > AUTO_FIRE_RANGE) continue;          // terlalu jauh untuk auto-target: menunggu klik pemain
            if (d < bestDist) { bestDist = d; best = t; }
        }
        return best;
    }

    // Mencari naga terdekat yang masih terlihat oleh warrior.
    private Destroyer nearestDestroyer(EcoWarrior w) {
        Destroyer best = null;
        double bestDist = SIGHT;
        for (Destroyer d : destroyers) {
            double dist = Math.hypot(d.x - w.x, d.y - w.y);
            if (dist < bestDist) { bestDist = dist; best = d; }
        }
        return best;
    }

    // =====================================================================
    //  KLIK MOUSE: pilih Destroyer atau titik api -> Eco Warrior TERDEKAT bergerak menyerang
    // =====================================================================
    private static final double CLICK_MARGIN = 24;       // area klik diperluas agar mudah mengenai target

    /** Mengembalikan Destroyer atau Tree (yang sedang terbakar) di titik (mx, my), atau null. */
    private Object pickAt(double mx, double my) {
        Destroyer bestDragon = null;
        double best = Double.MAX_VALUE;
        for (Destroyer d : destroyers) {                  // naga diperiksa dulu (tampil di atas pohon)
            double dist = Math.hypot(mx - d.x, my - d.y);
            if (dist <= d.getHitRadius() + CLICK_MARGIN && dist < best) { best = dist; bestDragon = d; }
        }
        if (bestDragon != null) return bestDragon;
        Tree bestTree = null;
        for (Tree t : trees) {
            if (!t.isValidTarget()) continue;
            double dist = Math.min(Math.hypot(mx - t.getCenterX(), my - t.getCenterY()),
                                   Math.hypot(mx - t.getFireX(), my - t.getFireY()));
            if (dist <= t.getHitRadius() + CLICK_MARGIN && dist < best) { best = dist; bestTree = t; }
        }
        return bestTree;
    }

    /** Dipakai View untuk mengubah kursor menjadi tangan saat mouse berada di atas target. */
    public boolean hasTargetAt(double mx, double my) { return pickAt(mx, my) != null; }

    /** @return true jika klik mengenai Destroyer atau pohon yang sedang terbakar. */
    public boolean handleClick(double mx, double my) {
        // Cari tahu apa yang diklik pemain: naga, pohon terbakar, atau bukan keduanya.
        Object picked = pickAt(mx, my);
        if (picked == null) return false;
        Destroyer dragon = picked instanceof Destroyer ? (Destroyer) picked : null;
        Tree tree = picked instanceof Tree ? (Tree) picked : null;

        double tx = dragon != null ? dragon.x : tree.getCenterX();
        double ty = dragon != null ? dragon.y : tree.getCenterY();
        EcoWarrior nearest = null;                        // warrior dengan jarak paling dekat ke target
        double nearestDist = Double.MAX_VALUE;
        for (EcoWarrior w : warriors) {
            // Warrior yang sudah ditugaskan pemain ke target yang sama dilewati (diberi jarak palsu yang besar),
            // jadi klik berulang pada satu target akan mengirim warrior terdekat berikutnya (bisa fokus tembak).
            boolean alreadyThere = w.manualTarget && ((tree != null && w.treeTarget == tree) || (dragon != null && w.dragonTarget == dragon));
            double dist = Math.hypot(tx - w.x, ty - w.y) + (alreadyThere ? 100000 : 0);
            if (dist < nearestDist) { nearestDist = dist; nearest = w; }
        }
        if (nearest == null) return false;
        // Warrior terdekat langsung diberi target pilihan pemain.
        nearest.treeTarget = tree;
        nearest.dragonTarget = dragon;
        nearest.manualTarget = true;
        nearest.hadTarget = true;
        effects.add(new Effect(Effect.Type.MARKER, tx, ty, 0.7, null));
        effects.add(new Effect(Effect.Type.TARGET, nearest.x, nearest.y - 38, 0.6, null));
        return true;
    }

    // =====================================================================
    //  ECO WARRIOR: bergerak dan menembak air
    // =====================================================================
    // Gerak dan serangan semua Eco Warrior.
    private void updateWarriors(double dt) {
        for (EcoWarrior w : warriors) {
            // Kurangi hitung mundur jeda tembakan.
            w.cooldown -= dt;
            if (!w.hasTarget()) {                         // tanpa target: kembali ke titik jaga
                if (Math.hypot(w.idleX - w.x, w.idleY - w.y) > 8) moveWarrior(w, w.idleX, w.idleY, dt);
                continue;
            }
            double tx, ty, range;
            if (w.treeTarget != null) { tx = w.treeTarget.getCenterX(); ty = w.treeTarget.getCenterY(); range = TREE_RANGE; }
            else { tx = w.dragonTarget.x; ty = w.dragonTarget.y; range = DRAGON_RANGE; }
            // Warrior menghadap ke arah targetnya.
            w.facingRight = tx > w.x;
            if (Math.hypot(tx - w.x, ty - w.y) > range) {
                moveWarrior(w, tx, ty, dt);               // dekati target
            } else if (w.cooldown <= 0) {
                projectiles.add(new Projectile(w.x, w.y - 45, false, w.treeTarget, w.dragonTarget));   // tembak air
                w.cooldown = FIRE_DELAY;
            }
        }
        separate(warriors.size(), 24, true);
    }

    /** Bergerak lurus ke tujuan; batang pohon jadi penghalang sehingga warrior menyusuri sisinya. */
    private void moveWarrior(EcoWarrior w, double tx, double ty, double dt) {
        double dx = tx - w.x, dy = ty - w.y, d = Math.hypot(dx, dy);
        if (d < 1) return;
        // Hitung arah gerak (nx, ny) dan jarak langkah di frame ini (step).
        double nx = dx / d, ny = dy / d, step = w.speed * dt;
        w.x += nx * step;
        w.y += ny * step;
        // Tabrakan dengan batang pohon: kalau terlalu dekat, warrior didorong keluar lalu bergeser ke samping.
        for (Tree t : trees) {
            double ox = w.x - t.getX(), oy = w.y - t.getY(), od = Math.hypot(ox, oy);
            double minDist = TRUNK_RADIUS + WARRIOR_RADIUS;
            if (od < minDist && od > 0.001) {
                w.x = t.getX() + ox / od * minDist;       // dorong keluar dari batang
                w.y = t.getY() + oy / od * minDist;
                double sx = -oy / od, sy = ox / od;       // arah menyamping
                if (sx * nx + sy * ny < 0) { sx = -sx; sy = -sy; }
                w.x += sx * step * 0.8;
                w.y += sy * step * 0.8;
            }
        }
        // Jaga agar warrior tidak keluar dari arena.
        w.x = Math.max(30, Math.min(WIDTH - 30, w.x));
        w.y = Math.max(60, Math.min(HEIGHT - 10, w.y));
    }

    /** Mendorong unit yang saling bertumpuk agar tidak menumpuk di satu titik. */
    private void separate(int n, double minDist, boolean warriorList) {
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double ax, ay, bx, by;
                if (warriorList) { ax = warriors.get(i).x; ay = warriors.get(i).y; bx = warriors.get(j).x; by = warriors.get(j).y; }
                else { ax = destroyers.get(i).x; ay = destroyers.get(i).y; bx = destroyers.get(j).x; by = destroyers.get(j).y; }
                double dx = bx - ax, dy = by - ay, d = Math.hypot(dx, dy);
                if (d >= minDist || d < 0.001) continue;
                double push = (minDist - d) / 2, ux = dx / d * push, uy = dy / d * push;
                if (warriorList) {
                    warriors.get(i).x -= ux; warriors.get(i).y -= uy; warriors.get(j).x += ux; warriors.get(j).y += uy;
                } else {
                    destroyers.get(i).x -= ux; destroyers.get(i).y -= uy; destroyers.get(j).x += ux; destroyers.get(j).y += uy;
                }
            }
        }
    }

    // =====================================================================
    //  DESTROYER: terbang ke pohon yang belum terbakar, lalu menyemburkan api
    // =====================================================================
    // Gerak dan serangan semua naga.
    private void updateDestroyers(double dt) {
        for (Destroyer d : destroyers) {
            d.fireCooldown -= dt;
            d.age += dt;                                  // naga makin lama hidup, makin ganas
            if (d.targetTree != null && (d.targetTree.isCharred() || d.targetTree.isOnFire())) d.targetTree = null;
            // Kalau belum punya pohon incaran, pilih pohon baru.
            if (d.targetTree == null) d.targetTree = pickTreeFor(d);
            Tree t = d.targetTree;
            if (t == null) continue;                      // tidak ada pohon yang bisa dibakar
            double dx = t.getFireX() - d.x, dy = t.getFireY() - d.y, dist = Math.hypot(dx, dy);
            // Terbang mendekati pohon sampai masuk jarak semprot, lalu semburkan api.
            if (dist > STRIKE_RANGE) {
                d.x += dx / dist * d.speed * dt;
                d.y += dy / dist * d.speed * dt;
            } else if (d.fireCooldown <= 0) {
                projectiles.add(new Projectile(d.x, d.y + 10, true, t, null));   // semburan api
                // Jeda semburan: naga baru santai, naga yang lama dibiarkan hidup makin ganas (sampai 2,5x lebih cepat).
                // Jadi pemain perlu aktif mengklik naga, tidak cukup mengandalkan auto-target.
                double enrage = Math.min(4.0, 1 + d.age / 40.0);
                d.fireCooldown = (2.0 + rnd.nextDouble() * 0.8) / (enrage * (1 + elapsed / 300.0));
                d.targetTree = null;                      // cari pohon berikutnya
            }
        }
        separate(destroyers.size(), 70, false);
    }

    /** Pilih satu dari 3 pohon terdekat yang belum terbakar dan belum jadi sasaran bola api lain. */
    private Tree pickTreeFor(final Destroyer d) {
        Set<Tree> inFlight = new HashSet<Tree>();
        for (Projectile p : projectiles) if (p.isFire) inFlight.add(p.treeTarget);
        List<Tree> candidates = new ArrayList<Tree>();
        for (Tree t : trees) {
            if (!t.isCharred() && !t.isOnFire() && !inFlight.contains(t)) candidates.add(t);
        }
        if (candidates.isEmpty()) return null;
        Collections.sort(candidates, new Comparator<Tree>() {
            public int compare(Tree a, Tree b) {
                return Double.compare(Math.hypot(a.getX() - d.x, a.getY() - d.y), Math.hypot(b.getX() - d.x, b.getY() - d.y));
            }
        });
        return candidates.get(rnd.nextInt(Math.min(3, candidates.size())));
    }

    // =====================================================================
    //  PROYEKTIL + COLLISION
    // =====================================================================
    // Menggerakkan semua proyektil (air dan api) lalu mengecek tabrakan dengan targetnya.
    private void updateProjectiles(double dt) {
        for (Projectile p : projectiles) {
            // titik sasaran: bola api -> puncak pohon; air -> pusat pohon atau pusat naga
            double tx, ty, hitR;
            if (p.dragonTarget != null) {
                if (p.dragonTarget.hp <= 0) { p.alive = false; continue; }   // naga sudah kalah
                tx = p.dragonTarget.x; ty = p.dragonTarget.y; hitR = p.dragonTarget.getHitRadius();
            } else if (p.isFire) {
                tx = p.treeTarget.getFireX(); ty = p.treeTarget.getFireY(); hitR = 8;
            } else {
                tx = p.treeTarget.getCenterX(); ty = p.treeTarget.getCenterY(); hitR = p.treeTarget.getHitRadius();
            }
            // Hitung jarak peluru ke target. Peluru selalu mengarah ke posisi target yang terbaru (homing).
            double dx = tx - p.x, dy = ty - p.y, dist = Math.hypot(dx, dy);
            double step = (p.isFire ? FIREBALL_SPEED : WATER_SPEED) * dt;
            p.angle = Math.atan2(dy, dx);
            // COLLISION: proyektil menyentuh lingkaran tumbukan target (atau akan melewatinya di langkah ini)
            if (dist <= (p.isFire ? 8 : hitR * 0.6) || dist <= step) {
                p.alive = false;
                if (p.isFire) p.treeTarget.ignite();        // pohon mulai terbakar, timernya dimulai
                else onWaterHit(p);
            } else {
                p.x += dx / dist * step;
                p.y += dy / dist * step;
            }
        }
        // Buang proyektil yang sudah mengenai target.
        projectiles.removeIf(p -> !p.alive);
        destroyers.removeIf(d -> d.hp <= 0);               // naga yang kalah dihapus dari arena
    }

    // Dipanggil saat peluru air mengenai target. Di sinilah poin dihitung, tepat satu kali per keberhasilan.
    private void onWaterHit(Projectile p) {
        if (p.dragonTarget != null) {
            Destroyer d = p.dragonTarget;
            effects.add(new Effect(Effect.Type.SPLASH, d.x, d.y, 0.45, null));
            effects.add(new Effect(Effect.Type.HIT, d.x, d.y - 10, 0.35, null));       // Destroyer terkena serangan
            // Naga kena tembakan, nyawanya berkurang 1.
            d.hp--;
            if (d.hp <= 0) {                                // Destroyer benar-benar dikalahkan (dihitung sekali)
                sessionDestroyer++;
                effects.add(new Effect(Effect.Type.EXPLOSION, d.x, d.y, 0.8, null));
                effects.add(new Effect(Effect.Type.TEXT, d.x, d.y - 50, 1.1, "+1 poin", 0xE0A010));
                onPoint();
            }
        } else {
            Tree t = p.treeTarget;
            boolean wasOnFire = t.isOnFire();
            effects.add(new Effect(Effect.Type.SPLASH, t.getCenterX(), t.getCenterY(), 0.45, null));
            if (wasOnFire) effects.add(new Effect(Effect.Type.STEAM, t.getFireX(), t.getFireY(), 0.6, null));
            if (t.extinguish()) {                           // true hanya SEKALI per titik api
                sessionFire++;
                effects.add(new Effect(Effect.Type.SPARKLE, t.getFireX(), t.getFireY(), 0.7, null));
                effects.add(new Effect(Effect.Type.TEXT, t.getFireX(), t.getFireY() - 25, 1.0, "+1 poin", 0x28A03C));
                onPoint();
            }
        }
    }

    // =====================================================================
    //  STATISTIK & PENYIMPANAN (dipakai Presenter)
    // =====================================================================
    public int getUnsavedDestroyer() { return sessionDestroyer - savedDestroyer; }
    public int getUnsavedFire() { return sessionFire - savedFire; }
    /** Dipanggil SETELAH berhasil menyimpan agar statistik yang sama tidak tersimpan dua kali. */
    public void markSaved() { savedDestroyer = sessionDestroyer; savedFire = sessionFire; }

    // Menghitung pohon dengan status tertentu (untuk dashboard dan layar akhir).
    public int countTrees(Tree.State s) {
        int n = 0;
        for (Tree t : trees) if (t.getState() == s) n++;
        return n;
    }

    /** True jika pohon ini terbakar dan belum ada warrior yang menanganinya (View menandainya dengan tanda seru). */
    public boolean isUnattendedFire(Tree t) {
        if (!t.isValidTarget()) return false;
        for (EcoWarrior w : warriors) if (w.treeTarget == t) return false;
        return true;
    }

    /** Jumlah titik api yang masih menyala di arena. */
    public int getActiveFires() {
        int n = 0;
        for (Tree t : trees) if (t.isOnFire()) n++;
        return n;
    }

    // Getter: dipakai View dan Presenter untuk membaca data permainan tanpa bisa mengubahnya.
    public String getUsername() { return username; }
    public Result getResult() { return result; }
    public boolean isGameOver() { return result != Result.PLAYING; }
    public double getElapsed() { return elapsed; }
    public double getTimeLeft() { return Math.max(0, DURATION - elapsed); }
    public int getSessionDestroyer() { return sessionDestroyer; }
    public int getSessionFire() { return sessionFire; }
    public int getSessionAchievement() { return sessionDestroyer + sessionFire; }
    public int getRecruitProgress() { return recruitProgress; }
    public int getRecruited() { return recruited; }
    public double getLastPointTime() { return lastPointTime; }
    public double getLastRecruitTime() { return lastRecruitTime; }
    public List<Tree> getTrees() { return trees; }
    public List<Decoration> getDecorations() { return decorations; }
    public List<EcoWarrior> getWarriors() { return warriors; }
    public List<Destroyer> getDestroyers() { return destroyers; }
    public List<Projectile> getProjectiles() { return projectiles; }
    public List<Effect> getEffects() { return effects; }
}
