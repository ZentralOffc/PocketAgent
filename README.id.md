# PocketAgent

Mobile Agentic IDE untuk Android. Agent AI bekerja lewat Termux di ponselmu sendiri atau lewat server SSH.

Dibuat oleh [ZentralOffc](https://zentral.my.id). English: [README.md](README.md).

## Status

Versi awal. Tampilan ditulis ulang di rilis ini dan belum diuji di perangkat. Harapkan bug.

Yang sudah ada:
- Chat agent dengan 7 tool, izin 3 tingkat, banyak obrolan tersimpan, dan lampiran (foto, video, berkas, foto kamera).
- Backend eksekusi Termux (`RUN_COMMAND`) dan SSH.
- Pakai kunci sendiri. Setelah pemasangan baru tidak ada provider: tambahkan Gemini, OpenAI, DeepSeek, OpenRouter, atau server kustom yang kompatibel OpenAI lebih dulu.
- Skill (`SKILL.md`) dipasang langsung dari aplikasi lewat tautan atau zip, tanpa terminal.
- Penjelajah berkas, pratinjau WebView dengan konsol, tab terminal sungguhan, login GitHub lewat `gh`.
- Bahasa Inggris dan Indonesia, tema terang, gelap, dan ikuti sistem.

## Logo provider

Aplikasi mencari gambar asli merek di `app/src/main/res/drawable/`. Tambahkan sendiri dengan nama berikut, kalau tidak ada akan tampil kotak berhuruf:

`provider_gemini.png`, `provider_openai.png`, `provider_deepseek.png`, `provider_openrouter.png`

## Build

Android Studio (Ladybug atau lebih baru): buka folder proyek, tunggu Gradle sync, lalu Run. Minimum Android 8.0 (API 26).

Tanpa PC: unggah `PocketAgent.zip` dan `.github/workflows/build-from-zip.yml` ke repositori GitHub. Actions membangun APK debug.

Pasang Termux dari F-Droid, bukan Play Store.

## Lisensi

Apache License 2.0. Lihat [LICENSE](LICENSE).

Kamu boleh memakai, mengubah, dan membagikan ulang kode ini, termasuk untuk produk komersial.
Syaratnya: pertahankan berkas [NOTICE](NOTICE) dan cantumkan **ZentralOffc (https://zentral.my.id)** sebagai pembuat asli,
serta tandai berkas yang kamu ubah.

Lisensi hanya mencakup kode. Nama "PocketAgent", logo, dan akun GitHub bot `pocketagent-bot` tidak ikut dilisensikan.
Jangan memakai akun bot itu untuk build yang bukan rilis resmi.

## Co-authored-by

Build resmi menambahkan trailer `Co-authored-by` ke setiap commit yang dibuat agent, dan itu tidak bisa dimatikan.
Fork bebas memutuskan sendiri, tetapi tidak boleh memakai identitas `pocketagent-bot` di trailernya.

## Keamanan

Kunci API disimpan terenkripsi di Android Keystore. Jangan pernah commit kunci, token, atau keystore rilis.
Laporkan celah keamanan lewat issue privat atau kontak di https://zentral.my.id.
