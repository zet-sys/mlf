<div align="center">

  <img src="https://raw.githubusercontent.com/kiuur/MLFinder/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="160" height="160" alt="MLFinder Logo" style="border-radius: 22%">

  <h1>MLFinder</h1>

  <p align="center">
    <strong>Profil &amp; Koleksi MLBB, rapi dalam satu aplikasi.</strong>
    <br />
    <em>Inspeksi profil, cari akun lewat nickname atau User ID, dan lihat seluruh koleksi skin-nya — cepat, offline-first, dan enak dilihat.</em>
  </p>

  <p align="center">
    <a href="#features"><b>Features</b></a> •
    <a href="#screenshots"><b>Screenshots</b></a> •
    <a href="#download-now"><b>Download</b></a> •
    <a href="#build"><b>Build</b></a> •
    <a href="https://github.com/kiuur/MLFinder/issues/new"><b>Support</b></a>
  </p>

  <div align="center">
    <img src="https://img.shields.io/badge/Android-24%2B-6366f1?style=for-the-badge&labelColor=1e1e2e&logo=android&logoColor=white" alt="Android" />
    <img src="https://img.shields.io/badge/Kotlin-Compose-6366f1?style=for-the-badge&labelColor=1e1e2e&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Material%203-Expressive-6366f1?style=for-the-badge&labelColor=1e1e2e&logo=materialdesign&logoColor=white" alt="Material 3" />
    <img src="https://img.shields.io/badge/Version-2.0-6366f1?style=for-the-badge&labelColor=1e1e2e&logo=android&logoColor=white" alt="Version 2.0" />
    <img src="https://img.shields.io/github/stars/kiuur/MLFinder?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Stars" />
    <img src="https://img.shields.io/github/last-commit/kiuur/MLFinder?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Last commit" />
    <a href="https://github.com/kiuur/MLFinder/actions/workflows/build-apk.yml"><img src="https://img.shields.io/github/actions/workflow/status/kiuur/MLFinder/build-apk.yml?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=githubactions&logoColor=white" alt="Build" /></a>
  </div>

<br />

<div align="center">

  <a href="https://kotlinlang.org" target="_blank">
    <img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/built-with/kotlin/cozy.svg" alt="MLFinder | Kotlin" />
  </a>
  <a href="https://developer.android.com/jetpack/compose" target="_blank">
    <img src="https://img.shields.io/badge/Built%20with-Jetpack%20Compose-4285F4?style=for-the-badge&labelColor=1e1e2e&logo=jetpackcompose&logoColor=white" alt="MLFinder | Jetpack Compose" />
  </a>
</div>

</div>

<hr />

> [!CAUTION]
> **BUKAN APLIKASI RESMI MOONTON**
>
> `MLFinder` adalah proyek pribadi dan **tidak berafiliasi dengan Moonton**. Aplikasi ini tidak memodifikasi akun, tidak mengirim data ke pihak ketiga di luar API milik proyek, dan hanya menampilkan data profil yang memang bisa dilihat publik lewat in-game.
>
> Semua nama hero, skin, dan aset visual **Mobile Legends: Bang Bang** adalah milik Moonton.

---

> [!WARNING]
> **Fork tidak didukung.**
> Tidak ada bantuan, maintenance, atau troubleshooting untuk versi fork dari proyek ini. Kalau tetap dipakai, risiko ditanggung sendiri.

**MLFinder** bukan sekadar wrapper situs cek skin. Semua sesi, parsing, dan penyusunan koleksi terjadi di aplikasi lewat API milik proyek — dibangun dengan Kotlin dan Jetpack Compose supaya hasilnya ringan, konsisten, dan enak dipakai sehari-hari.

---

## 📸 Showcase

<div align="center" id="screenshots">

<img src="https://cdn.nekohime.site/file/20mh5qle.jpg" alt="Beranda" width="30%" />
<img src="https://cdn.nekohime.site/file/5z0pocn2.jpg" alt="Pencarian" width="30%" />
<img src="https://cdn.nekohime.site/file/5gqvx1ay.jpg" alt="Profil Pemain" width="30%" />

</div>

---

## ✨ Features

<div align="center" id="features">

