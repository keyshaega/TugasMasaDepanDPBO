package ecowarrior.model;

/**
 * Satu Destroyer (naga merah). Semua instance memakai gambar destroyer_dragon.png yang sama.
 * Class ini hanya menyimpan DATA naga. Gerak dan serangannya diatur di GameModel.
 */
public class Destroyer {
    // Tinggi gambar naga saat digambar (piksel)
    public static final double SIZE = 120;

    // Posisi tengah naga di arena
    public double x, y;

    // Kecepatan terbang (piksel per detik)
    public double speed = 110;

    // Nyawa naga: hp saat ini dan hp maksimal (untuk menggambar bar nyawa)
    public int hp, maxHp;

    // Hitung mundur sebelum naga boleh menyembur api lagi
    public double fireCooldown;

    // Pohon yang sedang didekati naga untuk dibakar (null kalau belum memilih)
    public Tree targetTree;

    // Lama naga sudah hidup di arena (detik). Naga yang dibiarkan hidup lama makin ganas (menyembur lebih sering)
    public double age;

    // Angka acak supaya gerakan naik-turun setiap naga tidak sama persis
    public double phase;

    // Constructor: dipanggil saat naga baru muncul dari Destroyer Bunker
    public Destroyer(double x, double y, int hp, double firstShotDelay, double phase) {
        this.x = x; this.y = y; this.hp = hp; this.maxHp = hp;
        this.fireCooldown = firstShotDelay; this.phase = phase;
    }

    // Radius lingkaran tumbukan naga (untuk peluru air dan klik mouse)
    public double getHitRadius() { return SIZE * 0.42; }
}
