package ecowarrior.model;

/**
 * Satu pohon di arena. Posisi (x, y) adalah titik PANGKAL pohon (tengah-bawah).
 * Setiap pohon punya timer kebakaran sendiri, sehingga banyak pohon bisa terbakar
 * bersamaan secara independen.
 *
 * Alur status: HEALTHY -> BURNING -> DAMAGED -> CHARRED
 */
public class Tree {

    // Empat status pohon: HEALTHY (sehat), BURNING (terbakar), DAMAGED (rusak), CHARRED (hangus/mati).
    public enum State { HEALTHY, BURNING, DAMAGED, CHARRED }

    /** Detik dari mulai terbakar sampai pohon menjadi DAMAGED. */
    public static final double BURN_TO_DAMAGED = 8.0;
    /** Detik dari DAMAGED (masih terbakar) sampai pohon menjadi CHARRED. */
    public static final double DAMAGED_TO_CHARRED = 8.0;
    /** Banyaknya tembakan air yang dibutuhkan untuk memadamkan satu titik api. */
    public static final int HITS_TO_EXTINGUISH = 3;

    // Data tetap pohon: posisi pangkal (x, y) dan tinggi gambar. Nilainya tidak berubah selama permainan.
    private final double x, y, height;
    private final int variant;       // 0..2 -> tree_healthy_1..3
    private final boolean flipped;   // dicerminkan agar hutan terlihat lebih alami

    // Data yang berubah-ubah: status pohon, ada api atau tidak, timer api, dan jumlah tembakan air yang kena.
    private State state = State.HEALTHY;
    private boolean onFire = false;  // true = ada titik api aktif di pohon ini
    private double timer = 0;        // detik sejak api menyala / sejak fase terakhir
    private int waterHits = 0;       // jumlah semprotan air yang sudah mengenai api saat ini

    // Constructor: dipanggil sekali untuk tiap pohon saat permainan dimulai.
    public Tree(double x, double y, double height, int variant, boolean flipped) {
        this.x = x; this.y = y; this.height = height;
        this.variant = variant; this.flipped = flipped;
    }

    /** Dipanggil oleh serangan api Destroyer. Return true jika api baru menyala. */
    public boolean ignite() {
        // Pohon yang sudah hangus atau sedang terbakar tidak bisa disulut lagi, jadi langsung keluar.
        if (state == State.CHARRED || onFire) return false;
        // Pohon sehat berubah menjadi BURNING. Pohon yang sudah rusak tetap berstatus rusak.
        if (state == State.HEALTHY) state = State.BURNING;
        // Pohon DAMAGED yang tersulut lagi tetap DAMAGED, tapi timer menuju CHARRED diulang
        // Nyalakan api. Timer dan hitungan tembakan air dimulai lagi dari 0.
        onFire = true;
        timer = 0;
        waterHits = 0;
        return true;
    }

    /**
     * Dipanggil ketika air mengenai pohon. Return true hanya jika SATU titik api benar-benar padam
     * (dipakai untuk menambah skor 'fire' tepat satu kali).
     */
    public boolean extinguish() {
        if (state == State.CHARRED || !onFire) return false;
        // Setiap tembakan air yang kena api dihitung. Api baru padam kalau sudah kena beberapa kali.
        waterHits++;
        if (waterHits < HITS_TO_EXTINGUISH) return false;   // butuh beberapa tembakan
        waterHits = 0;
        if (state == State.BURNING) state = State.HEALTHY;  // masih bisa pulih penuh
        // jika DAMAGED: tetap memakai gambar rusak, hanya apinya yang padam
        onFire = false;
        timer = 0;
        return true;
    }

    /** Memajukan timer kebakaran. Return true pada saat pohon BARU SAJA berubah menjadi CHARRED. */
    public boolean update(double dt) {
        // Kalau pohon tidak sedang terbakar, timer tidak perlu jalan.
        if (!onFire) return false;
        // Tambahkan waktu yang berlalu ke timer api milik pohon ini.
        // Tiap pohon punya timer sendiri, jadi banyak pohon bisa terbakar bersamaan.
        timer += dt;
        // Kalau api tidak segera dipadamkan: BURNING jadi DAMAGED, lalu DAMAGED jadi CHARRED.
        if (state == State.BURNING && timer >= BURN_TO_DAMAGED) {
            state = State.DAMAGED;
            timer = 0;
        } else if (state == State.DAMAGED && timer >= DAMAGED_TO_CHARRED) {
            state = State.CHARRED;
            // Pohon sudah mati, jadi api berhenti.
            onFire = false;   // api berhenti, pohon mati
            timer = 0;
            return true;
        }
        return false;
    }

    /** Progres 0..1 menuju tahap kerusakan berikutnya (untuk bar kecil di atas pohon). */
    public double getBurnProgress() {
        if (!onFire) return 0;
        // Batas waktu tergantung status pohon: BURNING menuju DAMAGED, DAMAGED menuju CHARRED.
        double limit = (state == State.BURNING) ? BURN_TO_DAMAGED : DAMAGED_TO_CHARRED;
        return Math.min(1.0, timer / limit);
    }

    // Getter sederhana agar class lain bisa membaca data pohon.
    public double getX() { return x; }
    public double getY() { return y; }
    public double getHeight() { return height; }
    public int getVariant() { return variant; }
    public boolean isFlipped() { return flipped; }
    public State getState() { return state; }
    public boolean isOnFire() { return onFire; }
    public boolean isCharred() { return state == State.CHARRED; }

    /** Posisi titik api: di bagian atas tajuk pohon. */
    public double getFireX() { return x; }
    public double getFireY() { return y - height * 0.72; }

    public double getCenterX() { return x; }
    public double getCenterY() { return y - height * 0.55; }
    public double getHitRadius() { return height * 0.42; }
    /** Pohon hanya menjadi target air selama ada api yang bisa dipadamkan. */
    public boolean isValidTarget() { return onFire && state != State.CHARRED; }
}
