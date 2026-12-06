package ecowarrior.model;

/**
 * Satu class untuk dua jenis proyektil:
 *  - peluru air (isFire = false) dari Eco Warrior, menuju pohon terbakar ATAU Destroyer
 *  - bola api (isFire = true) dari Destroyer, menuju pohon
 * Proyektil terus mengejar targetnya sampai menabrak (collision).
 */
public class Projectile {
    // Posisi proyektil saat ini
    public double x, y;

    // Arah gerak (dalam radian). Dipakai View untuk memutar gambar peluru air
    public double angle;

    // true = bola api, false = peluru air
    public final boolean isFire;

    // Target proyektil: isi salah satu saja (pohon atau naga)
    public final Tree treeTarget;
    public final Destroyer dragonTarget;

    // Kalau false, proyektil dihapus dari daftar (sudah kena atau targetnya hilang)
    public boolean alive = true;

    // Constructor: dipanggil saat warrior menembak air atau naga menyembur api
    public Projectile(double x, double y, boolean isFire, Tree treeTarget, Destroyer dragonTarget) {
        this.x = x; this.y = y; this.isFire = isFire;
        this.treeTarget = treeTarget; this.dragonTarget = dragonTarget;
    }
}
