# Sihir

Plugin Minecraft bertema sihir untuk **Paper 1.21.11**. Pemain memakai skill dengan sistem **mana** (maksimum 100), dan semua pengaturan bisa diubah lewat **GUI** tanpa edit file.

> Status: versi awal (0.1.0). Belum ada integrasi voice chat.

## Fitur

- 5 skill sihir dengan mana cost, cooldown, dan power yang bisa diatur
- Mana dengan batas keras 100, regen otomatis, tampil sebagai bossbar
- GUI pengaturan untuk admin (`/sihir settings`)
- Tongkat sihir: klik kanan untuk memakai skill, Shift + klik kanan untuk ganti skill
- Semua pengaturan tersimpan otomatis ke `config.yml`

## Skill

| Skill | ID | Mana | Cooldown | Efek |
|---|---|---|---|---|
| Wind Dash | `wind_dash` | 20 | 3s | Dash ke arah pandang, tanpa fall damage |
| Wind Jump | `wind_jump` | 25 | 4s | Lompat tinggi ala wind charge |
| Stun Slam | `stun_slam` | 40 | 8s | Menghantam ke bawah dari udara; tanah retak dan terangkat, musuh terdorong dan *stun* |
| Blink | `blink` | 30 | 5s | Teleport jarak pendek ke arah pandang |
| Gale Burst | `gale_burst` | 35 | 6s | Ledakan angin yang mendorong musuh dalam radius 5 blok |

Angka di atas adalah nilai default dan bisa diubah lewat GUI.

Arti kolom **power** tiap skill:

| Skill | Power berarti |
|---|---|
| Wind Dash | Kecepatan dash |
| Wind Jump | Kekuatan lompat |
| Stun Slam | Radius (blok); damage = power × 1.5 |
| Blink | Jarak teleport (blok) |
| Gale Burst | Kekuatan dorongan |

## Kebutuhan

- Server **Paper 1.21.11**
- **Java 21**

## Instalasi

1. Build plugin (lihat bagian Build) atau ambil file `.jar`-nya.
2. Taruh `.jar` di folder `plugins/` server.
3. Jalankan ulang server.
4. Ubah `plugins/Sihir/config.yml` atau pakai GUI in-game.

## Build

```bash
gradle build
```

Hasilnya ada di `build/libs/`. Kalau ingin memakai Gradle wrapper, jalankan `gradle wrapper` sekali terlebih dahulu, lalu gunakan `./gradlew build`.

## Perintah

| Perintah | Fungsi | Permission |
|---|---|---|
| `/sihir wand` | Mengambil tongkat sihir | `sihir.use` |
| `/sihir cast <skill>` | Memakai skill langsung lewat ID | `sihir.use` |
| `/sihir mana` | Melihat mana saat ini | `sihir.use` |
| `/sihir settings` | Membuka GUI pengaturan | `sihir.admin` |

`sihir.use` aktif untuk semua pemain secara default. `sihir.admin` hanya untuk OP.

## Cara pakai tongkat sihir

1. Jalankan `/sihir wand`.
2. Pegang tongkat di tangan utama.
3. **Klik kanan** untuk memakai skill terpilih.
4. **Shift + klik kanan** untuk ganti skill.

## GUI pengaturan

Buka dengan `/sihir settings`. Tiap baris adalah satu skill:

- **Klik ikon skill**: aktifkan / nonaktifkan
- **Mana cost**, **Cooldown**, **Power**: klik kiri untuk menambah, klik kanan untuk mengurangi, Shift untuk ×5
- Baris bawah: **mana maksimum** (maks 100) dan **regen mana per detik**

Perubahan langsung tersimpan ke `config.yml`.

## Konfigurasi

```yaml
mana:
  max: 100            # batas keras 100
  regen-per-second: 5.0

skills:
  wind_dash:
    enabled: true
    mana-cost: 20
    cooldown: 3.0
    power: 1.8
  # ... skill lainnya
```

## Struktur proyek

```
src/main/java/com/sihir/
├── SihirPlugin.java     # entry point
├── ManaManager.java     # mana, regen, bossbar
├── Skill.java           # kelas dasar skill
├── Skills.java          # implementasi tiap skill
├── SkillManager.java    # cast, cooldown, pemilihan skill
├── WandListener.java    # tongkat sihir dan anti fall damage
├── SettingsGUI.java     # GUI pengaturan
└── SihirCommand.java    # command /sihir
src/main/resources/
├── plugin.yml
└── config.yml
```

## Menambah skill baru

1. Buat kelas baru di `Skills.java` yang meng-extend `Skill` dan implementasikan `cast(Player, double power)`. Kembalikan `true` jika skill berhasil dipakai.
2. Daftarkan di konstruktor `SkillManager` dengan `register(new Skills.NamaSkill(plugin))`.
3. Tambahkan entri di `config.yml` di bawah `skills:` dengan `enabled`, `mana-cost`, `cooldown`, dan `power`.

GUI menampilkan maksimal 5 skill; untuk lebih banyak, perbesar layout di `SettingsGUI`.

## Rencana

- [ ] Aktivasi skill lewat suara (Simple Voice Chat + pengenalan kata kunci)
- [ ] Skill tambahan: Wind Barrier, Gust Pull, Lightning Call, Frost Nova, Mana Shield
- [ ] Penyimpanan mana dan skill terpilih antar sesi

## Catatan

`SkillManager.cast(Player, String id)` adalah titik masuk untuk semua aktivasi skill (tongkat, command, dan nanti voice), jadi integrasi baru cukup memanggil fungsi itu.
