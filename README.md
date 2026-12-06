# Eco Warrior - Forest Protection (versi revisi)

Game 2D bertahan hidup selama **5 menit**. Eco Warrior (water blaster) melindungi hutan dari Destroyer (naga merah).
Java Swing + Java 2D + JDBC MySQL, arsitektur MVP, game loop memakai **Swing Timer** (tanpa thread manual).

## 1. Cara bermain
- **Menang**: bertahan sampai timer 00:00 dan masih ada pohon yang belum hangus.
- **Kalah**: seluruh pohon hangus (CHARRED) sebelum waktu habis.
- **Mouse**: klik naga atau pohon yang terbakar. Eco Warrior terdekat otomatis berlari dan menyerang (ada lingkaran putus-putus dan garis penanda). Warrior otomatis hanya memadamkan api yang dekat (maks. 380 px) dan mengejar naga yang sangat dekat; api yang jauh dan naga yang makin ganas (makin lama hidup, makin sering menembak) perlu kamu klik sendiri. Klik berulang pada target yang sama mengirim warrior lain, bukan yang itu-itu saja.
- **Jumlah pohon**: selalu 24, tersebar 1-4 pohon per zona (grid 4x3), jarak minimal 92 px, dan di luar area aman bunker.
- **Space** atau tombol Pause: hentikan game, simpan hasil, kembali ke menu.
- Tidak ada kontrol gerak manual (tanpa WASD / tombol panah).

### Eco Warrior dan poin
- Mulai dengan **2** Eco Warrior. Tidak ada penambahan berdasarkan waktu.
- 1 api padam = 1 poin, 1 Destroyer kalah = 1 poin.
- Setiap **3 poin** = 1 Eco Warrior baru, lalu progres kembali ke 0. Maksimal **8** warrior; setelah penuh poin tetap masuk achievement.

### Destroyer
- Destroyer pertama muncul setelah **13 detik**.
- Jeda muncul awalnya 14 detik, makin pendek sampai minimal 6 detik. Jumlah naga aktif: mulai 1, +1 tiap 50 detik, maksimal 5.
- Naga terbang ke pohon sehat dan menyembur api. Memadamkan api butuh 3 tembakan air; naga punya 26+ nyawa.

### Pohon
`HEALTHY -> BURNING (8 dtk) -> DAMAGED (8 dtk) -> CHARRED`. Tiap pohon punya timer sendiri; pohon hangus meninggalkan tanah hangus di bawahnya.
Pohon disebar per zona (4 kolom x 3 baris) dengan jarak minimum, jauh dari bunker, dan jalur utama dibiarkan terbuka.

## 2. Tampilan
- **Dashboard 5 kartu**: Player (username, jumlah warrior, progres rekrut), Battle (naga kalah/aktif, api padam/aktif), Forest (total, sehat, terbakar, rusak, hangus), Achievement (sesi dan total), Waktu (oranye di bawah 60 dtk, merah dan berkedip di bawah 30 dtk).
- **Arena**: rumput, jalur tanah, semak, batu, bunga, rumput liar, pagar semak di tepi, halaman batu di Eco Bunker dan tanah membara di Destroyer Bunker. Dekorasi digambar dengan Java 2D, jadi tidak ada aset tambahan dan tidak ada masalah lisensi.
- **Efek**: warrior dapat target, uap saat air kena api, percikan hijau saat api padam, percikan merah saat naga terkena, ledakan saat naga kalah, teks "+1 poin", kilau pada kartu Achievement, cincin dan teks saat warrior baru direkrut.
- **Layar akhir**: VICTORY! (hijau, bintang) atau GAME OVER (merah, naga), berisi statistik lengkap, kondisi hutan, waktu, status penyimpanan, dan tombol kembali ke menu.

## 3. Database
Tabel `tachievement` **tidak berubah**: `username`, `destroyer`, `fire`, `achievement`.
- Username baru di-INSERT saat Play; username lama tidak membuat baris baru.
- Hasil disimpan saat menang, kalah, maupun Space. Query memakai `kolom = kolom + hasil sesi`, dan `GameModel.markSaved()` mencegah penyimpanan ganda.

## 4. Persiapan
1. JDK 11 atau lebih baru (diuji dengan JDK 21).
2. Jalankan MySQL (XAMPP/Laragon), lalu impor `sql/db_ecowarrior.sql`.
3. Taruh `mysql-connector-j-x.x.x.jar` di folder `lib/`.
4. Sesuaikan `db.properties` jika user/password MySQL berbeda (bawaan: `root`, tanpa password).
5. Isi nama dan NIM pada Honesty Pledge di `src/ecowarrior/Main.java`.

## 5. Menjalankan di terminal Windows
```
cd C:\path\ke\EcoWarriorMVP
compile.bat
run.bat
```
Manual:
```
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
java -cp "out;lib/*" ecowarrior.Main
```
Linux/Mac: `./compile.sh` lalu `./run.sh`.

## 6. Menjalankan di IntelliJ IDEA
1. **File > Open**, pilih folder `EcoWarriorMVP`.
2. **File > Project Structure > Modules**: tandai folder `src` sebagai *Sources*.
3. **Project Structure > Libraries > + > Java**: pilih jar `mysql-connector-j` di `lib/`.
4. **Run > Edit Configurations > + > Application**: Main class `ecowarrior.Main`.
5. Di konfigurasi yang sama, set **Working directory** ke folder root `EcoWarriorMVP` (wajib agar folder `assets/` ditemukan).
6. Tekan **Run**.