<table>
  <tr>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Profil &amp; Inspeksi</h3>
        <ul>
          <li>Rank saat ini dan rank tertinggi lengkap dengan bintang</li>
          <li>Total skin, total match, likes, pengikut, following</li>
          <li>Battle likes dan likes profil</li>
          <li>Gelar, squad, lane favorit, dan gender</li>
          <li>Level serta poin koleksi</li>
          <li>Tanggal dibuat akun dan umur akun</li>
          <li>Afinitas: partner dikelompokkan per kategori (Pasangan, Saudara, Sahabat, Orang Kepercayaan) plus status, skor intimasi, dan showcase</li>
        </ul>
      </div>
    </td>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Pencarian</h3>
        <ul>
          <li>Cari lewat nickname atau User ID + Zone ID</li>
          <li>Hasil lengkap: rank, skin, level, squad, status aktif, bio</li>
          <li>Latensi respons ditampilkan (cache vs live)</li>
          <li>Pencarian terakhir bisa dipanggil ulang sekali tap</li>
        </ul>
      </div>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Koleksi Skin</h3>
        <ul>
          <li>Grid skin dengan potret resmi tiap skin</li>
          <li>Grouping per tier dan seri (StarLight, Annual Starlight, Collector, MSC, season, dan lainnya)</li>
          <li>Pencarian di dalam koleksi: hero, nama skin, atau seri</li>
          <li>Painted variant punya entri sendiri</li>
          <li>Rincian per kategori: Grand, Exquisite, Deluxe, Exceptional, Painted, Resplendent</li>
        </ul>
      </div>
    </td>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Poster &amp; Galeri</h3>
        <ul>
          <li>Generate poster koleksi skin langsung dari hp</li>
          <li>Gaya Pixel Expressive, kartu bisa dipilih</li>
          <li>Hasil poster siap dibagikan</li>
          <li>Galeri poster di beranda</li>
        </ul>
      </div>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Penyimpanan &amp; Riwayat</h3>
        <ul>
          <li>Riwayat pencarian tersimpan otomatis (Room, offline)</li>
          <li>Favorit tersimpan lokal</li>
          <li>Bersihkan cache gambar kapan saja</li>
          <li>Hapus seluruh riwayat dan reset pengaturan</li>
        </ul>
      </div>
    </td>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Tampilan &amp; Preferensi</h3>
        <ul>
          <li>Material 3 Expressive dengan MotionScheme</li>
          <li>Palet warna bisa diganti</li>
          <li>Bio di hasil cari bisa dinyalakan/dimatikan</li>
          <li>Efek zoom kartu skin</li>
          <li>Mode simpan otomatis riwayat</li>
        </ul>
      </div>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Contact Mail</h3>
        <ul>
          <li>Kirim pesan langsung ke developer via aplikasi email favoritmu</li>
          <li>Tanpa login &mdash; langsung compose ke <code>support@kyuurzy.com</code></li>
          <li>Subjek + isi pesan, kategori tersusun rapi</li>
          <li>Salin alamat email tujuan dengan sekali tap</li>
        </ul>
      </div>
    </td>
    <td width="50%" valign="top">
      <div align="left">
        <h3>Tampilan Sesuai Selera</h3>
        <ul>
          <li>Toggle tampilkan/sembunyikan tanggal dibuat &amp; umur akun</li>
          <li>Toggle tampilkan/sembunyikan section Afinitas</li>
          <li>Pengaturan tersimpan permanen di perangkat</li>
          <li>Default keduanya aktif</li>
        </ul>
      </div>
    </td>
  </tr>
</table>

</div>

---

## 📥 Download Now

<div align="center" id="download-now">

<h2>Build Terbaru</h2>

<table>
  <thead>
    <tr>
      <th align="center">GitHub Actions</th>
      <th align="center">GitHub Releases</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center">
        <a href="https://github.com/kiuur/MLFinder/actions/workflows/build-apk.yml">
          <img src="https://img.shields.io/badge/Build%20APK-GitHub%20Actions-6366f1?style=for-the-badge&labelColor=1e1e2e&logo=githubactions&logoColor=white" height="45" alt="Build APK">
        </a>
      </td>
      <td align="center">
        <a href="https://github.com/kiuur/MLFinder/releases/latest">
          <img src="https://img.shields.io/badge/Download-Latest%20Release-6366f1?style=for-the-badge&labelColor=1e1e2e&logo=github&logoColor=white" height="45" alt="Download">
        </a>
      </td>
    </tr>
  </tbody>
</table>

</div>

> [!WARNING]
> **Sumber resmi cuma dua:** GitHub Actions artifact dan GitHub Releases dari repo ini. File APK yang di-share ulang di grup atau situs lain bukan build resmi dan tidak didukung.

## 🗒️ Changelog

### v2.2 — Navigasi Liquid Glass Interaktif (iOS 26 / VisionOS)

- **Geser antar tab (scrub).** Seret jari menyamping di atas bar: indikator cair mengikuti jari, tab berpindah saat jari melewati batas tab, dengan getar haptic tiap pindah tab. Lepas jari, indikator membal ke tab dengan spring.
- **Magnifikasi ala Dock.** Ikon di dekat jari membesar, makin jauh makin kecil — seperti Dock macOS / VisionOS.
- **Tekan & tahan.** Tahan sebuah tab: muncul gelembung kaca di atas bar berisi ikon + nama tab, dengan getar haptic, lalu hilang sendiri setelah ~1,6 detik.
- **Kaca lebih dalam.** Halo warna primer di belakang bar (kedalaman ala VisionOS), fringe kromatik cyan/magenta di tepi (kesan bias lensa), kilau specular yang mengikuti jari / tab aktif, dan bar sedikit membesar + bayangannya naik saat diinteraksi.
- **Rail tablet ikut interaktif.** `LiquidNavigationRail` sekarang bisa di-scrub vertikal, dengan magnifikasi dan long-press yang sama.
- **Catatan:** backdrop blur asli tetap tidak didukung Compose, jadi efek kaca memakai translusensi + highlight + border + halo. Empat tab dan `testTag` tetap sama, tanpa dependensi baru.

### v2.1 — Navigasi Liquid Glass

