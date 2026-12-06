package ecowarrior.model;

/**
 * Satu baris tabel tachievement di database: username, destroyer, fire, achievement.
 * Dipakai untuk menampilkan tabel di menu utama dan membawa data pemain ke dalam permainan.
 */
public class PlayerStats {
    public final String username;     // nama pemain (primary key di database)
    public final int destroyer;       // total Destroyer yang pernah dikalahkan
    public final int fire;            // total titik api yang pernah dipadamkan
    public final int achievement;     // total poin achievement (destroyer + fire)

    public PlayerStats(String username, int destroyer, int fire, int achievement) {
        this.username = username;
        this.destroyer = destroyer;
        this.fire = fire;
        this.achievement = achievement;
    }
}