## 7. Struktur dan ringkasan perubahan per class
| Package | Class | Perubahan pada revisi ini |
|---|---|---|
| `ecowarrior` | `Main` | Tetap; komentar ditambah |
| `model` | `GameModel` | **Banyak diubah**: timer 5 menit dan hasil menang/kalah (`Result`), rekrut warrior lewat poin (`onPoint`), spawn naga bertahap dengan jeda awal dan batas jumlah, persebaran pohon per zona, pembuatan dekorasi, efek visual baru, area klik lebih besar (`hasTargetAt`), arena 1100x640 |
| | `Tree` | Waktu api 8 detik, 3 tembakan untuk memadamkan, `isCharred()` |
| | `EcoWarrior` | Tambah `hadTarget`, kecepatan 110 |
| | `Destroyer`, `Projectile`, `PlayerStats`, `Database` | Logika tetap; komentar ditambah |
| | `Effect` | Jenis efek baru (STEAM, SPARKLE, HIT, TARGET, RECRUIT) dan warna teks |
| | `Decoration` | **Baru**: data dekorasi (rumput, bunga, semak, batu) |
| `view` | `GamePanel` | **Ditulis ulang**: dashboard 5 kartu, background arena di-cache, dekorasi procedural, efek visual, kursor tangan di atas target, layar VICTORY/GAME OVER |
| | `MenuPanel`, `MainFrame` | Teks subjudul dan ukuran jendela; komentar ditambah |
| `presenter` | `GamePresenter` | Alur tetap (Swing Timer, Space, simpan satu kali); komentar ditambah |
| `util` | `Assets` | Tetap; komentar ditambah |

Seluruh kode diberi komentar berbahasa Indonesia sederhana.

## 8. Cara menguji
| Fitur | Cara |
|---|---|
| Timer dan menang | Bertahan 5 menit; layar VICTORY! muncul, hasil tersimpan |
| Kalah | Biarkan semua pohon hangus; layar GAME OVER muncul |
| Rekrut warrior | Padamkan 3 api atau kalahkan naga; jumlah warrior +1, tiga lingkaran progres kembali kosong |
| Tanpa rekrut otomatis | Jumlah warrior tidak berubah selama tidak ada poin |
| Naga bertahap | Naga pertama baru muncul sekitar detik 13 |
| Tanpa klik (auto saja) | Warrior otomatis tetap menang tipis, tetapi kehilangan sekitar 13 dari 24 pohon; bermain aktif dengan mouse menyisakan lebih banyak pohon (simulasi bot, bukan pemain asli) |
| Simpan sekali | Menang, kalah, atau Space: achievement hanya masuk database satu kali (diuji dengan driver JDBC tiruan) |
| Klik target | Klik naga/pohon terbakar; warrior terdekat bergerak dan menembak |
| Pause | Space; kembali ke menu, tabel diperbarui |
| Tidak simpan ganda | Tekan Space dua kali; angka di tabel hanya bertambah sekali |

## 9. Catatan aset
Aset JPG asli sudah dikonversi menjadi PNG transparan. ZIP hanya berisi satu gambar pohon sehat, jadi `tree_healthy_2/3.png` dibuat dari gambar itu (cermin, warna dan ukuran berbeda). Tidak ada aset dari sumber lain.

Parameter keseimbangan ada di bagian atas `GameModel` dan `Tree`.


## 10. Revisi tampilan menu
`MenuPanel` didesain ulang: judul bertingkat + subtitle, panel username/PLAY/QUIT terpisah, dan FOREST LEADERBOARD berisi kartu per pemain (medali emas/perak/perunggu untuk peringkat 1-3, kolom Destroyer, Fire, dan Score, dalam `JScrollPane`). Data tetap dari `GamePresenter` -> `Database.findAll()` (urut achievement tertinggi, lalu username), tanpa batas jumlah pemain. Class lain (gameplay, GamePanel, GameModel, database) tidak diubah.

## 11. Audio (backsound, sound effect, pengaturan volume)
- Di menu ada slider **MUSIC** dan **SFX** (0-100%) yang diatur sebelum menekan PLAY. Nilainya diingat (Java Preferences). Volume 0 = hening. Menggeser slider SFX memutar bunyi contoh.
- Backsound: `music_menu.wav` di menu, `music_game.wav` saat bermain (loop). Layar Victory/Game Over memutar jingle sendiri.
- Sound effect: klik target, tembakan air, api padam, semburan api naga, Destroyer kalah, Destroyer muncul, rekrut warrior.
- Semua file ada di `assets/audio/` (WAV) dan dibuat dari rumus oleh `tools/generate_audio.py` (tidak memakai sumber luar). Ingin suara sendiri? Ganti file WAV dengan nama yang sama (PCM 16-bit).
- Kalau komputer tidak punya perangkat audio atau file hilang, game tetap berjalan tanpa suara.
- Class baru: `util/SoundManager`. Perubahan: `GamePresenter` (memutar suara dari kejadian di Model, tanpa mengubah `GameModel`) dan `MenuPanel` (slider volume).
