# Pembuat aset audio Eco Warrior. Semua suara disintesis dari rumus (tidak ada file dari sumber lain).
# Jalankan: python3 tools/generate_audio.py  -> menghasilkan file .wav di assets/audio/
import math, random, struct, wave, os
SR = 22050
random.seed(7)
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets", "audio")
os.makedirs(OUT, exist_ok=True)

def save(name, samples, gain=0.9):
    peak = max(1e-9, max(abs(s) for s in samples))
    with wave.open(os.path.join(OUT, name), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s / peak * gain)) * 32767)) for s in samples))

def env(i, n, a=0.01, r=0.3):          # amplop: naik cepat, turun halus
    t = i / SR; d = n / SR
    return min(1, t / a) * max(0, 1 - max(0, t - (d - r)) / r) if d > r else 1

def tone(freq, dur, wave_fn="sine", a=0.01, r=0.2, decay=0.0):
    n = int(SR * dur); out = []
    for i in range(n):
        t = i / SR; ph = 2 * math.pi * freq * t
        v = math.sin(ph) if wave_fn == "sine" else (1 if math.sin(ph) > 0 else -1) * 0.5 if wave_fn == "square" else (2 * ((freq * t) % 1) - 1)
        out.append(v * env(i, n, a, r) * math.exp(-decay * t))
    return out

def noise(dur, lp=0.3, a=0.005, r=0.2):  # derau yang disaring (lp kecil = lebih "halus")
    n = int(SR * dur); y = 0; out = []
    for i in range(n):
        y += lp * (random.uniform(-1, 1) - y); out.append(y * env(i, n, a, r))
    return out

def mix(*parts):
    n = max(len(p[0]) + p[1] for p in parts); out = [0.0] * n
    for s, off in parts:
        for i, v in enumerate(s): out[off + i] += v
    return out

def sweep(f0, f1, dur, a=0.005, r=0.1, kind="sine"):
    n = int(SR * dur); ph = 0; out = []
    for i in range(n):
        f = f0 + (f1 - f0) * i / n; ph += 2 * math.pi * f / SR
        v = math.sin(ph) if kind == "sine" else (1 if math.sin(ph) > 0 else -1) * 0.6
        out.append(v * env(i, n, a, r))
    return out

# ---------- EFEK SUARA ----------
save("click.wav", mix((tone(880, 0.07, a=0.002, r=0.05), 0), (tone(1320, 0.07, a=0.002, r=0.05), 0)))
save("water.wav", mix((sweep(900, 420, 0.16, r=0.1), 0), (noise(0.16, 0.5, r=0.12), 0)), 0.7)
save("splash.wav", mix((noise(0.35, 0.45, a=0.01, r=0.3), 0), (sweep(1000, 400, 0.2, r=0.15), 0), (tone(1568, 0.25, a=0.005, r=0.2), int(SR * 0.12))), 0.85)
save("fireball.wav", mix((noise(0.3, 0.12, a=0.03, r=0.25), 0), (sweep(220, 110, 0.3, r=0.2, kind="square"), 0)), 0.6)
save("explosion.wav", mix((noise(0.7, 0.08, a=0.003, r=0.6), 0), (sweep(180, 40, 0.6, r=0.5), 0), (noise(0.2, 0.6, r=0.15), 0)), 0.95)
save("roar.wav", mix((sweep(150, 70, 0.9, a=0.1, r=0.5, kind="square"), 0), (noise(0.9, 0.15, a=0.1, r=0.6), 0)), 0.7)
save("recruit.wav", mix(*[(tone(f, 0.18, a=0.005, r=0.12), int(SR * 0.09 * k)) for k, f in enumerate([523, 659, 784, 1047])]), 0.85)
save("point.wav", mix((tone(988, 0.08, a=0.003, r=0.06), 0), (tone(1319, 0.14, a=0.003, r=0.1), int(SR * 0.07))), 0.7)
save("victory.wav", mix(*[(tone(f, d, wave_fn="saw", a=0.01, r=0.15, decay=1.2), int(SR * s)) for f, d, s in
     [(523, .2, 0), (659, .2, .18), (784, .2, .36), (1047, .7, .54), (784, .2, .54), (1319, .8, .54)]]), 0.8)
save("gameover.wav", mix(*[(tone(f, d, wave_fn="saw", a=0.01, r=0.25, decay=1.5), int(SR * s)) for f, d, s in
     [(392, .35, 0), (370, .35, .35), (330, .35, .7), (262, 1.0, 1.05)]]), 0.75)

# ---------- BACKSOUND (musik loop) ----------
def music(name, bpm, bass_notes, melody_notes, bars, seed, bird=True, mel_wave="sine", mel_gain=0.5):
    random.seed(seed)
    beat = 60.0 / bpm; total = int(SR * beat * 4 * bars); buf = [0.0] * total
    def add(s, at):
        a = int(at * SR)
        for i, v in enumerate(s):
            if a + i < total: buf[a + i] += v
    for b in range(bars * 4):                       # bass / pad tiap ketukan
        root = bass_notes[(b // 4) % len(bass_notes)]
        add([v * 0.45 for v in tone(root, beat * 3.6, a=0.08, r=0.6)], b * beat)
        add([v * 0.2 for v in tone(root * 1.5, beat * 3.6, a=0.15, r=0.6)], b * beat) if b % 4 == 0 else None
    for k in range(bars * 8):                       # melodi pentatonik sederhana, tiap setengah ketukan
        if random.random() < 0.55:
            f = random.choice(melody_notes)
            add([v * mel_gain for v in tone(f, beat * 1.2, wave_fn=mel_wave, a=0.01, r=0.5, decay=2.5)], k * beat / 2)
    if bird:                                        # kicau burung pelan di tempat acak
        for _ in range(bars):
            at = random.uniform(0, total / SR - 0.6); f0 = random.choice([2200, 2600, 3000])
            for j in range(3):
                add([v * 0.12 for v in sweep(f0, f0 * 1.25, 0.09, a=0.01, r=0.05)], at + j * 0.12)
    for i in range(total):                          # fade pinggir agar loop tidak "klik"
        f = min(1, i / 400, (total - i) / 400); buf[i] *= f
    save(name, buf, 0.6)

Am = [110, 82.4, 98, 87.3]           # akor sederhana A - E - G - F (bass)
penta = [440, 523, 587, 659, 784, 880]
music("music_menu.wav", 72, Am, penta, 8, 3)
music("music_game.wav", 104, [110, 110, 98, 87.3], [330, 392, 440, 494, 587, 659], 8, 5, bird=False, mel_wave="saw", mel_gain=0.18)
print("selesai:", sorted(os.listdir(OUT)))