- **Navigasi bawah jadi liquid glass.** `ShortNavigationBar` bawaan diganti `LiquidNavigationBar` (`ui/components/LiquidNavigationBar.kt`): bar kaca mengambang (pil translusen, highlight, border tipis, bayangan lembut), tanpa dependensi baru.
- **Indikator cair.** Pil warna primer meluncur antar tab dengan spring bouncy (overshoot) plus squash & stretch — memanjang saat bergerak, kembali membulat saat tiba. Ikon tab aktif membesar sedikit, tab ditekan mengecil.
- **Rail tablet ikut liquid.** `NavigationRail` di layar lebar diganti `LiquidNavigationRail` dengan indikator cair vertikal yang sama.
- **Fungsi tetap sama.** Empat tab (Home, Search, History, Settings) dan `testTag` (`app_navigation_bar`, `nav_<route>`, `rail_<route>`) dipertahankan, jadi alur dan pengujian lama tidak berubah.

### v2.0 — Tema Baru & Bersih-Bersih Repo

- **Tema launcher & komponen UI baru.** Warna, ikon adaptif, dan beberapa komponen tampilan diperbarui.
- **Firebase dibuang.** Semua dependency Firebase, plugin `google-services`, `google-services.json`, `firestore.rules`, `firestore.test.js`, `firebase.json`, `firebase-blueprint.json`, dan `firebase_applet_config.xml` dihapus. Contact mail sudah lama jalan lewat `mailto:`, jadi tidak ada fitur yang hilang.
- **Aset AI Studio dibersihkan.** Folder `public/assets/aistudio` (gambar mentah, screenshot, file `.py` sisa generator) dan `metadata.json` dibuang dari repo — tidak dipakai aplikasi.
- **Build lebih ringan.** APK tidak lagi menyertakan runtime Firebase maupun plugin Google Services, jadi proses build lebih cepat dan ukuran file lebih kecil.

### v1.9 — Galeri &amp; Data Lebih Akurat

- **Skin art yang benar.** Potret skin sekarang dicocokkan dengan skin aslinya. Aang, Katara, Kagura (Summer Festival), Nolan (Spectral Strider), dan Granger (Cosmic Finality / Thunder Ascendant) memakai gambar yang sesuai, bukan potret hero atau splash 16:9 yang ditarik penuh.
- **Tier &amp; seri dirapikan.** Kolaborasi Avatar: The Last Airbender masuk **Deluxe** dengan seri sendiri. Gaara ikut **Deluxe**. StarLight dan Annual Starlight tampil sebagai pill terpisah, bukan digabung.
- **Nama skin dari client.** Placeholder seperti `Zilong Skin #14` sekarang diterjemahkan ke nama asli lewat tabel kode skin (2.123 entri), dan baris yang tetap tidak dikenal dibuang — tidak ada lagi entri tanpa nama jelas.
- **Album profil lengkap.** Album membawa URL resolusi penuh (`_hd.jpg`), jumlah view per foto, likes, tanggal upload, dan penanda berapa slot yang dikirim server (`raw_slots`) — jadi kelihatan kalau akun cuma punya 2 foto dari 4 slot tampilan.

### v1.8 — Contact Mail Tanpa Login, Toggle Tampilan &amp; Afinitas Terkelompok

- Contact mail langsung dari aplikasi tanpa login.
- Toggle tampil/sembunyi tanggal dibuat, umur akun, dan section Afinitas.
- Afinitas dikelompokkan per kategori dengan skor intimasi dan showcase.

### v1.7 — Rebrand &amp; Google Pixel Style

- Nama aplikasi menjadi **MLFinder**, `applicationId` `com.kyuurzy.dev`.
- UI dirombak ke gaya Google Pixel dengan Material 3 Expressive.

## ❓ Need Help or Have Questions?

Ada bug, crash, atau permintaan fitur? Buka issue di repo ini.

