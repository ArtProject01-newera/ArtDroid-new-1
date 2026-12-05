# ArtDroid PC Launcher — HyperDroid Edition (v1.0.0)

**ArtDroid Launcher** (`com.alfadesk.artdroid`) adalah aplikasi **Android Native Java PC Desktop Launcher** bergaya **Windows 11**, terinspirasi dari HyperDroid dan dikembangkan oleh **ArtProject · AlfaDesk Team**.

---

## Ringkasan & Identitas

- **App Name:** ArtDroid Launcher
- **Package Name:** `com.alfadesk.artdroid`
- **Developer:** ArtProject · AlfaDesk Team
- **Version:** `1.0.0`
- **Language:** Java (Android Native XML)
- **Compatibility:** Android 5.0 Lollipop (API 21) – Android 15 (API 35)
- **Form Factors:** Smartphone, Tablet, Landscape, RAM rendah, Touchscreen, Mouse & Keyboard Bluetooth

---

## Daftar Fitur Lengkap

1. **Desktop Experience (Touchscreen, Mouse & Keyboard)**
   - Wallpaper preset (Bloom, Midnight, Sunrise, Emerald) dan gambar kustom dari galeri.
   - Grid desktop dengan Drag & Drop ikon, Folder, Pintasan Aplikasi, dan Pintasan Web App.
   - Klik kanan mouse (`BUTTON_SECONDARY`), scroll wheel antar-workspace, tekan lama sentuh, drag & drop.
   - Pintasan keyboard: `Windows/Meta` (Start Menu), `Alt+Tab` (Window Switcher), `Ctrl+C`/`Ctrl+V` (Copy/Paste shortcut), `Ctrl+W` (Close Window), `Ctrl+M` (Minimize Window), `Ctrl+Space` (Search), `Ctrl+Left/Right` (Pindah Desktop), `F5` (Refresh Desktop), `Esc` (Tutup overlay), `Enter` (Buka item terpilih).

2. **Floating Web Apps & Built-in Window Manager**
   - Jendela mengambang multi-window: Pindah (drag titlebar), Ubah ukuran (resize grip), Minimize, Maximize/Restore, Snap Left, Snap Right, dan Close.
   - **Floating Web Apps (`FloatingWebAppView`):** WebView internal dalam jendela mengambang dengan toggle Desktop Mode (PC User-Agent), address bar, progress bar, download manager, dan tombol pop-out ke Browser layar penuh. *(Catatan kompatibilitas Android non-root: Floating Window bekerja untuk aplikasi & Web Apps internal ArtDroid, sementara aplikasi Android eksternal dibuka melalui standar Android Intent).*
   - **Web App Manager (`WebAppManagerView`):** Tambah, edit, hapus, pilih mode Floating Window atau Full Browser, dan pasang shortcut Web App langsung ke Desktop.

3. **Display Profiles & Scaling**
   - Profil tampilan untuk HP dan Tablet: **Auto**, **Phone Compact (0.86x)**, **Phone Standard (1.0x)**, **Tablet HD (1.12x)**, dan **Desktop PC / External Display (1.22x)**, ditambah slider skala manual `75%–140%`.

4. **Multi-Language (Bahasa Indonesia & English)**
   - Dukungan penuh `values/strings.xml`, `values-id/strings.xml`, dan `values-in/strings.xml` dengan pengalih bahasa langsung di Settings (`LocaleHelper`).

5. **Built-in Apps & System Information**
   - **File Manager:** Internal Storage, Downloads, Documents, Pictures, Music, Videos, APK, Grid/List View, Search, Copy/Move/Rename/Delete, dan Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`).
   - **System Information (`SystemInfoView`):** Menampilkan versi ArtDroid, status Default Launcher, model perangkat, versi Android & API, arsitektur CPU & core, resolusi & profil layar, penggunaan RAM, penyimpanan internal, baterai & suhu, serta status Wi-Fi dengan tombol Refresh dan Copy.
   - **Lainnya:** Multi-Tab Browser, Calculator, Notes, Calendar, Clock (Clock/Stopwatch/Timer), Photos, Music Player, Video Player, PDF Viewer (`PdfRenderer`), Text Editor, dan Settings.

6. **Desktop Widgets & Context Menu**
   - Tiga widget desktop yang bisa digeser (Drag & Drop): **System Monitor** (Jam, Tanggal, RAM, Storage, Baterai), **Sticky Note** (catatan cepat persisten di desktop), dan **Quick Tools** (akses cepat File Manager, Web Apps, System Info, Settings).
   - Desktop Context Menu lengkap untuk membuat Folder, Dokumen Teks, Pintasan Web App baru, menambah Widget, Paste Shortcut, Refresh, Personalisasi, dan System Information.

7. **App Personalization, Pinning & Default Launcher**
   - Ubah nama shortcut (`Rename`), ganti ikon shortcut kustom, serta reset nama & ikon ke bawaan di Desktop dan Start Menu.
   - Sematkan aplikasi (`Pin/Unpin`) ke Start Menu dan Taskbar.
   - Deteksi status Default Home Launcher (`isArtDroidDefaultLauncher`) dan pintasan langsung ke pengaturan Home Android.

8. **Window Switcher & Multiple Workspaces**
   - Pengalih jendela ramah sentuhan di Taskbar (`Window Switcher`) beserta overlay `Alt+Tab` keyboard untuk Focus/Restore, Snap Left/Right, dan Close window.
   - Multi-Workspace virtual yang dapat dibuat, diganti namanya, atau dihapus melalui Workspace Bar maupun mouse wheel.

9. **Theme Manager & Desktop Backup/Restore**
   - Mode **System / Light / Dark**, 4 wallpaper preset + gambar kustom, serta 5 pilihan **Accent Color** (Blue, Indigo, Emerald, Crimson, Amber).
   - Snapshot layout internal plus **Ekspor & Impor Backup JSON (`.json`)** lengkap melalui Storage Access Framework (`BackupHelper`).

---

## Cara Build APK Menggunakan GitHub Actions

1. Push kode ke branch `main`, atau buka tab **Actions** → pilih **ArtDroid Android APK Build** → klik **Run workflow**.
2. Setelah sukses, unduh artifact **ArtDroid-Debug-APK** (berisi `app-debug.apk`).
3. Untuk **Release APK**, tambahkan GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) — jangan commit `.keystore` ke Git — lalu push tag seperti `v1.0.0`.

---

## Pengembang

**ArtProject · AlfaDesk Team**  
License: Apache-2.0
