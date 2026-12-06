package ecowarrior.model;

/**
 * Satu pasukan Eco Warrior (semua instance memakai gambar eco_warrior.png yang sama).
 * Class ini hanya menyimpan DATA warrior. Cara bergerak dan menembak diatur di GameModel.
 */
public class EcoWarrior {
    // Posisi kaki warrior (titik tengah-bawah gambar) di arena
    public double x, y;

    // Kecepatan jalan dalam piksel per detik
    public double speed = 110;

    // Status hidup. Saat ini warrior tidak bisa mati, tapi atribut ini sesuai spesifikasi tugas
    public boolean alive = true;

    // Target warrior. Isi salah satu saja: pohon yang terbakar ATAU Destroyer (yang lain null)
    public Tree treeTarget;
    public Destroyer dragonTarget;

    // true kalau target dipilih pemain dengan klik mouse (bukan dipilih otomatis)
    public boolean manualTarget;

    // Hitung mundur untuk jeda antar tembakan (detik)
    public double cooldown;

    // Arah hadap gambar: true = menghadap kanan
    public boolean facingRight = true;

    // Dipakai agar efek "dapat target" hanya muncul sekali saat target baru didapat
    public boolean hadTarget;

    // Titik jaga: tempat warrior menunggu kalau sedang tidak punya target
    public double idleX, idleY;

    // Constructor: dipanggil saat warrior baru muncul dari bunker
    public EcoWarrior(double x, double y, double idleX, double idleY) {
        this.x = x; this.y = y; this.idleX = idleX; this.idleY = idleY;
    }

    // Apakah warrior sedang punya target (pohon atau naga)?
    public boolean hasTarget() { return treeTarget != null || dragonTarget != null; }

    // Hapus semua target warrior
    public void clearTarget() { treeTarget = null; dragonTarget = null; manualTarget = false; }
}
