# ArtDroid PC Launcher — HyperDroid Edition

**ArtDroid Launcher** (`com.alfadesk.artdroid`) adalah launcher Android Native Java bergaya **Windows 11**, terinspirasi dari HyperDroid dan dikembangkan oleh **ArtProject · AlfaDesk Team**.

Source code Android lengkap berada di direktori [`ArtDroid/`](./ArtDroid), dan build APK otomatis berjalan melalui [`.github/workflows/android-build.yml`](./.github/workflows/android-build.yml).

---

## Ringkasan Proyek

- **App Name:** ArtDroid Launcher
- **Package Name:** `com.alfadesk.artdroid`
- **Developer:** ArtProject · AlfaDesk Team
- **Version:** `1.0.0` (HyperDroid Feature Expansion)
- **Language:** Java (Android Native XML)
- **Compatibility:** Android 5.0 Lollipop (API 21) – Android 15 (API 35)
- **Dukungan Perangkat:** Smartphone, Tablet, Landscape, RAM rendah, Touchscreen, Mouse & Keyboard Bluetooth

---

## Fitur Utama

- **Desktop & Multi-Workspace:** Drag & Drop grid, Rename/Reset ikon & nama aplikasi, Desktop Context Menu, Workspace dinamis (buat, ganti nama, hapus), serta Desktop Widgets (System Monitor, Sticky Note, Quick Tools).
- **Floating Web Apps & Built-in Apps:** Jendela mengambang dengan move, resize, minimize, maximize, snap left/right untuk Web Apps internal (`FloatingWebAppView` + `WebAppManager`), File Manager (SAF), Calculator, Notes, Calendar, Clock, Photos, Music/Video Player, PDF Viewer, Text Editor, dan System Information. *(Aplikasi Android eksternal diluncurkan secara native melalui Android Intent).*
- **Display Scaling & Profiles:** Auto, Phone Compact, Phone Standard, Tablet HD, Desktop PC, plus slider skala manual `75%–140%`.
- **Multi-Language:** Bahasa Indonesia & English (`values-id` / `values-in` / `values`).
- **Theme Manager & Backup:** Mode System/Light/Dark, Wallpaper preset & kustom, Accent Color, Snapshot, serta Ekspor/Impor Backup JSON via Storage Access Framework.
- **Window Switcher & Input:** `Alt+Tab`, tombol Window Switcher sentuh di Taskbar, klik kanan mouse, scroll wheel antar-workspace, `Ctrl+C/V/W/M`, `F5`, dan tombol `Windows/Meta`.

---

## Build APK di GitHub Actions

1. Push ke branch `main` atau jalankan workflow **ArtDroid Android APK Build** secara manual di tab **Actions** (`workflow_dispatch`).
2. Setelah workflow selesai, buka run terbaru dan unduh artifact **ArtDroid-Debug-APK**.
3. Untuk build **Release APK**, tambahkan GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) lalu push tag rilis (contoh: `v1.0.0`).

Dokumentasi lengkap instalasi dan struktur file tersedia di [`ArtDroid/README.md`](./ArtDroid/README.md).
