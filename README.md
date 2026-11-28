# Sihir

Minigame **battle royale bertema sihir** untuk **Paper 1.21.11**. Pemain di-RTP ke arena dengan border yang terus menyempit, mencari chest berisi gear dan **buku skill**, lalu memakai skill dengan **mengucapkan namanya lewat voice chat**. Setiap skill memakai **mana** (maksimum 100). Semua pengaturan ada di **GUI**.

> Status: versi 0.3.0. Belum diuji di server sungguhan, jadi laporkan bug lewat Issues.

## Alur game

1. Admin menjalankan `/sihir start`. Semua pemain online (kecuali yang spectator) ikut.
2. Pemain di-RTP ke titik acak di dalam border awal (default 500x500) dengan jarak antarpemain. Inventory dikosongkan.
3. Chest acak sudah tersebar di arena. Ada hitung mundur, lalu game mulai.
4. Masa tanpa PvP (default 60 detik), lalu PvP aktif.
5. Border menyempit bertahap. Tiap penyempitan memunculkan chest baru di dalam border. Pemain di luar border terkena damage.
6. Pemain yang mati menjadi spectator. Pemain terakhir yang hidup menang. Border dan chest dibersihkan otomatis.

## Loot chest

Tiap chest berisi 3-6 item acak dari tabel berbobot:

- **Armor**: chainmail, iron, diamond (langka)
- **Senjata**: stone/iron/diamond sword, iron axe, bow, crossbow, arrow, shield
- **Makanan**: cooked beef, bread, golden apple, golden carrot, enchanted golden apple (sangat langka)
- **Utilitas**: cobweb, water/lava bucket, ender pearl, TNT, flint and steel, snowball, cobblestone, oak planks, fishing rod, totem
- **Ramuan lempar**: healing dan swiftness
- **Botol Mana**: botol air yang memulihkan mana saat diminum (default +40)
- **Buku Sihir**: buku skill acak

## Skill

| Skill | ID | Mana | Cooldown | Efek |
|---|---|---|---|---|
| Wind Dash | `wind_dash` | 20 | 3s | Dash ke arah pandang, tanpa fall damage |
| Wind Jump | `wind_jump` | 25 | 4s | Lompat tinggi ala wind charge |
| Stun Slam | `stun_slam` | 40 | 8s | Menghantam ke bawah dari udara; tanah retak dan terangkat, musuh terdorong dan *stun* |
| Blink | `blink` | 30 | 5s | Teleport jarak pendek ke arah pandang |
| Gale Burst | `gale_burst` | 35 | 6s | Ledakan angin yang mendorong musuh dalam radius 5 blok |

Arti **power**: kecepatan dash (Wind Dash), kekuatan lompat (Wind Jump), radius dengan damage = power × 1.5 (Stun Slam), jarak teleport (Blink), kekuatan dorongan (Gale Burst).

Skill hanya bisa dipakai kalau buku skill-nya ada di inventory (atau dipegang, lihat `book.location`).

## Kebutuhan

- Server **Paper 1.21.11** dan **Java 21**
- Plugin **[Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat)** di server, dan **mod Simple Voice Chat di setiap pemain**
- **Model Vosk** (pengenalan suara offline)
- Server perlu internet saat pertama menyala (Paper mengunduh library Vosk dari Maven Central)

Library Vosk menyertakan native library untuk Windows, Linux, dan macOS x86_64. ARM belum didukung.

## Instalasi

1. Taruh `Sihir.jar` dan Simple Voice Chat di folder `plugins/`.
2. Unduh model Vosk bahasa Inggris kecil, misalnya `vosk-model-small-en-us-0.15`, dari <https://alphacephei.com/vosk/models>.
3. Ekstrak dan ganti nama foldernya menjadi `model`, lalu taruh di `plugins/Sihir/model/`. Folder `am`, `conf`, dan `graph` harus langsung ada di dalam `model/`.
4. Jalankan server. Log akan menampilkan "Model suara dimuat".
5. Opsional: set `loot.chance: 0` di `config.yml` supaya buku tidak ikut muncul di chest vanilla.