[![Issues](https://img.shields.io/badge/GitHub-Issues-6366f1?style=for-the-badge&logo=github&logoColor=white)](https://github.com/kiuur/MLFinder/issues/new)

---

## 🛠️ Build

Butuh **JDK 21** dan **Android SDK 37** (platform + build-tools).

```bash
git clone https://github.com/kiuur/MLFinder.git
cd MLFinder

# debug
./gradlew :app:assembleDebug
```

APK debug ada di `app/build/outputs/apk/debug/`.

Workflow [`build-apk.yml`](.github/workflows/build-apk.yml) otomatis jalan tiap push ke `main`: generate debug keystore, build `assembleDebug`, lalu upload artifact `MLFinder-debug-apk`.

### ✨ Project Contributors
<a href="https://github.com/kiuur/MLFinder/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=kiuur/MLFinder&columns=6" />
</a>

### 🧑‍💻 Credits
<table>
  <thead>
    <tr>
      <th align="left">Nama</th>
      <th align="left">Peran</th>
    </tr>
  </thead>
  <tbody>
    <tr><td><a href="https://github.com/kiuur">kyuurzy</a></td><td>Developer</td></tr>
    <tr><td><b>S</b></td><td>my bini</td></tr>
    <tr><td><a href="https://github.com/sanzydev">sanzy</a></td><td>Contributor</td></tr>
    <tr><td><a href="https://github.com/Daff404">Daff404</a></td><td>Contributor</td></tr>
    <tr><td><a href="https://caliphcloud.web.id/">CaliphCloud</a></td><td>Cloud</td></tr>
    <tr><td><a href="https://github.com/weirdsync">weirdsync</a></td><td>Pemburu Burassa</td></tr>
  </tbody>
</table>

---

### Open-Source Acknowledgments

`MLFinder` berdiri di atas kerja proyek open-source ini:

- [Jetpack Compose](https://developer.android.com/jetpack/compose) &amp; [Material 3 Expressive](https://m3.material.io/) untuk seluruh UI.
- [Coil](https://github.com/coil-kt/coil) untuk pemuatan gambar skin.
- [Retrofit](https://github.com/square/retrofit) + [OkHttp](https://github.com/square/okhttp) + [Moshi](https://github.com/square/moshi) untuk networking dan parsing data.
- [Room](https://developer.android.com/jetpack/androidx/releases/room) dan [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) untuk penyimpanan lokal.
- [Lottie](https://github.com/airbnb/lottie-android) untuk animasi.
- Kontributor, tester, dan siapa pun yang melaporkan skin yang gambarnya salah.

---

## ⚖️ Legal Disclaimer

`MLFinder` adalah aplikasi pihak ketiga yang independen.

- Tidak berafiliasi dengan Moonton, publisher, atau pengembang Mobile Legends: Bang Bang.
- Tidak melakukan bypass proteksi teknis apa pun.
- Data yang ditampilkan hanya data profil publik dari akun yang dicek.
- Dukung developer aslinya: beli item dari kanal resmi kalau memang menginginkannya.

## ⚖️ Copyright &amp; Trademark Notice

Source code `MLFinder` dibuat oleh kyuurzy dan kontributor proyek ini.

Nama **MLFinder**, logo, ikon aplikasi, dan branding resmi proyek **tidak** ikut dalam lisensi kode. Fork boleh jalan, tapi **tidak boleh** mengaku sebagai rilis resmi `MLFinder` atau menyiratkan endorsement dari maintainer.

Semua merek, nama hero, skin, dan aset visual Mobile Legends: Bang Bang adalah milik Moonton. Penggunaan di aplikasi ini murni untuk identifikasi dan informasi.

---

## Nokos (v2.6)

Tab **Nokos** di navbar (menggantikan Camera) — nomor virtual + OTP via
Zenex Core API, langsung dari aplikasi (tanpa perantara bot/server).

- `ui/screens/NokosScreen.kt` — layar Nokos: Ambil Nomor (aplikasi
  terpopuler dari `/v1/active-ranges`), Range Online, Nomor China (86),
  Custom Range (`4473845XXX`), Nomor Saya, pantau SMS otomatis tiap 5 detik
  selama layar terbuka, tombol salin nomor/kode. Tanpa batas per HP: tiap perangkat
  bisa ambil nomor sepuasnya, dan SMS lama pemilik nomor sebelumnya
  tidak ikut tampil.
- Kunci akses Zenex disimpan langsung di kode (`NokosScreen.kt`), dipecah
  jadi beberapa potong dan dirakit saat dipakai, supaya tidak langsung
  ketahuan kalau dibaca sekilas. Semua potongan ada di satu file itu supaya
  build tidak gagal kalau file config tertinggal versi lamanya (v2.4 gagal
  di GitHub Actions karena potongan di `NokosConfig.kt` tidak ikut ter-push).
  Ini penyamaran saja, bukan pengamanan penuh: siapa pun yang membongkar
  APK tetap bisa menemukannya. Jangan bagikan APK ini ke sembarang orang
  kalau tidak mau jatah saldonya dipakai orang lain.

## Akun Berbayar (v2.10, Supabase)

Aplikasi berbayar: pengguna daftar sendiri, owner yang mengaktifkan.

- Pengguna membuka aplikasi, pilih **Daftar**, isi username + kata sandi.
  Akun langsung tersimpan dengan status **pending** dan aplikasi
  menampilkan layar "Menunggu Aktivasi" + tombol **Chat Owner** (link di
  `OWNER_CONTACT_URL` pada `AuthConfig.kt`).
- Layar pending memantau perubahan akun lewat **Supabase Realtime**
  (websocket Phoenix) — begitu owner mengaktifkan, layar langsung
  kembali ke layar masuk. Pengecekan tiap 15 detik tetap jalan sebagai
  cadangan kalau koneksi realtime putus.
- Owner masuk dengan akun yang sudah ada sejak awal: username `Zyexe`,
  kata sandi `zyegram`. Di **Panel Owner** (Pengaturan → Akun → Panel
  Owner) terlihat semua yang menunggu aktivasi; owner menekan **Harian**
  (1 hari), **Bulanan** (30 hari), atau **Tahunan** (365 hari) — atau isi
  sendiri jumlah + satuan (misal 7 hari, 3 bulan, 2 tahun, maks 10 tahun)
  — untuk mengaktifkan. Perpanjang akun aktif juga pakai input yang sama.
  Di sana juga bisa hapus akun.
- Kalau masa akun habis, muncul pop-up "Masa akun telah habis, silakan
  contact owner untuk perpanjangan".
- Database: Supabase Postgres. Kata sandi di-hash bcrypt di tabel
  `account_secrets` yang terkunci total; semua aksi lewat fungsi
  `SECURITY DEFINER` di `supabase-accounts.sql` (lihat
  `README-SUPABASE.md` untuk cara pasang: buat proyek, jalankan SQL,
  isi `SUPABASE_URL` + `SUPABASE_ANON_KEY` di `AuthConfig.kt`).
  Server bot tidak lagi dipakai untuk akun.
- File-file: `ui/AuthViewModel.kt`, `ui/screens/AuthScreen.kt`,
  `ui/screens/OwnerPanelScreen.kt`, `ui/screens/AuthApi.kt` (RPC
  PostgREST), `ui/screens/SupabaseRealtime.kt` (websocket Phoenix,
  tanpa library tambahan — memakai OkHttp yang sudah ada),
  `ui/screens/AuthConfig.kt`.
- **v2.12 (perbaikan build):** GitHub Actions run #26 gagal dengan 10 error
  kompilasi — `MainActivity` memakai smart-cast pada properti `by`
  (tidak bisa), dan `SettingsScreen` kehilangan definisi
  `ColorPaletteChip` + `SettingsActionListItem` yang ikut terhapus saat
  Credits dihapus di v2.7. Keduanya dikembalikan dari sumber asli;
  kartu Donate dihapus sekalian (sesuai "semua credit hapus aja").

## Nekopoi (18+) — baru

Kategori baru di tab Tools (SEARCH -> Tools -> tab "Nekopoi").

- `data/remote/NekopoiRepository.kt` — port Kotlin dari `nekopoi_scraper.js`:
  list homepage / `?s=<query>` / `/category/<cat>/` + paginasi, detail post
  (server stream + link unduh per kualitas), dan `resolveM3u8()`:
  embed streampoi -> cari `file: "https://...m3u8"` -> HLS.
- `ui/screens/NekopoiScreen.kt` — `NekopoiTool()`:
  gate 18+ dulu, lalu daftar (thumbnail via Coil, judul, tanggal, seri, genre),
  cari + kategori + halaman Sebelumnya/Berikutnya, klik item -> detail.
  Tombol "Putar Server N" mengambil .m3u8 lalu memutar langsung di APK
  dengan ExoPlayer (Media3, lihat `libs.versions.toml` + `app/build.gradle.kts`).
  Kalau embed bukan streampoi / m3u8 tidak ketemu, pakai tombol "Browser".
  Link unduh kebanyakan dibungkus shortener (ouo.io dkk) — di APK dibuka
  manual di browser, tidak di-bypass otomatis.
- `nekopoi_scraper.js` di root repo — versi Node companion (tanpa dependency),
  CLI sama seperti sebelumnya: `--pages`, `--query`, `--cat`, `--url`, `--dl`, `--mp4`, `--out`.
  Test cepat di server: `node nekopoi_scraper.js --query hitori --out hasil.json`
  lalu `node nekopoi_scraper.js --url <url-post>`.

Catatan: situs sumber sering diblokir / di-reset oleh provider di Indonesia.
Kalau list kosong di APK, itu biasanya blokir jaringan, bukan bug UI —
coba lagi dengan koneksi lain. Konten kategori ini hanya untuk 18+.

## Login — perbaikan tampilan & sesi tersimpan

**Teks kadang tidak kelihatan (`AuthScreen.kt`):**
- `AuthField` sekarang memakai warna eksplisit, bukan default M3:
  teks input putih penuh, label `#C2D0E8`, ikon putih/terang, kursor Accent,
  border fokus Accent, border tidak fokus `#4A618F` (dulu `#26395C`, hampir
  tak terlihat), container field solid `#0E1930`.
- Kartu login dulu `White 6%` (transparan, glow biru di belakang tembus)
  -> sekarang solid `#0E1930` dengan border putih 22%.
- Subtitle / teks sekunder dulu `Muted #9DB0CC` -> sekarang `#D3DEF2`,
  judul + subtitle diberi shadow hitam supaya tetap kebaca di atas glow.
- Teks non-aktif di toggle Masuk/Daftar dibuat lebih terang, error
  dimasukkan ke chip merah gelap `#3A0E14` dengan teks `#FFB3BA`.

**Keluar APK disuruh login lagi (`AuthViewModel.kt`, `MainActivity.kt`):**
- `saveSession()` pakai `commit()` (sinkron), bukan `apply()` — sesi harus
  sudah di disk sebelum state jadi LoggedIn. Dengan `apply()`, kalau
  aplikasi langsung dimatikan setelah login, tulisannya bisa hilang.
- `normalizeExpiry()`: `expires_at` 0 untuk owner tidak lagi dianggap
  kedaluwarsa (pakai +30 hari), dan nilai dalam detik (bukan milidetik)
  dikali 1000 — dulu nilai detik selalu `< currentTimeMillis()` sehingga
  sesi selalu dianggap habis saat `restore()`.
- `restore()`: gagal cek ke server (jaringan / Supabase error) TIDAK lagi
  memanggil `logout()` dan menghapus sesi. Dulu error yang mengandung
  "tidak ditemukan" langsung menghapus sesi tersimpan.
- `backToLogin()` tidak lagi `clear()` total — username dipertahankan di
  prefs dan dipakai AuthScreen sebagai isi awal field (`savedUsername`).
  Kata sandi tetap tidak pernah disimpan.
- `MainActivity`: saat `AuthState.Checking`, tampilkan loading
  "Memuat sesi..." dulu, bukan langsung `AuthScreen` — dulu layar login
  sempat berkedip tiap buka aplikasi walau sesi sebenarnya masih ada.

## Nekopoi — kenapa di Indonesia kadang gagal, dan apa yang sudah diperbaiki
Error di screenshot: `Hostname nekopoi.care not verified ... DN: CN=*.ioh.co.id`
artinya provider (Indosat/IOH) memblokir lewat DNS: DNS ISP mengembalikan IP
halaman blokir, sertifikatnya jadi milik *.ioh.co.id, bukan nekopoi.care.
Situsnya sendiri masih hidup (cek langsung: HTTP 200).

Perbaikan di `NekopoiRepository.kt` (tanpa VPN):
1. Coba langsung dulu (cepat kalau pakai VPN / DNS pribadi).
2. Kalau gagal karena sertifikat/DNS diblokir, resolve IP asli lewat
   DNS-over-HTTPS (`dns.google` -> 172.67.157.174 / 104.21.14.33),
   lalu sambung ke IP itu dengan SNI `nekopoi.care` dan verifikasi
   sertifikat terhadap hostname asli. Diverifikasi dengan
   `curl --resolve nekopoi.care:443:172.67.157.174` -> HTTP 200.
3. Terakhir coba AllOrigins sebagai cadangan (sering 522, jangan diandalkan;
   corsproxy.io sekarang minta API key, codetabs 521).
Kalau semua gagal, pesan error di APK sekarang jelas: aktifkan VPN / DNS
pribadi (1.1.1.1), lalu tap Muat Daftar lagi. Thumbnail dibiarkan langsung
(tidak di-proxy) supaya dengan VPN tampil normal.

## Enhance Foto — sekarang offline (tidak lagi pakai iLoveIMG)
Dulu `EnhanceTool.kt` mengandalkan web orang lain: scrape token + CSRF dari
https://www.iloveimg.com/upscale-image, lalu POST ke api*.iloveimg.com.
Web mereka berubah sedikit saja -> token tidak ketemu / 403 / timeout.

Sekarang `OfflineEnhancer.kt` mengerjakan semuanya di HP, tanpa internet:
upscale bilinear 2x/4x (output dibatasi 4096px supaya tidak OOM) +
unsharp mask dari box-blur 3x3 + kontras/saturasi tipis, dengan slider
ketajaman 0.5-1.5. Tidak ada dependency baru, tidak ada model yang diunduh.
Jujur: ini mempertajam detail yang sudah ada, bukan AI super-resolution
yang menciptakan detail baru seperti Remini. Kalau mau AI beneran di HP,
langkah berikutnya adalah bundel model Real-ESRGAN (TFLite).

## Enhance Foto — AI Real-ESRGAN x4plus (gratis, offline)
Model: `app/src/main/assets/real_esrgan_x4plus_f32.tflite` (67.024.900 byte,
SHA-256 026fcdd456423335fee6a7d7a624722e286e7d98adce2d651491819eb41bad87,
BSD-3-Clause, export TFLite Qualcomm AI Hub v0.60.0 dari Real-ESRGAN-x4plus).
Sumber: https://huggingface.co/Mogfbkx/pixellift-models
(file models/real_esrgan_x4plus_f32.tflite, input [1,128,128,3] float32
NHWC 0..1, output [1,512,512,3] float32 NHWC 0..1, 4x).

Cara kerja (`RealEsrganUpscaler.kt`): foto dipotong tile 128x128 overlap
16px, tiap tile di-AI-kan (GPU delegate kalau bisa, jatuh ke CPU XNNPACK
4 thread kalau tidak), lalu disambung ambil bagian tengah tiap tile.
Input AI dibatasi max 768px sisi terpanjang supaya waktu masuk akal
(x4plus itu berat; di CPU satu tile bisa 0,5-2 detik). Mode 2x = jalankan
4x lalu downscale ke 2x. Mode Offline (cepat) di `OfflineEnhancer.kt`
tetap ada sebagai fallback kalau model tidak ada / HP terlalu lambat.
APK jadi ~70 MB lebih besar karena model ikut di dalam APK.
Catatan: /setup mengunggah model 67 MB ke GitHub via API (limit blob
100 MB, base64 ~89 MB) — bisa lambat. Kalau /setup gagal di file ini,
opsi berikutnya adalah download-on-demand: model diunduh sekali di HP
saat pertama pakai AI, lalu tersimpan dan offline selamanya.

## Nekopoi — Tombol VPN Anti-Blokir (on/off)

Indosat/IOH memblokir nekopoi.care lewat DNS (DNS ISP mengembalikan IP
halaman blokir + sertifikat *.ioh.co.id). DoH/proxy di dalam kode
kadang masih gagal di HP, jadi ada tombol **VPN Anti-Blokir** di atas
daftar Nekopoi.

Jujur: ini BUKAN VPN full (tidak ada server) — ini VpnService yang
hanya mengalihkan query DNS sistem ke 1.1.1.1 lewat DNS-over-HTTPS
(`DnsVpnService.kt`, route /32 hanya untuk 1.1.1.1/1.0.0.1, trafik
lain tetap langsung). Karena blokirnya DNS saja, itu cukup: DNS yang
dijawab 1.1.1.1 mengembalikan IP Cloudflare asli + sertifikat benar.

Cara pakai: nyalakan tombolnya, izinkan dialog VPN sistem sekali,
lalu tap "Muat Daftar". Matikan lagi kalau sudah selesai.

## Roblox — Buat Akun Roblox di APK

Kategori baru "Roblox" di Tools (`RobloxScreen.kt`).

Alur resmi Roblox (dicek 2027-01-02): buka
https://www.roblox.com/createaccount, isi tanggal lahir, username,
password, gender, lalu Sign Up. Kalau muncul CAPTCHA (Arkose
FunCaptcha), captcha itu tampil DI DALAM WebView di APK dan user yang
menyelesaikannya sendiri. Selesai -> Roblox mengarahkan ke /home dan
tool menampilkan pesan sukses.

Sengaja TIDAK dibuat bot: tidak ada isi form otomatis, tidak ada
daftar lewat API, tidak ada jasa solver captcha — akun hasil bot akan
diblokir Roblox. WebView mengaktifkan JavaScript + cookie pihak ketiga
supaya FunCaptcha (arkoselabs.com / funcaptcha.com) bisa dimuat.

## Roblox — Hybrid: form asli di APK + captcha di WebView

`RobloxScreen.kt` (form) + `RobloxSignupRepository.kt` (API).

Form (username, password, tanggal lahir, gender) adalah UI asli
aplikasi. Aplikasi mengirim pendaftaran ke API resmi Roblox
(`POST auth.roblox.com/v2/signup`, diawali warmup + cek username
`POST /v1/usernames/validate` + CSRF). Kalau Roblox menjawab 403
dengan header `rblx-challenge-*`, metadata-nya (base64 JSON) diambil
`dataExchangeBlob` + `unifiedCaptchaId`-nya, lalu widget Arkose
FunCaptcha (public key WEB_SIGNUP `A2A14B1D-...`) ditampilkan di
WebView kecil — user menyelesaikan puzzle-nya sendiri, tokennya
dikirim ke `POST apis.roblox.com/challenge/v1/continue`, lalu signup
diulang dengan header challenge. 200 = akun jadi.

Batasan (jujur): challenge selain FunCaptcha (captchav2 "Press &
Hold" / proofofwork) tidak didukung dan dialihkan ke form web.
Token captcha hasil puzzle manusia kadang ditolak Roblox di jalur
API ini — kalau begitu, UI menawarkan daftar lewat form web
(RobloxSignupWebView) sebagai cadangan, yang selalu bisa karena
jalur resmi. Daftar berulang dari satu IP cepat kena rate limit 429.

## Nekopoi — Ad Blocker otomatis + anti-redirect pemutar

- **Ad Blocker (DNS):** begitu tombol VPN Anti-Blokir dinyalakan,
  Ad Blocker ikut nyala otomatis (bisa dimatikan sendiri dari kartu
  VPN tanpa mematikan VPN). `DnsVpnService` memeriksa nama domain
  di setiap query DNS; kalau domainnya ada di daftar iklan/tracker
  (doubleclick, googlesyndication, popads, adsterra, exoclick, dll.),
  query dijawab NXDOMAIN — iklan tidak pernah dimuat. Shortener
  (ouo.io dkk.) sengaja tidak diblokir karena link unduh melewatinya.
- **Anti-redirect pemutar WebView:** kalau halaman embed mencoba
  memindahkan halaman utama ke situs lain (iklan/popup), navigasi
  itu diblokir dan WebView otomatis balik ke halaman video-nya.
  Popup (window.open) dimatikan. Redirect server dan resource video
  (CDN, .m3u8) tidak kena aturan ini.

## Roblox — WebView fallback pakai UA desktop

`RobloxSignupWebView` memakai User-Agent desktop Chrome. Dengan UA
mobile, Roblox menampilkan layar perantara "Jelajahi Roblox di
aplikasi seluler kami" (tombol "Lanjutkan di Aplikasi") dan form
signup tidak langsung terlihat. Dengan UA desktop, form signup
desktop langsung tampil dan captcha (termasuk captchav2 "Press &
Hold") bisa diselesaikan di tempat.

## Roblox — DIHAPUS (2027-01-02)

Fitur Roblox (form hybrid + WebView fallback) dihapus atas permintaan
user — fokus balik ke Nekopoi. File yang dihapus:
`app/src/main/java/com/example/ui/screens/RobloxScreen.kt`,
`app/src/main/java/com/example/data/remote/RobloxSignupRepository.kt`,
plus kategori "Roblox" di `ToolsScreen.kt`. Alasan: signup API Roblox
sering melempar challenge captchav2 (PerimeterX) yang tidak bisa
ditangani di APK, dan tidak ada solver gratis untuk itu.

## Nekopoi — VPN pakai AdGuard DNS (2027-01-02)

DNS VPN sekarang memakai AdGuard DNS (`dns.adguard-dns.com`,
94.140.14.14 / 94.140.15.15) sebagai resolver DoH utama, cadangan
`dns.google`. Alasan: AdGuard DNS punya blokir iklan/tracker/malware
server-side (daftar blokir mereka jauh lebih besar dari daftar lokal
~50 domain di `AdBlockList`), jadi iklan berkurang jauh lebih banyak
daripada waktu DNS-nya masih 1.1.1.1. Daftar lokal tetap dipertahankan
sebagai lapis kedua. Blokir DNS tetap tidak bisa menghentikan iklan
yang domainnya sama dengan host videonya atau yang disisipkan ke
dalam stream video — itu batas cara DNS, bukan bug.

## Nekopoi — Perbaiki VPN AdGuard yang tidak menjawab DNS (2027-01-02)

Bug yang dilaporkan user (screenshot 04:36): VPN nyala (ikon VPN
tampil, toggle on) tapi daftar tetap gagal "Unable to resolve host".
Penyebabnya: route /32 untuk 94.140.14.14 menangkap SEMUA trafik ke
IP itu, termasuk koneksi TCP DoH milik service VPN sendiri. Request
DoH ke dns.adguard-dns.com masuk ke tunnel lalu dibuang loop paket
(yang hanya menjawab UDP/53) — DoH tidak pernah kembali, query DNS
tidak pernah terjawab. Perbaikan: `dohClient` sekarang memakai
SocketFactory yang memanggil `VpnService.protect()` pada setiap
socket SEBELUM connect, supaya koneksi DoH-nya langsung lewat
jaringan biasa, bukan lewat tunnel. Pelajaran: setiap kali IP
endpoint DoH masuk ke dalam route /32 VPN, socket upstream-nya
WAJIB di-protect. (Waktu DNS-nya masih 1.1.1.1, bug ini tidak muncul
karena DoH-nya ke dns.google/8.8.8.8 yang tidak ada di route.)

## Chat Global + Kelola Akun (2027-01-02)

- **Chat Global** (tab Chat di navbar bawah, sebelah Nokos): ngobrol bareng
  semua user aplikasi. Pesan tersimpan di Supabase
  (`global_chat_messages`), diambil ulang tiap 4 detik (polling).
  Bisa kirim (max 500 karakter, 1 pesan / 3 detik), balas pesan
  (tahan pesan > Balas), hapus pesan sendiri (tahan pesan > Hapus);
  owner boleh hapus pesan siapa pun. Tidak ada filter kata otomatis
  — owner menghapus manual.
- **Kelola Akun** (Settings > Akun > Kelola Akun):
  - Ubah kata sandi (verifikasi kata sandi lama di server).
  - Perpanjang masa aktif: pilih durasi (7 hari, 30 hari, 3 bulan,
    6 bulan, 1 tahun, atau jumlah sendiri hari/bulan/tahun),
    lihat tanggal habis yang baru, lalu ajukan ke owner.
    Permintaan muncul di Panel Owner (bagian "Permintaan
    Perpanjang"); owner menyetujui dengan extend_account yang
    sudah ada. Pembayaran diurus di luar aplikasi (chat owner).
- **WAJIB sebelum dipakai:** jalankan
  `project/supabase_chat_account.sql` di Supabase SQL Editor
  (sekali saja). File itu membuat tabel `global_chat_messages`
  + `extend_requests` dan fungsi RPC `delete_chat_message`,
  `change_password`, `request_extension`, `my_extend_request`,
  `list_extend_requests`, `decide_extend_request`. SQL-nya
  mengasumsikan tabel akun bernama `accounts` dengan kolom
  username / password_hash (bcrypt pgcrypto) / plan /
  expires_at / created_at / status — sesuaikan kalau beda.

- Chat Global: riwayat pesan dihapus otomatis tiap jam 00.00 WIB
  (pg_cron di `supabase_chat_account.sql`, jadwal `0 17 * * *`
  UTC) supaya tabel tidak membengkak.

## UI Chat Global & Panel Owner (redesain 2027-01-02)
- Chat Global: kolom tulis tidak lagi tertutup navbar mengambang
  (padding bawah memakai `LocalNavSpace`), ada header berikon +
  tombol muat ulang, empty state "Belum ada pesan" saat chat masih
  kosong, gelembung pesan membulat dengan badge OWNER, status/error
  tampil sebagai kartu, tombol kirim bulat.
- Panel Owner: header dengan avatar huruf awal + nama owner, 3 kartu
  ringkasan (Menunggu / Perpanjang / Akun Aktif), judul seksi berikon
  + hitungan, kartu akun dengan avatar + chip status (Menunggu /
  Aktif / Habis / Perpanjang), empty state tiap seksi, pemilih durasi
  dalam kotak berbingkai. Semua aksi tetap sama (aktivasi, perpanjang,
  setujui/tolak permintaan, hapus akun).
- Perbaikan SQL: `supabase_chat_account.sql` kini menyertakan
  `GRANT SELECT, INSERT ... TO anon, authenticated` + `GRANT USAGE`
  pada sequence id — tanpa ini PostgREST menolak dengan error 42501
  "permission denied for table" walaupun RLS policy sudah ada
  (policy hanya menyaring baris, GRANT-lah yang memberi hak akses).

## Kontak owner untuk user pending (2027-01-02)
- Layar "Menunggu Aktivasi" kini menampilkan dua tombol: **Chat via
  WhatsApp** (`wa.me/62895321308269`, pesan sudah terisi otomatis
  dengan username yang minta aktivasi) dan **Chat via Telegram**
  (`t.me/Zyexe`). Sebelumnya tombol "Chat Owner" tidak pernah tampil
  karena `OWNER_CONTACT_URL` masih kosong.
- Kontak owner didefinisikan di `AuthConfig.kt` (`OWNER_WHATSAPP_URL`,
  `OWNER_TELEGRAM_URL`, `OWNER_CONTACT_URL` = WhatsApp) — ganti di
  satu tempat itu kalau nomor/username berubah. Tombol "Hubungi
  Owner" di Kelola Akun juga memakai `OWNER_CONTACT_URL` yang sama.
