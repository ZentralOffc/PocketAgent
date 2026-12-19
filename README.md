# PocketAgent

Mobile Agentic IDE untuk Android. Agent AI yang bekerja lewat Termux di perangkat sendiri atau lewat server SSH/SFTP.

Dibuat oleh [ZentralOffc](https://zentral.my.id).

## Status

Versi awal. Kodenya ditulis tetapi belum teruji penuh di perangkat. Harapkan bug.

Yang sudah ada: chat agent dengan 7 tool, izin 3 tingkat, backend Termux (`RUN_COMMAND`) dan SSH, BYOK multi-provider
(Gemini, OpenAI, DeepSeek, OpenRouter, dan server OpenAI-compatible kustom), skill `SKILL.md`, penjelajah berkas,
pratinjau WebView dengan konsol, dan login GitHub lewat `gh`.

## Build

Android Studio (Ladybug atau lebih baru): buka folder proyek, tunggu Gradle sync, lalu Run. Minimum Android 8.0 (API 26).

Tanpa PC: unggah `PocketAgent.zip` dan `.github/workflows/build-from-zip.yml` ke repositori GitHub. Actions membangun APK debug.

Pasang Termux dari F-Droid, bukan Play Store.

## Lisensi

Apache License 2.0. Lihat [LICENSE](LICENSE).

Kamu boleh memakai, mengubah, dan membagikan ulang kode ini, termasuk untuk produk komersial.
Syaratnya: pertahankan berkas [NOTICE](NOTICE) dan cantumkan **ZentralOffc (https://zentral.my.id)** sebagai pembuat asli,
serta tandai berkas yang kamu ubah.

Lisensi ini hanya mencakup kode. Nama "PocketAgent", logo, dan akun GitHub bot `pocketagent-bot` tidak ikut dilisensikan.
Jangan memakai akun bot itu untuk build yang bukan rilis resmi.

## Co-authored-by

Build resmi menambahkan trailer `Co-authored-by` ke setiap commit yang dibuat agent, dan itu tidak bisa dimatikan.
Fork bebas memutuskan sendiri, tetapi tidak boleh memakai identitas `pocketagent-bot` di trailernya.

## Keamanan

Kunci API disimpan terenkripsi di Android Keystore. Jangan pernah commit kunci, token, atau keystore rilis.
Laporkan celah keamanan lewat issue privat atau kontak di https://zentral.my.id.