## Perintah (semua admin kecuali `/sihir mana`)

| Perintah | Fungsi |
|---|---|
| `/sihir start` | Mulai game |
| `/sihir stop` | Hentikan game |
| `/sihir setcenter [reset]` | Jadikan posisimu pusat arena (reset = spawn dunia) |
| `/sihir game` | GUI pengaturan game |
| `/sihir settings` | GUI pengaturan skill dan mana |
| `/sihir book <skill> [pemain]` | Memberi buku skill |
| `/sihir bottle [pemain]` | Memberi Botol Mana |
| `/sihir cast <skill>`, `/sihir wand` | Memakai skill tanpa suara (testing) |
| `/sihir mana` | Melihat mana (semua pemain) |

Permission: `sihir.admin` (default OP) dan `sihir.use` (default semua).

## GUI pengaturan

**`/sihir game`**: jumlah pemain minimum, hitung mundur, masa tanpa PvP, jumlah chest, chest baru per fase, ukuran border awal dan akhir, jumlah fase, jeda dan lama tiap penyempitan, damage border, mana per Botol Mana. Ada tombol Mulai dan Hentikan game.

**`/sihir settings`**: tiap skill (aktif/nonaktif, mana cost, cooldown, power), mana maksimum (maks 100), regen mana, dan peluang buku di chest vanilla. Ada tombol menuju pengaturan game.

Klik kiri menambah, klik kanan mengurangi, Shift untuk ×5. Semua tersimpan otomatis ke `config.yml`.

## Border menyempit

Ukuran tiap fase dihitung linear dari ukuran awal ke ukuran akhir. Contoh default: 500 → 40 dalam 5 fase, tiap fase menunggu 90 detik lalu menyempit selama 60 detik.

## Konfigurasi

Semua opsi ada di `config.yml` (lihat komentar di dalamnya): `mana`, `skills`, `book`, `loot`, `voice`, dan `game`.

Pengenalan suara dibatasi ke daftar `voice.phrases`. Kalau pelafalanmu sering salah dikenali, tambahkan alias, misalnya `["wind dash", "win dash"]`.

## Build

Build otomatis lewat GitHub Actions (`.github/workflows/build.yml`): push ke `main`, lalu ambil artifact **Sihir** di tab Actions. Push tag `v*` untuk membuat Release otomatis. Build lokal: `gradle build`.

## Struktur proyek

```
src/main/java/com/sihir/
├── SihirPlugin.java       # entry point
├── GameManager.java       # alur game: RTP, chest, border, eliminasi
├── GameListener.java      # kematian, freeze countdown, grace PvP
├── GameLoot.java          # tabel loot chest
├── GameSettingsGUI.java   # GUI pengaturan game
├── ManaManager.java       # mana, regen, bossbar
├── ManaBottle.java        # Botol Mana
├── Skill.java / Skills.java / SkillManager.java
├── BookManager.java       # buku skill
├── LootListener.java      # buku di loot chest vanilla
├── SihirVoice.java        # Simple Voice Chat + Vosk
├── WandListener.java      # tongkat admin, anti fall damage
├── SettingsGUI.java       # GUI pengaturan skill
└── SihirCommand.java
```

## Menambah skill atau loot

- **Skill baru**: kelas di `Skills.java` (extend `Skill`), daftarkan di `SkillManager`, tambah entri di `config.yml` pada `skills:` dan `voice.phrases:`.
- **Loot baru**: tambah baris `add(bobot, Material.X, min, max)` di konstruktor `GameLoot`.

## Rencana

- [ ] Skill tambahan: Wind Barrier, Gust Pull, Lightning Call, Frost Nova, Mana Shield
- [ ] Lobby dan antrean pemain sebelum game
- [ ] Simpan dan kembalikan inventory pemain setelah game
- [ ] Dukungan model suara bahasa lain
